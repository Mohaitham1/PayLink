# PayLink — Digital Wallet & Bill Payment Platform

**A backend platform for digital wallet management and bill payments in Egypt.**

PayLink is a software engineering project focused on building a secure, reliable, and maintainable backend system that enables users to manage digital wallets, make payments, and pay essential bills through integrated biller services.

The platform is being developed using Java and Spring Boot, with Microsoft SQL Server as its relational database.

---

## Table of Contents

- [Project Overview](#project-overview)
- [Technology Stack](#technology-stack)
- [Architecture](#architecture)
- [Project Structure](#project-structure)
- [Getting Started](#getting-started)
- [Running with Docker Compose](#running-with-docker-compose)
- [Health Endpoint](#health-endpoint)
- [Testing and Code Quality](#testing-and-code-quality)
- [Continuous Integration](#continuous-integration)
- [Database and Migrations](#database-and-migrations)
- [Reliability and Security Goals](#reliability-and-security-goals)
- [Development Workflow](#development-workflow)
- [Documentation](#documentation)
- [Project Information](#project-information)
- [Official Documentation](#official-documentation)

---

## Project Overview

PayLink aims to simplify everyday financial transactions by providing a unified platform for digital wallet operations and bill payments.

The system is designed around a modular backend architecture, emphasizing:

- Maintainability and separation of concerns.
- Financial transaction integrity.
- Secure wallet operations.
- Reliable payment processing.
- Consistent database management.
- Automated testing and continuous integration.

### Core Modules

| Module | Responsibility |
|---|---|
| Accounts & Wallet | Customer/agent accounts, wallets, ledger, balances, holds, and refunds |
| Biller Catalog | Management and discovery of billers, services, and required input fields |
| Biller Integration | Communication with external biller providers and callback handling |
| Payment Processing | Payment initiation, idempotency, and transaction lifecycle |
| Fees & Commissions | Fee strategies, promotions, and agent commissions |
| Fraud | Fraud rules, velocity checks, and account blocks |
| Notifications | SMS/push delivery and retry handling |
| Reconciliation | Settlement ingestion, matching, and discrepancy reporting |

---

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 25 | Primary programming language |
| Spring Boot 4.2.0 | Backend application framework |
| Maven | Dependency management and build automation |
| Spring Web MVC | REST API development |
| Spring Data JPA | Database access and persistence |
| Hibernate | Object-relational mapping |
| Microsoft SQL Server 2022 | Relational database |
| Microsoft JDBC Driver | Java-to-SQL Server connectivity |
| Flyway | Database schema versioning and migrations |
| Spring Validation | Request and data validation |
| Spring Boot Actuator | Application monitoring capabilities |
| Springdoc OpenAPI | OpenAPI 3 specification and Swagger UI |
| JUnit / Spring Boot Test | Automated testing |
| Docker | Application containerization |
| Docker Compose | Multi-container application orchestration |
| RabbitMQ / Spring AMQP | Asynchronous module events (`payment.completed.v1`, `payment.failed.v1`) |
| GitHub Actions | Continuous integration, JaCoCo gate, and Docker Compose smoke check |
| Checkstyle | Google Java Style validation (`failsOnError=true`) |
| ArchUnit | Automated NFR-04 / ADR-001 module-boundary & domain-purity tests |
| JaCoCo | Automated line & branch coverage reporting (`> 70%` domain target) |

---

## Architecture

PayLink follows a **Modular Monolith architecture based on Hexagonal Architecture principles**.

The application runs as a single deployable Spring Boot application while maintaining clear boundaries between business modules and infrastructure concerns.

This approach provides:

- Separation of business logic from infrastructure.
- Clear responsibilities for controllers, services, and repositories.
- Dependency inversion through interfaces.
- Database access isolated behind persistence components.
- External biller integrations handled through dedicated adapters.

The modular structure supports independent development and testing without introducing the operational complexity of microservices prematurely.

---

## Project Structure

The repository follows the standard Maven and Spring Boot project structure.

```text
PayLink/
│
├── .github/
│   └── workflows/
│       └── ci.yml                 # GitHub Actions CI pipeline
│
├── docs/
│   ├── adr/                       # Architecture Decision Records
│   ├── design/                    # Architecture and design diagrams
│   ├── requirements/              # Functional and non-functional requirements
│   └── team/                      # Onboarding, contracts, ownership, deployment, and event rules
│
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/paylink/
│   │   │       ├── health/        # Application health endpoint
│   │   │       ├── shared/        # API, exceptions, security, and shared audit infrastructure
│   │   │       └── PaylinkApplication.java
│   │   │
│   │   └── resources/
│   │       ├── db/
│   │       │   └── migration/     # Flyway migration scripts
│   │       └── application.properties
│   │
│   └── test/
│       └── java/                  # Automated tests
│
├── .dockerignore
├── .env.example                   # Environment variable template
├── .gitignore
├── Dockerfile                     # Application container image
├── docker/
│   └── sql/init.sql               # Creates the app database login
├── docker-compose.yml             # App, SQL Server, and RabbitMQ services
├── mvnw
├── mvnw.cmd
├── pom.xml
└── README.md
```

Each business module follows the existing `api`, `application`, `domain`, and `infrastructure` package boundaries. The Wallet Balance implementation is the reference vertical slice; see `docs/team/START_HERE.md` before creating new packages.

---

## Getting Started

### Prerequisites

Before running the project, make sure you have:

- Git.
- Docker Desktop with Docker Compose support.
- An internet connection for the initial image and dependency downloads.

For local development outside Docker, you will also need:

- JDK 25.
- An IDE such as IntelliJ IDEA, Eclipse, or Visual Studio Code.

Maven is provided through the Maven Wrapper, so a separate Maven installation is not required.

### 1. Clone the Repository

```bash
git clone https://github.com/Mohaitham1/PayLink.git
```

### 2. Navigate to the Project Directory

```bash
cd PayLink
```

---

## Running with Docker Compose

Docker Compose runs the PayLink Spring Boot application, Microsoft SQL Server, and RabbitMQ together.

### Step 1 — Configure Environment Variables

Create your local environment file from the provided template.

**Windows (PowerShell):**

```powershell
Copy-Item .env.example .env
```

**Linux / macOS:**

```bash
cp .env.example .env
```

Open `.env` and replace the placeholder passwords with your own strong passwords. Also replace `APP_ENCRYPTION_KEY` with a Base64-encoded 32-byte key and `JWT_SECRET` with a unique random secret of at least 32 bytes.

**PowerShell key generation (run locally; do not paste generated values into Git):**

```powershell
$bytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
$encryptionKey = [Convert]::ToBase64String($bytes)

$jwtBytes = New-Object byte[] 48
[System.Security.Cryptography.RandomNumberGenerator]::Fill($jwtBytes)
$jwtSecret = [Convert]::ToBase64String($jwtBytes)
```

Copy `$encryptionKey` into `APP_ENCRYPTION_KEY` and `$jwtSecret` into `JWT_SECRET` in `.env`.

The `db-init` Compose service creates `PayLinkDb` and the restricted `paylink_app` login before the application starts. Do not manually create the database or login.

**Important:** Never commit `.env` or expose database credentials. The `.env.example` file is safe to share because it contains placeholders.

### Step 2 — Build and Start the Services

```bash
docker compose up --build -d
```

This command:

1. Builds the PayLink application Docker image.
2. Starts SQL Server and RabbitMQ.
3. Waits for SQL Server to pass its health check.
4. Runs `db-init` to create the application database and login.
5. Starts the Spring Boot application after database initialization.
6. Connects the application to SQL Server and RabbitMQ through the Docker Compose network.

The application waits for the database health check before starting.

Optional staff (`SUPPORT` and `ADMIN`) JWT logins can be enabled in `.env` by setting `PAYLINK_SUPPORT_USERNAME` / `PAYLINK_SUPPORT_PASSWORD` (or `PAYLINK_SUPPORT_PASSWORD_HASH`) and `PAYLINK_ADMIN_USERNAME` / `PAYLINK_ADMIN_PASSWORD`; when left blank, privileged logins are disabled.

Two-command quick start (after copying and editing `.env`):

```bash
cp .env.example .env   # PowerShell: Copy-Item .env.example .env
docker compose up --build -d
```

### Step 3 — Verify the Containers

```bash
docker compose ps
```

Check that:

- The database container reports `healthy`.
- The RabbitMQ container reports `healthy`.
- The application container is running.

### Step 4 — Access the Application

Open the health endpoint:

http://localhost:8080/health

Expected response:

```json
{
  "status": "UP"
}
```

### Step 5 — View Application Logs

```bash
docker compose logs app
```

To follow the logs continuously:

```bash
docker compose logs -f app
```

### Step 6 — Stop the Services

```bash
docker compose down
```

This stops and removes the containers while preserving the database volume.

To remove the database volume and its stored data as well:

```bash
docker compose down -v
```

**Warning:** The second command permanently removes the persisted database data in that Docker volume.

---

## Health Endpoint

PayLink currently provides a basic application health endpoint.

| Property | Value |
|---|---|
| Method | GET |
| Endpoint | `/health` |
| Port | 8080 |
| Success Status | HTTP 200 |
| Response | `{"status":"UP"}` |

## Mock billers

`docker compose up --build -d` also starts `mock-billers` (ElectroCo v2 `9101` signed JSON/piasters, AquaCo `9102` XML, TopUpNet `9103` async callback). `NetCo` is implemented inside PayLink as a daily batch CSV adapter (`NetCoBatchAdapter`, `NETCO`) integrated with nightly settlement reconciliation. Change mock runtime behavior with:
`curl -X POST "http://localhost:9101/control?mode=slow"`. Details: `mock-billers/README.md`
and `docs/design/biller-mock-contract.md`.

## API Documentation

RabbitMQ AMQP is available at `localhost:5672` and its management UI at `http://localhost:15672` (credentials are in the local `.env`).

The OpenAPI document is available at `http://localhost:8080/v3/api-docs` (38 operations across 37 paths), and Swagger UI is available at `http://localhost:8080/swagger-ui.html`. Contracts are documented in `docs/team/API_CONTRACTS.md` and `docs/team/EVENT_CONTRACTS.md`.


Example request:

```http
GET http://localhost:8080/health
```

Example response:

```json
{
  "status": "UP"
}
```

This endpoint provides a simple way to verify that the application is running and responding to HTTP requests.

---

## Testing and Code Quality

Automated testing and code quality checks are integrated into the Maven build process.

### Run Tests and Verification

**Windows (PowerShell):**

```powershell
.\mvnw.cmd clean verify
```

**Linux / macOS:**

```bash
./mvnw clean verify
```

The Maven verification lifecycle includes:

- Project compilation.
- Automated test execution.
- Checkstyle validation.

### Current Automated Test

The test suite includes 171 automated unit, WebMvc slice, RabbitMQ listener/publisher, ArchUnit modular-boundary, and repository/adapter tests (`0` failures, `0` skipped, `0` Checkstyle violations). JaCoCo measures **89.22% combined domain line coverage** and **79.17% domain branch coverage** (exceeding the 70% NFR-06 target). GitHub Actions runs Maven verification, enforces the 70% domain coverage gate, uploads the JaCoCo report, and runs a Docker Compose smoke test against `/health`, `/v3/api-docs`, and RabbitMQ.

### Code Style

PayLink uses Checkstyle with Google Java Style rules to maintain consistent Java formatting and coding conventions.

Style violations are checked during Maven verification and can cause the build to fail.

---

## Continuous Integration

PayLink uses **GitHub Actions** to automate build, testing, and code quality checks.

The workflow is located at:

```text
.github/workflows/ci.yml
```

### CI Triggers

The workflow runs automatically on:

- Push events.
- Pull request events.

### CI Pipeline

The pipeline performs the following steps:

1. Checks out the repository.
2. Sets up Temurin JDK 25.
3. Configures Maven dependency caching.
4. Executes `clean verify` (compilation, tests, Checkstyle, and JaCoCo report).
5. Uploads the JaCoCo HTML report as a build artifact.
6. Creates temporary CI-only credentials.
7. Builds and starts the Docker Compose stack (SQL Server, RabbitMQ, and PayLink).
8. Verifies `/health`, `/v3/api-docs`, and RabbitMQ health.
9. Removes the temporary containers and volumes.

The goal is to ensure that changes are verified before they are integrated into the main branch.

---

## Database and Migrations

**Database engine:** Microsoft SQL Server 2022

PayLink uses Spring Data JPA for persistence and Flyway for version-controlled database schema management.

The database environment is configured through environment variables rather than hardcoded credentials.

### Database Management

The current setup includes:

- SQL Server running through Docker Compose.
- Environment-based database configuration.
- JDBC connectivity between Spring Boot and SQL Server.
- Flyway integration for database migrations.
- One-time `db-init` service to create the application database and restricted login.
- RabbitMQ for asynchronous module events.
- Persistent SQL Server and RabbitMQ storage through Docker volumes.

`V1__initial_schema.sql` through `V10__seed_netco_and_fraud_rules.sql` manage schema evolution, catalog seeds, notifications/reconciliation extensions, initial fee configs, NetCo batch catalog/tiered fee config, and the `VELOCITY` fraud rule. The next available migration number is **V11** (see `docs/design/database-ownership.md`).

Database schema changes will be managed through versioned SQL migration scripts located in:

```text
src/main/resources/db/migration/
```

---

## Reliability and Security Goals

PayLink is being designed with the following engineering priorities:

| Principle | Objective |
|---|---|
| Transaction Integrity | Prevent inconsistent wallet balances and incomplete financial operations |
| Idempotency | Prevent duplicate processing of the same payment request |
| Concurrency Safety | Protect wallet balances during simultaneous transactions |
| Failure Handling | Handle biller timeouts, failed payments, and uncertain transaction outcomes |
| Input Validation | Validate incoming requests before processing |
| Observability | Monitor application health and operational behavior |
| Secure Configuration | Keep credentials and sensitive settings outside source control |

These principles will guide the implementation and testing of the payment processing system.

---

## Development Workflow

The project uses Git and GitHub for version control and team collaboration.

The intended development workflow is:

1. Create a dedicated feature branch.
2. Implement the assigned changes.
3. Run tests and code quality checks locally.
4. Push the feature branch to GitHub.
5. Open a Pull Request targeting `main`.
6. Allow CI checks and code review to take place.
7. Merge the approved Pull Request into `main`.

This workflow promotes collaboration, code review, and integration quality.

---

## Documentation

Project documentation is maintained in the `docs/` directory.

| Directory | Contents |
|---|---|
| `docs/requirements/` | Functional and non-functional requirements |
| `docs/team/` | Team onboarding, API contracts, integration rules, and requirement ownership |
| `docs/design/` | Architecture diagrams and design documentation |
| `docs/adr/` | Architecture Decision Records |

---

## Project Information

| Attribute | Details |
|---|---|
| Project | PayLink |
| Type | Backend Software Engineering Project |
| Domain | Digital Wallets & Bill Payments |
| Primary Language | Java |
| Framework | Spring Boot |
| Build Tool | Maven |
| Database | Microsoft SQL Server |
| Architecture | Modular Monolith / Hexagonal Architecture |
| Repository | [GitHub — PayLink](https://github.com/Mohaitham1/PayLink) |
| Current Status | Under Development |

---

## Official Documentation

- [Java Documentation](https://docs.oracle.com/en/java/)
- [Spring Boot Reference](https://docs.spring.io/spring-boot/reference/)
- [Spring Data JPA](https://docs.spring.io/spring-data/jpa/reference/)
- [Maven Documentation](https://maven.apache.org/guides/)
- [Microsoft SQL Server Documentation](https://learn.microsoft.com/en-us/sql/sql-server/)
- [Microsoft JDBC Driver](https://learn.microsoft.com/en-us/sql/connect/jdbc/)
- [Flyway Documentation](https://documentation.red-gate.com/flyway)
- [Docker Compose Documentation](https://docs.docker.com/compose/)
- [GitHub Actions Documentation](https://docs.github.com/en/actions)
- [Checkstyle Documentation](https://checkstyle.org/)

---

*PayLink — Building reliable digital payment experiences, one transaction at a time.*