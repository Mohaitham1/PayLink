# Chain of Responsibility — Fraud Evaluation

`FraudCheckService` evaluates the four checks in the approved order and stops at the first rejection:

1. **BlockedAccount** — an active manual or velocity block rejects a new payment.
2. **AmountRange** — the bill amount must be within the biller-service bounds and EGP 5.00–10,000.00.
3. **DailyLimit** — BASIC customers have EGP 5,000.00; VERIFIED customers and agents have EGP 30,000.00. The daily sum uses bill amount only, excludes fees, and uses the Cairo calendar day.
4. **Velocity** — the sixth validated payment request in a sliding 60-second window is rejected and creates a 10-minute account block.

The current payment row is inserted as `Initiated` before the chain runs. This makes rejected-but-validated attempts count toward velocity. The daily calculation includes only `FundsHeld`, `SentToBiller`, `Unknown`, and `Completed`; the current request's bill amount is added separately. Idempotent replays return before the chain and do not count.

`FRAUD_RULES` can override amount-range and velocity settings through JSON configuration. The default values match the approved requirements document.
