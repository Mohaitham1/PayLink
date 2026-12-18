package com.paylink.notifications.application.service;

import com.paylink.notifications.application.model.PaymentNotificationEvent;
import com.paylink.notifications.application.port.CustomerContactPort;
import com.paylink.notifications.application.port.CustomerContactPort.CustomerContact;
import com.paylink.notifications.application.port.NotificationRepository;
import com.paylink.notifications.application.port.NotificationSender;
import com.paylink.notifications.application.port.NotificationTemplateRenderer;
import com.paylink.notifications.domain.model.Notification;
import com.paylink.notifications.domain.model.NotificationChannel;
import com.paylink.notifications.domain.model.RenderedNotificationMessage;
import com.paylink.notifications.domain.model.RetryPolicy;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Application service that processes payment outcome events, creates channel notifications,
 * renders templates, and dispatches SMS and Push deliveries independently.
 */
@Service
public class NotificationEventHandler {

  private static final Logger log = LoggerFactory.getLogger(NotificationEventHandler.class);
  private static final String DEFAULT_BILLER_NAME = "PayLink biller";
  private static final String DEFAULT_FAILURE_REASON = "Payment could not be completed";

  private final NotificationRepository repository;
  private final NotificationTemplateRenderer templateRenderer;
  private final NotificationDeliveryHelper deliveryHelper;
  private final Clock clock;

  /** Creates the handler with the standard FR-23 retry policy and UTC clock. */
  @Autowired
  public NotificationEventHandler(
      NotificationRepository repository,
      NotificationTemplateRenderer templateRenderer,
      CustomerContactPort customerContactPort,
      List<NotificationSender> senders) {
    this(
        repository,
        templateRenderer,
        customerContactPort,
        senders,
        RetryPolicy.standard(),
        Clock.systemUTC());
  }

  /** Creates the handler with explicit retry policy and clock for testing. */
  public NotificationEventHandler(
      NotificationRepository repository,
      NotificationTemplateRenderer templateRenderer,
      CustomerContactPort customerContactPort,
      List<NotificationSender> senders,
      RetryPolicy retryPolicy,
      Clock clock) {
    this.repository = Objects.requireNonNull(repository, "repository must not be null");
    this.templateRenderer =
        Objects.requireNonNull(templateRenderer, "templateRenderer must not be null");
    this.clock = Objects.requireNonNull(clock, "clock must not be null");
    this.deliveryHelper =
        new NotificationDeliveryHelper(
            repository, customerContactPort, senders, retryPolicy, clock);
  }

  /**
   * Handles a normalized payment notification event across all channels required for its type.
   * Failures on one channel never prevent processing of other channels.
   */
  public void handle(PaymentNotificationEvent event) {
    Objects.requireNonNull(event, "event must not be null");

    if (event.customerId() == null) {
      log.info(
          "Skipping customer notification for paymentId={} eventId={} because customerId is null",
          event.paymentId(),
          event.eventId());
      return;
    }

    Map<String, String> parameters = buildTemplateParameters(event);
    Optional<CustomerContact> contact = deliveryHelper.loadContactSafely(event.customerId());

    for (NotificationChannel channel : event.type().channels()) {
      processChannel(event, channel, parameters, contact);
    }
  }

  private void processChannel(
      PaymentNotificationEvent event,
      NotificationChannel channel,
      Map<String, String> parameters,
      Optional<CustomerContact> contact) {
    try {
      if (repository.existsByEventIdAndChannel(event.eventId(), channel)) {
        log.debug(
            "Ignoring duplicate notification eventId={} channel={}", event.eventId(), channel);
        return;
      }

      RenderedNotificationMessage message =
          templateRenderer.render(event.type(), channel, parameters);
      Instant now = clock.instant();
      Notification pending =
          Notification.createPending(
              UUID.randomUUID(),
              event.eventId(),
              event.customerId(),
              event.paymentId(),
              channel,
              event.type(),
              event.failureReason(),
              message,
              now);
      Notification persisted = repository.save(pending);
      deliveryHelper.attemptDelivery(persisted, contact);
    } catch (DataIntegrityViolationException exception) {
      log.debug(
          "Ignoring concurrent duplicate notification eventId={} channel={}",
          event.eventId(),
          channel);
    } catch (RuntimeException exception) {
      log.error(
          "Failed to process notification for eventId={} paymentId={} channel={}",
          event.eventId(),
          event.paymentId(),
          channel,
          exception);
    }
  }

  private static Map<String, String> buildTemplateParameters(PaymentNotificationEvent event) {
    Map<String, String> params = new LinkedHashMap<>();
    params.put("reference", event.paymentReference());
    params.put("amount", event.amount().toPlainString());
    params.put(
        "billerName", event.billerName() == null ? DEFAULT_BILLER_NAME : event.billerName());
    params.put(
        "reason",
        event.failureReason() == null ? DEFAULT_FAILURE_REASON : event.failureReason());
    return Map.copyOf(params);
  }
}
