# PayLink — Digital Wallet & Bill Payment Platform

**A backend platform for digital wallet management and bill payments in Egypt.**

PayLink is a backend software engineering project designed to support digital wallet operations and bill payments through integrated biller services.

The platform is built using **Java 25** and **Spring Boot 4.2.0**, with **Microsoft SQL Server** for relational data storage. It uses a modular architecture to separate business responsibilities and support maintainable development.

---

## Table of Contents

- [Project Overview](#project-overview)
- [Core Modules](#core-modules)
- [Technology Stack](#technology-stack)
- [Architecture](#architecture)
- [Project Structure](#project-structure)
- [Getting Started](#getting-started)
- [Running with Docker Compose](#running-with-docker-compose)
- [Available Services](#available-services)
- [API Documentation](#api-documentation)
- [Database and Migrations](#database-and-migrations)
- [Testing and Code Quality](#testing-and-code-quality)
- [Continuous Integration](#continuous-integration)
- [Security and Reliability](#security-and-reliability)
- [Development Workflow](#development-workflow)
- [Project Documentation](#project-documentation)

---

## Project Overview

PayLink provides a unified backend for digital wallet management and bill payment operations.

The system is organized into business modules, each responsible for a specific part of the payment workflow.

Key engineering concerns include:

- Wallet balance and ledger management.
- Payment lifecycle and transaction handling.
- Integration with external biller services.
- Fee calculation and commission rules.
- Fraud checks and transaction limits.
- Database consistency and schema versioning.
- Asynchronous communication through RabbitMQ.
- Automated testing and continuous integration.

## Project Demonstration

A video demonstration of PayLink is available below:

**[Watch the PayLink Demo]https://drive.google.com/file/d/1HUD19Nny45z5YWMtt9r871DO329jgQXW/view?usp=sharing**

The demonstration covers:
- Swagger Overview
- CI pipeline and automated testing.
- Application health and running Docker services.
- Project architecture and implementation.

## Core Modules

| Module | Responsibility |
|---|---|
| Accounts & Wallet | Customer and agent accounts, wallets, ledger entries, balances, holds, and refunds |
| Biller Catalog | Biller and service catalog management, including required input fields |
| Biller Integration | Communication with biller providers, adapters, and callback handling |
| Payment Processing | Payment initiation, transaction lifecycle, and payment state management |
| Fees & Commissions | Fee calculation strategies, promotions, and agent commissions |
| Fraud | Fraud rules, transaction limits, velocity checks, and account blocks |
| Notifications | Notification handling and delivery-related operations |
| Reconciliation | Settlement processing and reconciliation operations |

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

The application runs as one deployable Spring Boot application while keeping business modules separated by clear responsibilities and package boundaries.

Business modules follow these main layers:

| Layer | Responsibility |
|---|---|
| API | REST controllers and external entry points |
| Application | Use cases, orchestration, and application services |
| Domain | Business rules, entities, and domain logic |
| Infrastructure | Database persistence and external service integrations |

This structure helps keep business logic separated from infrastructure details and makes individual modules easier to maintain and test.

The project also uses design patterns such as Adapter, Factory, Strategy, State, and Chain of Responsibility in relevant business areas.

---

## Project Structure

The repository follows a Maven and Spring Boot project structure.

```text
PayLink/
│
├── .github/
│   └── workflows/
│       └── ci.yml
│
├── docs/
│   ├── adr/
│   ├── design/
│   ├── requirements/
│   ├── team/
│   └── PayLink-Prompt-Log.md
│
├── docker/
│   └── sql/
│       └── init.sql
│
├── mock-billers/
│   ├── Dockerfile
│   ├── MockBillers.java
│   └── README.md
│
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/paylink/
│   │   │       ├── accounts/
│   │   │       ├── billercatalog/
│   │   │       ├── billers/
│   │   │       ├── fees/
│   │   │       ├── fraud/
│   │   │       ├── health/
│   │   │       ├── notifications/
│   │   │       ├── payments/
│   │   │       ├── reconciliation/
│   │   │       ├── shared/
│   │   │       └── PaylinkApplication.java
│   │   │
│   │   └── resources/
│   │       ├── db/
│   │       │   └── migration/
│   │       └── application.properties
│   │
│   └── test/
│       └── java/
│
├── .dockerignore
├── .env.example
├── .gitignore
├── Dockerfile
├── docker-compose.yml
├── mvnw
├── mvnw.cmd
├── pom.xml
└── README.md
```

Business modules use the `api`, `application`, `domain`, and `infrastructure` package boundaries.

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

Docker Compose starts the PayLink application along with SQL Server, RabbitMQ, and the mock biller services.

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

Open `.env` and replace the placeholder values with your own strong credentials.

The application also requires:

- `APP_ENCRYPTION_KEY`: a Base64-encoded 32-byte key.
- `JWT_SECRET`: a unique random secret of at least 32 bytes.

**PowerShell key generation:**

```powershell
$bytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
$encryptionKey = [Convert]::ToBase64String($bytes)

$jwtBytes = New-Object byte[] 48
[System.Security.Cryptography.RandomNumberGenerator]::Fill($jwtBytes)
$jwtSecret = [Convert]::ToBase64String($jwtBytes)
```

Copy the generated values into the corresponding variables in `.env`.

The `db-init` service creates the application database and restricted application login before the Spring Boot application starts.

**Important:** Never commit `.env` or expose real credentials. Only `.env.example` should be committed.

### Step 2 — Build and Start the Services

```bash
docker compose up --build -d
```

This command:

1. Builds the PayLink application image.
2. Starts SQL Server and RabbitMQ.
3. Starts the mock biller service.
4. Waits for SQL Server to become healthy.
5. Runs the database initialization service.
6. Starts the Spring Boot application after its required services are ready.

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

Check that the database and RabbitMQ containers are healthy and the application container is running.

### Step 4 — Access the Application

Open:

- Application: `http://localhost:8080/`
- Health endpoint: `http://localhost:8080/health`

Expected health response:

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

This stops and removes the containers while preserving the named data volumes.

To remove the containers and their persisted volumes:

```bash
docker compose down -v
```

**Warning:** The second command removes the stored SQL Server and RabbitMQ volume data.

---

## Available Services

When running the complete Docker Compose stack, the following services are available:

| Service | Address | Description |
|---|---|---|
| PayLink API | `http://localhost:8080` | Main Spring Boot application |
| Health Endpoint | `http://localhost:8080/health` | Application health check |
| Swagger UI | `http://localhost:8080/swagger-ui.html` | Interactive API documentation |
| OpenAPI JSON | `http://localhost:8080/v3/api-docs` | OpenAPI specification |
| SQL Server | `localhost:1433` | Relational database |
| RabbitMQ AMQP | `localhost:5672` | Message broker |
| RabbitMQ Management | `http://localhost:15672` | RabbitMQ management interface |
| ElectroCo Mock Biller | `localhost:9101` | Mock biller endpoint |
| AquaCo Mock Biller | `localhost:9102` | Mock biller endpoint |
| TopUpNet Mock Biller | `localhost:9103` | Mock biller endpoint |

RabbitMQ management credentials are configured in the local `.env` file.

`docker compose up --build -d` also starts `mock-billers` (ElectroCo v2 `9101` signed JSON/piasters, AquaCo `9102` XML, TopUpNet `9103` async callback). `NetCo` is implemented inside PayLink as a daily batch CSV adapter (`NetCoBatchAdapter`, `NETCO`) integrated with nightly settlement reconciliation. Change mock runtime behavior with:
`curl -X POST "http://localhost:9101/control?mode=slow"`. Details: `mock-billers/README.md`
and `docs/design/biller-mock-contract.md`.
### Mock Biller Controls

The mock billers provide different response modes for integration and failure-handling tests.

| Biller | Port | Available Modes |
|---|---:|---|
| ElectroCo | 9101 | `normal`, `slow`, `error` |
| AquaCo | 9102 | `normal`, `fast`, `slow`, `error` |
| TopUpNet | 9103 | `normal`, `fail`, `duplicate`, `nocallback`, `error` |

Example:

```bash
curl -X POST "http://localhost:9101/control?mode=slow"
```

For additional mock-biller details and test scenarios, see [`mock-billers/README.md`](mock-billers/README.md) and [`docs/design/biller-mock-contract.md`](docs/design/biller-mock-contract.md).

---

## API Documentation

PayLink uses Springdoc OpenAPI to expose its API specification and Swagger UI.

The OpenAPI document is available at `http://localhost:8080/v3/api-docs` (38 operations across 37 paths), and Swagger UI is available at `http://localhost:8080/swagger-ui.html`. Contracts are documented in `docs/team/API_CONTRACTS.md` and `docs/team/EVENT_CONTRACTS.md`.
After starting the application, access:

- **Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **OpenAPI JSON:** `http://localhost:8080/v3/api-docs`

These endpoints provide an interactive way to inspect the available API operations, request parameters, and response schemas.

---

## Database and Migrations

**Database Engine:** Microsoft SQL Server 2022

PayLink uses Spring Data JPA and Hibernate for persistence, while Flyway manages version-controlled database schema changes.

The current setup includes:

- SQL Server running through Docker Compose.
- Environment-based database configuration.
- JDBC connectivity between Spring Boot and SQL Server.
- Flyway-managed database migrations.
- A dedicated `db-init` service for database and application login initialization.
- Persistent SQL Server storage through Docker volumes.
- RabbitMQ storage through a named Docker volume.

### Migration Files

Database migration scripts are located in:

```text
src/main/resources/db/migration/
```

The repository currently includes versioned migrations from V1 through V10.

Flyway applies the available migrations during application startup. Hibernate uses schema validation rather than automatically creating or updating the database schema.

New database changes should be added through new migration scripts instead of manually modifying an existing migration.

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
./mvnw -B clean verify
```

The Maven verification lifecycle includes:

- Project compilation.
- Automated test execution.
- Checkstyle validation.
- JaCoCo coverage report generation.

### Code Coverage

The test suite includes 171 automated unit, WebMvc slice, RabbitMQ listener/publisher, ArchUnit modular-boundary, and repository/adapter tests (`0` failures, `0` skipped, `0` Checkstyle violations). JaCoCo measures **89.22% combined domain line coverage** and **79.17% domain branch coverage** (exceeding the 70% NFR-06 target). GitHub Actions runs Maven verification, enforces the 70% domain coverage gate, uploads the JaCoCo report, and runs a Docker Compose smoke test against `/health`, `/v3/api-docs`, and RabbitMQ.
JaCoCo generates the HTML coverage report at:

```text
target/site/jacoco/index.html
```

Open this file in a browser after running the verification command to inspect the coverage results.

### Code Style

PayLink uses Checkstyle with Google Java Style rules to maintain consistent Java formatting and coding conventions.

Style violations can cause the Maven verification process to fail.

---

## Continuous Integration

PayLink uses **GitHub Actions** to automate build verification and integration checks.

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
4. Runs `clean verify`.
5. Executes automated tests and Checkstyle validation.
6. Generates and uploads the JaCoCo coverage report.
7. Creates temporary CI-only environment credentials.
8. Builds and starts the Docker Compose stack.
9. Verifies the application health endpoint and OpenAPI endpoint.
10. Checks RabbitMQ broker availability.
11. Stops the containers and removes temporary volumes.

The CI workflow verifies the application build and Docker-based integration startup. It does not represent a persistent production deployment.

---

## Security and Reliability

The project focuses on important backend engineering concerns, including:

| Concern | Approach |
|---|---|
| Financial Data | Database-backed wallet and ledger operations |
| Transaction Handling | Payment lifecycle and state management |
| Duplicate Requests | Idempotency-related payment handling |
| Concurrency | Wallet transaction consistency |
| Fraud Prevention | Configurable fraud checks and velocity rules |
| External Integrations | Dedicated biller adapters and callback handling |
| Sensitive Configuration | Environment variables for credentials and secrets |
| Database Changes | Version-controlled Flyway migrations |
| Service Communication | RabbitMQ integration |

These mechanisms help the application handle financial workflows and external service interactions more reliably.

---

## Development Workflow

The project uses Git and GitHub for version control and team collaboration.

The development workflow is:

1. Create or switch to a dedicated feature branch.
2. Implement the assigned changes.
3. Run tests and code quality checks locally.
4. Push the feature branch to GitHub.
5. Open a Pull Request targeting `main`.
6. Allow CI checks and code review to take place.
7. Merge the approved Pull Request into `main`.

This workflow supports collaboration, code review, and controlled integration.

---

## Project Documentation

Additional project resources are maintained in the `docs/` directory.

| Location | Contents |
|---|---|
| `docs/adr/` | Architecture Decision Records |
| `docs/design/` | Architecture diagrams, design patterns, and technical design notes |
| `docs/requirements/` | Functional and non-functional requirements |
| `docs/team/` | Team onboarding and integration-related information |
| `docs/PayLink-Prompt-Log.md` | AI prompt log |

---

## Project Information

| Attribute | Details |
|---|---|
| Project | PayLink |
| Type | Backend Software Engineering Project |
| Domain | Digital Wallets & Bill Payments |
| Primary Language | Java 25 |
| Framework | Spring Boot 4.2.0 |
| Build Tool | Maven |
| Database | Microsoft SQL Server 2022 |
| Architecture | Modular Monolith / Hexagonal Architecture |
| Repository | [GitHub — PayLink](https://github.com/Mohaitham1/PayLink) |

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
