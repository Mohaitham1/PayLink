package com.paylink.payments.infrastructure.messaging;

import com.paylink.payments.application.event.PaymentOutcomeEvent;
import com.paylink.payments.application.port.PaymentEventPublisher;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Publishes payment outcome events to RabbitMQ strictly after the owning database transaction
 * commits.
 *
 * <p>Uses Spring's {@code AFTER_COMMIT} transactional listener so rolled-back transactions never
 * emit events and broker outages never roll back completed payments.
 */
@Component
public class SpringAfterCommitPaymentEventPublisher implements PaymentEventPublisher {

  private static final Logger log =
      LoggerFactory.getLogger(SpringAfterCommitPaymentEventPublisher.class);

  private final ApplicationEventPublisher applicationEventPublisher;
  private final RabbitTemplate rabbitTemplate;
  private final String exchangeName;

  /** Creates the publisher. */
  public SpringAfterCommitPaymentEventPublisher(
      ApplicationEventPublisher applicationEventPublisher,
      RabbitTemplate rabbitTemplate,
      @Value("${paylink.events.exchange:paylink.events}") String exchangeName) {
    this.applicationEventPublisher =
        Objects.requireNonNull(
            applicationEventPublisher, "applicationEventPublisher must not be null");
    this.rabbitTemplate = Objects.requireNonNull(rabbitTemplate, "rabbitTemplate must not be null");
    this.exchangeName = Objects.requireNonNull(exchangeName, "exchangeName must not be null");
  }

  @Override
  public void publish(PaymentOutcomeEvent event) {
    Objects.requireNonNull(event, "event must not be null");
    applicationEventPublisher.publishEvent(event);
  }

  /** Sends the event envelope to RabbitMQ after the payment transaction commits. */
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onAfterCommit(PaymentOutcomeEvent event) {
    PaymentEventEnvelope envelope = PaymentEventEnvelope.from(event);
    try {
      rabbitTemplate.convertAndSend(exchangeName, event.eventType(), envelope);
      log.debug(
          "Published {} for paymentId={} eventId={}",
          event.eventType(),
          event.paymentId(),
          event.eventId());
    } catch (RuntimeException exception) {
      // Broker unavailability must never fail or reverse an already-committed payment.
      log.error(
          "Failed to publish {} to RabbitMQ for paymentId={} eventId={}",
          event.eventType(),
          event.paymentId(),
          event.eventId(),
          exception);
    }
  }
}
