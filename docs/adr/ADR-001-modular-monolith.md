# ADR-001: Modular Monolith with Hexagonal Boundaries

- Status: Accepted (baseline architecture)
- Date: 2026-12-06
- Decision owners: Project team

## Context

PayLink Phase 2 is a student project with multiple business capabilities and four parallel contributors. Independently deployed microservices would add operational complexity and make transactional wallet/payment guarantees harder to coordinate.

## Decision

Run one Spring Boot application and organize business capabilities as modules. Each module separates `api`, `application`, `domain`, and `infrastructure`. Cross-module interaction uses public application-level contracts; one module must not access another module's JPA entities or repositories.

## Consequences

- One application deployment and one shared relational database.
- Module boundaries are enforced in package structure and code review.
- Database tables have one owning module even though the physical database is shared.
- Notifications and Reconciliation may be extracted later only through an explicit architecture decision and event boundary.
