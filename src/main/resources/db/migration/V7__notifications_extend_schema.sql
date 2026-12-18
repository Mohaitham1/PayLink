-- Extend NOTIFICATIONS table for event deduplication, retry scheduling, and rendered content
-- Owner: Notifications (Person 4)
ALTER TABLE dbo.NOTIFICATIONS
ADD event_id UNIQUEIDENTIFIER NULL,
    next_retry_at DATETIME2 NULL,
    rendered_title NVARCHAR(200) NULL,
    rendered_message NVARCHAR(1000) NULL,
    last_error NVARCHAR(500) NULL;
GO

CREATE UNIQUE INDEX UX_NOTIFICATIONS_EVENT_CHANNEL
ON dbo.NOTIFICATIONS(event_id, channel)
WHERE event_id IS NOT NULL;
GO

CREATE INDEX IX_NOTIFICATIONS_RETRY_DUE
ON dbo.NOTIFICATIONS(status, next_retry_at)
WHERE status = 'FAILED' AND next_retry_at IS NOT NULL;
GO

CREATE INDEX IX_NOTIFICATIONS_CUSTOMER_CREATED
ON dbo.NOTIFICATIONS(customer_id, created_at DESC);
GO

CREATE INDEX IX_NOTIFICATIONS_PAYMENT
ON dbo.NOTIFICATIONS(payment_id)
WHERE payment_id IS NOT NULL;
GO
