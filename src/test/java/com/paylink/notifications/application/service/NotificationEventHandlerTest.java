package com.paylink.notifications.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.paylink.notifications.application.model.PaymentNotificationEvent;
import com.paylink.notifications.application.port.CustomerContactPort;
import com.paylink.notifications.application.port.CustomerContactPort.CustomerContact;
import com.paylink.notifications.application.port.NotificationRepository;
import com.paylink.notifications.application.port.NotificationSender;
import com.paylink.notifications.application.port.NotificationSender.DeliveryCommand;
import com.paylink.notifications.application.port.NotificationSender.DeliveryResult;
import com.paylink.notifications.application.port.NotificationTemplateRenderer;
import com.paylink.notifications.domain.model.Notification;
import com.paylink.notifications.domain.model.NotificationChannel;
import com.paylink.notifications.domain.model.NotificationStatus;
import com.paylink.notifications.domain.model.NotificationType;
import com.paylink.notifications.domain.model.RenderedNotificationMessage;
import com.paylink.notifications.domain.model.RetryPolicy;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for {@link NotificationEventHandler}. */
@ExtendWith(MockitoExtension.class)
class NotificationEventHandlerTest {

  private static final Instant T0 = Instant.parse("2026-12-18T10:00:00Z");
  private static final Clock FIXED_CLOCK = Clock.fixed(T0, ZoneOffset.UTC);

  @Mock private NotificationRepository repository;
  @Mock private NotificationTemplateRenderer templateRenderer;
  @Mock private CustomerContactPort customerContactPort;
  @Mock private NotificationSender smsSender;
  @Mock private NotificationSender pushSender;

  private NotificationEventHandler handler;

  @BeforeEach
  void setUp() {
    when(smsSender.channel()).thenReturn(NotificationChannel.SMS);
    when(pushSender.channel()).thenReturn(NotificationChannel.PUSH);
    handler =
        new NotificationEventHandler(
            repository,
            templateRenderer,
            customerContactPort,
            List.of(smsSender, pushSender),
            RetryPolicy.standard(),
            FIXED_CLOCK);
    clearInvocations(smsSender, pushSender);
  }

  @Test
  void handlesPaymentCompletedEventAcrossSmsAndPush() {
    UUID eventId = UUID.randomUUID();
    UUID paymentId = UUID.randomUUID();
    UUID customerId = UUID.randomUUID();

    when(customerContactPort.findCustomerContact(customerId))
        .thenReturn(Optional.of(new CustomerContact(customerId, "01012345678", true)));
    when(repository.existsByEventIdAndChannel(eq(eventId), any())).thenReturn(false);
    when(templateRenderer.render(
            eq(NotificationType.PAYMENT_COMPLETED), eq(NotificationChannel.SMS), any()))
        .thenReturn(new RenderedNotificationMessage(null, "SMS body"));
    when(templateRenderer.render(
            eq(NotificationType.PAYMENT_COMPLETED), eq(NotificationChannel.PUSH), any()))
        .thenReturn(new RenderedNotificationMessage("Payment Completed", "Push body"));
    when(repository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
    when(smsSender.send(any())).thenReturn(DeliveryResult.succeeded());
    when(pushSender.send(any())).thenReturn(DeliveryResult.succeeded());

    PaymentNotificationEvent event =
        new PaymentNotificationEvent(
            eventId,
            paymentId,
            customerId,
            "PL-20261218-100001",
            NotificationType.PAYMENT_COMPLETED,
            new BigDecimal("352.50"),
            "ElectroCo",
            null);
    handler.handle(event);

    ArgumentCaptor<DeliveryCommand> smsCaptor = ArgumentCaptor.forClass(DeliveryCommand.class);
    ArgumentCaptor<DeliveryCommand> pushCaptor = ArgumentCaptor.forClass(DeliveryCommand.class);
    verify(smsSender).send(smsCaptor.capture());
    verify(pushSender).send(pushCaptor.capture());

    assertEquals("01012345678", smsCaptor.getValue().destination());
    assertEquals("SMS body", smsCaptor.getValue().message().body());
    assertEquals(customerId.toString(), pushCaptor.getValue().destination());
    assertEquals("Payment Completed", pushCaptor.getValue().message().title());

    ArgumentCaptor<Notification> savedCaptor = ArgumentCaptor.forClass(Notification.class);
    verify(repository, times(4)).save(savedCaptor.capture());
    List<Notification> finalStates = savedCaptor.getAllValues();
    assertEquals(NotificationStatus.SENT, finalStates.get(1).getStatus());
    assertEquals(NotificationStatus.SENT, finalStates.get(3).getStatus());
    assertEquals(0, finalStates.get(1).getRetryCount());
    assertEquals(0, finalStates.get(3).getRetryCount());
  }

  @Test
  void handlesPaymentFailedEventWithFailureReason() {
    UUID eventId = UUID.randomUUID();
    UUID paymentId = UUID.randomUUID();
    UUID customerId = UUID.randomUUID();

    when(customerContactPort.findCustomerContact(customerId))
        .thenReturn(Optional.of(new CustomerContact(customerId, "01112345678", true)));
    when(repository.existsByEventIdAndChannel(eq(eventId), any())).thenReturn(false);
    when(templateRenderer.render(eq(NotificationType.PAYMENT_FAILED), any(), any()))
        .thenReturn(new RenderedNotificationMessage("Payment Failed", "Failed: BILLER_DECLINED"));
    when(repository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
    when(smsSender.send(any())).thenReturn(DeliveryResult.succeeded());
    when(pushSender.send(any())).thenReturn(DeliveryResult.succeeded());

    PaymentNotificationEvent event =
        new PaymentNotificationEvent(
            eventId,
            paymentId,
            customerId,
            "PL-20261218-100002",
            NotificationType.PAYMENT_FAILED,
            new BigDecimal("122.50"),
            "AquaCo",
            "BILLER_DECLINED");
    handler.handle(event);

    @SuppressWarnings("unchecked")
    ArgumentCaptor<Map<String, String>> paramsCaptor = ArgumentCaptor.forClass(Map.class);
    verify(templateRenderer)
        .render(eq(NotificationType.PAYMENT_FAILED), eq(NotificationChannel.SMS),
            paramsCaptor.capture());
    assertEquals("BILLER_DECLINED", paramsCaptor.getValue().get("reason"));
    assertEquals("AquaCo", paramsCaptor.getValue().get("billerName"));
    assertEquals("122.50", paramsCaptor.getValue().get("amount"));
    assertEquals("PL-20261218-100002", paramsCaptor.getValue().get("reference"));
  }

  @Test
  void isolatesChannelFailuresSoPushSucceedsWhenSmsFails() {
    UUID eventId = UUID.randomUUID();
    UUID paymentId = UUID.randomUUID();
    UUID customerId = UUID.randomUUID();

    List<NotificationStatus> recordedSmsStatuses = new ArrayList<>();
    List<NotificationStatus> recordedPushStatuses = new ArrayList<>();

    when(customerContactPort.findCustomerContact(customerId))
        .thenReturn(Optional.of(new CustomerContact(customerId, "01212345678", true)));
    when(repository.existsByEventIdAndChannel(eq(eventId), any())).thenReturn(false);
    when(templateRenderer.render(eq(NotificationType.PAYMENT_COMPLETED), any(), any()))
        .thenReturn(new RenderedNotificationMessage("Title", "Body"));
    when(repository.save(any(Notification.class)))
        .thenAnswer(
            inv -> {
              Notification n = inv.getArgument(0);
              if (n.getChannel() == NotificationChannel.SMS) {
                recordedSmsStatuses.add(n.getStatus());
              } else {
                recordedPushStatuses.add(n.getStatus());
              }
              return n;
            });
    when(smsSender.send(any())).thenThrow(new RuntimeException("SMS gateway unreachable"));
    when(pushSender.send(any())).thenReturn(DeliveryResult.succeeded());

    PaymentNotificationEvent event =
        new PaymentNotificationEvent(
            eventId,
            paymentId,
            customerId,
            "PL-20261218-100003",
            NotificationType.PAYMENT_COMPLETED,
            new BigDecimal("50.00"),
            "TopUpNet",
            null);
    handler.handle(event);

    assertEquals(
        List.of(NotificationStatus.PENDING, NotificationStatus.FAILED), recordedSmsStatuses);
    assertEquals(
        List.of(NotificationStatus.PENDING, NotificationStatus.SENT), recordedPushStatuses);
    verify(pushSender).send(any());
  }

  @Test
  void ignoresDuplicateEventsWithoutResendingNotifications() {
    UUID eventId = UUID.randomUUID();
    UUID customerId = UUID.randomUUID();

    when(customerContactPort.findCustomerContact(customerId))
        .thenReturn(Optional.of(new CustomerContact(customerId, "01012345678", true)));
    when(repository.existsByEventIdAndChannel(eventId, NotificationChannel.SMS)).thenReturn(true);
    when(repository.existsByEventIdAndChannel(eventId, NotificationChannel.PUSH)).thenReturn(true);

    PaymentNotificationEvent event =
        new PaymentNotificationEvent(
            eventId,
            UUID.randomUUID(),
            customerId,
            "PL-20261218-100004",
            NotificationType.PAYMENT_COMPLETED,
            new BigDecimal("100.00"),
            "ElectroCo",
            null);
    handler.handle(event);

    verify(repository, never()).save(any());
    verifyNoInteractions(templateRenderer, smsSender, pushSender);
  }

  @Test
  void recordsFailureWithoutCallingSendersWhenCustomerContactIsMissing() {
    UUID eventId = UUID.randomUUID();
    UUID customerId = UUID.randomUUID();

    List<Notification> saved = new ArrayList<>();
    when(customerContactPort.findCustomerContact(customerId)).thenReturn(Optional.empty());
    when(repository.existsByEventIdAndChannel(eq(eventId), any())).thenReturn(false);
    when(templateRenderer.render(eq(NotificationType.PAYMENT_FAILED), any(), any()))
        .thenReturn(new RenderedNotificationMessage("Payment Failed", "Body"));
    when(repository.save(any(Notification.class)))
        .thenAnswer(
            inv -> {
              Notification n = inv.getArgument(0);
              saved.add(n);
              return n;
            });

    PaymentNotificationEvent event =
        new PaymentNotificationEvent(
            eventId,
            UUID.randomUUID(),
            customerId,
            "PL-20261218-100005",
            NotificationType.PAYMENT_FAILED,
            new BigDecimal("200.00"),
            "ElectroCo",
            "INSUFFICIENT_FUNDS");
    handler.handle(event);

    verifyNoInteractions(smsSender, pushSender);
    verify(repository, atLeastOnce()).save(any());
    Notification smsFinal = saved.get(1);
    Notification pushFinal = saved.get(3);
    assertEquals(NotificationStatus.FAILED, smsFinal.getStatus());
    assertEquals(NotificationStatus.FAILED, pushFinal.getStatus());
    assertEquals(0, smsFinal.getRetryCount());
    assertEquals(T0.plus(Duration.ofMinutes(1)), smsFinal.getNextRetryAt());
  }

  @Test
  void missingPhoneNumberFailsSmsOnlyWhilePushStillSucceeds() {
    UUID eventId = UUID.randomUUID();
    UUID customerId = UUID.randomUUID();

    List<NotificationStatus> smsStatuses = new ArrayList<>();
    List<NotificationStatus> pushStatuses = new ArrayList<>();

    when(customerContactPort.findCustomerContact(customerId))
        .thenReturn(Optional.of(new CustomerContact(customerId, null, true)));
    when(repository.existsByEventIdAndChannel(eq(eventId), any())).thenReturn(false);
    when(templateRenderer.render(eq(NotificationType.PAYMENT_COMPLETED), any(), any()))
        .thenReturn(new RenderedNotificationMessage("Title", "Body"));
    when(repository.save(any(Notification.class)))
        .thenAnswer(
            inv -> {
              Notification n = inv.getArgument(0);
              if (n.getChannel() == NotificationChannel.SMS) {
                smsStatuses.add(n.getStatus());
              } else {
                pushStatuses.add(n.getStatus());
              }
              return n;
            });
    when(pushSender.send(any())).thenReturn(DeliveryResult.succeeded());

    PaymentNotificationEvent event =
        new PaymentNotificationEvent(
            eventId,
            UUID.randomUUID(),
            customerId,
            "PL-20261218-100006",
            NotificationType.PAYMENT_COMPLETED,
            new BigDecimal("75.00"),
            "TopUpNet",
            null);
    handler.handle(event);

    verifyNoInteractions(smsSender);
    verify(pushSender).send(any());
    assertEquals(List.of(NotificationStatus.PENDING, NotificationStatus.FAILED), smsStatuses);
    assertEquals(List.of(NotificationStatus.PENDING, NotificationStatus.SENT), pushStatuses);
  }

  @Test
  void skipsEventGracefullyWhenCustomerIdIsNullForAgentPayment() {
    PaymentNotificationEvent agentEvent =
        new PaymentNotificationEvent(
            UUID.randomUUID(),
            UUID.randomUUID(),
            null,
            "PL-20261218-100007",
            NotificationType.PAYMENT_COMPLETED,
            new BigDecimal("350.00"),
            "ElectroCo",
            null);

    handler.handle(agentEvent);

    verifyNoInteractions(customerContactPort, repository, templateRenderer, smsSender, pushSender);
    assertNull(agentEvent.customerId());
  }
}
