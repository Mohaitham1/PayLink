# PayLink -- AI Prompt Log

**Project:** PayLink -- Bill Payment and Wallet Backend\
**Phases:** Phase 1 and Phase 2

This log records examples of AI assistance used during development.
Prompts are kept short and focused on technical work. AI suggestions
were reviewed and adjusted to match the project requirements and the
existing code.

## Team

  Member            Role
  ----------------- -----------------------------
  Maryam Nabil      Requirements & Product Lead
  Mohamed Haitham   Quality & DevOps Lead
  Katren Wageh      Architecture Lead
  Mazen Nasser      Design Lead

------------------------------------------------------------------------

# Phase 1

## Mohamed Haitham -- Quality & DevOps

### B-01 -- Docker Setup

-   **Tool:** AI assistant
-   **Prompt:** \> Help me create a Dockerfile and Docker Compose setup
    for our Spring Boot PayLink app with SQL Server. Configure the app
    to connect through the database service name and add a database
    health check.
-   **AI response:** Suggested a Dockerfile and a Compose setup for the
    application and SQL Server.
-   **Verdict:** Changed and tested.
-   **What needed fixing:** The first setup did not fully match our SQL
    Server configuration and environment variable names, so we adjusted
    it to fit the repository.

### B-02 -- SQL Server and Flyway

-   **Tool:** AI assistant
-   **Prompt:** \> Our Spring Boot project uses SQL Server and Flyway.
    Which Maven dependencies and application properties do we need, and
    how should the database connection work when the app runs through
    Docker Compose?
-   **AI response:** Suggested the SQL Server JDBC driver, Flyway
    dependencies, and database connection properties.
-   **Verdict:** Corrected after review.
-   **What needed fixing:** Some earlier guidance referred to
    PostgreSQL, but our selected database was SQL Server. We corrected
    the configuration to match our actual stack.

------------------------------------------------------------------------

# Phase 2

## Mohamed Haitham -- Quality & DevOps

### B-03 -- Docker Compose Services

-   **Tool:** ChatGPT
-   **Prompt:** \> Update our Docker Compose setup to run the Spring
    Boot app, SQL Server, and RabbitMQ. Make sure the app waits for the
    database initialization and RabbitMQ health check before starting.
-   **AI response:** Helped structure the services, dependencies, health
    checks, ports, and persistent volumes.
-   **Verdict:** Adjusted and validated.
-   **What needed fixing:** We checked the service names, container
    connection settings, and startup conditions against our actual
    Compose configuration.

### B-04 -- GitHub Actions CI

-   **Tool:** ChatGPT
-   **Prompt:** \> Help me set up GitHub Actions for this Maven project
    using Java 25. Run the tests and build, generate JaCoCo coverage,
    then start the Docker Compose stack and check the app health
    endpoint.
-   **AI response:** Suggested a workflow for Maven verification,
    coverage artifact upload, and Docker-based smoke checks.
-   **Verdict:** Reviewed and adjusted.
-   **What needed checking:** The local environment used during
    preparation had Java 21, while the project requires Java 25. The
    full workflow therefore needed confirmation through the GitHub
    Actions run.

## Katren Wageh -- Architecture

### C-01 -- Reviewing the Domain Class Diagram

-   **Tool:** AI assistant
-   **Prompt:** \> Check my PayLink class diagram against the payment
    requirements. In particular, verify whether every Payment must have
    a Hold and whether the payment state names match the project brief.
-   **AI response:** Pointed out that a rejected payment should not
    require a Hold and that some state names did not match the brief.
-   **Verdict:** Corrected.
-   **What changed:** The Hold relationship became optional (`0..1`),
    and the state names were aligned with the brief.

## Mazen Nasser -- Design

### D-01 -- Understanding the Refund Flow

-   **Tool:** ChatGPT

-   **Prompt:** \> In our PayLink backend, explain what should happen
    when a biller rejects a payment. Include the payment status and what
    happens to the wallet hold, based on the requirements.

-   **AI response:** Explained the failed-payment flow, including
    releasing the wallet hold.

-   **Verdict:** Needed clarification.

-   **What was wrong:** An earlier answer mixed this flow with a
    customer's request to refund an already completed payment.

-   **Improved prompt:** \> Explain biller-rejected payments separately
    from refund requests for completed payments. Do not change the
    original Completed status when a refund request is only submitted.

-   **Final outcome:** The two refund cases were treated as separate
    workflows.

### D-02 -- Reviewing the ER Diagram

-   **Tool:** ChatGPT
-   **Prompt:** \> Review the relationships in my PayLink ER diagram,
    especially Customers, Wallets, Payments, Ledger Entries, Billers,
    and Refunds. Point out relationships that look inconsistent with the
    requirements.
-   **AI response:** Highlighted relationships that needed to be checked
    against the requirements and the class diagram.
-   **Verdict:** Used as review feedback, not accepted automatically.
-   **Final outcome:** Suggested changes were subject to team review
    before being applied.

------------------------------------------------------------------------

## Phase 2 -- Shared Repository Work

### D-03 -- Reviewing the Existing Backend Structure

-   **Tool:** ChatGPT (GPT-6)
-   **Prompt:** \> Review our PayLink Spring Boot repository against the
    Phase 2 requirements. Keep the existing modular-monolith structure,
    identify shared technical issues, and avoid changing business
    modules assigned to other team members.
-   **AI response:** Helped identify shared repository work, including
    audit persistence, validation and error handling, OpenAPI support,
    RabbitMQ setup, database initialization, and CI checks.
-   **Verdict:** Partially implemented and required verification.
-   **What needed checking:** The full build and Docker workflow needed
    to be verified with the project's required Java 25 environment.
    Business logic owned by other teammates was left to them.

### D-04 -- RabbitMQ Integration

-   **Tool:** ChatGPT (GPT-6)
-   **Prompt:** \> Help us add RabbitMQ to our Spring Boot PayLink
    project as the event-bus foundation. Keep the setup consistent with
    Docker Compose and avoid inventing event payload fields that are not
    defined by the team.
-   **AI response:** Suggested the Spring AMQP setup and shared
    event-bus foundation.
-   **Verdict:** Reviewed against the project structure.
-   **What needed checking:** Event names and payload contracts had to
    remain consistent with the team's agreed implementation.

### D-05 -- Audit Persistence

-   **Tool:** ChatGPT (GPT-6)
-   **Prompt:** \> Help implement a reusable audit persistence service
    in our Spring Boot project. Keep audit records immutable, use the
    existing database approach, and include tests for the service.
-   **AI response:** Suggested a shared audit persistence service, audit
    metadata changes, a Flyway migration, and unit tests.
-   **Verdict:** Prepared for integration and verification.
-   **What needed checking:** The migration, service behavior, and tests
    had to be checked in the actual Java 25 project environment.

------------------------------------------------------------------------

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
