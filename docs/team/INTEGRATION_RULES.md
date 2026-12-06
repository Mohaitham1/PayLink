# Integration Rules — Avoiding Team Conflicts

## Git and pull requests

- `main` is protected. Work on `feature/<module>-<short-description>`.
- Keep PRs small and focused on one module or one explicitly shared concern.
- Every PR requires at least one approving review and passing CI.
- Do not push directly to `main`, disable checks, or merge your own unreviewed work.
- Rebase/update from `main` before requesting review; resolve conflicts in your feature branch.
- Do not commit generated `target/`, local IDE files, `.env`, logs, or database dumps.

## File and package ownership

- Module owners may change only their module packages and owned tests.
- Shared files (`pom.xml`, `application.properties`, `docker-compose.yml`, `.github/workflows/ci.yml`, shared security/API/exception/audit packages) require prior coordination with Person 4 (Integration Lead).
- `docker-compose.yml` changes are coordinated with the teammate responsible for Notifications/Reconciliation and deployment integration.
- Do not move or rename the existing Wallet Balance packages without team approval.

## Flyway migration protocol

- `V1__initial_schema.sql` is the baseline and must not be edited after it has been applied by teammates.
- `V2__add_audit_metadata.sql` is reserved for the shared audit metadata extension; the next available version is V3.
- Person 4 (Integration Lead) reserves a unique version for each later migration in `docs/design/database-ownership.md`.
- One migration per PR where practical; file name format: `V<number>__short_description.sql`.
- A module owner may alter only tables it owns. Cross-module foreign keys or schema changes require approval from both owners.
- Never use Hibernate schema generation (`ddl-auto` stays `validate`) or manual SSMS edits.
- Test migrations against a clean database and, when relevant, an existing database before merge.
- If two branches need migrations, reserve versions first; never resolve a collision by silently renaming a migration already applied elsewhere.

## Transaction and money rules

- Store all monetary values as `DECIMAL(19,2)` / Java `BigDecimal`; never use `float` or `double`.
- Use one transaction for the wallet/ledger/hold/payment state/audit writes that must succeed or fail together.
- Prevent negative available balance under concurrent requests using database locking/atomic conditional updates; a read-then-write check alone is not sufficient.
- Never update or delete ledger entries. Insert compensating entries.
- Idempotency must be enforced by a database unique constraint, not only an in-memory check.
- Do not mark a biller timeout as failed if the approved requirement says the outcome is `Unknown`.

## Audit protocol

`AuditLogService.record(...)` is shared infrastructure and requires an existing transaction (`Propagation.MANDATORY`).

Every module owner must call it from the same transactional application-service method for:
- money movement, holds, capture/release, refund, fee, and commission changes;
- payment lifecycle transitions and provider callback processing;
- registration, verification, block/unblock, and role-sensitive administrative actions;
- changes to biller, fee, promotion, fraud, or limit configuration.

Use an actor value containing account id and role (or `SYSTEM` plus component name), a stable action code, entity type, mandatory reason code, and a useful non-sensitive reason/reference. For configuration changes, store before/after values in valid JSON in `detailsJson`. Do not log passwords, raw tokens, full payment credentials, or secrets. Audit rows are append-only by convention; do not add update/delete APIs.

## Definition of Ready for parallel work

A story is ready when its owner, acceptance criteria, endpoint contract, tables, migration reservation, consumers, security role, audit requirement, and tests are known.

## Definition of Done

A story is done only when:
- implementation is in the correct module/layer;
- validation and authorization are applied;
- business rules and failure paths are covered;
- required audit record is written in the same transaction;
- migration is versioned and respects table ownership;
- unit and relevant integration/API tests pass;
- OpenAPI documentation is updated;
- module contract and pattern/ADR docs are updated when relevant;
- CI passes and at least one teammate approves the PR;
- no unrelated module or shared file is changed without coordination.
