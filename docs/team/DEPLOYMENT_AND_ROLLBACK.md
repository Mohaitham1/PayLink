# Local Deployment, Smoke Test, and Rollback

## Prerequisites

- Docker Desktop with Docker Compose v2.
- A local `.env` copied from `.env.example`.
- Unique local database and JWT/encryption secrets in `.env`.

## Start

From the repository root:

```powershell
Copy-Item .env.example .env
docker compose up --build -d
```

The startup order is:
1. SQL Server starts and becomes healthy.
2. `db-init` creates `PayLinkDb`, creates/updates the `paylink_app` login, and grants the permissions needed for Flyway and application data access.
3. RabbitMQ starts alongside the application; its health check reports when it is ready. The application does not wait for broker health.
4. The application starts, Flyway applies pending migrations, and Hibernate validates the schema.

Check the services and endpoints:

```powershell
docker compose ps
curl.exe http://localhost:8080/health
curl.exe http://localhost:8080/v3/api-docs
docker compose exec -T rabbitmq rabbitmq-diagnostics -q ping
```

Expected health response: `{"status":"UP"}`.

## Logs and shutdown

```powershell
docker compose logs -f app
docker compose down
```

`docker compose down` preserves both SQL Server and RabbitMQ volumes. Do not use `docker compose down -v` unless you intentionally want to delete the local database and broker state.

## Rollback

- If an application release is faulty, revert the corresponding merge commit through a reviewed PR, then rebuild and redeploy with `docker compose up --build -d`.
- Preserve the database volume during application rollback.
- Flyway migrations are forward-only in this project. Do not manually delete Flyway history or edit an applied migration. A schema rollback must be a reviewed forward migration or a tested database restore.
- Before a release that changes financial tables, take a database backup and record the migration version.
- After rollback, verify `/health`, `/v3/api-docs`, login, wallet balance, and the relevant payment smoke tests.

## CI/CD and local main deployment

GitHub Actions (`.github/workflows/ci.yml`) runs two stages:
1. **`build` job (`ubuntu-latest`, every push & PR):** runs `./mvnw -B clean verify` (compilation, 171 tests, Checkstyle, ArchUnit, JaCoCo), enforces >= 70% domain line coverage, uploads the JaCoCo report, starts the full Compose stack with temporary CI credentials, checks `/health`, `/v3/api-docs`, and RabbitMQ, and tears down only the temporary CI stack.
2. **`deploy-local` job (`self-hosted`, pushes to `main` when `vars.ENABLE_LOCAL_DEPLOY == 'true'`):** deploys on the registered local Docker host using `docker compose up --build -d` (**preserving existing volumes**) and verifies `/health` and `/v3/api-docs`. If no GitHub `self-hosted` runner is registered/enabled, local deployment uses the identical two-step Compose update (`docker compose up --build -d`) without `down -v`.
