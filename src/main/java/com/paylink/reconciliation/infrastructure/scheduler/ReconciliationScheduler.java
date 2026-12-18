package com.paylink.reconciliation.infrastructure.scheduler;

import com.paylink.reconciliation.application.service.ReconciliationService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Nightly reconciliation job running at 02:00 Africa/Cairo (configurable) for the previous Cairo
 * business day (AMB-27).
 */
@Component
public class ReconciliationScheduler {

  private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");
  private static final Logger log = LoggerFactory.getLogger(ReconciliationScheduler.class);

  private final ReconciliationService reconciliationService;
  private final AtomicBoolean running = new AtomicBoolean(false);

  /** Creates the nightly reconciliation scheduler. */
  public ReconciliationScheduler(ReconciliationService reconciliationService) {
    this.reconciliationService =
        Objects.requireNonNull(reconciliationService, "reconciliationService must not be null");
  }

  /** Runs nightly reconciliation for yesterday's Cairo calendar date. */
  @Scheduled(
      cron = "${paylink.reconciliation.cron:0 0 2 * * *}",
      zone = "${paylink.reconciliation.zone:Africa/Cairo}")
  public void runNightly() {
    if (!running.compareAndSet(false, true)) {
      log.debug("Skipping nightly reconciliation because a prior run is still active");
      return;
    }
    try {
      LocalDate yesterday = LocalDate.now(CAIRO).minusDays(1);
      var reports =
          reconciliationService.runNightlyReconciliation(yesterday, "SYSTEM|RECONCILIATION");
      log.info(
          "Completed nightly reconciliation for businessDate={} reports={}",
          yesterday,
          reports.size());
    } finally {
      running.set(false);
    }
  }
}
