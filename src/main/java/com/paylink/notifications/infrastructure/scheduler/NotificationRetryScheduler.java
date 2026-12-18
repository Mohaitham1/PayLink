package com.paylink.notifications.infrastructure.scheduler;

import com.paylink.notifications.application.service.NotificationRetryService;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically triggers {@link NotificationRetryService} for due failed notifications while
 * preventing overlapping executions within the monolith instance.
 */
@Component
public class NotificationRetryScheduler {

  private static final Logger log = LoggerFactory.getLogger(NotificationRetryScheduler.class);

  private final NotificationRetryService retryService;
  private final AtomicBoolean running = new AtomicBoolean(false);

  /** Creates the scheduler. */
  public NotificationRetryScheduler(NotificationRetryService retryService) {
    this.retryService = Objects.requireNonNull(retryService, "retryService must not be null");
  }

  /** Polls and executes due notification retries if no prior poll is currently running. */
  @Scheduled(fixedDelayString = "${paylink.notifications.retry-poll-interval-ms:30000}")
  public void pollDueRetries() {
    if (!running.compareAndSet(false, true)) {
      log.debug("Skipping notification retry poll because previous run is still active");
      return;
    }
    try {
      int processed = retryService.processDueRetries();
      if (processed > 0) {
        log.info("Processed {} due notification retry attempt(s)", processed);
      }
    } finally {
      running.set(false);
    }
  }
}
