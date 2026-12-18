package com.paylink.notifications.infrastructure.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * Declares durable RabbitMQ topology for PayLink payment events and Notifications consumption,
 * including dead-letter routing and JSON message conversion.
 */
@Configuration
public class RabbitMqNotificationConfig {

  public static final String ROUTING_KEY_PAYMENT_COMPLETED = "payment.completed.v1";
  public static final String ROUTING_KEY_PAYMENT_FAILED = "payment.failed.v1";

  @Bean
  TopicExchange paylinkEventsExchange(
      @Value("${paylink.events.exchange:paylink.events}") String exchangeName) {
    return new TopicExchange(exchangeName, true, false);
  }

  @Bean
  DirectExchange paylinkEventsDeadLetterExchange(
      @Value("${paylink.events.dlx:paylink.events.dlx}") String dlxName) {
    return new DirectExchange(dlxName, true, false);
  }

  @Bean
  Queue notificationsDeadLetterQueue(
      @Value("${paylink.notifications.dlq:notifications.payment-events.dlq}") String dlqName) {
    return QueueBuilder.durable(dlqName).build();
  }

  @Bean
  Binding notificationsDeadLetterBinding(
      Queue notificationsDeadLetterQueue,
      DirectExchange paylinkEventsDeadLetterExchange,
      @Value("${paylink.notifications.dlq:notifications.payment-events.dlq}") String dlqName) {
    return BindingBuilder.bind(notificationsDeadLetterQueue)
        .to(paylinkEventsDeadLetterExchange)
        .with(dlqName);
  }

  @Bean
  Queue notificationsPaymentEventsQueue(
      @Value("${paylink.notifications.queue:notifications.payment-events.q}") String queueName,
      @Value("${paylink.events.dlx:paylink.events.dlx}") String dlxName,
      @Value("${paylink.notifications.dlq:notifications.payment-events.dlq}") String dlqName) {
    return QueueBuilder.durable(queueName)
        .deadLetterExchange(dlxName)
        .deadLetterRoutingKey(dlqName)
        .build();
  }

  @Bean
  Binding paymentCompletedBinding(
      Queue notificationsPaymentEventsQueue, TopicExchange paylinkEventsExchange) {
    return BindingBuilder.bind(notificationsPaymentEventsQueue)
        .to(paylinkEventsExchange)
        .with(ROUTING_KEY_PAYMENT_COMPLETED);
  }

  @Bean
  Binding paymentFailedBinding(
      Queue notificationsPaymentEventsQueue, TopicExchange paylinkEventsExchange) {
    return BindingBuilder.bind(notificationsPaymentEventsQueue)
        .to(paylinkEventsExchange)
        .with(ROUTING_KEY_PAYMENT_FAILED);
  }

  @Bean
  MessageConverter jacksonRabbitMessageConverter(JsonMapper jsonMapper) {
    return new JacksonJsonMessageConverter(jsonMapper);
  }
}
