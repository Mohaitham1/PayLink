# State Pattern — Payment Lifecycle

`PaymentStateMachine` is the single guard for the payment lifecycle. The payment application service asks it to validate each transition before persisting the new status and a `PAYMENT_HISTORY_ENTRIES` row.

The eight states and exactly nine allowed transitions are:

| Current state | Allowed next states |
|---|---|
| Initiated | FundsHeld, Rejected |
| FundsHeld | SentToBiller |
| SentToBiller | Completed, Failed, Unknown |
| Unknown | Completed, Failed |
| Failed | Refunded |
| Completed, Rejected, Refunded | None |

A biller refusal or a confirmed “no payment found” response releases the wallet hold, records `Failed`, then records `Refunded`. An `Unknown` payment retains its hold and cannot be refunded automatically. Late callbacks for final states are ignored and audited without changing the payment or ledger.

The unit test iterates all 64 `(from, to)` combinations and asserts that exactly nine are accepted.
