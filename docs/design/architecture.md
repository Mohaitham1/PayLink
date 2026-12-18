# PayLink Architecture Note (Phase 1)

**Author:** Person C (Architecture lead) · **Status:** Phase 1 design, to be built in Phase 2

## 1. Decision

PayLink is built as a **hexagonal (ports and adapters) modular monolith**: one deployable Spring Boot application, split into 8 modules with strict boundaries, each organised in four layers.

**Declared technology (fixed for the project):** Java 25, Spring Boot 4.2.0, Maven, Spring Data JPA / Hibernate, Flyway, Microsoft SQL Server (all as in the repository `pom.xml`). Java's `BigDecimal` gives us the exact decimal money type the brief requires, and JPA pessimistic locking gives us safe concurrent wallet updates.

![Architecture diagram](architecture.png)

Source: `docs/design/architecture.puml`.

## 2. Layers and where each module sits

Package convention: `com.paylink.<module>.{api, application, domain, infrastructure}`.

| # | Layer | Contains | Modules that live mainly here |
|---|---|---|---|
| 1 | **API** (driving adapters) | REST controllers (OpenAPI), TopUpNet callback endpoint, schedulers | entry points of every module |
| 2 | **Application** | Use cases, orchestration, transactions, ports | **Payment Processing** (the core), **Reconciliation** (extra) |
| 3 | **Domain** | Entities, value objects, business rules, no framework code | **Accounts and Wallet**, **Fees and Commissions**, **Fraud Checks** (extra), **Biller Catalog** |
| 4 | **Infrastructure** (driven adapters) | JPA repositories, HTTP/SOAP/CSV clients, SMS/email/push senders | **Biller Integration**, **Notifications**, persistence |

## 3. Rules that keep it modular

1. **Modules talk only through a public interface** (e.g. `BillerAdapter`, `FeeCalculator`, `FraudChain`), never through another module's internals. Phase 2 enforces this with an ArchUnit test.
2. **Dependencies point inward.** Payment Processing depends on the `BillerAdapter` interface, never on `ElectroCoAdapter`. This is what makes "add a biller" touch only Biller Integration (NFR Modifiability, hard case #8, ElectroCo v2 change).
3. **Money integrity:** balances are never stored; they are the sum of `LedgerEntry` rows. Placing a hold and capturing a hold are each **one database transaction** with the wallet row locked, which prevents double spending (hard case #4). The **biller call happens outside** that transaction, and the payment is saved as `SentToBiller` first, so a crash never loses track of it.
4. **Business numbers (limits, fees, timeouts, retry delays) live in configuration**, not in code.
5. **Async inside the monolith first:** Notifications and retries run from in-process events, so they can move to a broker in Phase 2.

## 4. Design patterns and why

| Pattern | Where | Reason |
|---|---|---|
| **Adapter + Factory** | `BillerAdapter`, `ElectroCoAdapter`, `AquaCoAdapter`, `TopUpNetAdapter`, `NetCoBatchAdapter`, `BillerAdapterFactory` | Four billers speak REST/JSON, SOAP-XML, async callbacks and batch CSV; the core must see one interface. |
| **Strategy** | `FeeStrategy` (fixed, percentage, tiered, promotion) | Fee rules differ per service and change often. |
| **State** | `PaymentState` and one class per state | Only the transitions of brief section 2.5 may happen; illegal ones throw. |
| **Chain of Responsibility** | `FraudRule` chain: blocked account, amount range, daily limit, velocity | Rules can be added, removed or reordered without touching the payment flow. |
| **Observer** | `PaymentEventPublisher` / `PaymentEventListener` / `NotificationService` | A failing SMS must never stop a payment (hard case #5). |
| **Command** | `RetryCommand`: `RequeryPaymentCommand`, `RetryNotificationCommand` | Retries (1, 5, 15 min; 3 notification retries) are scheduled work items. |

## 5. Why this choice, and what we rejected

* **Why:** it is simple to build, test and deploy for a 4-person team, keeps business logic independent from SQL Server and biller protocols, and meets the modifiability goal.
* **Rejected: microservices now.** Too much operational cost and distributed-transaction risk for money handling at this stage.
* **Rejected: plain layered monolith without ports.** Faster at first, but biller details would leak into the payment code and break modifiability.
* **Phase 2 status:** Notifications and Reconciliation are decoupled from Payment Processing via RabbitMQ (`paylink.events` / `payment.completed.v1` / `payment.failed.v1`), and modular boundaries + NFR-04 rules are verified automatically by ArchUnit (`ArchitectureRulesTest`).

## 6. Quality Attribute Analysis

| Quality Attribute | Architectural Mechanisms | Evidence / Trade-offs |
|---|---|---|
| **Performance** (`NFR-03`) | Hold placement and hold capture run in short transactions (`UPDLOCK`/`ROWLOCK`), while external biller HTTP/XML calls run **outside** database transactions so DB connections/locks are never held waiting on a 10 s biller timeout. | Eliminates lock starvation during slow biller responses (AquaCo 2–4 s). Trade-off: requires an explicit `SentToBiller` -> `Unknown` reconciliation path. Load testing (100 req/s for 60 s) remains an external manual benchmark. |
| **Availability & Resilience** | Per-biller `10 s` HTTP timeouts convert transient I/O, 5xx, and timeouts into `TIMED_OUT -> Unknown` without losing funds. RabbitMQ uses durable queues, dead-letter exchanges (`paylink.events.dlx`), and after-commit publishing so broker or SMS/Push outages never roll back payments. Failed notifications retry 3 times (`1, 5, 15 min`). | Preserves payment availability when RabbitMQ or SMS/Push providers degrade. Trade-off: `AFTER_COMMIT` publishing can drop an event if the JVM crashes between DB commit and broker ack (mitigated later by a transactional outbox). |
| **Modifiability** (`NFR-04`) | Modules interact only through `*.application.port` interfaces and DTOs; external billers sit behind `BillerAdapter` + `BillerAdapterFactory`. ElectroCo API v2 and NetCo batch CSV touched only `com.paylink.billers`, config, and seed migrations. | Enforced continuously by `ArchitectureRulesTest` (ArchUnit 1.5.1) asserting zero external references to concrete biller adapters and zero framework imports inside domain packages (`89.22%` domain line coverage). |
