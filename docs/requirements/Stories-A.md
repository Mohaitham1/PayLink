# User Stories: FR-1 to FR-7

---

**Author:** Student A, Requirements and Product lead
**Modules covered:** Accounts and Wallet, Biller Catalog
**Numbering:** story **US-nn** covers requirement **FR-nn**. When one FR holds two different goals it is split into two stories with a letter: **US-03a** and **US-03b** both come from FR-3. FR-1, FR-2 and FR-7 are not split. No two FRs were merged, because the FRs in this range are different goals of different actors. Priorities are copied from the brief's FR table (both parts of a split FR keep its priority). Assumptions point to the decisions in `overview.md` (AMB-n).

---

## Summary

| Story | Source FR | Title | Priority | Module |
|---|---|---|---|---|
| US-01 | FR-1 | Register as a customer | Must | Accounts and Wallet |
| US-02 | FR-2 | Upgrade a customer to verified | Should | Accounts and Wallet |
| US-03a | FR-3 | View wallet balance (available and held) | Must | Accounts and Wallet |
| US-03b | FR-3 | View transaction history | Must | Accounts and Wallet |
| US-04a | FR-4 | Top up the wallet by simulated card | Must | Accounts and Wallet |
| US-04b | FR-4 | Cash top-up through an agent | Must | Accounts and Wallet |
| US-05a | FR-5 | Record every balance change as an immutable ledger entry | Must | Accounts and Wallet |
| US-05b | FR-5 | Compute balances from the ledger | Must | Accounts and Wallet |
| US-06a | FR-6 | Add billers and services | Must | Biller Catalog |
| US-06b | FR-6 | Edit and disable billers and services | Must | Biller Catalog |
| US-07 | FR-7 | See billers and the input fields each requires | Must | Biller Catalog |

## Why these FRs were split

| FR | Split into | Reason |
|---|---|---|
| FR-3 | US-03a balance, US-03b history | Two different things to see (a balance and a list); each can be built and tested alone |
| FR-4 | US-04a card, US-04b agent cash | Two different actors and two different flows (a card gateway, and a transfer from an agent's wallet) with different failures |
| FR-5 | US-05a entries, US-05b balances | The FR has two clauses: write immutable entries, and compute balances from them |
| FR-6 | US-06a add, US-06b edit and disable | Adding needs an existing adapter; editing and disabling have their own rules (new payments only, payments in progress continue) |

## Conventions used in the criteria

- Amounts are in EGP with 2 decimals. Timestamps are stored in UTC.
- A ledger entry has a **bucket** (AVAILABLE or HELD) and a signed amount (credit +, debit −). Balance = sum of entries per bucket (AMB-5).
- HTTP status codes and error codes (for example `CARD_DECLINED`) are indicative: they show the observable outcome, and the exact names are finalised in the OpenAPI document in Phase 2.
- All names, phone numbers and passwords in the examples are made-up test data.

---

## US-01: Register as a customer

| Field | Value |
|---|---|
| **Story ID** | US-01 |
| **Source FR** | FR-1 |
| **Priority** | Must |
| **Module** | Accounts and Wallet |

**Story:**
As a new customer,
I want to register with my mobile number and a password,
so that I get a wallet at basic verification level and can start using PayLink to pay my bills.

**Acceptance criteria:**

**AC-1 (success):**

- **Given** no account exists for phone `01012345678`
- **When** a visitor registers with full name "Sara Ahmed", phone `01012345678` and password "Pay1Link2026"
- **Then** the system answers 201 and creates a customer with role CUSTOMER and verification level **BASIC**, plus one wallet in EGP with available balance 0.00 and held balance 0.00 (no ledger entries yet); the password is stored only as a salted hash and is never returned.

**AC-2 (duplicate phone):**

- **Given** a customer with phone `01012345678` already exists
- **When** someone registers again with that phone and the name "Omar Ali"
- **Then** the system answers 409 `PHONE_ALREADY_REGISTERED`; no new account or wallet is created and the existing account is unchanged.

**AC-3 (invalid phone):**

- **Given** no account exists
- **When** a visitor registers with phone `12345` (not 11 digits starting 010, 011, 012 or 015)
- **Then** the system answers 400 with an error on the field `phone`, and nothing is created.

**AC-4 (weak password):**

- **Given** no account exists for phone `01112345678`
- **When** a visitor registers with password "abc" (shorter than 8 characters, no digit)
- **Then** the system answers 400 with an error on the field `password`, and nothing is created.

**AC-5 (role cannot be chosen):**

- **Given** a visitor sends a registration request that also contains `"role": "ADMIN"`
- **When** the request is processed
- **Then** the role in the request is not accepted: the account that is created (if the other fields are valid) has role CUSTOMER.

**Notes / assumptions:** AMB-1 (identity and password rules), AMB-3 (roles), AMB-28 (hashing, no real personal data). Logging in is not an FR; see AMB-4.

---

## US-02: Upgrade a customer to verified

| Field | Value |
|---|---|
| **Story ID** | US-02 |
| **Source FR** | FR-2 |
| **Priority** | Should |
| **Module** | Accounts and Wallet |

**Story:**
As an admin,
I want to upgrade a customer from BASIC to VERIFIED after a simulated identity check,
so that the customer's daily payment limit rises from 5,000 EGP to 30,000 EGP.

**Acceptance criteria:**

**AC-1 (success):**

- **Given** customer Sara has level BASIC (daily limit 5,000.00) and an admin is logged in
- **When** the admin upgrades Sara with the reason "ID checked at branch"
- **Then** Sara's level is **VERIFIED**, her daily limit is 30,000.00 from her next payment attempt, and an audit record is written with the admin's id and role, the UTC timestamp, the action `UPGRADE_VERIFICATION`, the reason, the old value BASIC and the new value VERIFIED.

**AC-2 (limit really changes):**

- **Given** Sara is BASIC and has Completed payments of 4,800.00 today
- **When** she attempts a payment of 1,000.00 before the upgrade, and the same payment again after the upgrade
- **Then** before the upgrade it is Rejected with `DAILY_LIMIT_EXCEEDED` (4,800.00 + 1,000.00 = 5,800.00 is more than 5,000.00); after the upgrade the limit check passes (5,800.00 is not more than 30,000.00).

**AC-3 (already verified):**

- **Given** Sara is already VERIFIED
- **When** an admin upgrades her again
- **Then** the system answers 409 `ALREADY_VERIFIED`, her level and limit are unchanged, and no new audit record is created.

**AC-4 (only an admin):**

- **Given** a logged-in user with role CUSTOMER, AGENT or SUPPORT
- **When** the user calls the upgrade operation for Sara
- **Then** the system answers 403 and Sara's level is unchanged.

**AC-5 (reason required):**

- **Given** an admin is logged in and Sara is BASIC
- **When** the admin upgrades Sara without a reason
- **Then** the system answers 400 (a reason is mandatory for manual admin actions) and Sara stays BASIC.

**Notes / assumptions:** AMB-2 (admin does the upgrade; no downgrade in Phase 1), AMB-10 to AMB-12 (how the daily limit is counted), AMB-25 (audit fields).

---

## US-03a: View wallet balance (available and held)

| Field | Value |
|---|---|
| **Story ID** | US-03a |
| **Source FR** | FR-3 (balance part) |
| **Priority** | Must |
| **Module** | Accounts and Wallet |

**Story:**
As a customer,
I want to see my available balance and my held balance,
so that I know how much I can spend now and how much is reserved for payments that are not finished yet.

**Acceptance criteria:**

**AC-1 (success, available and held):**

- **Given** Sara's wallet has these ledger entries: TOP_UP AVAILABLE +1,000.00; HOLD AVAILABLE −352.50; HOLD HELD +352.50 (a payment is waiting for the biller)
- **When** Sara requests her wallet
- **Then** the answer shows available balance **647.50** and held balance **352.50** (EGP, 2 decimals), and available plus held equals 1,000.00.

**AC-2 (new wallet):**

- **Given** a customer who has just registered
- **When** the customer requests the wallet
- **Then** the balances are 0.00 and 0.00 (no ledger entries yet) and the system answers 200, not an error.

**AC-3 (only my own wallet):**

- **Given** Sara is logged in and Omar is another customer
- **When** Sara requests Omar's wallet
- **Then** the system answers 403 and returns no data about Omar.

**AC-4 (not logged in):**

- **Given** a request without a valid login token
- **When** it asks for any wallet
- **Then** the system answers 401.

**Notes / assumptions:** AMB-5 (available and held come from the same ledger), AMB-6, AMB-7 (balance is never stored on its own), AMB-19 (money of an Unknown payment stays in the held balance). The transaction list is US-03b.

---

## US-03b: View transaction history

| Field | Value |
|---|---|
| **Story ID** | US-03b |
| **Source FR** | FR-3 (history part) |
| **Priority** | Must |
| **Module** | Accounts and Wallet |

**Story:**
As a customer,
I want to see the history of the transactions in my wallet,
so that I can check where my money went and when.

**Acceptance criteria:**

**AC-1 (history and paging):**

- **Given** Sara has 45 ledger entries and the page size is 20
- **When** she requests her history pages 1, 2 and 3
- **Then** she gets 20, 20 and 5 entries, newest first; each entry shows the UTC timestamp, type, bucket, signed amount and, when it belongs to a payment, the payment reference.

**AC-2 (no history yet):**

- **Given** a customer who has just registered
- **When** the customer requests the history
- **Then** the history is an empty list (200, not an error).

**AC-3 (only my own history):**

- **Given** Sara is logged in and Omar is another customer
- **When** Sara requests Omar's history
- **Then** the system answers 403 and returns no data about Omar.

**AC-4 (not logged in):**

- **Given** a request without a valid login token
- **When** it asks for any history
- **Then** the system answers 401.

**Notes / assumptions:** AMB-5 (each history entry is a ledger entry with a type and a bucket), AMB-6 (entries are never changed, so the history is complete). The balances are US-03a.

---

## US-04a: Top up the wallet by simulated card

| Field | Value |
|---|---|
| **Story ID** | US-04a |
| **Source FR** | FR-4 (card part) |
| **Priority** | Must |
| **Module** | Accounts and Wallet |

**Story:**
As a customer,
I want to add money to my wallet with a simulated card,
so that there are funds available to pay bills.

**Acceptance criteria:**

**AC-1 (success):**

- **Given** Sara has available balance 100.00 and held balance 0.00
- **When** she tops up 500.00 with a simulated card that the gateway approves, sending idempotency key K1
- **Then** the system answers 201; one TOP_UP entry AVAILABLE +500.00 is written (and its counterpart on the EXTERNAL_FUNDS system wallet, −500.00); Sara's available balance is **600.00**, her held balance is 0.00, no fee is charged, and an audit record exists.

**AC-2 (card declined):**

- **Given** Sara has available balance 100.00
- **When** she tops up 500.00 with a simulated card that the gateway declines
- **Then** the system answers with `CARD_DECLINED`; no ledger entry is written and her balance stays 100.00.

**AC-3 (amount out of range):**

- **Given** Sara is logged in
- **When** she tops up 4.99, 10,000.01, 0.00 or −5.00
- **Then** the system answers 400 `AMOUNT_OUT_OF_RANGE` (allowed: 5.00 to 10,000.00) and no entry is written.

**AC-4 (same request twice):**

- **Given** Sara has available balance 100.00 and has just sent a top-up of 500.00 with key K1
- **When** the app sends the identical request with key K1 again because the network was slow
- **Then** exactly one entry of +500.00 exists, her balance is 600.00, and the second answer is the same as the first and marked as a replay; the same key sent with a *different* amount is refused and changes nothing.

**Notes / assumptions:** AMB-8 (limits 5.00 to 10,000.00, no fee, simulated card gateway), AMB-9 (exact decimals), AMB-21 (idempotency key rules; hard case 1). The cash top-up through an agent is US-04b.

---

## US-04b: Cash top-up through an agent

| Field | Value |
|---|---|
| **Story ID** | US-04b |
| **Source FR** | FR-4 (agent cash part) |
| **Priority** | Must |
| **Module** | Accounts and Wallet |

**Story:**
As an agent who takes cash from a customer,
I want to credit that customer's wallet from my own wallet,
so that the customer has funds available to pay bills without a card.

**Acceptance criteria:**

**AC-1 (success):**

- **Given** agent Hassan has available balance 2,000.00 and Sara (phone `01012345678`) has 100.00
- **When** Hassan submits a cash top-up of 300.00 for Sara's phone with idempotency key K2
- **Then** Hassan's wallet becomes **1,700.00** and Sara's becomes **400.00**; both entries carry the same transaction id and are saved together or not at all.

**AC-2 (agent has too little money):**

- **Given** agent Hassan has available balance 200.00
- **When** he submits a cash top-up of 300.00 for Sara
- **Then** the system answers `INSUFFICIENT_AGENT_FUNDS`; Hassan stays at 200.00, Sara is unchanged and no entries are written.

**AC-3 (unknown customer):**

- **Given** no customer has phone `01299999999`
- **When** an agent submits a cash top-up for that phone
- **Then** the system answers 404 `CUSTOMER_NOT_FOUND` and no entries are written.

**AC-4 (amount out of range):**

- **Given** agent Hassan has available balance 2,000.00
- **When** he submits a cash top-up of 4.99 or 10,000.01 for Sara's phone
- **Then** the system answers 400 `AMOUNT_OUT_OF_RANGE` (allowed: 5.00 to 10,000.00); Hassan stays at 2,000.00, Sara is unchanged and no entries are written.

**AC-5 (same request twice):**

- **Given** agent Hassan has available balance 2,000.00 and Sara has 100.00, and Hassan has just sent a cash top-up of 300.00 for Sara with key K2
- **When** the app sends the identical request with key K2 again because the network was slow
- **Then** exactly one transfer of 300.00 exists (Hassan 1,700.00, Sara 400.00), and the second answer is the same as the first and marked as a replay.

**Notes / assumptions:** AMB-8 (agent float model: the agent's wallet is debited, the customer's wallet is credited, no fee), AMB-9 (exact decimals), AMB-17 (agent wallet), AMB-21 (idempotency key rules; hard case 1). The simulated card top-up is US-04a.

---

## US-05a: Record every balance change as an immutable ledger entry

| Field | Value |
|---|---|
| **Story ID** | US-05a |
| **Source FR** | FR-5 (entries part) |
| **Priority** | Must |
| **Module** | Accounts and Wallet |

**Story:**
As an admin acting for PayLink finance,
I want every balance change recorded as a ledger entry that can never be changed,
so that every pound can be traced and nobody can silently alter a balance.

**Acceptance criteria:**

**AC-1 (success, entries per operation):**

- **Given** Sara's wallet is new (available 0.00, held 0.00)
- **When** she tops up 500.00 and then a payment places a hold of 52.50
- **Then** her wallet has exactly 3 ledger entries: AVAILABLE +500.00, AVAILABLE −52.50 and HELD +52.50.

**AC-2 (entries cannot be changed):**

- **Given** a ledger entry E1 of AVAILABLE +500.00 that was written by mistake
- **When** any part of the system tries to update or delete E1, including a direct SQL statement run with the application's database user
- **Then** the attempt is refused and E1 is unchanged; the mistake is fixed only by a new compensating entry AVAILABLE −500.00 of type CORRECTION that references E1.

**AC-3 (all or nothing):**

- **Given** a hold needs two entries (AVAILABLE −52.50 and HELD +52.50)
- **When** saving the second entry fails during a test with an injected fault
- **Then** neither entry is stored and the wallet's balances are unchanged.

**AC-4 (the whole ledger adds up to zero):**

- **Given** a day with a top-up of 500.00, one Completed agent payment of 350.00 (fee 2.50, agent commission 1.00) and one Failed payment that was refunded
- **When** all ledger entries of the system are summed
- **Then** the sum is exactly 0.00 (the capture moves 352.50 from HELD to BILLER_PAYABLE +350.00 and FEE_INCOME +2.50, and the commission moves 1.00 from FEE_INCOME to the agent's wallet).

**AC-5 (invalid amounts):**

- **Given** any operation that writes a ledger entry
- **When** the amount is 0.00 or has more than 2 decimals (for example 10.005)
- **Then** the entry is refused and nothing is written.

**Notes / assumptions:** AMB-5 (buckets), AMB-6 (append-only, compensating entries, zero-sum, system wallets), AMB-9 (decimals), AMB-25 (every ledger entry is audited). Supports NFR-01 and NFR-02; hard case 4. Computing balances from the entries is US-05b.

---

## US-05b: Compute balances from the ledger

| Field | Value |
|---|---|
| **Story ID** | US-05b |
| **Source FR** | FR-5 (balance part) |
| **Priority** | Must |
| **Module** | Accounts and Wallet |

**Story:**
As an admin acting for PayLink finance,
I want every wallet balance computed from its ledger entries and never stored or changed on its own,
so that a balance can always be proved from the records.

**Acceptance criteria:**

**AC-1 (success, balances from entries):**

- **Given** Sara's wallet has the ledger entries AVAILABLE +500.00, AVAILABLE −52.50 and HELD +52.50
- **When** her balance is requested
- **Then** the available balance is **447.50** and the held balance is **52.50**.

**AC-2 (balance comes from the ledger):**

- **Given** any wallet with ledger entries
- **When** its balance is requested
- **Then** available and held equal the sums of its AVAILABLE and HELD entries (difference 0.00 EGP), and no operation exists that writes a balance directly.

**AC-3 (correction is visible in the balance):**

- **Given** Sara's available balance is 100.00, and a mistaken entry E1 of AVAILABLE +500.00 has raised it to 600.00
- **When** a compensating entry AVAILABLE −500.00 of type CORRECTION that references E1 is added
- **Then** her computed available balance is 100.00 and both entries stay in her history.

**AC-4 (wallet without entries):**

- **Given** a wallet that has no ledger entries
- **When** its balance is requested
- **Then** the available balance is 0.00 and the held balance is 0.00.

**Notes / assumptions:** AMB-5 (buckets), AMB-6, AMB-7 (a stored balance can only be a derived cache, never written on its own). Supports NFR-01. Writing the entries is US-05a.

---

## US-06a: Add billers and services

| Field | Value |
|---|---|
| **Story ID** | US-06a |
| **Source FR** | FR-6 (add part) |
| **Priority** | Must |
| **Module** | Biller Catalog |

**Story:**
As an admin,
I want to add a biller and its services to the catalog,
so that customers can pay them without redeploying the system.

**Acceptance criteria:**

**AC-1 (success, add):**

- **Given** an admin is logged in, no biller with code `ELECTROCO` exists, and an integration adapter named `ELECTROCO` exists in the system
- **When** the admin creates biller `ELECTROCO` ("ElectroCo", category ELECTRICITY) with the service "Electricity bill": input field `meter_number` (text, digits only, 6 to 12 long), has inquiry = yes, amount comes from the inquiry, minimum 5.00, maximum 10,000.00, status ACTIVE
- **Then** the system answers 201, the biller and service are stored and appear in the customer catalog (US-07), and an audit record is written with the admin's id, the action `CREATE_BILLER`, the reason and the new values.

**AC-2 (limits outside the allowed range):**

- **Given** an admin is logged in and the adapter `ELECTROCO` exists
- **When** the admin creates a service with a maximum of 12,000.00, or a minimum of 3.00, or a minimum of 500.00 with a maximum of 400.00
- **Then** the system answers 400 with a clear message and nothing is stored (service limits may only narrow the global 5.00 to 10,000.00 range).

**AC-3 (duplicate or unknown adapter):**

- **Given** biller `ELECTROCO` already exists
- **When** the admin creates another biller with code `ELECTROCO`, or a biller with adapter `FAWRY` that does not exist in the system
- **Then** the first request is answered 409 and the second 400 `UNKNOWN_ADAPTER`; no biller is stored.

**AC-4 (only an admin):**

- **Given** a logged-in user with role CUSTOMER, AGENT or SUPPORT
- **When** the user tries to create a biller or a service
- **Then** the system answers 403 and nothing is created.

**Notes / assumptions:** AMB-3 (roles), AMB-24 (the adapter must already exist in the system; limits only narrow), AMB-25 (audit). Hard case 8: adding a biller means a new adapter plus configuration; the catalog row alone creates nothing that works. Editing and disabling is US-06b.

---

## US-06b: Edit and disable billers and services

| Field | Value |
|---|---|
| **Story ID** | US-06b |
| **Source FR** | FR-6 (edit and disable part) |
| **Priority** | Must |
| **Module** | Biller Catalog |

**Story:**
As an admin,
I want to edit and disable billers and their services,
so that I can change what customers can pay, or stop a biller that has a problem, without redeploying the system.

**Acceptance criteria:**

**AC-1 (success, edit):**

- **Given** the service "Electricity bill" has maximum 10,000.00 and a payment of 9,000.00 is already in progress
- **When** the admin edits the maximum to 8,000.00 with a reason
- **Then** 8,000.00 applies to payments started after the edit; the payment already in progress continues unchanged; an audit record shows before 10,000.00 and after 8,000.00.

**AC-2 (limits outside the allowed range):**

- **Given** the service has minimum 5.00 and maximum 10,000.00
- **When** the admin sets the maximum to 12,000.00, or the minimum to 3.00, or the minimum to 500.00 with a maximum of 400.00
- **Then** the system answers 400 with a clear message and nothing changes (service limits may only narrow the global 5.00 to 10,000.00 range).

**AC-3 (disable):**

- **Given** biller AquaCo is ACTIVE and one AquaCo payment is SentToBiller
- **When** the admin disables AquaCo with the reason "maintenance"
- **Then** AquaCo's services disappear from the customer catalog, a new inquiry or payment for them is refused with `BILLER_DISABLED`, the payment already SentToBiller still receives its answer, retries and reconciliation, and an audit record is written.

**AC-4 (enable again):**

- **Given** biller AquaCo is DISABLED
- **When** the admin edits its status to ACTIVE with a reason
- **Then** AquaCo's services appear in the customer catalog again, new inquiries and payments are accepted, and an audit record is written.

**AC-5 (only an admin):**

- **Given** a logged-in user with role CUSTOMER, AGENT or SUPPORT
- **When** the user tries to edit or disable a biller or service
- **Then** the system answers 403 and nothing changes.

**Notes / assumptions:** AMB-3 (roles), AMB-24 (no deletion, edits affect payments started afterwards, in-progress payments continue when a biller is disabled), AMB-25 (audit). Re-enabling a biller is an edit that sets its status to ACTIVE. Adding is US-06a.

---

## US-07: See billers and the input fields each requires

| Field | Value |
|---|---|
| **Story ID** | US-07 |
| **Source FR** | FR-7 |
| **Priority** | Must |
| **Module** | Biller Catalog |

**Story:**
As a customer,
I want to see the list of billers I can pay and what information each one needs,
so that I know what to enter (a meter number, a phone number, an amount) before I start a payment.

**Acceptance criteria:**

**AC-1 (success):**

- **Given** ElectroCo ("Electricity bill", field `meter_number`), AquaCo ("Water bill", field `account_number`) and TopUpNet ("Mobile top-up", field `phone_number` plus a customer-entered amount) are all ACTIVE
- **When** Sara, who is logged in, requests the list of billers
- **Then** she gets 3 billers; each service shows its name, category, input fields (name, label, type, pattern), minimum 5.00 and maximum 10,000.00, and how the amount is set: from the inquiry for electricity and water, entered by the customer for TopUpNet.

**AC-2 (disabled biller):**

- **Given** AquaCo is DISABLED and the others are ACTIVE
- **When** Sara requests the list
- **Then** she gets 2 billers without AquaCo, and an inquiry for an AquaCo service is refused with `BILLER_DISABLED`.

**AC-3 (biller without an active service):**

- **Given** ElectroCo is ACTIVE but its only service is DISABLED
- **When** Sara requests the list
- **Then** ElectroCo is not in the list.

**AC-4 (empty catalog):**

- **Given** every biller is DISABLED
- **When** Sara requests the list
- **Then** the system answers 200 with an empty list, not an error.

**AC-5 (not logged in):**

- **Given** a request without a valid login token
- **When** it asks for the list of billers
- **Then** the system answers 401.

**Notes / assumptions:** AMB-13 (amount comes from the inquiry or from the customer), AMB-24 (catalog attributes, disabled billers). The field names for AquaCo and the exact patterns are example catalog data, set by the admin (US-06).
