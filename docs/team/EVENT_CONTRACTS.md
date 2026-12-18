# Asynchronous Event Contracts (RabbitMQ)

## Broker choice

The shared starter uses RabbitMQ through Spring AMQP. Person 4 owns the broker service and event-consumer integration. Module owners own the events they publish and must coordinate payload changes with consumers.

- Local AMQP endpoint: `localhost:5672`.
- Management UI: `http://localhost:15672`.
- Credentials come from `.env`; never commit real credentials.
- Synchronous in-process calls remain the default for immediate business decisions. Use RabbitMQ for asynchronous notifications and reconciliation workflows.

## Event envelope

Every event must use a versioned envelope with these fields:

| Field | Type | Rule |
|---|---|---|
| `eventId` | UUID | Unique for this event; used for consumer deduplication |
| `eventType` | String | Stable name, for example `payment.completed.v1` |
| `schemaVersion` | Integer | Starts at 1 |
| `occurredAt` | UTC ISO-8601 timestamp | Producer event time |
| `aggregateType` | String | `PAYMENT`, `WALLET`, `ACCOUNT`, or `SETTLEMENT` |
| `aggregateId` | UUID/String | Identifier of the source aggregate |
| `correlationId` | UUID/String | Connects the event to the originating request/payment |
| `payload` | JSON object | Only fields needed by consumers; no secrets or full credentials |

## Initial event ownership (implemented and planned)

| Event | Producer | Consumers | Status |
|---|---|---|---|
| `payment.completed.v1` | P3 Payment Processing (`PaymentTransactionService` + `SpringAfterCommitPaymentEventPublisher`) | P4 Notifications (`notifications.payment-events.q`) | Implemented |
| `payment.failed.v1` | P3 Payment Processing (`PaymentTransactionService` + `SpringAfterCommitPaymentEventPublisher`) | P4 Notifications (`notifications.payment-events.q`) | Implemented |
| `payment.unknown.v1` | P3 Payment Processing | P4 Notifications / Reconciliation | Planned |
| `wallet.topup.completed.v1` | P1 Accounts & Wallet | P4 Notifications | Planned |
| `account.blocked.v1` | P1 Accounts / P3 Fraud | P4 Notifications | Planned |
| `settlement.discrepancy.detected.v1` | P4 Reconciliation | Support/reporting consumers as approved | Planned |

### Implemented `payment.completed.v1` / `payment.failed.v1` payload (`schemaVersion = 1`)

```json
{
  "eventId": "UUID",
  "eventType": "payment.completed.v1",
  "schemaVersion": 1,
  "occurredAt": "2026-12-18T12:00:00Z",
  "aggregateType": "PAYMENT",
  "aggregateId": "paymentId",
  "correlationId": "paymentId",
  "payload": {
    "paymentId": "UUID",
    "customerId": "UUID (nullable for agent payments)",
    "agentId": "UUID (nullable for customer payments)",
    "paymentReference": "PL-20261218-123456",
    "paymentStatus": "Completed",
    "billAmount": 350.00,
    "feeAmount": 2.50,
    "totalAmount": 352.50,
    "billerName": "ElectroCo",
    "failureReason": null
  }
}
```

### Publishing mechanism and reliability notes

- `PaymentTransactionService` emits `PaymentOutcomeEvent` internally on completion (`Completed`) and refusal/failure (`Failed`), never on intermediate states (`Initiated`, `FundsHeld`, `SentToBiller`, `Unknown`, `Rejected`).
- `SpringAfterCommitPaymentEventPublisher` listens with `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` and calls `RabbitTemplate.convertAndSend(...)` inside a fault-isolated `try/catch` so broker outages never roll back committed payments.
- **Documented limitation:** Because an `AFTER_COMMIT` listener is used instead of a database outbox table in `payments`, a JVM crash in the narrow window between DB commit and RabbitMQ send would lose the broker notification without failing the payment.

## Queue and exchange topology (implemented)

- **Topic Exchange:** `paylink.events` (durable)
- **Dead-Letter Exchange:** `paylink.events.dlx` (durable `DirectExchange`)
- **Notifications Queue:** `notifications.payment-events.q` (durable, bound to `payment.completed.v1` and `payment.failed.v1`, dead-lettering to `paylink.events.dlx` / `notifications.payment-events.dlq`)
- **Notifications DLQ:** `notifications.payment-events.dlq` (durable)
- **Consumer deduplication:** Enforced in `NotificationEventHandler` via `existsByEventIdAndChannel` plus SQL Server unique index `UX_NOTIFICATIONS_EVENT_CHANNEL(event_id, channel)`.

## Reliability rules

1. Assume at-least-once delivery. Every consumer must be idempotent using `eventId` or a durable business key.
2. A duplicate event must not send duplicate customer messages or create duplicate reconciliation effects.
3. A consumer failure must not roll back an already-completed payment.
4. Do not make payment completion depend on RabbitMQ availability.
5. Acknowledge a message only after its durable processing succeeds. Failed messages route to the dead-letter queue (`notifications.payment-events.dlq`).
6. Do not introduce a second broker, Spring Cloud Stream, Kafka, or another event framework without an ADR and team approval.
