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
- Future migrations use globally unique sequential versions: V2, V3, and so on.
- The Integration Lead assigns migration versions.
- Each module owner is responsible for changes to their owned tables.
- Cross-module schema changes require review from affected module owners.
- Migrations must be tested before merging.
- Hibernate uses ddl-auto=validate and must not create or modify the schema.
- Never create or modify project tables manually in SQL Server Management Studio.
