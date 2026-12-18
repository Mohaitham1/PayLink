# ADR-001: Modular Monolith with Hexagonal Boundaries

- Status: Accepted (baseline architecture)
- Date: 2026-12-06
- Decision owners: Project team

## Context

PayLink Phase 2 is a student project with multiple business capabilities and four parallel contributors. Independently deployed microservices would add operational complexity and make transactional wallet/payment guarantees harder to coordinate.

## Decision

Run one Spring Boot application and organize business capabilities as modules. Each module separates `api`, `application`, `domain`, and `infrastructure`. Cross-module interaction uses public application-level contracts; one module must not access another module's JPA entities or repositories (enforced by ArchUnit `ArchitectureRulesTest`).

## Alternatives Considered

1. **Separately deployed microservices per module (Rejected):** Would require distributed sagas/two-phase commits across wallet holds, payments, fraud checks, and audit logs, plus extra CI/CD and service discovery overhead beyond a 4-person student project.
2. **Unstructured layered Spring Boot monolith without module ports (Rejected):** Faster to scaffold initially, but would let JPA entities and biller protocol classes leak into `Payments`, violating `NFR-04` modifiability.

## Consequences

- One application deployment and one shared relational database.
- Module boundaries are enforced in package structure and code review.
- Database tables have one owning module even though the physical database is shared.
- Notifications and Reconciliation may be extracted later only through an explicit architecture decision and event boundary.
