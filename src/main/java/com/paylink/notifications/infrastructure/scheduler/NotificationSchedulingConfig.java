package com.paylink.notifications.infrastructure.scheduler;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Activates Spring scheduled jobs for PayLink background processing (notification retries and
 * nightly reconciliation).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(
    name = "paylink.scheduling.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class NotificationSchedulingConfig {}
