# PayLink — 8-Minute Demonstration Outline

**Goal:** Demonstrate an integrated, fault-tolerant wallet and bill-payment backend with RabbitMQ notifications, reconciliation, and automated CI/CD checks.

---

### 0:00 – 1:30 | Architecture, Contracts, and Stack Health
- Show `README.md` two-command startup (`docker compose up --build -d`) and active containers (`paylink-app`, `paylink-db`, `paylink-rabbitmq`, `paylink-mock-billers`).
- Hit `GET http://localhost:8080/health` (`{"status":"UP"}`) and Swagger UI (`http://localhost:8080/swagger-ui.html`, 38 OpenAPI operations across 37 paths).
- Briefly show modular package layout + `ArchitectureRulesTest` (ArchUnit preventing cross-module concrete adapter/infrastructure leakage).

### 1:30 – 3:30 | Successful Payment Flow + Asynchronous Notifications
- Register a customer (`POST /api/v1/accounts/customers`), log in (`CUSTOMER`), and top up wallet (`2,000.00 EGP`).
- Run ElectroCo v2 inquiry (`meter_number=12345678` -> `350.00 EGP + 2.50 EGP fee = 352.50 EGP`), explaining piasters & `X-Signature` isolation inside `ElectroCoAdapter`.
- Execute `POST /api/v1/payments` with `Idempotency-Key` -> returns `200 Completed`; verify replay with the same key returns the original payment without charging twice (Hard Case 1).
- Show RabbitMQ queue `notifications.payment-events.q` and call `GET /api/v1/notifications/payments/{paymentId}` showing both `SMS` and `PUSH` `PAYMENT_COMPLETED` records in `SENT` status.

### 3:30 – 5:30 | Failed Payment / Immediate Refund + Async Notification Retries
- Execute AquaCo XML payment with refused account `999999` (`POST /api/v1/payments`) -> payment fails (`Failed -> Refunded`, `reasonCode=HOLD_RELEASED`), wallet balance returns cleanly, and `PAYMENT_FAILED` `SMS` + `PUSH` notifications are persisted (Hard Case 3).
- Execute TopUpNet async payment (`SentToBiller` HTTP `202`) -> show mock callback completing (`Completed`) or failing (`Refunded`).
- Show `PAYLINK_SMS_SIMULATE_FAILURE=true` test result / retry logs (`FR-23`, Hard Case 5): payment stays `Completed` while failed `SMS` retries asynchronously (`retryCount: 0 -> 1 -> 2 -> 3 -> UNDELIVERED`, or recovers to `SENT`).

### 5:30 – 6:45 | NetCo Batch CSV & Daily Reconciliation
- Submit NetCo Internet payment (`200.01 EGP`, tiered fee `4.00 EGP`) -> enters `Unknown` awaiting batch settlement.
- Log in as `SUPPORT` (`POST /api/v1/accounts/login`) and upload settlement CSV (`POST /api/v1/reconciliation/settlement-files`) including matched, `AMOUNT_MISMATCH`, missing-at-biller, missing-at-PayLink, and the `Unknown` NetCo record.
- Show `GET /api/v1/reconciliation/reports/{id}`, `PATCH /differences/{id}`, `Unknown -> Completed` capture, and `GET /api/v1/reconciliation/daily-totals`.

### 6:45 – 8:00 | CI/CD Pipeline, Rollback, and Quality Evidence
- Walk through `.github/workflows/ci.yml`: `./mvnw -B clean verify` (`171` tests, `0` Checkstyle violations, `89.22%` combined domain line coverage >= `70%` gate), Compose smoke test (`/health`, `/v3/api-docs`, RabbitMQ), and volume-safe `deploy-local` / rollback (`docker compose down` without `-v`, forward-only Flyway `V1`–`V10`).
