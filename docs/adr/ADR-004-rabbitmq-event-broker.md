# ADR-004: RabbitMQ for Asynchronous Module Events

- **Status:** Accepted
- **Date:** 2026-12-06
- **Decision owners:** PayLink project team

## Context

PayLink includes business workflows that need to communicate information to other capabilities without requiring the initiating operation to wait for all downstream processing.

Notifications and reconciliation are examples of capabilities that may consume information produced by payment and wallet workflows.

The application remains a Modular Monolith. Communication that requires an immediate result should not be turned into an asynchronous broker interaction.

## Decision

PayLink uses **RabbitMQ with Spring AMQP** as its message broker for asynchronous communication.

RabbitMQ is included in the Docker Compose environment so that the messaging infrastructure can be started alongside the application during local development and integration testing.

The communication approach is:

- Use synchronous, in-process application-level calls when the caller requires an immediate response.
- Use RabbitMQ messages for workflows that can be processed asynchronously.
- Keep event contracts explicit and coordinated between the producing and consuming modules.
- Keep broker connection details and credentials in environment-based configuration rather than committing secrets to the repository.

The use of RabbitMQ does not change the application's Modular Monolith architecture or imply that each module is independently deployed.

## Alternatives Considered

1. **Synchronous calls for all module communication:** Simple, but can couple the completion of one workflow to downstream processing that does not require an immediate response.
2. **A different message broker:** Not selected for this project because RabbitMQ with Spring AMQP meets the project's messaging requirements and is integrated into the existing Spring ecosystem.
3. **RabbitMQ for asynchronous workflows (chosen):** Provides a dedicated messaging mechanism while allowing immediate business decisions to remain synchronous.

## Consequences

- RabbitMQ is an infrastructure dependency for workflows that use asynchronous messaging.
- Producers and consumers must agree on message contracts and routing configuration.
- Consumers should be designed with duplicate delivery and retry behavior in mind.
- Broker availability and message-processing failures must be handled by the relevant messaging components.
- RabbitMQ credentials must be supplied through environment configuration and must never be committed.
- Any change to event contracts or messaging topology must be coordinated with the affected modules.
