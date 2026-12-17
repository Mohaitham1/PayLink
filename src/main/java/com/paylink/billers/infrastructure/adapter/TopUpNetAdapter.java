package com.paylink.billers.infrastructure.adapter;

import com.paylink.billers.domain.exception.BillerUnavailableException;
import com.paylink.billers.domain.model.BillerContracts;
import com.paylink.billers.domain.model.BillerContracts.BillerCallback;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentRequest;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentResult;
import com.paylink.billers.domain.port.BillerAdapter;
import com.paylink.billers.infrastructure.http.BillerHttpClient;
import com.paylink.billers.infrastructure.http.BillerHttpClient.HttpResult;
import com.paylink.shared.exception.DomainExceptions;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Adapter for TopUpNet (mobile top-up): REST and JSON, answers "accepted" then calls back. */
@Component
public class TopUpNetAdapter implements BillerAdapter {

  private final BillerHttpClient http;
  private final JsonMapper jsonMapper;
  private final String baseUrl;
  private final String callbackUrl;

  /** Creates the adapter. */
  public TopUpNetAdapter(
      BillerHttpClient http,
      JsonMapper jsonMapper,
      @Value("${paylink.billers.topupnet.base-url}") String baseUrl,
      @Value("${paylink.billers.topupnet.callback-url}") String callbackUrl) {
    this.http = http;
    this.jsonMapper = jsonMapper;
    this.baseUrl = baseUrl;
    this.callbackUrl = callbackUrl;
  }

  @Override
  public String billerCode() {
    return "TOPUPNET";
  }

  @Override
  public BillerPaymentResult pay(BillerPaymentRequest request) {
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("reference", request.reference());
    payload.put("phoneNumber", requireInput(request.inputValues(), "phone_number"));
    payload.put("amount", request.amount().amount());
    payload.put("callbackUrl", callbackUrl);

    try {
      HttpResult response =
          http.post(
              baseUrl + "/api/topups",
              "application/json",
              jsonMapper.writeValueAsString(payload),
              Map.of());
      if (response.status() == 202) {
        return BillerPaymentResult.acceptedPending(
            String.valueOf(parse(response.body()).get("topupId")));
      }
      if (response.status() == 422) {
        String code = String.valueOf(parse(response.body()).get("errorCode"));
        return BillerPaymentResult.refused(
            "INVALID_NUMBER".equals(code) ? code : BillerContracts.BILLER_REFUSED);
      }
      return BillerPaymentResult.timedOut();
    } catch (BillerUnavailableException exception) {
      return BillerPaymentResult.timedOut();
    }
  }

  @Override
  public BillerPaymentResult queryStatus(String reference) {
    try {
      HttpResult response =
          http.get(
              baseUrl + "/api/topups/" + URLEncoder.encode(reference, StandardCharsets.UTF_8),
              Map.of());
      if (response.status() == 404) {
        return BillerPaymentResult.notFound();
      }
      if (response.status() != 200) {
        return BillerPaymentResult.timedOut();
      }
      return switch (String.valueOf(parse(response.body()).get("status"))) {
        case "SUCCESS" -> BillerPaymentResult.confirmed(reference);
        case "FAILED" -> BillerPaymentResult.refused(BillerContracts.BILLER_REFUSED);
        case "PENDING" -> BillerPaymentResult.acceptedPending(reference);
        default -> BillerPaymentResult.timedOut();
      };
    } catch (BillerUnavailableException exception) {
      return BillerPaymentResult.timedOut();
    }
  }

  @Override
  public BillerCallback parseCallback(String rawBody) {
    try {
      Map<?, ?> body = jsonMapper.readValue(rawBody, Map.class);
      String reference = String.valueOf(body.get("reference"));
      String status = String.valueOf(body.get("status"));
      Object error = body.get("errorCode");
      String reason = error == null 
          || String.valueOf(error).isBlank() ? null : String.valueOf(error);

      if ("null".equals(reference) || reference.isBlank()) {
        throw new DomainExceptions.BadRequestException("INVALID_CALLBACK");
      }
      if ("SUCCESS".equals(status)) {
        return new BillerCallback(reference, true, null);
      }
      if ("FAILED".equals(status)) {
        return new BillerCallback(
            reference, false, reason == null ? BillerContracts.BILLER_REFUSED : reason);
      }
      throw new DomainExceptions.BadRequestException("INVALID_CALLBACK");
    } catch (DomainExceptions.BadRequestException exception) {
      throw exception;
    } catch (RuntimeException exception) {
      throw new DomainExceptions.BadRequestException("INVALID_CALLBACK", exception);
    }
  }

  private Map<?, ?> parse(String body) {
    try {
      return jsonMapper.readValue(body, Map.class);
    } catch (RuntimeException exception) {
      throw new BillerUnavailableException("invalid TopUpNet response", exception);
    }
  }
}