# Design Patterns Implemented in PayLink

PayLink implements **six** structural and behavioral design patterns across its modular monolith boundaries. Every pattern solves an explicit business or modifiability problem from the project brief rather than serving as decorative abstraction.

---

## 1. Strategy Pattern — Fee Calculation (`Fees and Commissions`)

- **Problem solved:** Different biller services require completely different fee rules (`FIXED` EGP 2.50 for ElectroCo/AquaCo, `PERCENTAGE` 1.5% with EGP 1.00 minimum for TopUpNet, and `TIERED` EGP 2.00 vs 4.00 at threshold 200.00 for NetCo Internet), plus runtime changes and promotional zero-fee overrides (`US-16`, `FR-24`) without redeploying `Payments`.
- **Original implementation:** Phase 1 initially modeled fee calculation conceptually inside `Fees`; an early single `switch` prototype in `FeeCalculator` would have mixed validation, rounding, and branching rules for every new fee model.
- **AI refactoring prompt & answer:** Prompted AI to isolate each pricing rule behind a `FeeStrategy` domain interface using `Money` (2-decimal half-up `BigDecimal`), keeping active promotion lookup and strategy selection inside `FeeCalculator`.
- **Honest critique:** Selecting from a fixed enum (`FeeStrategyType`) keeps persistence simple in `FEE_CONFIGS`, though adding an unknown strategy still requires one new `FeeStrategy` implementation and enum entry. Mixing promotion waiver logic inside `FeeCalculator` avoids extra indirection while keeping strategies pure.
- **Final implementation:** `FeeStrategy` defines `Money calculate(Money billAmount)`, implemented by `FixedFeeStrategy`, `PercentageFeeStrategy`, and `TieredFeeStrategy`. `FeeCalculator` checks `PromotionRepository.hasActivePromotion(...)` in `Africa/Cairo` first (waiving fees to `0.00`) and otherwise delegates to the mapped strategy.
- **Repository mapping:**
  - `src/main/java/com/paylink/fees/domain/strategy/` (`FeeStrategy`, `FixedFeeStrategy`, `PercentageFeeStrategy`, `TieredFeeStrategy`)
  - `src/main/java/com/paylink/fees/application/service/FeeCalculator.java`

---

## 2. State Pattern / Guarded State Machine — Payment Lifecycle (`Payment Processing`)

- **Problem solved:** PayLink manages eight payment states (`Initiated`, `FundsHeld`, `SentToBiller`, `Unknown`, `Completed`, `Failed`, `Rejected`, `Refunded`) and exactly nine legal transitions (`US-11`). Illegal transitions (such as refunding a `Completed` hold directly or paying from `Rejected`) would cause double charges or corrupt balances.
- **Original implementation:** String status fields scattered across service methods (`"Completed"`, `"Failed"`) risked ad-hoc `if` checks drifting between sync payments, callbacks, and nightly reconciliation.
- **AI refactoring prompt & answer:** Modeled `PaymentStatus` enum with explicit allowed-target transitions (`canTransitionTo`) and centralized every state change guard in `PaymentStateMachine.transition(current, next)`, accompanied by an exhaustive 64-pair (`8 × 8`) test (`PaymentStateMachineTest`).
- **Honest critique:** Technically a centralized enum-backed transition table (`PaymentStatus.canTransitionTo`) paired with `PaymentStateMachine` rather than eight separate GoF state classes—chosen deliberately to avoid class explosion and keep database status mapping transparent.
- **Final implementation:** Every status update across `PaymentTransactionService` (sync finalization, `processCallback`, and `resolveUnknownFromReconciliation`) must pass `stateMachine.transition(...)` and append an immutable `PAYMENT_HISTORY_ENTRIES` audit row.
- **Repository mapping:**
  - `src/main/java/com/paylink/payments/domain/model/PaymentStatus.java`
  - `src/main/java/com/paylink/payments/application/PaymentStateMachine.java`

---

## 3. Chain of Responsibility — Fraud Evaluation (`Fraud Checks`)

- **Problem solved:** Every payment attempt must pass four independent checks in deterministic order—blocked account, allowed amount range, daily limit (excluding fees, Africa/Cairo day), and 60-second velocity limit (`US-18`, `US-19`)—short-circuiting at the first violation.
- **Original implementation:** Early conditional checks risked mixing fraud limits with wallet hold logic or checking velocity before blocked status, which could emit duplicate blocks on already-blocked accounts.
- **AI refactoring prompt & answer:** Ordered four composable `FraudRuleHandler` steps inside `FraudCheckService` (`blockedHandler -> amountRangeHandler -> dailyLimitHandler -> velocityHandler`), backed by `FRAUD_RULES` JSON configuration (`V10__seed_netco_and_fraud_rules.sql`) and transactional `AuditLogService` logging on auto-block.
- **Honest critique:** Handler list is assembled inside `FraudCheckService`'s constructor in a fixed code sequence rather than dynamically reordered by `FRAUD_RULES.priority`; this guarantees the brief's exact precedence while allowing JSON thresholds (`maxPayments`, `windowSeconds`, `blockMinutes`) to change in DB without redeploying.
- **Final implementation:** `FraudCheckService.evaluate(FraudCheckContext)` iterates the chain, returning the first non-approved `FraudDecision` (and creating an `ACCOUNT_BLOCKS` + `AUDIT_LOG_ENTRIES` record when velocity exceeds threshold).
- **Repository mapping:**
  - `src/main/java/com/paylink/fraud/application/FraudCheckService.java`
  - `src/main/java/com/paylink/fraud/application/FraudCheckContext.java` & `FraudDecision.java`

---

## 4. Adapter + Factory — External Biller Protocols (`Biller Integration`)

- **Problem solved:** PayLink integrates heterogeneous billers—ElectroCo v2 (signed REST/JSON in integer piasters), AquaCo (SOAP-style XML always returning HTTP 200 with `<Fault>`), TopUpNet (async REST + callback), and NetCo (daily batch CSV)—without leaking HTTP, XML, signing, or currency-unit conversions into `Payments` (`NFR-04`, Hard Case #8).
- **Original implementation:** Initial ElectroCo v1 used path params and pound decimals; adding ElectroCo v2 (`b53a93b`), AquaCo XML, TopUpNet callbacks, and NetCo batch risked tight coupling inside `PaymentService`.
- **AI refactoring prompt & answer:** Introduced neutral `BillerContracts` + `BillerAdapter` port, implemented protocol-specific adapters, and wired Spring auto-discovery via `BillerAdapterFactory` keyed by catalog `billerCode` (`ADR-005`). Later refactored duplicate callback persistence (`cede5c1`) into `BillerCallbackPortAdapter`.
- **Honest critique:** Keying solely by `billerCode` prevents two adapters from sharing a code at startup (fail-fast) and prevents renaming a biller code once seeded, though it completely eliminates database/code mapping drift. Also enforced automatically by ArchUnit (`ArchitectureRulesTest`).
- **Final implementation:** `AdapterBillerPaymentGateway` resolves adapters dynamically via `BillerAdapterFactory.getAdapter(code)`. ElectroCo v2 conversion (`pounds <-> piasters`, `X-Signature`) and NetCo CSV queueing remain encapsulated inside `billers.infrastructure.adapter`.
- **Repository mapping:**
  - `src/main/java/com/paylink/billers/domain/port/BillerAdapter.java`
  - `src/main/java/com/paylink/billers/application/service/BillerAdapterFactory.java`
  - `src/main/java/com/paylink/billers/infrastructure/adapter/` (`ElectroCoAdapter`, `ElectroCoRequestSigner`, `AquaCoAdapter`, `TopUpNetAdapter`, `NetCoBatchAdapter`)

---

## 5. Observer (Event-Driven Pub/Sub) — Payment Completion & Failure Notifications (`Payments` -> `Notifications`)

- **Problem solved:** Customers must receive SMS and Push notifications on payment completion or failure without a failing notification channel or RabbitMQ outage ever rolling back or delaying a committed payment (`FR-22`, Hard Case #5, `ADR-004`).
- **Original implementation:** Calling a notification service synchronously inside `PaymentTransactionService` would violate module independence and risk losing notifications or failing commits when external providers error out.
- **AI refactoring prompt & answer:** Defined `PaymentEventPublisher` port in Payments (`SpringAfterCommitPaymentEventPublisher` with `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` forwarding `PaymentEventEnvelope` to RabbitMQ topic exchange `paylink.events`), consumed independently by `PaymentNotificationRabbitListener` -> `NotificationEventHandler` with DB idempotency on `(event_id, channel)`. Originally suggested adding `EMAIL` channel; rejected because `V1` `NOTIFICATIONS` constraint and `API_CONTRACTS.md` restrict channels to `SMS` and `PUSH`.
- **Honest critique:** `AFTER_COMMIT` avoids maintaining an extra `OUTBOX_EVENTS` table and relay worker in `payments`, with the explicit trade-off documented in `ADR-004` that a process crash between SQL commit and broker publish could drop an event.
- **Final implementation:** `PaymentTransactionService` emits `PaymentCompletedEvent` / `PaymentFailedEvent` on terminal outcomes (including TopUpNet async callbacks and NetCo batch resolution); `Notifications` consumes asynchronously via RabbitMQ with per-channel failure isolation and DLQ support.
- **Repository mapping:**
  - `src/main/java/com/paylink/payments/application/port/PaymentEventPublisher.java` & `payments/infrastructure/messaging/`
  - `src/main/java/com/paylink/notifications/infrastructure/messaging/PaymentNotificationRabbitListener.java`
  - `src/main/java/com/paylink/notifications/application/service/NotificationEventHandler.java`

---

## 6. Command / Scheduled Work-Item Pattern — Asynchronous Retries (`Notifications` & `Biller Integration`)

- **Problem solved:** Failed SMS/Push deliveries must retry exactly 3 times (`1`, `5`, `15` minutes) before transitioning to `UNDELIVERED` (`FR-23`, Hard Case #5), and timed-out `Unknown` payments require scheduled re-query tracking (`1`, `5`, `15` minutes, `US-13`) surviving restarts.
- **Original implementation:** In-memory `Thread.sleep` or `@Async` loops would lose retry state on container restart and mix schedule backoff math into infrastructure schedulers.
- **AI refactoring prompt & answer:** Extracted pure domain `RetryPolicy` (`Notification` tracks `retryCount` and `nextRetryAt`) and `NotificationRetryService` executing due retries via `NotificationSender` ports, driven periodically by `NotificationRetryScheduler` (`@Scheduled`) and backed by SQL Server index `IX_NOTIFICATIONS_RETRY_DUE`. Fixed a subtle bug where initial failures risked consuming retry #1 immediately by separating `recordInitialFailure` (`retryCount = 0`) from retry attempts `1..3`.
- **Honest critique:** Database-backed polling (`retry-poll-interval-ms=30000`) is durable across restarts and simple to operate, though multi-replica horizontal scaling later requires a distributed scheduler lock (e.g., ShedLock) to prevent overlapping workers picking the same due rows simultaneously.
- **Final implementation:** Each retry item persists its rendered title/body, attempt count, and due timestamp in SQL Server, ensuring restarts never lose pending retries.
- **Repository mapping:**
  - `src/main/java/com/paylink/notifications/domain/model/` (`Notification.java`, `RetryPolicy.java`)
  - `src/main/java/com/paylink/notifications/application/service/NotificationRetryService.java`
  - `src/main/java/com/paylink/notifications/infrastructure/scheduler/NotificationRetryScheduler.java`
  - `src/main/java/com/paylink/billers/application/service/PaymentRetryService.java`
