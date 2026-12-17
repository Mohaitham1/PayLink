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

/** Adapter for ElectroCo (electricity): REST and JSON, API v1. */
@Component
public class ElectroCoAdapter implements BillerAdapter {

  private static final Map<String, String> REASONS =
      Map.of("AMOUNT_MISMATCH", "AMOUNT_MISMATCH", "METER_NOT_FOUND", "ACCOUNT_NOT_FOUND");

  private final BillerHttpClient http;
  private final JsonMapper jsonMapper;
  private final String baseUrl;

  /** Creates the adapter. */
  public ElectroCoAdapter(
      BillerHttpClient http,
      JsonMapper jsonMapper,
      @Value("${paylink.billers.electroco.base-url}") String baseUrl) {
    this.http = http;
    this.jsonMapper = jsonMapper;
    this.baseUrl = baseUrl;
  }

  @Override
  public String billerCode() {
    return "ELECTROCO";
  }

  @Override
  public BillInquiryResult inquire(BillInquiryRequest request) {
    String meter = requireInput(request.inputValues(), "meter_number");
    HttpResult response =
        http.get(
            baseUrl + "/api/bills/" + URLEncoder.encode(meter, StandardCharsets.UTF_8), Map.of());

    if (response.status() == 404) {
      throw new DomainExceptions.NotFoundRequestException("BILL_NOT_FOUND");
    }
    if (response.status() != 200) {
      throw new BillerUnavailableException("ElectroCo answered " + response.status());
    }
    Map<?, ?> body = parse(response.body());
    return new BillInquiryResult(Money.of(new BigDecimal(String.valueOf(body.get("amountDue")))));
  }

  @Override
  public BillerPaymentResult pay(BillerPaymentRequest request) {
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("reference", request.reference());
    payload.put("meterNumber", requireInput(request.inputValues(), "meter_number"));
    payload.put("amount", request.amount().amount());

    try {
      HttpResult response =
          http.post(
              baseUrl + "/api/payments",
              "application/json",
              jsonMapper.writeValueAsString(payload),
              Map.of());
      return toResult(response);
    } catch (BillerUnavailableException exception) {
      return BillerPaymentResult.timedOut();
    }
  }

  @Override
  public BillerPaymentResult queryStatus(String reference) {
    try {
      return toResult(
          http.get(
              baseUrl + "/api/payments/" + URLEncoder.encode(reference, StandardCharsets.UTF_8),
              Map.of()));
    } catch (BillerUnavailableException exception) {
      return BillerPaymentResult.timedOut();
    }
  }

  /** Anything that is not a clear PAID, REFUSED or 404 is treated as "no safe answer". */
  private BillerPaymentResult toResult(HttpResult response) {
    if (response.status() == 404) {
      return BillerPaymentResult.notFound();
    }
    if (response.status() >= 500) {
      return BillerPaymentResult.timedOut();
    }
    Map<?, ?> body = parse(response.body());
    if ("PAID".equals(body.get("status"))) {
      return BillerPaymentResult.confirmed(String.valueOf(body.get("transactionId")));
    }
    if ("REFUSED".equals(body.get("status"))) {
      String code = String.valueOf(body.get("errorCode"));
      return BillerPaymentResult.refused(
          REASONS.getOrDefault(code, BillerContracts.BILLER_REFUSED));
    }
    return BillerPaymentResult.timedOut();
  }

  private Map<?, ?> parse(String body) {
    try {
      return jsonMapper.readValue(body, Map.class);
    } catch (RuntimeException exception) {
      throw new BillerUnavailableException("invalid ElectroCo response", exception);
    }
  }
}