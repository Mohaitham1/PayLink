# PayLink Testing

## Local verification

Run from the project root with Java 25:

```powershell
.\mvnw.cmd -B clean verify
```

The Maven verification lifecycle runs the unit tests, Checkstyle, and JaCoCo.
The JaCoCo report is generated at:

```text
target/site/jacoco/index.html
```

The build enforces at least 70% line coverage across the Accounts/Wallet
application and domain logic, Fees/Commissions application and domain logic,
the `Money` value object, and the audit service.

## Automated tests included

- Account registration and login: customer and agent flows, duplicate account
  handling, token creation, invalid credentials, and unsupported roles.
- Wallet and ledger: ledger-derived balances, top-up validation, ownership,
  holds, capture, release, commission credits, and verification-based limits.
- Hard Case 4: concurrent attempts to reserve the same available balance.
- Fees and commissions: fixed, percentage, tiered, promotion, rounding,
  duplicate commission, and invalid-input rules.
- Money and audit: monetary precision, addition, positive-amount behavior, and
  audit-record validation.

## API and database integration in CI

After the Maven tests pass, GitHub Actions starts the SQL Server, RabbitMQ, and
application containers. The workflow then registers and logs in a customer,
performs a top-up, starts two simultaneous holds for the same available amount,
asserts that exactly one succeeds and one is rejected, verifies the ledger-based
balance, and captures the successful hold.

This integration flow exercises the real API, JWT authentication, SQL Server
persistence, wallet row locking, and Hard Case 4. It is intentionally run after
the Compose stack is healthy rather than as a mocked unit test.
