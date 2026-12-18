package com.paylink.notifications.domain.model;

import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Template for rendering notification messages for a specific type and channel.
 *
 * @param type notification business type
 * @param channel target delivery channel
 * @param language ISO language tag (for example {@code en})
 * @param titleTemplate optional title template (required for {@code PUSH})
 * @param bodyTemplate body template containing {@code {placeholder}} tokens
 */
public record MessageTemplate(
    NotificationType type,
    NotificationChannel channel,
    String language,
    String titleTemplate,
    String bodyTemplate) {

  private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{([a-zA-Z0-9_]+)}");

  /** Validates template invariants. */
  public MessageTemplate {
    Objects.requireNonNull(type, "type must not be null");
    Objects.requireNonNull(channel, "channel must not be null");
    if (language == null || language.isBlank()) {
      throw new IllegalArgumentException("language must not be blank");
    }
    language = language.trim();
    if (bodyTemplate == null || bodyTemplate.isBlank()) {
      throw new IllegalArgumentException("bodyTemplate must not be blank");
    }
    bodyTemplate = bodyTemplate.trim();
    titleTemplate = (titleTemplate == null || titleTemplate.isBlank())
        ? null
        : titleTemplate.trim();
    if (channel == NotificationChannel.PUSH && titleTemplate == null) {
      throw new IllegalArgumentException("titleTemplate must not be blank for PUSH templates");
    }
  }

  /** Renders this template by substituting all {@code {key}} placeholders from {@code params}. */
  public RenderedNotificationMessage render(Map<String, String> params) {
    Objects.requireNonNull(params, "params must not be null");
    String renderedTitle = titleTemplate == null ? null : substitute(titleTemplate, params);
    String renderedBody = substitute(bodyTemplate, params);
    return new RenderedNotificationMessage(renderedTitle, renderedBody);
  }

  private static String substitute(String template, Map<String, String> params) {
    Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
    StringBuilder result = new StringBuilder();
    while (matcher.find()) {
      String key = matcher.group(1);
      String value = params.get(key);
      if (value == null || value.isBlank()) {
        throw new IllegalArgumentException("Missing template parameter: " + key);
      }
      matcher.appendReplacement(result, Matcher.quoteReplacement(value.trim()));
    }
    matcher.appendTail(result);
    return result.toString();
  }
}
