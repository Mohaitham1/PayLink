import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Mock servers for ElectroCo (9101), AquaCo (9102) and TopUpNet (9103).
 * Change behaviour at runtime: POST http://localhost:PORT/control?mode=MODE
 * ElectroCo modes: normal, slow (12 s), error (500).
 * AquaCo modes: normal (2-4 s), fast, slow (12 s), error (500).
 * TopUpNet modes: normal, fail (callback FAILED), duplicate (callback twice), nocallback.
 * Test data: ElectroCo meter 12345678 = 350.00, 99999999 = not found, others 50.00.
 *            AquaCo account 123456 = 120.00, 999999 = not found, others 50.00.
 */
public final class MockBillers {

  private static final String CALLBACK_SECRET = 
    env("TOPUPNET_CALLBACK_SECRET", "dev-callback-secret");
  private static final String BILLER_ID = "b1000000-0000-0000-0000-000000000003";
  private static final String SIGNING_SECRET = env("ELECTROCO_SIGNING_SECRET", "dev-electroco-secret");
  private static final Map<String, String> MODES =
      new ConcurrentHashMap<>(Map.of("electroco", "normal", "aquaco", "normal", "topupnet", "normal"));
  private static final Map<String, String> STATE = new ConcurrentHashMap<>();
  private static final HttpClient CLIENT =
      HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

  private record Reply(int status, String body) {}

  private interface Handler {
    Reply handle(String method, String uri, String body, HttpExchange exchange) throws Exception;
  }

  public static void main(String[] args) throws Exception {
    start(9101, "electroco", MockBillers::electroCo);
    start(9102, "aquaco", MockBillers::aquaCo);
    start(9103, "topupnet", MockBillers::topUpNet);
    System.out.println("Mock billers running on 9101 (ElectroCo), 9102 (AquaCo), 9103 (TopUpNet)");
  }

  private static void start(int port, String name, Handler handler) throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
    server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
    server.createContext("/", exchange -> {
      String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
      String uri = exchange.getRequestURI().toString();
      Reply reply;
      try {
        if (uri.startsWith("/control")) {
          String mode = uri.substring(uri.indexOf("mode=") + 5);
          MODES.put(name, mode);
          reply = new Reply(200, "{\"mode\":\"" + mode + "\"}");
        } else {
          reply = handler.handle(exchange.getRequestMethod(), uri, body, exchange);
        }
      } catch (Exception exception) {
        reply = new Reply(500, "{\"error\":\"MOCK_FAILURE\"}");
      }
      byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
      exchange.getResponseHeaders()
          .set("Content-Type", name.equals("aquaco") ? "text/xml" : "application/json");
      exchange.sendResponseHeaders(reply.status(), bytes.length);
      try (var out = exchange.getResponseBody()) {
        out.write(bytes);
      }
    });
    server.start();
  }

  // ---------------------------------------------------------------- ElectroCo (v1 and v2)
  private static Reply electroCo(String method, String uri, String body, HttpExchange exchange)
      throws Exception {
    String mode = MODES.get("electroco");
    if (mode.equals("slow")) {
      Thread.sleep(12_000);
    }
    if (mode.equals("error")) {
      return new Reply(500, "{\"error\":\"INTERNAL\"}");
    }
    boolean v2 = uri.startsWith("/api/v2/");
    if (v2 && !sign(method + "\n" + uri + "\n" + body)
        .equals(exchange.getRequestHeaders().getFirst("X-Signature"))) {
      return new Reply(401, "{\"error\":\"INVALID_SIGNATURE\"}");
    }
    boolean isBill = uri.startsWith("/api/bills/") || uri.startsWith("/api/v2/bills?");
    boolean isPaymentPost = method.equals("POST") && uri.endsWith("/payments");
    if (method.equals("GET") && isBill) {
      String meter = v2 ? uri.substring(uri.indexOf("meter_no=") + 9) : uri.substring(11);
      BigDecimal bill = electroBill(meter);
      if (bill == null) {
        return new Reply(404, "{\"error\":\"METER_NOT_FOUND\"}");
      }
      return v2
          ? new Reply(200, "{\"meter_no\":\"" + meter + "\",\"amount_due_piasters\":"
              + bill.movePointRight(2).longValue() + "}")
          : new Reply(200, "{\"meterNumber\":\"" + meter + "\",\"amountDue\":" + bill + "}");
    }
    if (isPaymentPost) {
      String reference = json(body, v2 ? "payment_ref" : "reference");
      String meter = json(body, v2 ? "meter_no" : "meterNumber");
      BigDecimal amount = v2
          ? BigDecimal.valueOf(Long.parseLong(json(body, "amount_piasters")), 2)
          : new BigDecimal(json(body, "amount"));
      BigDecimal bill = electroBill(meter);
      String error = bill == null ? "METER_NOT_FOUND"
          : amount.compareTo(bill) != 0 ? "AMOUNT_MISMATCH" : null;
      if (error != null) {
        return new Reply(422, v2
            ? "{\"result\":\"REFUSED\",\"error_code\":\"" + error + "\"}"
            : "{\"status\":\"REFUSED\",\"errorCode\":\"" + error + "\"}");
      }
      STATE.put("electroco:" + reference, "PAID");
      return paidReply(v2, reference);
    }
    if (method.equals("GET") && uri.contains("/payments/")) {
      String reference = uri.substring(uri.lastIndexOf('/') + 1);
      return STATE.containsKey("electroco:" + reference)
          ? paidReply(v2, reference)
          : new Reply(404, "{\"error\":\"PAYMENT_NOT_FOUND\"}");
    }
    return new Reply(404, "{\"error\":\"NOT_FOUND\"}");
  }

  private static Reply paidReply(boolean v2, String reference) {
    return v2
        ? new Reply(200, "{\"result\":\"PAID\",\"txn_id\":\"EC-" + reference + "\"}")
        : new Reply(200, "{\"status\":\"PAID\",\"transactionId\":\"EC-" + reference + "\"}");
  }

  private static BigDecimal electroBill(String meter) {
    if (meter.equals("99999999")) {
      return null;
    }
    return meter.equals("12345678") ? new BigDecimal("350.00") : new BigDecimal("50.00");
  }

  // ---------------------------------------------------------------- AquaCo (XML)
  private static Reply aquaCo(String method, String uri, String body, HttpExchange exchange)
      throws Exception {
    String mode = MODES.get("aquaco");
    if (mode.equals("slow")) {
      Thread.sleep(12_000);
    } else if (mode.equals("normal")) {
      Thread.sleep(ThreadLocalRandom.current().nextLong(2000, 4000));
    }
    if (mode.equals("error")) {
      return new Reply(500, "<Fault><Code>AQ-500</Code><Message>Internal</Message></Fault>");
    }
    if (uri.equals("/aquaco/inquiry")) {
      BigDecimal bill = aquaBill(xml(body, "AccountNumber"));
      return bill == null
          ? fault("AQ-101", "Account not found")
          : new Reply(200, "<InquiryResponse><Status>OK</Status><AmountDue>" + bill
              + "</AmountDue></InquiryResponse>");
    }
    if (uri.equals("/aquaco/payment")) {
      String reference = xml(body, "Reference");
      BigDecimal bill = aquaBill(xml(body, "AccountNumber"));
      BigDecimal amount = new BigDecimal(xml(body, "Amount"));
      if (bill == null) {
        return fault("AQ-101", "Account not found");
      }
      if (amount.compareTo(bill) > 0) {
        return fault("AQ-201", "Amount above bill");
      }
      STATE.put("aquaco:" + reference, "PAID");
      return aquaPaid(reference);
    }
    if (uri.equals("/aquaco/status")) {
      String reference = xml(body, "Reference");
      return STATE.containsKey("aquaco:" + reference)
          ? aquaPaid(reference)
          : fault("AQ-301", "Payment not found");
    }
    return fault("AQ-404", "Unknown operation");
  }

  private static Reply aquaPaid(String reference) {
    return new Reply(200, "<PaymentResponse><Status>PAID</Status><TransactionId>AQ-" + reference
        + "</TransactionId></PaymentResponse>");
  }

  private static Reply fault(String code, String message) {
    return new Reply(200, "<Fault><Code>" + code + "</Code><Message>" + message
        + "</Message></Fault>");
  }

  private static BigDecimal aquaBill(String account) {
    if (account.equals("999999")) {
      return null;
    }
    return account.equals("123456") ? new BigDecimal("120.00") : new BigDecimal("50.00");
  }

  // ---------------------------------------------------------------- TopUpNet (async)
  private static Reply topUpNet(String method, String uri, String body, HttpExchange exchange) {
    String mode = MODES.get("topupnet");
    if (mode.equals("error")) {
      return new Reply(500, "{\"error\":\"INTERNAL\"}");
    }
    if (method.equals("POST") && uri.equals("/api/topups")) {
      String reference = json(body, "reference");
      if (!json(body, "phoneNumber").matches("^01[0125][0-9]{8}$")) {
        return new Reply(422, "{\"status\":\"REFUSED\",\"errorCode\":\"INVALID_NUMBER\"}");
      }
      STATE.put("topupnet:" + reference, "PENDING");
      String callbackUrl = json(body, "callbackUrl");
      Thread.startVirtualThread(() -> finishLater(reference, callbackUrl, mode));
      return new Reply(202, "{\"status\":\"ACCEPTED\",\"topupId\":\"TN-" + reference + "\"}");
    }
    if (method.equals("GET") && uri.startsWith("/api/topups/")) {
      String status = STATE.get("topupnet:" + uri.substring("/api/topups/".length()));
      return status == null
          ? new Reply(404, "{\"error\":\"NOT_FOUND\"}")
          : new Reply(200, "{\"status\":\"" + status + "\"}");
    }
    return new Reply(404, "{\"error\":\"NOT_FOUND\"}");
  }

  private static void finishLater(String reference, String callbackUrl, String mode) {
    try {
      Thread.sleep(3000);
      if (mode.equals("nocallback")) {
        return;
      }
      String status = mode.equals("fail") ? "FAILED" : "SUCCESS";
      STATE.put("topupnet:" + reference, status);
      String payload = "{\"billerId\":\"" + BILLER_ID + "\",\"callbackReference\":\"CB-"
          + reference + "\",\"paymentReference\":\"" + reference + "\",\"result\":\"" + status
          + "\",\"providerReference\":\"TN-" + reference + "\"}";
      sendCallback(callbackUrl, payload);
      if (mode.equals("duplicate")) {
        sendCallback(callbackUrl, payload);
      }
    } catch (Exception exception) {
      System.out.println("Callback failed: " + exception.getMessage());
    }
  }

  private static void sendCallback(String url, String payload) throws Exception {
    HttpRequest request = HttpRequest.newBuilder(URI.create(url))
        .header("Content-Type", "application/json")
        .header("X-Biller-Secret", CALLBACK_SECRET)
        .header("X-Callback-Secret", CALLBACK_SECRET)
        .POST(HttpRequest.BodyPublishers.ofString(payload))
        .build();
    HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    System.out.println("Callback sent, PayLink answered " + response.statusCode());
  }

  // ---------------------------------------------------------------- helpers
  private static String json(String body, String field) {
    Matcher matcher = Pattern.compile("\"" + field + "\"\\s*:\\s*\"?([^\",}]*)\"?").matcher(body);
    return matcher.find() ? matcher.group(1) : "";
  }

  private static String xml(String body, String tag) {
    Matcher matcher = Pattern.compile("<" + tag + ">([^<]*)</" + tag + ">").matcher(body);
    return matcher.find() ? matcher.group(1).trim() : "";
  }

  private static String sign(String canonical) throws Exception {
    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(new SecretKeySpec(SIGNING_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
    return HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
  }

  private static String env(String name, String fallback) {
    String value = System.getenv(name);
    return value == null || value.isBlank() ? fallback : value;
  }

  private MockBillers() {}
}