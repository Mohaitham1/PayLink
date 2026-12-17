# Database Ownership

## Table Ownership

| Module | Owned Tables |
|---|---|
| Accounts | CUSTOMERS, AGENTS, WALLETS, HOLDS, LEDGER_ENTRIES, REFUND_REQUESTS |
| Biller Catalog | BILLERS, BILLER_SERVICES, REQUIRED_INPUT_FIELDS |
| Payments | PAYMENTS, PAYMENT_HISTORY_ENTRIES, IDEMPOTENCY_RECORDS |
| Fees and Commissions | FEE_CONFIGS, PROMOTIONS, COMMISSIONS |
| Fraud | FRAUD_RULES, ACCOUNT_BLOCKS |
| Notifications | NOTIFICATIONS |
| Reconciliation | SETTLEMENT_FILES, SETTLEMENT_LINES, RECONCILIATION_DIFFERENCES |
| Biller Integration | PAYMENT_RETRIES, BILLER_CALLBACK_EVENTS |
| Shared / Audit | AUDIT_LOG_ENTRIES |

## Migration Naming and Ownership

- Flyway versioned SQL migrations are the source of truth.
- Initial schema migration: V1__initial_schema.sql.
- Shared audit metadata migration: V2__add_audit_metadata.sql (reserved and included in this starter).
- The next available migration version is V3; future versions are globally unique and sequential.
- The Integration Lead assigns migration versions.
- Each module owner is responsible for changes to their owned tables.
- Cross-module schema changes require review from affected module owners.
- Migrations must be tested before merging.
- Hibernate uses ddl-auto=validate and must not create or modify the schema.
- Never create or modify project tables manually in SQL Server Management Studio.
- V5__billercatalog_extend_schema.sql (Biller Catalog): adds BILLERS.category,
  BILLER_SERVICES.amount_source, REQUIRED_INPUT_FIELDS.label/field_type + unique (service, name).
- V6__seed_billers_catalog.sql (Biller Catalog): seeds ELECTROCO, AQUACO, TOPUPNET.
- The next available migration version is V7. (V3 and V4 already exist.)

## Shared Audit Implementation

- `AUDIT_LOG_ENTRIES` is owned by Shared / Audit and is already created by V1.
- The reusable persistence implementation is in `com.paylink.shared.audit`.
- `AuditLogService.record(...)` uses `Propagation.MANDATORY`; call it inside the same transaction as the business operation.
- `actor` stores account id plus role (or `SYSTEM` plus component name); `reason_code` is mandatory; `reason` is mandatory for manual admin/support actions; `details_json` stores before/after values for configuration changes.
- Module owners remain responsible for emitting the audit record from their own application services.
- Do not add a second audit table or create a module-specific audit repository.
