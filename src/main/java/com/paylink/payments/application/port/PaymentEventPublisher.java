package com.paylink.payments.application.port;

import com.paylink.payments.application.event.PaymentOutcomeEvent;

/** Port for emitting payment outcome events from transactional payment workflows. */
public interface PaymentEventPublisher {

  /** Publishes a payment outcome event (delivered to external consumers after commit). */
  void publish(PaymentOutcomeEvent event);
}
