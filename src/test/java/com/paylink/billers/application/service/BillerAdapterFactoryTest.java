package com.paylink.billers.application.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.paylink.billers.domain.model.BillerContracts.BillerPaymentRequest;
import com.paylink.billers.domain.model.BillerContracts.BillerPaymentResult;
import com.paylink.billers.domain.port.BillerAdapter;
import com.paylink.shared.exception.DomainExceptions;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Unit tests for the adapter factory (also proves Hard Case 8: add a new biller). */
class BillerAdapterFactoryTest {

  private static BillerAdapter adapter(String code) {
    return new BillerAdapter() {
      @Override
      public String billerCode() {
        return code;
      }

      @Override
      public BillerPaymentResult pay(BillerPaymentRequest request) {
        return BillerPaymentResult.confirmed("X");
      }

      @Override
      public BillerPaymentResult queryStatus(String reference) {
        return BillerPaymentResult.notFound();
      }
    };
  }

  @Test
  void returnsTheAdapterForAknownCodeIgnoringCase() {
    BillerAdapter electro = adapter("ELECTROCO");
    BillerAdapterFactory factory = new BillerAdapterFactory(List.of(electro, adapter("AQUACO")));

    assertSame(electro, factory.getAdapter("electroco"));
    assertTrue(factory.isSupported("AQUACO"));
  }

  @Test
  void unknownCodeIsRejected() {
    BillerAdapterFactory factory = new BillerAdapterFactory(List.of(adapter("ELECTROCO")));

    assertFalse(factory.isSupported("FAWRY"));
    assertThrows(DomainExceptions.BadRequestException.class, () -> factory.getAdapter("FAWRY"));
  }

  @Test
  void hardCase8NewBillerNeedsOnlyAnewAdapter() {
    BillerAdapter dummy = adapter("DUMMYCO");

    BillerAdapterFactory factory =
        new BillerAdapterFactory(List.of(adapter("ELECTROCO"), dummy));

    assertSame(dummy, factory.getAdapter("DUMMYCO"));
  }
}