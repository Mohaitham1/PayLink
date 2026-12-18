# PayLink – Phase 1 AI Prompt Log

**Log Owner:** Mazen Nasser – Design & Documentation Lead
**Project:** PayLink – Bill Payment and Wallet Backend

**Team**

| Member | Role |
|---|---|
| Maryam Nabil | Requirements & Product Lead |
| Mohamed Haitham | Quality & DevOps Lead |
| Katren Wageh | Architecture Lead |
| Mazen Nasser | Design & Documentation Lead |

> Each team member records their AI prompts and summaries here. Keep the prompts and summaries truthful: edit them if the actual AI conversation or final decision was different.

---

## Maryam Nabil – Requirements & Product Lead

### A-01 – User Stories for FR-1 to FR-7

- **Task:** Requirements: user stories FR-1 to FR-7
- **Tool:** Claude Sonnet 5.5
- **Prompt:**

  > Role: product analyst writing testable stories.
  > Context: FR-1 to FR-7 with priorities from the brief and the story template.
  > Task: one or more story per FR using the template (ID, source FR, priority, module, story, acceptance criteria, notes).
  > Constraints: Given/When/Then with concrete values; at least one success and one failure or edge case per story; priority exactly as in the FR table; no invented features.
  > Format: one Markdown file, stories-A.md.

- **AI Response Summary:** 11 stories for FR-1 to FR-7. FR-3, FR-4, FR-5 and FR-6 were each split into two stories with a letter (for example US-03a and US-03b). The output included acceptance criteria, a summary table, a table explaining each split, and the conventions used.
- **Verdict:** Accepted, with checks.
- **Reason:** Priorities match the FR table (FR-2 is Should, the others Must), all 7 FRs are covered, and the example numbers were recalculated (for example 1,000.00 - 352.50 = 647.50 and 500.00 - 52.50 = 447.50).

---

### A-02 – NFRs for Correctness and Auditability

- **Task:** Requirements: NFRs Correctness and Auditability
- **Tool:** Claude Sonnet 5.5
- **Prompt:**

  > Role: quality engineer.
  > Context: brief section 3.3 quality targets (zero double charges and negative balances; 100% of movements audited), hard cases 1, 4, 6, decisions AMB-5 to AMB-9 and AMB-25.
  > Task: write NFR-01 Correctness and NFR-02 Auditability with the NFR template.
  > Constraints: each needs a number, a named test or tool, an exact scenario, where it runs and an exact pass condition; no words like "fast" or "reliable".
  > Format: Markdown, template fields, with a table of sub-checks.

- **AI Response Summary:** Two NFRs with 6 correctness checks (C1 to C6) and 6 auditability checks (A1 to A6), each with a numeric target and a measurement method.
- **Verdict:** Fixed.
- **Reason:** The first scenario for simultaneous spending used 50 payments from one wallet, which would also trigger the velocity rule (more than 5 payments in 60 seconds) and distort the result. The scenario now sets the velocity rule high in the test configuration. The expected numbers were recalculated: 19 x 52.50 = 997.50 fits in 1,000.00, while 20 x 52.50 = 1,050.00 does not.

---

## Mohamed Haitham – Quality & DevOps Lead

### B-01 – Dockerfile and Docker Compose Configuration

- **Task:** DevOps: Dockerfile and Docker Compose configuration
- **Prompt:**

  > Role: DevOps engineer.
  > Context: PayLink is a Spring Boot and Maven application using Microsoft SQL Server.
  > Task: create a Dockerfile for the application and a Docker Compose configuration to run the application and database together.
  > Constraints: configure the application to connect to SQL Server using the Compose service name, include the required environment variables and database health check, and explain the configuration.

- **AI Response Summary:** Suggested a Dockerfile for the Spring Boot application and a Docker Compose setup containing the application and SQL Server, with environment configuration and database health checks.
- **Verdict:** Fixed.
- **Reason:** The initial configuration required adjustments to match the team's actual SQL Server setup and environment variables. The Compose configuration was subsequently validated, and the containers were started to verify the setup.

---

### B-02 – Database Configuration: SQL Server and Flyway

- **Task:** Database configuration: SQL Server and Flyway
- **Prompt:**

  > Role: Spring Boot backend engineer.
  > Context: PayLink is a Spring Boot and Maven project, and the team has agreed to use Microsoft SQL Server as its database.
  > Task: explain and configure the required dependencies and application properties for SQL Server connectivity and Flyway database migrations.
  > Constraints: use SQL Server rather than PostgreSQL, explain the purpose of each dependency, and ensure the configuration works with the Docker Compose database service.

- **AI Response Summary:** Provided the SQL Server JDBC driver and Flyway dependencies, together with the database connection configuration required by Spring Boot.
- **Verdict:** Fixed.
- **Reason:** Earlier guidance considered PostgreSQL, but the team had decided to use SQL Server. The database dependencies and connection configuration were corrected to follow the team's final technology decision.

---

## Katren Wageh – Architecture Lead

### C-01 – Writing Stories FR-15 to FR-21 and the Modifiability NFR

- **Task:** Write the user stories for FR-15 to FR-21 and one Modifiability NFR.
- **Prompt:**

  > **Role:** Katren Wageh, architecture lead.
  > **Context:** I uploaded the project brief, the team plan, and the repo `pom.xml` and `README.md`.
  > **Request:** "Do all Katren Wageh's work and tell me which assumptions you made." Write stories FR-15 to FR-21 in the plan's template, and the Modifiability NFR.
  > **Constraints:** Given/When/Then with concrete numbers from brief section 2.6; priorities from the FR table; one NFR with a number and a measurement method.
  > **Output:** a markdown file.

- **AI Response Summary:** AI produced seven stories (US-15 to US-21) with 3 to 5 acceptance criteria each, one NFR (NFR-05, adding a biller), and a table of 15 ambiguities with decisions (AMB-C1 to AMB-C15).
- **Verdict:** Accepted after checking.
- **Reason:** Every number in the stories was recomputed. For example, 1.5% of 250.50 is 3.7575, which rounds half up to 3.76. A customer who has paid 4,800 and pays 200 more reaches exactly 5,000, which is allowed. The 6th payment at 10:00:50 is blocked, and a payment at 10:01:01 passes the sliding window. Decisions that go beyond the brief (the customer's wallet is charged for agent payments, the fee is excluded from the daily limit, the TopUpNet callback wait is 30 minutes) were listed as ambiguities for the team to confirm, not hidden.
- **Final Outcome:** The output was split into `Stories-C.md` (user stories) and `NFR-Modifiability-C.md` (the NFR).

---

### C-02 – Reviewing the Class Diagram Against the Brief

- **Task:** Check the Domain Class Diagram against the brief and find anything that contradicts it.
- **Prompt:**

  > Check the class diagram against brief sections 2.5, 2.6, FR-5 and the plan's consistency checklist. List anything that contradicts the brief.

- **AI Response Summary:** AI found two modelling errors in the first draft:
  1. `Hold "1" -- "1" Payment` said every payment has a hold, but a `Rejected` payment never gets one, so the hold must be optional (`0..1`).
  2. Payment states were written `FUNDS_HELD` and `SENT_TO_BILLER`, which would not match the state diagram and sequence diagrams that use the brief's names `FundsHeld` and `SentToBiller`.
- **Verdict:** Fixed (first answer wrong).
- **Reason:** Both errors contradicted the brief. A rejected payment never holds money, and the state names must be identical in every diagram. The relationship was fixed to `Hold "0..1" -- "1" Payment` and the state names were changed to the exact names from brief section 2.5, with a note that Java constants may be UPPER_SNAKE_CASE.
- **Improved Prompt:**

  > Use the state names exactly as in brief section 2.5, and model the hold as optional because Rejected payments never hold money.

- **Final Outcome:** The class diagram now has an optional hold and uses the brief's state names. The wallet has no stored balance (available and held balances are computed from ledger entries, FR-5), which was confirmed by reading the diagram.

---

## Mazen Nasser – Design & Documentation Lead

### D-01 – Understanding the Refund Workflow

- **Task:** Understand the difference between refunding a failed payment and requesting a refund for a completed payment.
- **Prompt:**

  > In PayLink, what is the difference between a failed payment refund and a refund request for a completed payment? Explain the steps and payment status changes in simple terms. Follow the project requirements.

- **AI Response Summary:** AI explained that these are two different workflows:
  - If the biller rejects a payment, the payment becomes `Failed`. The wallet hold is released, and then the payment becomes `Refunded`.
  - If a customer requests a refund for a completed payment (FR-27), the system creates a separate `RefundRequest` for Support to review. The original payment stays `Completed`.
- **Verdict:** Fixed.
- **Reason:** An earlier explanation mixed up the two refund cases. The team reviewed the project requirements and clarified that a completed payment must not be changed to `Refunded` just because a refund was requested. The two workflows were then documented separately.
- **Improved Prompt:**

  > Explain these two cases separately: (1) a biller rejects a payment and the wallet hold is released, and (2) a customer requests a refund for a completed payment under FR-27. For each case, state who starts the process, what happens to the wallet hold, and what happens to the original payment status. Do not combine the two workflows.

- **Final Outcome:** The failed-payment refund and the completed-payment refund are treated as separate workflows in the design.

---

### D-02 – Reviewing the ER Diagram

- **Task:** Check the main entities and relationships in the PayLink ER Diagram.
- **Prompt:**

  > I am designing the ER diagram for PayLink, a bill-payment and wallet system. Review the entities and relationships in my diagram against the project requirements. Point out missing or unclear relationships, and explain any suggested changes simply. Do not add features that are not required.

- **AI Response Summary:** AI helped review the database design by checking whether the entities and relationships support the main PayLink features, such as customers, wallets, payments, ledger entries, billers, refunds, notifications, and reconciliation. It also highlighted that the ER Diagram should be compared with the Domain Class Diagram before it is finalized.
- **Verdict:** Fixed / Under Review.
- **Reason:** The diagram is a draft. Suggested changes must be checked against the project requirements and Katren Wageh's Domain Class Diagram before the team approves the final version.
- **Improved Prompt (if needed):** Not required unless the review identifies a specific incorrect or unclear relationship. If changes are made, record the actual follow-up prompt here.
- **Final Outcome:** The ER Diagram is kept as a draft until the consistency review with the Domain Class Diagram is complete.

---

## Final Checklist

- [ ] Each team member has added at least 2 entries.
- [ ] The team has at least 8 entries in total (2 per person).
- [ ] At least 2 entries genuinely show an incorrect or incomplete first AI answer and the improved prompt used to fix it.
- [ ] Each entry has an honest verdict and reason.
- [ ] The team has checked that all summaries match the actual AI responses.


---

## Phase 2 – Shared Repository Preparation

### C-01 – Phase 2 shared repository readiness

- **Task:** Inspect the pre-team PayLink repository and prepare cross-cutting foundations that are not owned by one module.
- **Tool:** ChatGPT (GPT-6)
- **Prompt:**

  > Inspect the supplied PayLink project ZIP against the Phase 2 Student Brief, Phase 1 requirements/ambiguity decisions, and the four-person team allocation. Preserve the existing modular-monolith structure and working code. Implement shared foundations that prevent integration conflicts, document ownership for requirements not explicitly assigned, and prepare CI/local deployment checks. Do not implement another teammate's allocated business module or invent unresolved business contracts.

- **AI Response Summary:** Added team onboarding, API contract, integration, ownership, deployment, rollback, and GitHub workflow documentation. Chose Person 4 as Integration Lead because Person 4 already coordinates the shared Compose file; chose Person 1 to track final report/demo and prompt-log completeness because of the existing Design & Documentation responsibility. Added a reusable transactional audit persistence service and unit tests, extended audit metadata with a new Flyway migration, added immutable audit records, aligned shared roles to the four Phase 1 roles, standardized interceptor/request-validation errors, added OpenAPI UI support, selected RabbitMQ/Spring AMQP for the required event-bus foundation, documented event contracts, corrected SQL Server application-login initialization in Compose, added a deployment-comparison template, and expanded CI to publish coverage and smoke-test the containerized app and broker.
- **Verdict:** Pending full Java 25 and Docker CI verification.
- **Reason:** The working environment used for this preparation only has Java 21 and could not download Maven 3.10.1, while the project requires Java 25. Static XML/YAML checks passed, but the full Maven and Docker checks must be confirmed by GitHub Actions on the repository.
- **Suggestions intentionally not implemented:** Customer/agent registration, login/refresh endpoint, wallet mutations, payment processing, biller adapters, fraud rules, notifications, and reconciliation business logic remain with the teammates named in the allocation. The agent-login identifier conflict (Phase 1 phone login vs `AGENTS.terminal_id`) is documented for an explicit team decision rather than silently guessed.

---

## Phase 2 – Notifications, Reconciliation, and Full Stack Integration (Person 4 & Team)

### P4-01 – Notifications Module Design Before Implementation

- **Task:** Design domain, persistence, application services, RabbitMQ consumer contract, REST APIs, and retry workflow for `FR-22` and `FR-23`.
- **Prompt Summary:** Inspect the existing PayLink codebase and `V1` schema (`NOTIFICATIONS`), reuse existing tables without modifying Payments, and produce a design document for SMS/PUSH notifications with 3 retries (`1, 5, 15 min`) before `UNDELIVERED`.
- **AI Response & Suggestions Evaluated:** Proposed the 4-layer package split (`api`, `application`, `domain`, `infrastructure`), `Notification` aggregate, `RetryPolicy`, `V7` schema extension (`event_id`, `UX_NOTIFICATIONS_EVENT_CHANNEL`, `next_retry_at`, `rendered_message`), and RabbitMQ consumer contracts.
- **Rejected Suggestion #1 (Extra `EMAIL` Channel):** An initial design recommendation considered adding `EMAIL` alongside `SMS` and `PUSH` (as mentioned in an early Phase 2 guide). **Reason rejected:** `V1__initial_schema.sql` enforces `CHECK (channel IN ('SMS', 'PUSH'))` and `docs/team/API_CONTRACTS.md` explicitly warns not to add `EMAIL` without team/TA sign-off, so `EMAIL` was excluded.

---

### P4-02 – Notifications Domain, Application, and Retry Semantics

- **Task:** Implement pure `com.paylink.notifications.domain` and `application` layers strictly decoupled from Spring, JPA, and RabbitMQ.
- **Prompt Summary:** Implement `Notification`, `RetryPolicy`, `MessageTemplate`, `NotificationEventHandler`, `NotificationRetryService`, `NotificationQueryService`, and ports (`NotificationRepository`, `NotificationSender`, `CustomerContactPort`), then verify with `.\mvnw.cmd -B verify`.
- **AI Response & Suggestions Evaluated:** Implemented separate per-channel SMS/PUSH processing, idempotency on `(eventId, channel)`, and port abstractions with mock unit tests.
- **Rejected Suggestion #2 (Combining Initial Attempt & Retry Counter / Swallowing `FAILED -> SENT`):** During domain modeling, treating initial delivery failure as `retryCount = 1` would leave only 2 retries instead of the initial attempt + 3 retries required by `FR-23`. **Reason corrected:** Separated initial send (`retryCount = 0`) from scheduled retry attempts `1`, `2`, and `3`, transitioning to `UNDELIVERED` only after attempt `3` fails (`NotificationTest`, `NotificationRetryServiceTest`).

---

### P4-03 – Persistence, RabbitMQ Event Integration, and Reconciliation Module

- **Task:** Integrate Accounts contact lookup, Payment `AFTER_COMMIT` RabbitMQ publishing (`payment.completed.v1` / `payment.failed.v1`), `V7` Notifications migration, `V8` Reconciliation migration, `SettlementMatchingEngine`, schedulers, and REST endpoints.
- **Prompt Summary:** Complete `AccountsCustomerContactAdapter`, `SpringAfterCommitPaymentEventPublisher`, `PaymentNotificationRabbitListener`, `NotificationRetryScheduler`, and the full Reconciliation module (`CsvSettlementFileParser`, `ReconciliationService`, `DailyBillerReportService`, `NotificationController`, `ReconciliationController`).
- **AI Response & Suggestions Evaluated:** Wired RabbitMQ durable topic exchange `paylink.events`, DLX/DLQ, nightly 02:00 reconciliation, and 147 passing automated tests.
- **Rejected Suggestion #3 (Assuming Implicit Customer Push Opt-In):** Silently hardcoding `pushEnabled = true` in `CustomerNotificationContactService` was rejected because `CUSTOMERS` has no push-opt-in column; **Reason corrected:** Governed `pushEnabled` via explicit configuration (`paylink.accounts.default-push-enabled`), and documented the schema trade-off cleanly.
- **Rejected Suggestion #4 (Modifying Existing Migrations or Running `docker compose down -v`):** Resetting the database volume or editing `V1`–`V6` to add columns was rejected per `ADR-002` and financial data preservation rules; **Reason enforced:** All schema extensions were added as sequential forward-only migrations (`V7`–`V10`).

---

### P4-04 – Live Integration Blocker Resolution (`PaymentWalletPort`, Fees, Staff JWT, Hibernate Lock, TopUpNet Callback)

- **Task:** Resolve live Docker Compose runtime blockers preventing end-to-end payment, callback, and reconciliation API tests.
- **Prompt Summary:** Implement `PaymentWalletPortAdapter`, seed `FEE_CONFIGS` (`V9`), enable `SUPPORT`/`ADMIN` login, fix callback `Content-Type`, and re-test against live Compose.
- **AI Response & Corrections Verified Live:**
  - **Corrected Bug #5 (Hibernate 7 Native Query `@Lock` Defect):** `WalletJpaRepository.findByIdForUpdate` combined `@Lock(LockModeType.PESSIMISTIC_WRITE)` with `nativeQuery = true` and SQL Server `WITH (UPDLOCK, ROWLOCK)`, causing HTTP `500` (`IllegalStateException: Illegal attempt to set lock mode for a native query`) on live payments. Removed `@Lock` while retaining SQL Server's `WITH (UPDLOCK, ROWLOCK)`.
  - **Rejected Suggestion #6 (Public Staff Registration & Weakening Callback Media-Type Check):** Rather than allowing public `POST /api/v1/accounts/...` signup for `SUPPORT`/`ADMIN` roles (risking privilege escalation) or loosening Spring MVC `@RequestBody` media-type checks on `/callbacks/biller` for `application/octet-stream`, kept `SUPPORT`/`ADMIN` strictly config-provisioned (`PrivilegedAccountAuthProvider`, disabled by default) and fixed `MockBillers.sendCallback` to send `Content-Type: application/json`, verified with `PaymentCallbackControllerTest` and live Docker Compose callbacks.

---

### P4-05 – Technical Gap Closure, ArchUnit Boundaries, and Final Audit

- **Task:** Close remaining brief gaps (`NetCoBatchAdapter`, ArchUnit NFR-04 enforcement, `AUDIT_LOG_ENTRIES` immutability checks, `FRAUD_RULES` `VELOCITY` seed, live AquaCo verification, CI/CD coverage gate, and documentation).
- **Prompt Summary:** Add `NetCoBatchAdapter` + `V10__seed_netco_and_fraud_rules.sql`, add `ArchitectureRulesTest` with ArchUnit `1.5.1` (Java 25 compatible) including negative failure tests, harden `AuditLogEntryEntity` with `@Immutable`/`updatable=false`, add live AquaCo/NetCo/Fraud/Trigger verification, and update CI/CD and project documentation.
- **AI Response & Corrections Verified Live:**
  - **Corrected Choice #7 (Un-gated `self-hosted` CI Deploy Job & Outdated ArchUnit Version):** Initial GitHub Actions `deploy-local` design considerations flagged that running an ungated `self-hosted` job on every push to `main` would hang builds if no self-hosted runner is attached, and ArchUnit versions `< 1.4.0` fail on JDK 25 (`class file version 69`). Selected ArchUnit `1.5.1`, gated `deploy-local` behind `vars.ENABLE_LOCAL_DEPLOY == 'true'`, verified all `171` tests + `0` Checkstyle violations + `89.22%` domain line coverage + live AquaCo/NetCo/Fraud/Audit trigger checks against SQL Server and RabbitMQ.
