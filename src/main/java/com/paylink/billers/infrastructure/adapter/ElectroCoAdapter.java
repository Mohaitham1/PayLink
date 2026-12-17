package com.paylink.billers.infrastructure.adapter;

import com.paylink.billers.domain.exception.BillerUnavailableException;
import com.paylink.billers.domain.model.BillerContracts;
import com.paylink.billers.domain.model.BillerContracts.BillInquiryRequest;
import com.paylink.billers.domain.model.BillerContracts.BillInquiryResult;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentRequest;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentResult;
import com.paylink.billers.domain.port.BillerAdapter;
import com.paylink.billers.infrastructure.http.BillerHttpClient;
import com.paylink.billers.infrastructure.http.BillerHttpClient.HttpResult;
import com.paylink.shared.exception.DomainExceptions;
import com.paylink.shared.util.Money;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Adapter for ElectroCo (electricity): REST and JSON, API v2 (piasters, signed requests). */
@Component
public class ElectroCoAdapter implements BillerAdapter {

  private static final Map<String, String> REASONS =
      Map.of("AMOUNT_MISMATCH", "AMOUNT_MISMATCH", "METER_NOT_FOUND", "ACCOUNT_NOT_FOUND");

  private final BillerHttpClient http;
  private final JsonMapper jsonMapper;
  private final ElectroCoRequestSigner signer;
  private final String baseUrl;

  /** Creates the adapter. */
  public ElectroCoAdapter(
      BillerHttpClient http,
      JsonMapper jsonMapper,
      ElectroCoRequestSigner signer,
      @Value("${paylink.billers.electroco.base-url}") String baseUrl) {
    this.http = http;
    this.jsonMapper = jsonMapper;
    this.signer = signer;
    this.baseUrl = baseUrl;
  }

  @Override
  public String billerCode() {
    return "ELECTROCO";
  }

  @Override
  public BillInquiryResult inquire(BillInquiryRequest request) {
    String meter = requireInput(request.inputValues(), "meter_number");
    String path = "/api/v2/bills?meter_no=" + URLEncoder.encode(meter, StandardCharsets.UTF_8);
    HttpResult response = http.get(baseUrl + path, signedHeaders("GET", path, ""));

    if (response.status() == 404) {
      throw new DomainExceptions.NotFoundRequestException("BILL_NOT_FOUND");
    }
    if (response.status() != 200) {
      throw new BillerUnavailableException("ElectroCo answered " + response.status());
    }
    Map<?, ?> body = parse(response.body());
    long piasters = Long.parseLong(String.valueOf(body.get("amount_due_piasters")));
    return new BillInquiryResult(Money.of(BigDecimal.valueOf(piasters, 2)));
  }

  @Override
  public BillerPaymentResult pay(BillerPaymentRequest request) {
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("payment_ref", request.reference());
    payload.put("meter_no", requireInput(request.inputValues(), "meter_number"));
    payload.put("amount_piasters", request.amount().amount().movePointRight(2).longValueExact());

    String path = "/api/v2/payments";
    String body = jsonMapper.writeValueAsString(payload);
    try {
      return toResult(
          http.post(baseUrl + path, "application/json", body, signedHeaders("POST", path, body)));
    } catch (BillerUnavailableException exception) {
      return BillerPaymentResult.timedOut();
    }
  }

  @Override
  public BillerPaymentResult queryStatus(String reference) {
    String path = "/api/v2/payments/" + URLEncoder.encode(reference, StandardCharsets.UTF_8);
    try {
      return toResult(http.get(baseUrl + path, signedHeaders("GET", path, "")));
    } catch (BillerUnavailableException exception) {
      return BillerPaymentResult.timedOut();
    }
  }

  private Map<String, String> signedHeaders(String method, String path, String body) {
    return Map.of("X-Signature", signer.sign(method, path, body));
  }

  /** Anything that is not a clear PAID, REFUSED or 404 is treated as "no safe answer". */
  private BillerPaymentResult toResult(HttpResult response) {
    if (response.status() == 404) {
      return BillerPaymentResult.notFound();
    }
    if (response.status() >= 400) {
      return response.status() == 422 ? refusal(response) : BillerPaymentResult.timedOut();
    }
    Map<?, ?> body = parse(response.body());
    if ("PAID".equals(body.get("result"))) {
      return BillerPaymentResult.confirmed(String.valueOf(body.get("txn_id")));
    }
    return BillerPaymentResult.timedOut();
  }

  private BillerPaymentResult refusal(HttpResult response) {
    Map<?, ?> body = parse(response.body());
    if (!"REFUSED".equals(body.get("result"))) {
      return BillerPaymentResult.timedOut();
    }
    String code = String.valueOf(body.get("error_code"));
    return BillerPaymentResult.refused(REASONS.getOrDefault(code, BillerContracts.BILLER_REFUSED));
  }

  private Map<?, ?> parse(String body) {
    try {
      return jsonMapper.readValue(body, Map.class);
    } catch (RuntimeException exception) {
      throw new BillerUnavailableException("invalid ElectroCo response", exception);
    }
  }
}