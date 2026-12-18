package com.paylink.notifications.infrastructure.scheduler;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.notifications.application.service.NotificationRetryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for {@link NotificationRetryScheduler}. */
@ExtendWith(MockitoExtension.class)
class NotificationRetrySchedulerTest {

  @Mock private NotificationRetryService retryService;

  @InjectMocks private NotificationRetryScheduler scheduler;

  @Test
  void delegatesDueRetryPollingToNotificationRetryService() {
    when(retryService.processDueRetries()).thenReturn(2);

    scheduler.pollDueRetries();

    verify(retryService).processDueRetries();
  }
}
