package com.paylink.notifications.infrastructure.adapter;

import com.paylink.notifications.application.port.NotificationTemplateRenderer;
import com.paylink.notifications.domain.model.MessageTemplate;
import com.paylink.notifications.domain.model.NotificationChannel;
import com.paylink.notifications.domain.model.NotificationType;
import com.paylink.notifications.domain.model.RenderedNotificationMessage;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * In-memory template catalog implementing {@link NotificationTemplateRenderer} with English
 * notification templates for SMS and Push channels.
 */
@Component
public class InMemoryNotificationTemplateRenderer implements NotificationTemplateRenderer {

  private static final String DEFAULT_LANGUAGE = "en";

  private final Map<TemplateKey, MessageTemplate> templates;

  /** Initializes the default English templates for all supported notification types/channels. */
  public InMemoryNotificationTemplateRenderer() {
    List<MessageTemplate> definitions =
        List.of(
            new MessageTemplate(
                NotificationType.PAYMENT_COMPLETED,
                NotificationChannel.SMS,
                DEFAULT_LANGUAGE,
                null,
                "PayLink: Payment {reference} to {billerName} for {amount} EGP succeeded."),
            new MessageTemplate(
                NotificationType.PAYMENT_COMPLETED,
                NotificationChannel.PUSH,
                DEFAULT_LANGUAGE,
                "Payment Completed",
                "Your {billerName} payment {reference} of {amount} EGP is completed."),
            new MessageTemplate(
                NotificationType.PAYMENT_FAILED,
                NotificationChannel.SMS,
                DEFAULT_LANGUAGE,
                null,
                "PayLink: Payment {reference} to {billerName} for {amount} EGP failed ({reason})."),
            new MessageTemplate(
                NotificationType.PAYMENT_FAILED,
                NotificationChannel.PUSH,
                DEFAULT_LANGUAGE,
                "Payment Failed",
                "Your {billerName} payment {reference} of {amount} EGP failed ({reason})."));

    this.templates =
        definitions.stream()
            .collect(
                Collectors.toUnmodifiableMap(
                    t -> new TemplateKey(t.type(), t.channel()), Function.identity()));
  }

  @Override
  public RenderedNotificationMessage render(
      NotificationType type, NotificationChannel channel, Map<String, String> parameters) {
    Objects.requireNonNull(type, "type must not be null");
    Objects.requireNonNull(channel, "channel must not be null");
    Objects.requireNonNull(parameters, "parameters must not be null");

    MessageTemplate template = templates.get(new TemplateKey(type, channel));
    if (template == null) {
      throw new IllegalArgumentException(
          "No notification template registered for type=" + type + ", channel=" + channel);
    }
    return template.render(parameters);
  }

  private record TemplateKey(NotificationType type, NotificationChannel channel) {}
}
