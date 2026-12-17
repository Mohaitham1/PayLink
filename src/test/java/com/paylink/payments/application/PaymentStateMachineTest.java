package com.paylink.payments.application;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.paylink.payments.domain.model.PaymentStatus;
import com.paylink.shared.exception.DomainExceptions;
import org.junit.jupiter.api.Test;

class PaymentStateMachineTest {
  private final PaymentStateMachine machine = new PaymentStateMachine();

  @Test
  void allowsTheNineTransitionsAndRejectsTheOtherFiftyFivePairs() {
    int allowed = 0;
    int rejected = 0;
    for (PaymentStatus from : PaymentStatus.values()) {
      for (PaymentStatus to : PaymentStatus.values()) {
        if (from.canTransitionTo(to)) {
          assertDoesNotThrow(() -> machine.transition(from.databaseValue(), to));
          allowed++;
        } else {
          assertThrows(
              DomainExceptions.ConflictRequestException.class,
              () -> machine.transition(from.databaseValue(), to));
          rejected++;
        }
      }
    }
    assertEquals(9, allowed);
    assertEquals(55, rejected);
  }
}
