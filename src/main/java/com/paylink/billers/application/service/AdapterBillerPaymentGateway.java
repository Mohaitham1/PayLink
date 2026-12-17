package com.paylink.billers.application.service;

import com.paylink.billercatalog.application.service.BillerCatalogService;
import com.paylink.billers.domain.exception.BillerUnavailableException;
import com.paylink.billers.domain.model.BillerContracts.BillInquiryRequest;
import com.paylink.billers.domain.model.BillerContracts.BillInquiryResult;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentRequest;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentResult;
import com.paylink.billers.domain.port.BillerAdapter;
import com.paylink.payments.application.BillerPaymentGateway;
import com.paylink.shared.exception.DomainExceptions;
import com.paylink.shared.util.Money;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Connects Payment Processing to the biller adapters. It picks the adapter by the biller code of
 * the service and translates adapter results into the gateway contract.
 */
@Component
public class AdapterBillerPaymentGateway implements BillerPaymentGateway {

  private final BillerCatalogService catalogService;
  private final BillerAdapterFactory adapterFactory;

  /** Creates the gateway. */
  public AdapterBillerPaymentGateway(
      BillerCatalogService catalogService, BillerAdapterFactory adapterFactory) {
    this.catalogService = catalogService;
    this.adapterFactory = adapterFactory;
  }

  @Override
  public ProviderInquiryResult inquire(UUID billerServiceId, Map<String, String> inputValues) {
    BillerAdapter adapter = adapterFor(billerServiceId);
    try {
      BillInquiryResult result = adapter.inquire(new BillInquiryRequest(inputValues));
      return new ProviderInquiryResult(Outcome.APPROVED, result.amountDue().amount(), null, null);
    } catch (DomainExceptions.NotFoundRequestException exception) {
      return new ProviderInquiryResult(Outcome.DECLINED, null, null, "BILL_NOT_FOUND");
    } catch (DomainExceptions.BadRequestException exception) {
      return new ProviderInquiryResult(Outcome.DECLINED, null, null, exception.getMessage());
    } catch (BillerUnavailableException exception) {
      return new ProviderInquiryResult(Outcome.UNKNOWN, null, null, "BILLER_UNAVAILABLE");
    }
  }

  @Override
  public ProviderResult pay(
      UUID billerServiceId,
      String paymentReference,
      BigDecimal amount,
      Map<String, String> inputValues) {
    BillerPaymentResult result =
        adapterFor(billerServiceId)
            .pay(new BillerPaymentRequest(paymentReference, Money.of(amount), inputValues));

    return switch (result.outcome()) {
      case CONFIRMED -> new ProviderResult(Outcome.APPROVED, result.billerReference(), null);
      case REFUSED -> new ProviderResult(Outcome.DECLINED, null, result.reasonCode());
      case ACCEPTED_PENDING ->
          new ProviderResult(Outcome.ACCEPTED, result.billerReference(), null);
      case TIMED_OUT -> new ProviderResult(Outcome.UNKNOWN, null, "BILLER_TIMEOUT");
      case NOT_FOUND -> new ProviderResult(Outcome.UNKNOWN, null, "BILLER_OUTCOME_UNKNOWN");
    };
  }

  private BillerAdapter adapterFor(UUID billerServiceId) {
    return adapterFactory.getAdapter(catalogService.findBillerCodeByServiceId(billerServiceId));
  }
}