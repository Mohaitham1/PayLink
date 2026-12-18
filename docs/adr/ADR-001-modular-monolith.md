# ADR-001: Modular Monolith with Hexagonal Boundaries

- **Status:** Accepted
- **Date:** 2026-12-06
- **Decision owners:** PayLink project team

## Context

PayLink contains several related business capabilities, including wallet management, biller integration, payment processing, fees, fraud checks, notifications, and reconciliation.

The project is developed by a team working in parallel. Deploying each capability as an independent microservice would introduce additional infrastructure and operational complexity. It would also make workflows that depend on consistent wallet and payment data harder to coordinate.

The project therefore needs an architecture that supports clear business boundaries while keeping deployment and transactional coordination manageable.

## Decision

PayLink is implemented as a **Modular Monolith**: the business capabilities run within one Spring Boot application and are organized into separate modules.

Modules follow Hexagonal Architecture boundaries, separating responsibilities into:

- `api`: external entry points such as REST controllers.
- `application`: use cases and application-level orchestration.
- `domain`: business rules and domain models.
- `infrastructure`: persistence and integrations with external systems.

Modules must interact through exposed application-level contracts. A module must not directly depend on another module's JPA entities or repositories.

The relational database is shared by the application, while ownership of tables remains assigned to individual modules.

## Alternatives Considered

1. **Microservices:** Provides independent deployment and scaling, but introduces distributed communication and operational overhead that is not justified by the project's current scope.
2. **Unstructured monolith:** Simpler initially, but does not provide sufficient boundaries between business capabilities.
3. **Modular Monolith (chosen):** Keeps deployment simple while establishing boundaries that support parallel development and maintainability.

## Consequences

- The application is deployed as one Spring Boot service.
- Modules can be developed and tested around defined business responsibilities.
- Cross-module dependencies remain explicit through application-level contracts.
- The database is physically shared, but each table has one owning module.
- Extracting a module into a separate service in the future requires a separate architecture decision and a clearly defined integration boundary.
