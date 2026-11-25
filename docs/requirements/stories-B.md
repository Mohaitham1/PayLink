# Stories FR-8 to FR-14 and NFRs Performance and Resilience (Person B)

> All amounts are in EGP and exact decimals. All numbers come from brief sections 2.4 to 2.7 and are configuration values, not code. Decisions `AMB-1` to `AMB-29` come from `Overview.md` (Person A). New ambiguities found while writing these stories are `AMB-B1` to `AMB-B14` (listed at the end; Person A renumbers them when merging). Story IDs follow the Overview: US-n belongs to FR-n.

---

## US-08: Bill inquiry before paying

| Field | Value |
|---|---|
| **Story ID** | US-08 |
| **Source FR** | FR-8 |
| **Priority** | Must |
| **Module** | Payment Processing |

**Story:**
As a customer,
I want to run a bill inquiry and see the amount, the fee and the total before I pay,
so that I know exactly how much will leave my wallet.

**Acceptance criteria:**

**AC-1 (success, ElectroCo):**

- **Given** a logged-in customer, ElectroCo is active, and meter number `12345678` has a bill of 350.00 EGP
- **When** the customer runs a bill inquiry for that meter
- **Then** the response shows amount due 350.00, fee 2.50 and total 352.50 EGP, and no payment record, hold or ledger entry is created

**AC-2 (success, slow AquaCo):**

- **Given** AquaCo has a water bill of 120.00 EGP and answers after 3 seconds
- **When** the customer runs the inquiry
- **Then** the response shows 120.00 + 2.50 = 122.50 EGP, because 3 seconds is below the 10-second timeout

**AC-3 (failure, biller does not answer):**

- **Given** ElectroCo does not answer within 10 seconds, or answers with a server error
- **When** the customer runs the inquiry
- **Then** the system answers `503 BILLER_UNAVAILABLE` with a clear message, creates no payment, and the wallet is unchanged

**AC-4 (failure, invalid input):**

- **Given** the electricity service requires a meter number of digits only
- **When** the customer sends meter number `12AB` (or leaves it empty)
- **Then** the system answers `400 INVALID_INPUT` naming the field `meterNumber`, and the biller is not called

**AC-5 (edge, bill outside the payable range):**

- **Given** the biller reports a bill of 12,500.00 EGP (above the 10,000.00 maximum), or 3.00 EGP (below the 5.00 minimum)
- **When** the customer runs the inquiry
- **Then** the response shows the amount with `payable = false` and the reason `AMOUNT_ABOVE_MAX` or `AMOUNT_BELOW_MIN`

**AC-6 (failure, disabled service):**

- **Given** an admin has disabled the water service
- **When** a customer runs an inquiry for it
- **Then** the system answers `422 SERVICE_DISABLED` and the biller is not called

**Notes / assumptions:** AMB-13, AMB-24, AMB-B2, AMB-B3. A promotion shows fee 0.00 (see US-16).

---

## US-09: Pay a bill from the wallet

| Field | Value |
|---|---|
| **Story ID** | US-09 |
| **Source FR** | FR-9 |
| **Priority** | Must |
| **Module** | Payment Processing |

**Story:**
As a customer,
I want to pay a bill from my wallet,
so that I settle it without going to the biller's office.

**Acceptance criteria:**

**AC-1 (success):**

- **Given** Sara is a BASIC customer with available balance 1,000.00 and held balance 0.00, has paid nothing today, and an electricity bill is 350.00 (fee 2.50)
- **When** she pays with `Idempotency-Key: K1` and ElectroCo confirms
- **Then** the payment passes through `Initiated`, `FundsHeld`, `SentToBiller` and becomes `Completed`; her available balance is 647.50 and held balance 0.00; fee income receives 2.50 and the ElectroCo payable receives 350.00; the response is `200` with the payment reference and status `Completed`; an SMS and a push message are queued

**AC-2 (failure, not enough money):**

- **Given** a customer with available balance 300.00
- **When** they pay a 350.00 bill (total 352.50)
- **Then** the payment becomes `Rejected` with `INSUFFICIENT_FUNDS`, no hold is created, the balance stays 300.00, the biller is not called, and the response is `422`

**AC-3 (failure, invalid request creates no payment):**

- **Given** a logged-in customer
- **When** the request has no `meterNumber`, or an amount of 4.99 EGP, or a disabled service
- **Then** the system answers `400` (or `422 SERVICE_DISABLED`) and creates no payment record and no hold

**AC-4 (failure, not logged in):**

- **Given** a request without a valid token
- **When** it calls the pay endpoint
- **Then** the system answers `401` and nothing is created

**Notes / assumptions:** AMB-5, AMB-14, AMB-17 (an agent pays from the agent's own wallet), AMB-18, AMB-B1, AMB-B4. Fraud checks are in US-18 and US-19; the fee in US-16.

---

## US-10: Repeated request is charged once (idempotency)

| Field | Value |
|---|---|
| **Story ID** | US-10 |
| **Source FR** | FR-10 |
| **Priority** | Must |
| **Module** | Payment Processing |

**Story:**
As a customer on a slow mobile network,
I want a payment that my app sends twice to be charged only once,
so that a retry never costs me double.

**Acceptance criteria:**

**AC-1 (success, duplicate returns the original):**

- **Given** Sara's electricity payment with `Idempotency-Key: K1` is `Completed` with reference `PL-20261124-000123`, and her available balance is 647.50
- **When** the app sends the exact same request with `K1` again
- **Then** the response is the original result (same reference, status `Completed`), no second hold and no second biller call happen, no new ledger entry is written, and her balance stays 647.50

**AC-2 (failure, same key with a different request):**

- **Given** key `K1` was used for the 350.00 electricity bill
- **When** the same customer sends `K1` for a 120.00 water bill
- **Then** the system answers `409 IDEMPOTENCY_KEY_REUSED`, nothing runs, and the wallet is unchanged

**AC-3 (edge, first request still running):**

- **Given** a payment with `K3` is `SentToBiller` and waiting for the biller
- **When** the same request arrives 2 seconds later
- **Then** the response shows the current state of the same payment (same reference, status `SentToBiller`), and there is exactly one hold, one payment and one biller call

**AC-4 (edge, key scope and expiry):**

- **Given** customer Sara has used key `K1`
- **When** another customer, Omar, sends `K1` for his own payment, or Sara sends `K1` again 25 hours later (keys are kept 24 hours)
- **Then** both are treated as new keys and processed normally

**AC-5 (failure, key missing):**

- **Given** a pay request without the `Idempotency-Key` header
- **When** it is sent
- **Then** the system answers `400 IDEMPOTENCY_KEY_REQUIRED` and nothing runs

**Notes / assumptions:** AMB-21, AMB-16 (a replay is not counted by the velocity rule), AMB-B5, AMB-B6. Hard case #1.

---

## US-11: Payment follows the life cycle and nothing else

| Field | Value |
|---|---|
| **Story ID** | US-11 |
| **Source FR** | FR-11 |
| **Priority** | Must |
| **Module** | Payment Processing |

**Story:**
As PayLink management,
I want every payment to follow the life cycle of brief section 2.5 and no other path,
so that no payment can reach a state that loses or duplicates money.

**Acceptance criteria:**

**AC-1 (success, allowed path is recorded):**

- **Given** a new payment in `Initiated`
- **When** the checks pass, the money is held, the request is sent and the biller confirms
- **Then** the payment moves `Initiated -> FundsHeld -> SentToBiller -> Completed`, and each step is saved in the payment history with time, reason and actor, in that order

**AC-2 (failure, every other transition is refused):**

- **Given** the 8 states and exactly 9 allowed transitions (Initiated to FundsHeld, Initiated to Rejected, FundsHeld to SentToBiller, SentToBiller to Completed, Failed or Unknown, Unknown to Completed or Failed, Failed to Refunded)
- **When** a test tries all 64 (from, to) pairs
- **Then** exactly the 9 allowed pairs succeed and the other 55 are refused without changing the payment

**AC-3 (edge, final states do not move):**

- **Given** payments in `Completed`, `Rejected` and `Refunded`
- **When** a late event arrives (for example a callback "failed" for a `Completed` payment)
- **Then** the state stays the same, no ledger entry is created, and the event is logged and flagged for support

**AC-4 (edge, Unknown is never refunded automatically):**

- **Given** a payment in `Unknown` and all 3 re-queries get no answer
- **When** the system waits for reconciliation
- **Then** the payment stays `Unknown` with its hold, and it can leave only to `Completed` or `Failed`

**AC-5 (edge, refund happens once):**

- **Given** a payment in `Failed` whose hold was released and is now `Refunded`
- **When** the release is requested a second time
- **Then** nothing changes and the customer's balance is credited only once

**Notes / assumptions:** AMB-18, AMB-19, AMB-B7. This story is the basis of the state diagram and the State pattern.

---

## US-12: Hold the money before calling the biller

| Field | Value |
|---|---|
| **Story ID** | US-12 |
| **Source FR** | FR-12 |
| **Priority** | Must |
| **Module** | Accounts and Wallet |

**Story:**
As a customer,
I want my money reserved before the biller is called and returned if the payment fails,
so that I am never charged for a payment the biller did not receive.

**Acceptance criteria:**

**AC-1 (success, hold):**

- **Given** a wallet with available 1,000.00 and held 0.00, paying a bill of 350.00 (fee 2.50)
- **When** the checks pass
- **Then** two ledger entries are written in one transaction (AVAILABLE -352.50 and HELD +352.50), available becomes 647.50 and held 352.50, and the biller is called only after this transaction has committed

**AC-2 (failure, biller refuses, hold is released):**

- **Given** the hold above and AquaCo refuses the payment with an error code
- **When** the payment becomes `Failed`
- **Then** the hold is released automatically (HELD -352.50, AVAILABLE +352.50), the payment becomes `Refunded`, available is 1,000.00 and held 0.00, the whole 352.50 including the fee returns, and fee income receives nothing

**AC-3 (edge, two payments at the same moment, hard case #4):**

- **Given** a wallet with available 400.00 and two payments of total 352.50 each, with different keys
- **When** both arrive at the same moment
- **Then** exactly one becomes `FundsHeld` (available 47.50, held 352.50) and the other is `Rejected` with `INSUFFICIENT_FUNDS`; no balance is ever negative

**AC-4 (success, capture):**

- **Given** the hold of 352.50 and ElectroCo confirms
- **When** the payment becomes `Completed`
- **Then** HELD -352.50, the ElectroCo payable +350.00 and fee income +2.50 are written in one transaction, and the entries of that operation add up to 0.00

**Notes / assumptions:** AMB-5, AMB-6, AMB-14, AMB-18. Brief hard cases #3 and #4.

---

## US-13: Slow biller makes the payment Unknown, never lost

| Field | Value |
|---|---|
| **Story ID** | US-13 |
| **Source FR** | FR-13 |
| **Priority** | Must |
| **Module** | Biller Integration |

**Story:**
As a customer,
I want to be told my payment is being processed when the biller is slow, and keep my money safe meanwhile,
so that I do not panic and pay a second time.

**Acceptance criteria:**

**AC-1 (timeout becomes Unknown, hard case #2):**

- **Given** a payment sent to ElectroCo at 10:00:01 with a hold of 352.50, and ElectroCo takes 12 seconds
- **When** the 10-second timeout passes (10:00:11)
- **Then** the payment becomes `Unknown`, the API answers `202` with the message "being processed", a push message says the same, the hold stays, and the payment still counts toward the daily limit

**AC-2 (re-query confirms):**

- **Given** the payment became `Unknown` at 10:00:11
- **When** the first re-query at 10:01:11 gets "paid"
- **Then** the payment becomes `Completed`, the hold is captured, and the customer gets an SMS and a push message

**AC-3 (edge, retry timing and end of retries):**

- **Given** the payment is `Unknown` and the biller never answers
- **When** the time passes
- **Then** re-queries happen exactly 3 times, at 10:01:11, 10:05:11 and 10:15:11 (1, 5 and 15 minutes after it became `Unknown`), and after the third the payment stays `Unknown` and waits for reconciliation; there is no automatic refund

**AC-4 (failure, biller says it never got the payment):**

- **Given** the payment is `Unknown`
- **When** the second re-query answers "no such payment"
- **Then** the payment becomes `Failed` and then `Refunded` automatically, and the hold of 352.50 returns to the wallet

**AC-5 (edge, restart does not lose work):**

- **Given** the application restarts while a payment is `Unknown` with re-queries still to come, or while a payment is `SentToBiller` and older than 10 seconds
- **When** the application starts again
- **Then** the stored re-queries still run at their due times, and the old `SentToBiller` payment becomes `Unknown` (never lost, never refunded)

**Notes / assumptions:** AMB-19, AMB-22, AMB-26, AMB-B8, AMB-B14. The retry delays and the timeout are configuration values.

---

## US-14: TopUpNet callback is accepted once

| Field | Value |
|---|---|
| **Story ID** | US-14 |
| **Source FR** | FR-14 |
| **Priority** | Must |
| **Module** | Biller Integration |

**Story:**
As PayLink,
I want to accept TopUpNet's asynchronous callback and ignore duplicates,
so that a mobile top-up completes exactly once.

**Acceptance criteria:**

**AC-1 (success):**

- **Given** a 100.00 top-up for phone `01000000000` (test data), fee 1.50, hold 101.50, payment `SentToBiller` after TopUpNet replied "accepted"
- **When** TopUpNet calls the callback with "success" and the payment reference
- **Then** the payment becomes `Completed` once, the hold is captured, the customer is notified, and the callback gets `200`

**AC-2 (duplicate callback, hard case #6):**

- **Given** the payment above is already `Completed`
- **When** TopUpNet sends the identical "success" callback again
- **Then** it is ignored and logged as a duplicate, no ledger entry and no notification is created, and the answer is still `200` so TopUpNet stops retrying

**AC-3 (failure callback):**

- **Given** the payment is `SentToBiller`
- **When** the callback says "failed"
- **Then** the payment becomes `Failed` and then `Refunded`, and the hold of 101.50 returns to the wallet

**AC-4 (edge, contradicting callback):**

- **Given** the payment is `Completed` after a "success" callback
- **When** a later callback says "failed"
- **Then** it is ignored, logged and flagged for support, and the payment stays `Completed`

**AC-5 (failure, unknown reference or no secret):**

- **Given** the callback endpoint requires the shared secret
- **When** a callback has reference `PL-00000000-000000`, or has no valid secret
- **Then** the system answers `404` for the unknown reference or `401` for the secret, logs it, and changes nothing

**AC-6 (edge, callback never arrives):**

- **Given** TopUpNet replied "accepted" at 10:00:02 and calls nothing back
- **When** the wait of 15 minutes (configurable) passes at 10:15:02
- **Then** the payment becomes `Unknown` and follows the re-query rules of US-13; a late "success" callback then makes it `Completed`

**Notes / assumptions:** AMB-22, AMB-B9, AMB-B10. Hard case #6.

---

# Non-functional requirements

## NFR-03: Performance (busiest day of the month)

| Field | Value |
|---|---|
| **NFR ID** | NFR-03 (Person A renumbers if needed) |
| **Quality attribute** | Performance |
| **Priority** | Must |

**Requirement:** The system sustains the load of the busiest day of the month: 100 payments per second for one minute against the mock billers, without errors, slow answers or wrong balances.

**Target (number):**

- **100 payments/s** (arrival rate of `POST /payments`) for **60 seconds** = 6,000 payments, with **0 dropped requests**
- At least **99.5%** of requests answered `200` or `202`, and **0** HTTP 5xx errors
- 95th percentile response time (p95): ElectroCo **at most 1.5 s**, AquaCo **at most 5 s**, TopUpNet "accepted" reply **at most 1.5 s**
- After the run: **0** negative balances, **0** duplicate charges (every idempotency key has exactly one payment), the sum of the whole ledger is **0.00**, and every payment is in a legal state

**Measurement method:**

- **Test or tool:** k6 (or Locust) load test with the constant-arrival-rate executor, plus an SQL check script run after the test
- **Scenario:** the full stack from `docker compose up` with the mock billers following the contract (ElectroCo under 1 s, AquaCo 2 to 4 s, TopUpNet "accepted" at once and callback after 1 to 5 s in the test). Mix of 60% ElectroCo, 20% AquaCo, 20% TopUpNet. At least **1,200 pre-funded accounts**, each with 1,000.00 and each making at most 5 payments of 50.00 (so the velocity rule of 5 payments per 60 s and the daily limit are never reached), a different `Idempotency-Key` per request, 30 seconds of warm-up
- **Where it runs:** the full run locally against the compose stack before the final tag (Phase 2); a short smoke version (10 payments/s for 10 s, same checks) in the CI pipeline
- **Pass condition:** all four target groups above are met in one run, and the k6 summary and the SQL check output are saved in `docs/perf/`

**Related stories / hard cases:** US-09, US-10, US-12, hard cases #1 and #4, NFR Correctness (NFR-01), AMB-7 (stored balance cache), AMB-B11, AMB-B12, AMB-B13.

---

## NFR-04: Resilience (one biller down, others keep working)

| Field | Value |
|---|---|
| **NFR ID** | NFR-04 (Person A renumbers if needed) |
| **Quality attribute** | Resilience |
| **Priority** | Must |

**Requirement:** When one biller is down or very slow, payments to the other billers continue normally, and payments to the failing biller end in a safe state and recover when it returns.

**Target (number):**

- During a **120-second** AquaCo outage at 50 payments/s total: ElectroCo and TopUpNet payments keep **at least 99%** success, **0** HTTP 5xx errors, and p95 response time **at most 1.5 s** (the same as the load test)
- Every AquaCo payment during the outage ends in a safe state: **100%** become `Unknown` after the 10 s timeout (no answer) or `Failed` then `Refunded` (error answer); **0** are lost and **0** are refunded while `Unknown`
- **Recovery:** within **30 s** after AquaCo is switched back on, at least **99%** of new AquaCo payments are `Completed`; the `Unknown` payments of the outage are resolved by the 1, 5, 15 minute re-queries or reconciliation

**Measurement method:**

- **Test or tool:** the mock biller's "fail on purpose" switch plus a k6 scenario in three phases (60 s baseline, 120 s AquaCo outage, 60 s recovery), comparing results per biller; and a small automated integration test
- **Scenario:** outage tested in two modes: AquaCo mock does not answer (hangs longer than 10 s), and AquaCo mock returns HTTP 500 or refuses connections. The CI integration test sends 1 AquaCo payment and 20 ElectroCo payments at once while AquaCo hangs
- **Where it runs:** the small integration test in the CI pipeline (all 20 ElectroCo payments `Completed` within 2 s each, the AquaCo payment `Unknown` after 10 s plus or minus 1 s); the full three-phase scenario locally
- **Pass condition:** all targets above are met, and the ledger check (sum 0.00, no negative balance) passes after the run

**Related stories / hard cases:** US-13, US-12, hard case #2 (timeout) and #3 (refusal), US-15 (different billers), NFR-05 (Modifiability), AMB-B14.

---

# Ambiguities and decisions

## A. Decisions from `Overview.md` that shape these stories

| ID | Decision in the Overview (short) | Used in |
|---|---|---|
| AMB-5, AMB-6 | Ledger entries have a bucket (AVAILABLE or HELD) and a signed amount; append-only; one operation's entries add up to 0.00 in one transaction | US-09, US-12 |
| AMB-7 | The ledger is the source of truth; a stored balance may exist only as a derived cache | NFR-03 |
| AMB-9 | EGP only, exact decimals with 2 places, half-up rounding | all stories |
| AMB-13 | The payment amount equals the amount due for ElectroCo and AquaCo; bills outside 5.00 to 10,000.00 cannot be paid | US-08, US-09 |
| AMB-14 | The hold is amount + fee; the fee is credited only on `Completed`; a failure returns the whole hold | US-09, US-12 |
| AMB-16 | The velocity window counts requests that passed validation, not idempotent replays | US-10, NFR-03 |
| AMB-17 | An agent pays from the agent's own wallet | US-09 |
| AMB-18 | A payment that reaches the fraud checks gets a record (also when `Rejected`); invalid requests create no payment; `Failed -> Refunded` is automatic and immediate | US-09, US-11, US-12 |
| AMB-19 | `Unknown` keeps its hold and counts toward the daily limit; re-queries 1, 5 and 15 minutes after it became `Unknown`; no automatic refund | US-11, US-13 |
| AMB-21 | `Idempotency-Key` header, scoped to the account, kept 24 hours, with a request hash; three cases (same, different, still running) | US-10 |
| AMB-22 | The 10 s timeout applies to the "accepted" reply; default 15 minute wait for the callback; duplicate and contradicting callbacks are ignored and logged | US-13, US-14 |
| AMB-23 | NetCo is out of scope | US-13, US-14 |
| AMB-24 | Disabling a service stops new inquiries and payments; payments in progress still get callbacks and retries | US-08 |
| AMB-26 | Completed and Failed: SMS and push; Unknown: push only; the API says the same | US-13 |
| AMB-28 | Phone numbers are masked in logs; only fake data in tests | US-14, NFR-03 |

## B. New ambiguities raised by Person B

| ID | Question or ambiguity | Decision made | Status / affects |
|---|---|---|---|
| AMB-B1 | The Overview says the amount equals the amount due (AMB-13). Does the pay request carry the amount, and does PayLink ask the biller again at payment time? | The pay request carries the amount shown at inquiry. PayLink does **not** re-inquire. If the bill changed, the biller refuses (AquaCo rejects amounts above the bill), the payment becomes `Failed` and is refunded. A stored inquiry id is a possible later improvement. | **Team to confirm** (C sequence diagram, which uses the same flow) |
| AMB-B2 | What does an inquiry create or count? | An inquiry is read-only: no payment record, no hold, no idempotency key, not counted by the velocity rule or the daily limit. It returns `payable = false` with a reason when the bill is outside 5.00 to 10,000.00. | Decided. US-08 |
| AMB-B3 | What happens when the biller fails during an inquiry? | The same 10 s timeout applies. The answer is `503 BILLER_UNAVAILABLE`, no payment is created (no money moved, so there is nothing to make `Unknown`). | Decided. US-08 |
| AMB-B4 | Which HTTP answers does "pay" return? | `200` for `Completed` and for `Failed` (with status and reason); `202` for `SentToBiller` and `Unknown` ("being processed"); `422` for `Rejected` with a reason code; `400` for invalid input; `401` or `403` for authentication or role; `409` for a reused key. | **Team to confirm** (C sequence diagram, OpenAPI in Phase 2) |
| AMB-B5 | Rules for the idempotency header (the Overview says "error" without a code) | The header is required on pay and top-up, 8 to 64 characters (a UUID is recommended); missing gives `400 IDEMPOTENCY_KEY_REQUIRED`; same key with a different request gives `409 IDEMPOTENCY_KEY_REUSED`. A request is "the same" when the hash of service, input fields and amount is equal. After 24 hours the key can be used again as a new key. | **Team to confirm** (AMB-21) |
| AMB-B6 | Two identical first-time requests with one key arrive at the same moment | A unique constraint on (account, key) lets exactly one create the payment; the other returns the same payment's current state. | Decided. US-10 |
| AMB-B7 | A biller answer arrives after the payment is `Completed`, `Failed`, `Refunded` or `Rejected` (late callback, retry result, settlement file) | The answer is ignored, logged and flagged for support, and no money moves. Settlement-file differences go to the reconciliation report (AMB-27). | **Team to confirm** (D, reconciliation) |
| AMB-B8 | Do retries survive a restart? Does an answer of "still processing" count as an attempt? | Re-queries are stored in the database with a due time and survive a restart. Every attempt counts, whatever the answer; after the third, the payment waits for reconciliation. A payment found in `SentToBiller` past the 10 s timeout at start-up becomes `Unknown`. | Decided. US-13 |
| AMB-B9 | How is the TopUpNet callback protected? | The callback endpoint needs a shared secret in a header, read from an environment variable (never committed). A wrong or missing secret gives `401`; an unknown reference gives `404`; both are logged and change nothing. | **Team to confirm** (C, security layer) |
| AMB-B10 | Which reference goes to the biller? | The PayLink payment reference (`PL-<yyyyMMdd>-<6 digits>`) is sent unchanged to every biller, on payment and on re-query. It is also the reconciliation key (AMB-27). | Decided |
| AMB-B11 | How can the load test reach 100 payments/s when the velocity rule allows only 5 payments per 60 s per account? | The test needs at least 1,200 pre-funded accounts (6,000 payments divided by 5) with small amounts (50.00) so the daily limit is not reached either. | Decided. NFR-03 |
| AMB-B12 | What does "100 payments per second sustained for 1 minute" measure? | The arrival rate of `POST /payments` (inquiries are not counted), 6,000 requests in 60 s, with no dropped requests and the success and latency targets of NFR-03. | Decided. NFR-03 |
| AMB-B13 | The brief gives no latency target. | Proposed: p95 at most 1.5 s for ElectroCo and for the TopUpNet "accepted" reply (the contract says under 1 s plus 0.5 s for PayLink), and at most 5 s for AquaCo (2 to 4 s plus 1 s). | **Team to confirm** |
| AMB-B14 | During an outage, may PayLink reject payments early (for example with a circuit breaker)? | Phase 1 adds **no** new rejection reason or transition, because section 2.5 is complete: payments to a down biller follow the normal states (timeout, then `Unknown`). Isolation is done with separate timeouts and concurrency limits per biller. A circuit breaker may only protect resources, never change a payment's state. | **Team to confirm** (C architecture) |

## C. Unclear or conflicting points found in `Overview.md` (for Person A to fix)

| # | Point | Why it is unclear | Proposal |
|---|---|---|---|
| 1 | AMB-13 | It says the amount equals the amount due but not how this is enforced. | See AMB-B1. |
| 2 | AMB-21 | It says "error" for a reused key without a code or message. | See AMB-B5 (`409 IDEMPOTENCY_KEY_REUSED`). |
| 3 | AMB-19 | Re-queries are required for an `Unknown` payment, but the brief defines no status query for TopUpNet (and NetCo is out of scope). | Our own TopUpNet mock offers a status endpoint by reference; if a biller cannot be re-queried, the 3 attempts are skipped and the payment waits for the callback or reconciliation. |
| 4 | AMB-17 | An agent pays from the agent's own wallet, but Person C's `stories-C.md` (AMB-C1) says the customer's wallet is charged. | Team decides one rule. The Overview rule (agent's wallet) is the more realistic one; C then updates US-17. |
| 5 | AMB-22 | The default callback wait is 15 minutes, but `stories-C.md` (AMB-C13) says 30 minutes. | Use 15 minutes everywhere (configurable). |
| 6 | AMB-14, AMB-16 | The Overview does not say which HTTP codes the API answers. | See AMB-B4. |
