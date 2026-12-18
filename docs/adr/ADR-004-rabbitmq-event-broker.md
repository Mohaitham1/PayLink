# ADR-004: RabbitMQ for Asynchronous Module Events

- Status: Proposed — team approval required before module listeners are merged
- Date: 2026-12-06
- Decision owner: Person 4 (Integration Lead)

## Context

Phase 2 requires event-based Notifications and Reconciliation with a message broker. The system remains a modular monolith; synchronous business decisions should not become distributed calls.

## Proposed decision

Use RabbitMQ with Spring AMQP for asynchronous events. Run RabbitMQ in Docker Compose for local development and CI. Keep module-to-module calls synchronous and in-process when a response is required immediately.

Payment and wallet events use versioned envelopes. Consumers are idempotent and assume at-least-once delivery. A broker outage must not reverse or block a completed payment; critical events should use an agreed transactional outbox.

## Consequences

- Person 4 owns broker configuration, topology coordination, and event-consumer integration.
- P1/P3 own the business events they publish; P4 owns notification/reconciliation consumers.
- The team must approve event payloads, queue topology, retry/dead-letter policy, and outbox ownership before implementation.
- RabbitMQ is a local infrastructure dependency; its credentials are environment variables and must never be committed.
