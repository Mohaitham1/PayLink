package com.paylink.billers.infrastructure.adapter;

import com.paylink.billers.application.port.BillerCallbackPort;
import com.paylink.billers.infrastructure.persistence.entity.BillerCallbackEventEntity;
import com.paylink.billers.infrastructure.persistence.repository.BillerCallbackEventJpaRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stores biller callback events so a repeated callback is never applied twice (Hard Case 6).
 * Payment Processing locks the payment row before calling this, so two identical callbacks for
 * one payment are never registered at the same moment.
 */
@Component
public class BillerCallbackPortAdapter implements BillerCallbackPort {

  private final BillerCallbackEventJpaRepository events;

  public BillerCallbackPortAdapter(BillerCallbackEventJpaRepository events) {
    this.events = events;
  }

  @Override
  @Transactional
  public CallbackRegistration register(
      UUID billerId, UUID paymentId, String callbackReference, String payloadHash) {
    Optional<BillerCallbackEventEntity> existing =
        events.findByBillerIdAndCallbackReference(billerId, callbackReference);

    if (existing.isEmpty()) {
      events.saveAndFlush(
          new BillerCallbackEventEntity(
              UUID.randomUUID(), billerId, paymentId, callbackReference, payloadHash, "RECEIVED"));
      return new CallbackRegistration(RegistrationStatus.REGISTERED);
    }

    BillerCallbackEventEntity event = existing.get();
    boolean samePayload = event.getPayloadHash().equals(payloadHash);
    event.setProcessingStatus(samePayload ? "DUPLICATE" : "CONFLICT");
    return new CallbackRegistration(
        samePayload ? RegistrationStatus.DUPLICATE : RegistrationStatus.CONFLICT);
  }

  @Override
  @Transactional
  public void markStatus(UUID billerId, String callbackReference, String status) {
    events
        .findByBillerIdAndCallbackReference(billerId, callbackReference)
        .ifPresent(event -> event.setProcessingStatus(status));
  }
}