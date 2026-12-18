package com.paylink.notifications.application.port;

import com.paylink.notifications.domain.model.Notification;
import com.paylink.notifications.domain.model.NotificationChannel;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Application persistence port for storing and querying {@link Notification} aggregates. */
public interface NotificationRepository {

  Notification save(Notification notification);

  Optional<Notification> findById(UUID notificationId);

  boolean existsByEventIdAndChannel(UUID eventId, NotificationChannel channel);

  List<Notification> findDueRetries(Instant now, int limit);

  List<Notification> findByPaymentId(UUID paymentId);

  List<Notification> findRecentByCustomerId(UUID customerId, int limit);
}
