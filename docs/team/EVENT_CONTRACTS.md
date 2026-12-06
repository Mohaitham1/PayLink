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

## Initial event ownership (contract proposal)

| Event | Producer | Consumers |
|---|---|---|
| `payment.completed.v1` | P3 Payment Processing | P4 Notifications and Reconciliation |
| `payment.failed.v1` | P3 Payment Processing | P4 Notifications and Reconciliation |
| `payment.unknown.v1` | P3 Payment Processing | P4 Notifications and Reconciliation |
| `wallet.topup.completed.v1` | P1 Accounts & Wallet | P4 Notifications |
| `account.blocked.v1` | P1 Accounts / P3 Fraud | P4 Notifications |
| `settlement.discrepancy.detected.v1` | P4 Reconciliation | Support/reporting consumers as approved |

Before publishing an event, the producer must agree on the exact payload fields and version with every consumer. This table defines names/ownership only; it is not a substitute for an approved JSON schema.

## Reliability rules

1. Assume at-least-once delivery. Every consumer must be idempotent using `eventId` or a durable business key.
2. A duplicate event must not send duplicate customer messages or create duplicate reconciliation effects.
3. A consumer failure must not roll back an already-completed payment.
4. Do not make payment completion depend on RabbitMQ availability. Prefer a transactional outbox for critical business events; P3 and P4 must agree on its owner, schema, retry policy, and monitoring before implementation.
5. Acknowledge a message only after its durable processing succeeds. Failed messages must follow the agreed retry/dead-letter policy.
6. Do not introduce a second broker, Spring Cloud Stream, Kafka, or another event framework without an ADR and team approval.

## Queue and exchange ownership

Person 4 coordinates exchange/queue naming and topology. Use durable exchanges/queues and explicit bindings. Each consumer gets its own queue so notification processing cannot consume reconciliation messages. Keep names versioned or version-compatible and document them here before wiring listeners.
