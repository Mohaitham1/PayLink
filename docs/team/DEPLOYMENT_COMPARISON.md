# Deployment Options Comparison — Phase 2 Report Input

- Owner: Person 4 (Integration Lead)
- Status: Research and evidence template; final recommendation must be completed by the team.
- Scope: Containerized Spring Boot modular monolith, SQL Server database, RabbitMQ, and three mock billers.

## Options to compare

| Criterion | AWS option | Azure option |
|---|---|---|
| Application hosting | Amazon ECS on AWS Fargate | Azure Container Apps |
| Relational database | Amazon RDS for SQL Server | Azure SQL Database or Azure SQL Managed Instance |
| Container registry | Amazon ECR | Azure Container Registry |
| Secrets | AWS Secrets Manager | Azure Key Vault |
| Messaging | Amazon MQ for RabbitMQ, or self-managed RabbitMQ container | Self-managed RabbitMQ container or Azure messaging service after compatibility review |
| Deployment automation | GitHub Actions with AWS OIDC | GitHub Actions with Azure OIDC |
| Health/monitoring | CloudWatch | Azure Monitor / Application Insights |

## Required comparison evidence

The final report must record:
- deployment region and date of price lookup;
- app CPU/memory and minimum replica count;
- database edition, vCore/instance size, storage, backup retention, and HA choice;
- broker hosting choice and persistent storage;
- data transfer/egress assumptions;
- secrets, TLS, logging, metrics, and health-check configuration;
- estimated monthly cost with links to official pricing calculators;
- operational complexity, scaling behavior, and SQL Server compatibility;
- rollback approach for application image and forward-only Flyway migrations.

## Important constraints

- Do not copy a price without recording region, sizing, and lookup date.
- Do not compare a managed SQL Server option with a differently sized database.
- Do not claim the application is production-ready solely because the local Compose smoke test passes.
- Keep the local Docker Compose workflow as the development baseline; cloud deployment is a comparison/demonstration task unless the assignment explicitly requires an actual cloud release.
