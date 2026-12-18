# ADR-002: Flyway Migrations and Single-Module Table Ownership

- **Status:** Accepted
- **Date:** 2026-12-06
- **Decision owners:** PayLink project team

## Context

PayLink is developed by multiple contributors working on different business modules against one shared SQL Server database.

Without a consistent schema-change process, parallel development can lead to conflicting migration versions, duplicate schema changes, and accidental modifications to tables owned by another module.

The project needs a single, reviewable mechanism for database changes and clear ownership of database tables.

## Decision

**Flyway SQL migrations are the authoritative mechanism for database schema changes.**

Migration versions are globally sequential across the project. Each new migration must use the next available version and must be reviewed as part of the normal integration process.

Every database table has exactly one owning module. The ownership mapping is maintained in `docs/design/database-ownership.md`.

Hibernate is configured with:

```properties
spring.jpa.hibernate.ddl-auto=validate
```

Hibernate validates the entity mapping against the database schema; it does not create or update the schema automatically.

`V1__initial_schema.sql` is the baseline migration and must not be edited after it has been applied to a shared or teammate database. Subsequent schema changes must be introduced through new versioned migration files.

## Alternatives Considered

1. **Hibernate schema generation:** Rejected because automatic schema updates do not provide the same explicit, version-controlled migration history.
2. **Manual database changes:** Rejected because changes would be difficult to reproduce consistently across developer environments.
3. **Flyway migrations (chosen):** Provides ordered, version-controlled SQL changes that can be reviewed and applied consistently.

## Alternatives Considered

1. **Hibernate `ddl-auto=update` automatic schema generation (Rejected):** Uncontrolled schema mutations across four developer branches cause race conditions, cannot express SQL Server triggers (`TR_AUDIT_LOG_ENTRIES_IMMUTABLE`) or partial unique indexes (`UX_WALLETS_CUSTOMER`), and risk silent financial data loss.
2. **Per-module independent database schemas or separate SQL Server instances (Rejected):** Complicates foreign-key integrity between `PAYMENTS`, `HOLDS`, `NOTIFICATIONS`, and `RECONCILIATION_DIFFERENCES` inside a single modular monolith.

## Consequences

- Schema changes are committed as Flyway migration files.
- Existing migrations that have already been applied must remain unchanged.
- A module owner is responsible for changes to tables owned by that module.
- Changes affecting another module's tables require review by the affected module owner.
- Migrations must be tested against a clean database before integration.
- Migration numbering must be coordinated across the repository to avoid version conflicts.
