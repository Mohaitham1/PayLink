# PayLink — Team Start Guide

## Purpose

This repository is the shared starting point for Phase 2. It contains the agreed modular-monolith structure, the initial database schema, the existing wallet-balance vertical slice, shared response/error handling, JWT/password/encryption utilities, and the initial CI workflow.

**Do not start by creating a new project structure.** Extend the existing packages and follow the rules in this folder.

## Shared coordination decision for this starter

**Person 4 is the Integration Lead** for Phase 2 shared integration, CI/CD, and merge coordination. This matches Person 4's existing responsibility for coordinating `docker-compose.yml`. Person 4 reserves Flyway migration versions and coordinates shared-file changes; each module owner still owns their own implementation and tests.

**Person 1 coordinates the final report/demo evidence and Phase 2 prompt-log completeness**, consistent with the existing Design & Documentation responsibility. Every teammate must contribute their own module evidence and prompt entries.

## First actions for every teammate

1. Read `docs/requirements/requirements.md` and the Phase 2 team allocation.
2. Read `docs/design/architecture.md`, `docs/design/database-ownership.md`, and this folder.
3. Pull the latest `main` before creating a feature branch.
4. Confirm your module's endpoint contracts, DTOs, table ownership, and migration number with the Integration Lead.
5. Implement only your allocated module and shared contracts. Do not edit another module's internals.
6. Run `./mvnw -B clean verify` (Windows: `.\mvnw.cmd -B clean verify`) before opening a PR.

## Existing shared foundation

| Concern | Existing location | Current state |
|---|---|---|
| Application entry point | `com.paylink.PaylinkApplication` | Present |
| Health endpoint | `com.paylink.health.HealthController` | Present |
| Success/error envelopes | `com.paylink.shared.api` | Present |
| Global exception mapping | `com.paylink.shared.exception` | Present |
| JWT creation/verification | `shared.security.service.TokenService` | Present |
| Password hashing | `shared.security.service.PasswordService` | Present |
| AES-GCM encryption | `shared.security.service.EncryptionService` | Present |
| Opt-in authentication/roles | `shared.security.annotation` + interceptor | Present; protect endpoints explicitly |
| Audit persistence service | `com.paylink.shared.audit` | Shared foundation added; module owners must call it |
| Database schema | `db/migration/V1__initial_schema.sql` | Initial shared schema present |
| Wallet balance vertical slice | `com.paylink.accounts` | Present; use as the architecture example |
| Container startup | `docker-compose.yml` | DB initialization and app startup are configured |
| OpenAPI generation | Springdoc OpenAPI | `/v3/api-docs` and Swagger UI are configured; owners must document their endpoints |
| Message broker | RabbitMQ + Spring AMQP | Compose service and dependency are present; P4 owns topology/consumers and module owners publish events |
| CI | `.github/workflows/ci.yml` | Maven verification, coverage artifact, Compose build/start, health/OpenAPI and broker smoke checks |

## Important boundaries

- The application is a **single Spring Boot modular monolith**, not a set of separately deployed services.
- Keep module code under `com.paylink.<module>`.
- Allowed module interaction is through public application-level contracts, not another module's entities, repositories, or internal services.
- The database is shared physically, but every table has one owning module.
- Flyway migrations are global and sequential. Never let two branches independently choose the same version.
- Financial writes must be transactional. Ledger entries are immutable; correct them with compensating entries.
- Do not calculate wallet balance from a mutable balance column. The agreed source is the ledger.
- Never commit `.env`, credentials, tokens, private keys, or real customer data.

## Start-up and local configuration

See the root `README.md`. Create `.env` from `.env.example`, then replace every placeholder locally. The template is safe to commit; `.env` is not.

## Team coordination checklist

Before parallel implementation starts, Person 4 (Integration Lead) must publish:
- endpoint request/response contracts;
- module-to-module application interfaces;
- database ownership and Flyway version reservations;
- event names/payload versions for asynchronous workflows;
- environment-variable changes;
- integration test ownership and the branch/PR sequence.

See `API_CONTRACTS.md`, `EVENT_CONTRACTS.md`, `INTEGRATION_RULES.md`, and `REQUIREMENTS_OWNERSHIP.md`.
