# Deployment Options Comparison

- **Date of pricing & architecture baseline:** 2026-12-18
- **Target reference regions:** AWS `us-east-1` (N. Virginia) and Azure `East US`
- **Workload baseline (single modular monolith):**
  - Application (`paylink-app` + `mock-billers` test harness): `2 vCPU / 8 GiB RAM` equivalent (1 always-on replica in baseline; horizontally scalable stateless API behind ALB/Ingress if `@Scheduled` retry jobs use a scheduler lock in multi-replica mode).
  - Relational database: Microsoft SQL Server (2 vCPU / 8 GiB RAM tier, 32 GiB GP storage, 7-day automated backups).
  - Broker: RabbitMQ (`paylink.events` topic exchange, durable queues + DLQ).
- **Pricing caveat:** Cloud monthly figures below are **public On-Demand reference estimates** (730 hours/month) excluding outbound internet egress, cross-AZ traffic, and backup storage overages. Confirm live quotes with the [AWS Pricing Calculator](https://calculator.aws/) or [Azure Pricing Calculator](https://azure.microsoft.com/pricing/calculator/) before budgeting.

---

## Comparison Matrix

| Dimension | 1. Current Local Deployment (Docker Compose) | 2. Cloud VM Option (Single Linux VM + Self-Managed Docker Stack) | 3. Managed Container Option (Cloud Containers + Managed SQL Server) |
|---|---|---|---|
| **Topology** | Local workstation / `self-hosted` runner running `docker compose up --build -d` (`paylink-app`, `paylink-db`, `rabbitmq`, `mock-billers`). | AWS EC2 `t3.large` (2 vCPU / 8 GiB) or Azure `Standard_D2s_v5` (2 vCPU / 8 GiB) running Docker Engine + Compose + EBS/Managed Disk (50 GB). | **AWS:** Amazon ECS on Fargate (2 vCPU / 8 GiB) + Amazon RDS for SQL Server Express (`db.t3.large`) + Amazon MQ / RabbitMQ container.<br>**Azure:** Azure Container Apps (Consumption or Dedicated `D2s_v5`) + Azure SQL Database (GP, 2 vCore Gen5, 32 GB) + RabbitMQ container. |
| **Estimated Monthly Cost** | **\$0 cloud compute** (uses existing developer/university hardware + electricity). | **~\$61 – \$75 / mo** compute (`t3.large` ~\$60.74/mo; `D2s_v5` ~\$70.08/mo) + ~\$4/mo disk (`50 GB gp3`), **excluding** Microsoft SQL Server commercial licensing if moved off Developer/Express edition. | **AWS ECS + RDS SQL Express:** ~\$85.07 (Fargate) + ~\$106 (RDS `db.t3.large` Express) ≈ **~\$191 – \$220 / mo** (ex-ALB/NAT/MQ).<br>**Azure ACA + Azure SQL GP:** ~\$35–\$75 (ACA) + ~\$372 (Azure SQL 2 vCore + 32 GB) ≈ **~\$407 – \$450 / mo**. |
| **Scaling Behavior** | Vertical only (single host CPU/RAM); cannot scale beyond one machine. Suitable for development, CI smoke tests, and demo. | Vertical scaling (resize VM with brief downtime); no automatic multi-replica scale-out without external orchestrator and DB separation. | Independent horizontal scaling for `paylink-app` replicas behind managed load balancing. Note: running >1 replica requires distributed lock (e.g., ShedLock) on `NotificationRetryScheduler` & `ReconciliationScheduler`, plus moving RabbitMQ to managed HA (`Amazon MQ`). |
| **Operational Complexity & Risk** | Lowest setup friction (2 commands), high single-node availability risk (workstation sleep/disk failure takes down app, DB, and broker together). Volumes preserved via `docker compose down` (never `-v`). | Medium ops burden: team owns OS patching, TLS termination (Nginx/Caddy + Let's Encrypt), SQL Server volume backups, and firewall hardening. Single VM is a single point of failure. | Lowest infrastructure maintenance for DB patching, automated backups, secrets (`Key Vault` / `Secrets Manager`), and TLS ingress; highest cloud cost and IAM/VPC setup complexity. |
| **SQL Server Compatibility** | 100% compatible (SQL Server 2022 Developer container; supports `datetime2`, `UPDLOCK`/`ROWLOCK`, `ISJSON`, `TR_AUDIT_LOG_ENTRIES_IMMUTABLE`). | 100% compatible (identical SQL Server 2022 Linux container or native package). | **RDS SQL Server:** full T-SQL compatibility (`10 GB` DB size cap on Express edition; Standard edition adds Windows/SQL licensing cost).<br>**Azure SQL Database:** high compatibility, verify Flyway cross-database statements (`db-init` scripts adapt to Azure SQL provisioning) and trigger/T-SQL semantics before cutover. |
| **Rollback & Release Safety** | Revert PR on `main` + `docker compose up --build -d`; volumes retained; forward-only Flyway (`V1`–`V10`). | Same image/tag rollback + snapshot restore (`EBS snapshot`) before schema migrations. | Immutable image digest rollback in ECR/ACR (zero-downtime blue/green revision swap) + managed point-in-time DB restore (`PITR`) before financial schema changes. |

---

## Recommendation for PayLink

- **Phase 2 / University Evaluation:** Keep the **Current Local Docker Compose** deployment as the active baseline (`docker compose up --build -d`), paired with GitHub Actions CI verification and optional `self-hosted` main-branch Compose deployment.
- **First Cloud Milestone (Staging):** Use the **Cloud VM** (`t3.large` or `D2s_v5`) with automated daily off-host SQL Server backups and TLS reverse proxy if a budget-constrained live URL is needed.
- **Production FinTech Target:** Move to the **Managed Container + Managed SQL Server** topology (`ECS Fargate + RDS SQL Server` or `Azure Container Apps + Azure SQL`) after adding distributed scheduler locking (ShedLock) for multi-replica notification/reconciliation jobs and switching `AFTER_COMMIT` event publishing (`ADR-004`) to a transactional outbox.
