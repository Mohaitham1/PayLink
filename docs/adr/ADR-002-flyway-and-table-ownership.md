# ADR-002: Flyway Migrations and Single-Module Table Ownership

- Status: Accepted (baseline database workflow)
- Date: 2026-12-06
- Decision owners: Project team

## Context

Parallel development can create conflicting schema changes, duplicate migrations, and accidental edits to another module's tables.

## Decision

Flyway SQL migrations are the only schema-change mechanism. Migration versions are globally sequential and reserved by the Integration Lead. Every table has exactly one owning module as recorded in `docs/design/database-ownership.md`. Hibernate remains `ddl-auto=validate`.

`V1__initial_schema.sql` is the baseline and must not be edited after it has been applied to a teammate's database. Future schema changes use new migrations.

## Alternatives Considered

1. **Hibernate `ddl-auto=update` automatic schema generation (Rejected):** Uncontrolled schema mutations across four developer branches cause race conditions, cannot express SQL Server triggers (`TR_AUDIT_LOG_ENTRIES_IMMUTABLE`) or partial unique indexes (`UX_WALLETS_CUSTOMER`), and risk silent financial data loss.
2. **Per-module independent database schemas or separate SQL Server instances (Rejected):** Complicates foreign-key integrity between `PAYMENTS`, `HOLDS`, `NOTIFICATIONS`, and `RECONCILIATION_DIFFERENCES` inside a single modular monolith.

## Consequences

- A module owner changes only tables they own.
- Cross-module schema changes require affected-owner review.
- Every migration is tested against a clean database before merge.
- Teammates must reserve migration numbers before implementing schema work.
