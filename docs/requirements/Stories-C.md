# Stories FR-15 to FR-21 (Person C)

> All amounts are in EGP and use exact decimals. All numbers come from brief sections 2.4 to 2.7 and are configuration values, not code constants. Ambiguity IDs `AMB-C*` mentioned in the notes are not listed in this file; Person A will renumber them when merging into `requirements.md`.

---

## US-15: Support billers with different formats

| Field | Value |
|---|---|
| **Story ID** | US-15 |
| **Source FR** | FR-15 |
| **Priority** | Must |
| **Module** | Biller Integration |

**Story:**
As a customer,
I want to pay electricity, water and mobile top-up bills in the same app, even though each biller works differently,
so that I do not need to know how each company's system works.

**Acceptance criteria:**

**AC-1 (success, ElectroCo REST/JSON):**

- **Given** ElectroCo is active and meter number `12345678` has a bill of 350.00 EGP
- **When** the customer runs a bill inquiry for that meter
- **Then** the system returns an internal inquiry result with amount due 350.00 EGP, within 1 second

**AC-2 (failure, AquaCo XML refusal):**

- **Given** AquaCo (SOAP-style XML) has a water bill of 120.00 EGP, and a payment of 150.00 EGP is sent
- **When** AquaCo answers with its own XML error code for "amount above the bill"
- **Then** the adapter maps it to the same internal outcome `REFUSED` with a PayLink reason code, the payment becomes `Failed`, and no XML or AquaCo-specific code appears in the API response

**AC-3 (edge, slow biller is not a timeout):**

- **Given** AquaCo answers in 3 seconds (it is slow by design, 2 to 4 seconds)
- **When** the payment is sent with the 10-second timeout
- **Then** the payment is processed normally and does not become `Unknown`

**AC-4 (edge, asynchronous TopUpNet):**

- **Given** a mobile top-up of 100.00 EGP for phone number `01000000000` (test data) is sent to TopUpNet
- **When** TopUpNet replies "accepted"
- **Then** the payment stays `SentToBiller` with the hold still active (not `Completed`); when TopUpNet later calls the callback with "success", the payment becomes `Completed`

**Notes / assumptions:** AMB-C12 (AquaCo error codes), AMB-C13 (waiting time for a callback). NetCo batch is optional and not covered here. Adding a fourth biller is covered by NFR-05 (see `NFR-Modifiability-C.md`).

---

## US-16: Calculate fees, including promotions

| Field | Value |
|---|---|
| **Story ID** | US-16 |
| **Source FR** | FR-16 |
| **Priority** | Must |
| **Module** | Fees and Commissions |

**Story:**
As a customer,
I want to see the exact service fee before I pay,
so that I know the total that will leave my wallet.

**Acceptance criteria:**

**AC-1 (success, fixed fee):**

- **Given** an electricity bill of 350.00 EGP and a water bill of 120.00 EGP, no promotion
- **When** the fee is calculated
- **Then** the fee is 2.50 EGP for both, so the totals are 352.50 EGP and 122.50 EGP

**AC-2 (success, percentage fee with minimum):**

- **Given** mobile top-ups of 100.00, 20.00 and 250.50 EGP
- **When** the fee is calculated (1.5% of the amount, minimum 1.00 EGP)
- **Then** the fees are 1.50 EGP, 1.00 EGP (1.5% would be 0.30, raised to the minimum) and 3.76 EGP (3.7575 rounded half up)

**AC-3 (edge, tiered fee boundary):**

- **Given** internet bills of 200.00 EGP and 200.01 EGP
- **When** the fee is calculated (2.00 EGP up to 200, 4.00 EGP above)
- **Then** the fees are 2.00 EGP and 4.00 EGP

**AC-4 (promotion applies only to the chosen biller and dates):**

- **Given** a promotion on TopUpNet from 2026-12-01 to 2026-12-07
- **When** a 100.00 EGP top-up is paid on 2026-12-03, an electricity bill of 350.00 EGP is paid the same day, and a 100.00 EGP top-up is paid on 2026-12-08
- **Then** the fees are 0.00 EGP (total 100.00), 2.50 EGP (unchanged), and 1.50 EGP (promotion over)

**Notes / assumptions:** AMB-C8 (rounding), AMB-C9 (tier boundary), AMB-C10 (promotion dates), AMB-C11 (fee recomputed on the server). Fee values are edited without redeploying under FR-24.

---

## US-17: Agent pays for a customer and earns commission

| Field | Value |
|---|---|
| **Story ID** | US-17 |
| **Source FR** | FR-17 |
| **Priority** | Should |
| **Module** | Fees and Commissions (commission), with Accounts and Wallet (agent wallet) |

**Story:**
As an agent,
I want to pay a bill on behalf of a customer at my terminal and earn a commission,
so that serving customers in my shop is worth my time.

**Acceptance criteria:**

**AC-1 (success):**

- **Given** agent `A-100` at a terminal and a customer wallet with 500.00 EGP available, paying an electricity bill of 350.00 EGP (fee 2.50)
- **When** ElectroCo confirms and the payment becomes `Completed`
- **Then** the agent's wallet receives a commission of 1.00 EGP (40% of 2.50) as a ledger entry of type `COMMISSION`, the commission record is `CREDITED`, and PayLink keeps 1.50 EGP of the fee

**AC-2 (failure, no commission without completion):**

- **Given** the same payment
- **When** the biller refuses and the payment becomes `Failed`, or it is `Unknown` after a timeout
- **Then** no commission is credited to the agent's wallet (it is credited only if the payment later becomes `Completed`)

**AC-3 (edge, zero fee):**

- **Given** an agent payment during a promotion where the fee is 0.00 EGP
- **When** the payment completes
- **Then** the commission is 0.00 EGP and no ledger entry is created

**Notes / assumptions:** AMB-C1 (whose wallet is charged: the customer's). Commission rate (40%) is configuration.

---

## US-18: Reject payments over the limits with a clear reason

| Field | Value |
|---|---|
| **Story ID** | US-18 |
| **Source FR** | FR-18 |
| **Priority** | Must |
| **Module** | Fraud Checks |

**Story:**
As a customer,
I want to be told clearly why my payment was refused when it is over a limit,
so that I can fix it, for example by paying less or getting verified.

**Acceptance criteria:**

**AC-1 (success, exactly at the limit):**

- **Given** a basic customer who has already paid 4,800.00 EGP today
- **When** they pay 200.00 EGP
- **Then** the payment is accepted (total 5,000.00 EGP equals the daily limit)

**AC-2 (failure, daily limit):**

- **Given** a basic customer who has already paid 4,800.00 EGP today
- **When** they try to pay 300.00 EGP
- **Then** the payment becomes `Rejected` with reason `DAILY_LIMIT_EXCEEDED` and a message naming the 5,000.00 EGP limit; no hold is created, the wallet is unchanged and the biller is not called

**AC-3 (failure, single payment limits):**

- **Given** any customer
- **When** they pay 10,000.01 EGP, or 4.99 EGP
- **Then** the payments become `Rejected` with `AMOUNT_ABOVE_MAXIMUM` and `AMOUNT_BELOW_MINIMUM`; payments of exactly 10,000.00 EGP and 5.00 EGP pass this rule

**AC-4 (verified limit):**

- **Given** a verified customer who has already paid 25,000.00 EGP today
- **When** they pay 6,000.00 EGP (total 31,000.00)
- **Then** the payment is `Rejected` with `DAILY_LIMIT_EXCEEDED` (limit 30,000.00 EGP); paying 5,000.00 EGP would be accepted

**AC-5 (edge, failed payments do not count):**

- **Given** a basic customer with a `Refunded` payment of 4,000.00 EGP and a `Completed` payment of 900.00 EGP today
- **When** they pay 4,000.00 EGP
- **Then** the payment is accepted, because only 900.00 EGP counts towards the daily total (4,900.00 after, still under 5,000.00)

**Notes / assumptions:** AMB-C2, AMB-C3, AMB-C4. Rule order in the chain: BlockedAccount, AmountRange, DailyLimit, Velocity; the first failing rule gives the reason.

---

## US-19: Block an account after too many fast payments

| Field | Value |
|---|---|
| **Story ID** | US-19 |
| **Source FR** | FR-19 |
| **Priority** | Should |
| **Module** | Fraud Checks |

**Story:**
As PayLink management,
I want an account that makes more than 5 payments in 60 seconds to be blocked for 10 minutes,
so that stolen accounts and runaway scripts cannot drain a wallet quickly.

**Acceptance criteria:**

**AC-1 (success, at the limit):**

- **Given** a customer who makes payments at 10:00:00, 10:00:10, 10:00:20, 10:00:30 and 10:00:40
- **When** each is submitted
- **Then** all 5 pass the velocity rule

**AC-2 (failure, 6th payment):**

- **Given** the 5 payments above
- **When** a 6th payment is submitted at 10:00:50
- **Then** it becomes `Rejected` with reason `VELOCITY_EXCEEDED` and the account is blocked until 10:10:50

**AC-3 (blocked period):**

- **Given** the account is blocked until 10:10:50
- **When** a payment is submitted at 10:05:00, and another at 10:11:00
- **Then** the first is `Rejected` with `ACCOUNT_BLOCKED` (the block is not extended); the second is accepted if other rules pass

**AC-4 (edge, sliding window):**

- **Given** 5 payments at 10:00:00, 10:00:10, 10:00:20, 10:00:30 and 10:00:40
- **When** a new payment is submitted at 10:01:01
- **Then** it is accepted, because only 4 payments fall in the last 60 seconds

**Notes / assumptions:** AMB-C5, AMB-C6. The 5, 60 s and 10 min values are configuration.

---

## US-20: Support searches a payment by reference

| Field | Value |
|---|---|
| **Story ID** | US-20 |
| **Source FR** | FR-20 |
| **Priority** | Must |
| **Module** | Payment Processing |

**Story:**
As a support employee,
I want to search a payment by its reference and see its full history,
so that I can answer a customer who asks "where is my money?".

**Acceptance criteria:**

**AC-1 (success):**

- **Given** payment `PL-20261124-000123` that timed out and is `Unknown`
- **When** a support employee searches by that reference
- **Then** they see its current state `Unknown`, the full state history (`Initiated` 10:00:00, `FundsHeld` 10:00:00, `SentToBiller` 10:00:01, `Unknown` 10:00:11), the amounts (bill 350.00, fee 2.50, total 352.50), the active hold of 352.50 EGP, its ledger entries and its notifications

**AC-2 (failure, not found):**

- **Given** no payment has reference `PL-00000000-000000`
- **When** a support employee searches for it
- **Then** the system answers `404 PAYMENT_NOT_FOUND` and shows no other payment's data

**AC-3 (failure, wrong role):**

- **Given** a logged-in customer (not support)
- **When** they call the support search endpoint
- **Then** the system answers `403 Forbidden`; the search never changes any payment

**Notes / assumptions:** AMB-C14 (reference format), AMB-C15 (who can see what).

---

## US-21: Support blocks and unblocks an account

| Field | Value |
|---|---|
| **Story ID** | US-21 |
| **Source FR** | FR-21 |
| **Priority** | Should |
| **Module** | Accounts and Wallet |

**Story:**
As a support employee,
I want to block and unblock a customer account,
so that I can stop suspected fraud quickly and restore service when it is cleared.

**Acceptance criteria:**

**AC-1 (success, block):**

- **Given** an active customer and a support employee `S-7`
- **When** `S-7` blocks the account with the reason "suspected fraud, case 42"
- **Then** the status is `BLOCKED`, an audit log entry records who (`S-7`), when and why, and the customer's next payment is `Rejected` with `ACCOUNT_BLOCKED` while the wallet is unchanged

**AC-2 (success, unblock):**

- **Given** a blocked customer
- **When** `S-7` unblocks the account
- **Then** the status is `ACTIVE`, an audit log entry is written, and the next valid payment is accepted

**AC-3 (failure, reason missing):**

- **Given** an active customer
- **When** a block request has no reason
- **Then** the system answers `400 REASON_REQUIRED` and the account stays `ACTIVE`

**AC-4 (edge, payments already in progress):**

- **Given** a payment already `SentToBiller` when the account is blocked
- **When** the biller confirms or refuses
- **Then** the payment still reaches its normal final state, and only new payments are rejected

**AC-5 (failure, wrong role):**

- **Given** a logged-in customer
- **When** they try to block an account
- **Then** the system answers `403 Forbidden`

**Notes / assumptions:** AMB-C6, AMB-C7.
