# ADR-004: RabbitMQ for Asynchronous Module Events

- Status: Accepted (implemented for `payment.completed.v1` and `payment.failed.v1`)
- Date: 2026-12-06 (updated 2026-12-18)
- Decision owner: Person 4 (Integration Lead)

## Context

Phase 2 requires event-based Notifications and Reconciliation with a message broker. The system remains a modular monolith; synchronous business decisions should not become distributed calls.

## Decision

Use RabbitMQ with Spring Boot RabbitMQ (`spring-boot-starter-rabbitmq` / `RabbitTemplate` and `@RabbitListener`) for asynchronous events. Run RabbitMQ in Docker Compose for local development and CI. Keep module-to-module calls synchronous and in-process when a response is required immediately.

Payment completion and failure events use the versioned `PaymentEventEnvelope` (`schemaVersion = 1`) on durable topic exchange `paylink.events` (`payment.completed.v1`, `payment.failed.v1`). Payment emission uses `ApplicationEventPublisher` with `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` and fault isolation so a broker outage never reverses a committed payment. Consumers use dedicated durable queues (`notifications.payment-events.q` with DLX `paylink.events.dlx` / DLQ `notifications.payment-events.dlq`) and enforce idempotency via `(event_id, channel)`.

## Alternatives Considered

1. **In-process Spring `ApplicationEvent` without an external broker (Rejected for Phase 2):** Fails the Phase 2 requirement for broker-backed asynchronous Notifications/Reconciliation, drops unqueued retries across restarts unless separately polled, and couples processing threads to delivery latency.
2. **Transactional Outbox table with CDC/Debezium relay (Deferred):** Guarantees zero event loss if the JVM crashes in the sub-millisecond window between SQL Server commit and `RabbitTemplate` send, but requires additional schema/ops complexity (`OUTBOX_EVENTS` + relay worker). The current `PaymentEventPublisher` port allows swapping in a transactional outbox later without changing RabbitMQ consumers.

## Consequences

- Person 4 owns broker configuration, topology coordination, and notification/reconciliation consumers.
- Notifications is fully decoupled from Payments and retries failed deliveries asynchronously up to 3 times.
- **Known limitation:** `AFTER_COMMIT` publishing avoids adding an outbox table to `payments`, but a JVM crash between DB commit and broker publish can drop an event; a transactional outbox can replace `SpringAfterCommitPaymentEventPublisher` later without changing the RabbitMQ contract.
- RabbitMQ is a local infrastructure dependency; its credentials are environment variables and must never be committed.
