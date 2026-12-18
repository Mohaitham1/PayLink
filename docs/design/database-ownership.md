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
- V7__notifications_extend_schema.sql (Notifications): adds event_id (with unique index
  UX_NOTIFICATIONS_EVENT_CHANNEL), next_retry_at (with IX_NOTIFICATIONS_RETRY_DUE),
  rendered_title, rendered_message, last_error, customer/payment lookup indexes.
- V8__reconciliation_extend_schema.sql (Reconciliation): adds SETTLEMENT_FILES summary/hash
  columns and UX_SETTLEMENT_FILES_BILLER_DATE_HASH, SETTLEMENT_LINES.biller_status, and
  RECONCILIATION_DIFFERENCES metadata, review columns, and type/status check constraints.
- V9__seed_fee_configs.sql (Fees and Commissions): seeds initial FEE_CONFIGS rows for the
  seeded ELECTROCO, AQUACO, and TOPUPNET services.
- V10__seed_netco_and_fraud_rules.sql (Biller Catalog, Fees, Fraud): seeds NETCO batch CSV
  internet biller/service with TIERED fee config (2.00 up to 200.00, 4.00 above) and the
  initial VELOCITY fraud rule (5 payments / 60 seconds / 10 minute block).
- The next available migration version is V11. (V3 through V10 already exist.)

## Shared Audit Implementation

- `AUDIT_LOG_ENTRIES` is owned by Shared / Audit and is already created by V1.
- The reusable persistence implementation is in `com.paylink.shared.audit`.
- `AuditLogService.record(...)` uses `Propagation.MANDATORY`; call it inside the same transaction as the business operation.
- `actor` stores account id plus role (or `SYSTEM` plus component name); `reason_code` is mandatory; `reason` is mandatory for manual admin/support actions; `details_json` stores before/after values for configuration changes.
- Module owners remain responsible for emitting the audit record from their own application services.
- Do not add a second audit table or create a module-specific audit repository.
