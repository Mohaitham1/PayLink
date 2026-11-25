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
* **Phase 2 evolution:** move Notifications and Reconciliation to an event-driven style (message broker) and record the decision, with these alternatives, in `docs/adr/`.
