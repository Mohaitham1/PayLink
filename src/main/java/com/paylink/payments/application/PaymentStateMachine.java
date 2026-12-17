package com.paylink.payments.application;

import com.paylink.payments.domain.model.PaymentStatus;
import com.paylink.shared.exception.DomainExceptions;
import org.springframework.stereotype.Component;

/** State Pattern guard for the nine allowed payment lifecycle transitions. */
@Component
public class PaymentStateMachine {

  /**
   * Executes the transition operation.
   */
  public void transition(String current, PaymentStatus next) {
    PaymentStatus from = PaymentStatus.fromDatabaseValue(current);
    if (!from.canTransitionTo(next)) {
      throw new DomainExceptions.ConflictRequestException(
          "Invalid payment state transition: " + from + " -> " + next);
    }
  }
}
