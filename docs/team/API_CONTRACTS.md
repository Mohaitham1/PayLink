# API and Cross-Module Contract Rules

This document establishes conventions, not undocumented business decisions. Exact field names and state transitions must remain aligned with the Student Brief, Phase 1 decisions, and the owning module's approved contract.

## Common REST conventions

- Base path: `/api/v1`.
- JSON request and response bodies use `application/json`.
- Success body: `ApiSuccessResponse<T>(message, status, data, extra)`.
- Error body: `ApiErrorResponse(timestamp, status, error, message, path)`.
- Use `UUID` for persisted identifiers and `BigDecimal` for money.
- Validate request DTOs with Jakarta Bean Validation (`@Valid`, `@NotNull`, `@NotBlank`, `@Positive`, and appropriate size/range constraints).
- Keep API DTOs in `<module>.api.dto`; never expose JPA entities.
- Use consistent HTTP status codes: `200` for successful reads/updates, `201` for created resources, `202` for accepted asynchronous work, `400` for invalid input, `401` unauthenticated, `403` forbidden, `404` missing resource, `409` conflict/idempotency or state conflict, and `500` unexpected server errors.
- Do not return stack traces, SQL details, credentials, token contents, or provider secrets.

## Authentication and authorization

- Shared annotations are opt-in: `@Authenticated` for a valid access token and `@AuthorizedRole({ ... })` when a role restriction is required.
- Public registration/login endpoints must remain unannotated.
- The `Role` enum contains the four Phase 1 roles: `CUSTOMER`, `AGENT`, `SUPPORT`, and `ADMIN`. Only customers self-register; agents are created by an admin; admin/support accounts are provisioned from configuration. Do not accept a role from a public registration request.
- `TokenService` creates access and refresh tokens. The interceptor currently accepts **ACCESS** tokens only. A refresh endpoint and refresh-token rotation/revocation policy still need an explicit owner and implementation.
- Do not put passwords or raw tokens in logs or audit reasons.

## Biller Catalog and Biller Integration

| Endpoint | Role | Purpose |
|---|---|---|
| GET /api/v1/billers | any authenticated | Active billers, services, amount rules, input fields |
| GET /api/v1/admin/billers | ADMIN | All billers including disabled |
| POST /api/v1/admin/billers | ADMIN | Create biller (code must match an adapter) |
| PUT /api/v1/admin/billers/{billerId} | ADMIN | Edit / disable (active=false) |
| POST /api/v1/admin/billers/{billerId}/services | ADMIN | Add service + input fields |
| PUT /api/v1/admin/services/{serviceId} | ADMIN | Edit / disable service |

Contracts implemented for Payment Processing:
- `BillerCatalogPort` -> `BillerCatalogPortAdapter` (active = biller and service active).
- `BillerPaymentGateway` -> `AdapterBillerPaymentGateway`
  (CONFIRMED->APPROVED, REFUSED->DECLINED, ACCEPTED_PENDING->ACCEPTED,
  TIMED_OUT / NOT_FOUND->UNKNOWN; unknown meter -> DECLINED BILL_NOT_FOUND).
- `BillerCallbackPort` -> `BillerCallbackPortAdapter`.
- `PaymentRetryService`: `scheduleRequeries`, `findDueRetries`, `markExecuted`, `cancelPending`
  (not called yet, see coordination notes).

### Phase 1 role matrix

| Role | Intended capabilities |
|---|---|
| CUSTOMER | Own wallet/balance/history, top-up, bill inquiry/payment, own refund request |
| AGENT | Agent wallet and commission view; initiate an eligible payment on behalf of a customer |
| SUPPORT | Search payment/reference and history; block/unblock accounts; review refund requests and reconciliation differences |
| ADMIN | Manage billers/services, fees/limits/promotions, customer verification, agent provisioning, and daily totals |

Only customers self-register. Agents are created by an admin. Admin and support accounts are provisioned from configuration, not public registration.

**Integration blocker to resolve before login implementation:** Phase 1 says login uses phone number and password, but the current `AGENTS` table stores `terminal_id` and has no phone column. The Integration Lead and Accounts owner must confirm the agent login identifier without silently changing the Phase 1 decision or schema.

## Scope clarification to resolve before Notifications schema changes

The Phase 2 Team Guide lists SMS, Email, and Push, while the Student Brief's FR-22/FR-23 requirement specifies SMS and Push, and the current V1 `NOTIFICATIONS` constraint allows only `SMS` and `PUSH`. Keep the existing SMS/PUSH schema until the team/TA confirms whether Email is in scope. Do not add `EMAIL` to the database or API silently.

## Contract ownership

| Contract | Provider / owner | Consumers |
|---|---|---|
| Customer, agent, wallet and ledger application operations | Accounts & Wallet | Payments, Fees, Fraud, Notifications |
| Biller/service catalogue query | Biller Catalog | Payments, Biller Integration |
| Biller provider request/response adapter | Biller Integration | Payments |
| Fee quote and commission calculation | Fees & Commissions | Payments, Accounts |
| Payment lifecycle and idempotency | Payment Processing | Biller Integration, Notifications, Reconciliation, Accounts |
| Fraud decision | Fraud | Payments, Accounts |
| Notification request | Notifications | Payments, Accounts |
| Settlement/reconciliation result | Reconciliation | Support/Admin reporting as approved |
| Audit recording | Shared audit service | Every module that changes money, identity, access, configuration, or payment state |

## Module interaction rules

1. A consumer calls a public application service/interface owned by the provider module.
2. The provider owns its domain rules and persistence.
3. Do not inject another module's JPA repository or entity.
4. Do not share mutable domain objects across module boundaries; use small immutable request/result records.
5. Keep synchronous calls in-process for the modular monolith. Use persisted events/outbox or the agreed event bus for asynchronous work; do not introduce a broker independently.
6. Any contract change must be discussed with all listed consumers before merge.

## Endpoint naming

Use plural resource names and nest only when the parent relationship is meaningful. The existing endpoint is the reference example:

`GET /api/v1/accounts/wallets/{walletId}/balance`

Proposed endpoint paths must be documented by their owning module before implementation. Do not invent a second route for a use case that another module already owns.

## Notifications and Reconciliation Endpoints

| Endpoint | Role | Purpose |
|---|---|---|
| `GET /api/v1/notifications` | CUSTOMER | List authenticated customer's recent notifications |
| `GET /api/v1/notifications/payments/{paymentId}` | CUSTOMER (own), SUPPORT, ADMIN | List notifications for a payment |
| `GET /api/v1/notifications/{notificationId}` | CUSTOMER (own), SUPPORT, ADMIN | Get individual notification details |
| `POST /api/v1/reconciliation/settlement-files` | SUPPORT, ADMIN | Ingest and reconcile a biller settlement file |
| `POST /api/v1/reconciliation/runs` | SUPPORT, ADMIN | Trigger daily reconciliation run |
| `GET /api/v1/reconciliation/reports` | SUPPORT, ADMIN | List settlement reconciliation reports |
| `GET /api/v1/reconciliation/reports/{settlementFileId}` | SUPPORT, ADMIN | Get detailed reconciliation report |
| `GET /api/v1/reconciliation/differences` | SUPPORT, ADMIN | List reconciliation discrepancies |
| `PATCH /api/v1/reconciliation/differences/{differenceId}` | SUPPORT, ADMIN | Acknowledge or resolve a discrepancy with note |
| `GET /api/v1/reconciliation/daily-totals` | ADMIN | View daily payment, fee, commission, and failure totals per biller |
