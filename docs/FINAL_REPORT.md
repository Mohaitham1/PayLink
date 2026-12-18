# PayLink — Final Project Report

## 1. Executive Summary

PayLink is a digital wallet and bill-payment backend built in **Java 25** and **Spring Boot 4.2.0** backed by **Microsoft SQL Server 2022** (Flyway `V1`–`V10`), **RabbitMQ**, and **Docker Compose**. The system prioritizes financial correctness (ledger-derived balances, pessimistic row-locked wallet holds, idempotency keys), resilience against heterogeneous external billers (ElectroCo v2 signed JSON/piasters, AquaCo SOAP/XML, TopUpNet async callback, NetCo daily batch CSV), asynchronous notifications with retries, and automated settlement reconciliation.

**Latest Verified Metrics (`.\mvnw.cmd -B verify` + Docker Compose):**
- **Automated Tests:** `171` tests passing (`0` failures, `0` errors, `0` skipped), including **ArchUnit** module-boundary tests
- **Code Style:** `0` Checkstyle violations (`google_checks.xml`, main + test sources)
- **JaCoCo Domain Coverage:** **89.22%** combined domain line coverage (`389 / 436`, exceeding the `70%` `NFR-06` target) and **79.17%** domain branch coverage (`190 / 240`); overall bundle line coverage **59.83%** (`2531 / 4230`)
- **OpenAPI Endpoints:** `38` operations across `37` paths verified at `/v3/api-docs` (minimum `20` required)

---

## 2. Architecture Overview

PayLink implements a **Hexagonal Modular Monolith** (`ADR-001`) organized into `api`, `application`, `domain`, and `infrastructure` layers per module (`accounts`, `billercatalog`, `billers`, `payments`, `fees`, `fraud`, `notifications`, `reconciliation`, plus `shared` and `health`):

- **Module Isolation (`NFR-04`):** Modules collaborate through application ports (`PaymentWalletPort`, `BillerCatalogPort`, `BillerPaymentGateway`, `BillerCallbackPort`, `CustomerNotificationContactPort`, `ReconciliationPaymentPort`, `CommissionQueryPort`) rather than injecting another module's JPA entities or concrete biller adapters. Verified automatically by `ArchitectureRulesTest` (ArchUnit `1.5.1`).
- **Financial & Transaction Integrity:** Wallet balances are computed dynamically as the sum of `LEDGER_ENTRIES` (`AVAILABLE` and `HELD` buckets). Wallet row locks (`WITH (UPDLOCK, ROWLOCK)`) commit **before** any external HTTP/XML biller call executes (`PaymentService`), ensuring slow billers never hold DB locks.
- **Asynchronous Broker (`ADR-004`):** `PaymentTransactionService` publishes `PaymentEventEnvelope` (`payment.completed.v1`, `payment.failed.v1`) after transaction commit to RabbitMQ durable topic exchange `paylink.events`. `Notifications` consumes asynchronously on `notifications.payment-events.q` (with DLX `paylink.events.dlx` / DLQ) and guarantees channel-level idempotency via `(event_id, channel)`.
- **Database Ownership & Immutability (`ADR-002`, `ADR-003`):** Each table has one module owner; migrations `V1`–`V10` are sequential and forward-only (`ddl-auto=validate`). `AUDIT_LOG_ENTRIES` enforces append-only immutability via Hibernate `@Immutable`/`updatable=false` and SQL Server trigger `TR_AUDIT_LOG_ENTRIES_IMMUTABLE` (`THROW 51001`).

*(See [architecture.md](design/architecture.md) for quality-attribute trade-offs on Performance, Availability, and Modifiability, and `docs/adr/ADR-001..005.md` for full ADRs with alternatives.)*

---

## 3. Design Patterns Implemented

PayLink implements six design patterns mapped cleanly to module packages (full code evolution and critiques in [DESIGN_PATTERNS.md](design/DESIGN_PATTERNS.md)):

| Pattern | Location | Problem Solved |
|---|---|---|
| **Strategy** | `com.paylink.fees.domain.strategy` + `FeeCalculator` | Runtime selection of `FIXED`, `PERCENTAGE` (min fee), and `TIERED` fee algorithms plus active promotion waiver |
| **State** | `PaymentStatus` + `PaymentStateMachine` | Enforces all 8 states and strictly 9 legal payment transitions (`64`-case test) |
| **Chain of Responsibility** | `FraudCheckService` (`blocked -> amountRange -> dailyLimit -> velocity`) | Ordered fraud evaluation stopping at first violation and persisting auto-block + audit record |
| **Adapter + Factory** | `BillerAdapter`, `BillerAdapterFactory`, `{ElectroCo,AquaCo,TopUpNet,NetCoBatch}Adapter` | Isolates JSON/piasters/HMAC, XML, async callbacks, and batch CSV behind one port (`NFR-04`) |
| **Observer (Pub/Sub)** | `PaymentEventPublisher` + RabbitMQ `paylink.events` + `PaymentNotificationRabbitListener` | Decouples committed payments from SMS/Push delivery so notification failures never fail payments |
| **Command / Scheduled Work** | `RetryPolicy`, `NotificationRetryScheduler`, `PaymentRetryService` | Persists durable retry schedules (`1, 5, 15 min`, max `3` retries before `UNDELIVERED`) across restarts |

---

## 4. Testing, Coverage, and Hard-Case Evidence

- **Unit, Slice, and Architecture Tests (`171` tests):** Covers domain rules, fee strategies, payment state machine (`64` transition pairs), concurrent wallet holds (`HardCase4ConcurrentHoldTest`), fraud chain rules (`FraudCheckServiceTest`), biller adapters + timeout/refusal/callback idempotency (`ElectroCoAdapterTest`, `AquaCoAdapterTest`, `TopUpNetAdapterTest`, `NetCoBatchAdapterTest`, `BillerCallbackPortAdapterTest`, `PaymentCallbackControllerTest`), RabbitMQ notifications/retries (`NotificationEventHandlerTest`, `NotificationRetryServiceTest`, `PaymentNotificationRabbitListenerTest`, `NotificationRetrySchedulerTest`), reconciliation matching (`SettlementMatchingEngineTest`, `ReconciliationServiceTest`, `DailyBillerReportServiceTest`), and ArchUnit modular-boundary rules (`ArchitectureRulesTest`).
- **Live End-to-End Verification (Docker Compose):**
  - **ElectroCo API v2 (signed JSON/piasters):** Inquiry (`350.00 + 2.50`), `Completed` (`350.00`), refusal (`99999999` -> `Refunded`), plus SMS/Push `SENT` notifications.
  - **AquaCo (SOAP/XML):** Inquiry (`120.00 + 2.50`), `Completed` (`120.00`), and refusal (`999999` -> `Refunded`) + SMS/Push notifications.
  - **TopUpNet (Async Callback):** Accepted (`SentToBiller`, `1.50` fee), completed asynchronously via callback (`200`), and failed via `mode=fail` callback (`Refunded`), emitting `PAYMENT_COMPLETED` / `PAYMENT_FAILED` SMS/Push.
  - **NetCo (Batch CSV + Tiered Fee):** Submitted `200.01` (`4.00` tiered fee -> `Unknown`), uploaded settlement CSV, verified `Unknown -> Completed` resolution and notification delivery.
  - **Notification Retries & Reconciliation:** Verified simulated SMS failure (`FAILED`, `retryCount=0`) recovering on scheduled retry (`SENT`, `retryCount=1`); verified settlement CSV matching, `AMOUNT_MISMATCH`, `MISSING_AT_PAYLINK`, `MISSING_AT_BILLER`, difference review (`PATCH`), and daily totals.
  - **Fraud & Audit Immutability:** Confirmed `6th` request in `60s` returns `422 VELOCITY_EXCEEDED` and live `UPDATE`/`DELETE` on `AUDIT_LOG_ENTRIES` is rejected (`Msg 51001`).

---

## 5. CI/CD Pipeline & Deployment Options

- **GitHub Actions (`.github/workflows/ci.yml`):** Every push/PR runs `./mvnw -B clean verify` (tests, Checkstyle, ArchUnit), extracts and uploads JaCoCo coverage while failing if combined domain line coverage drops below `70%`, boots the full Docker Compose stack, verifies `/health`, `/v3/api-docs`, and `rabbitmq-diagnostics ping`, and tears down the temporary CI stack. Pushes to `main` include a `deploy-local` job (`self-hosted` runner, gated by `vars.ENABLE_LOCAL_DEPLOY == 'true'`) running volume-preserving `docker compose up --build -d` + health checks. Safe rollback steps are documented in [DEPLOYMENT_AND_ROLLBACK.md](team/DEPLOYMENT_AND_ROLLBACK.md).
- **Cloud vs Local Deployment ([DEPLOYMENT_COMPARISON.md](team/DEPLOYMENT_COMPARISON.md)):** Compares local Docker Compose (`\$0` cloud cost), single Cloud VM (`~\$65–\$79/mo` est.), and Managed Containers + Managed SQL Server (`~\$191–\$450/mo` est.), detailing horizontal scaling lock requirements (`ShedLock` for scheduled jobs) and transactional outbox evolution (`ADR-004`).

---

## 6. AI Usage, TDD History, and Lessons Learned

- **TDD Evidence in Git History:** Multiple core slices commit failing tests before implementation and cleanup:
  - `55450fb` (`test(billercatalog): add failing tests`) -> `7cff979` (`feat(billercatalog): implement catalog services`) -> `d462b6a` (`controllers with tests`)
  - `6d08195` (`test(billers): add failing ElectroCo adapter tests`) -> `2d44078` (`ElectroCo v1`) -> `b53a93b` (`ElectroCo v2`) -> `832a417` / `cede5c1` (callback cleanup)
  - `57f0c7e` (`test(billers): add AquaCo XML adapter`) -> `0c5045f` (`feat(billers): add AquaCo XML adapter`) -> `6581a2a` (fix/cleanup)
- **Critical AI Corrections Recorded ([PayLink-Prompt-Log.md](PayLink-Prompt-Log.md)):** Real defects and overreach caught during AI-assisted work included rejecting unrequested `EMAIL` notification expansion against `V1` constraints, catching Hibernate 7 `@Lock` + `nativeQuery` incompatibility in `WalletJpaRepository`, rejecting public `SUPPORT`/`ADMIN` self-registration, fixing TopUpNet callback `Content-Type` at the mock sender rather than loosening controller validation, and separating initial attempt counts from `FR-23`'s 3 retries.
- **Lessons Learned:** (1) Automated ArchUnit and Checkstyle checks catch drift far earlier than manual code reviews; (2) keeping external biller calls outside DB transactions prevents timeout cascade; (3) Flyway + live Docker E2E testing immediately surfaces runtime issues (missing seed rows, missing media-type headers, Hibernate 7 query validation) that mocked unit tests alone miss.
