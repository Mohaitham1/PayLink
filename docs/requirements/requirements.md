# PayLink Requirements

**Phase 1 | Requirements pack**

---

## Contents

1. [Problem summary](#1-problem-summary)
2. [Stakeholders](#2-stakeholders)
3. [User stories summary](#3-user-stories-summary)
4. [User stories](#4-user-stories)
5. [Non-functional requirements](#5-non-functional-requirements)
6. [Questions asked by the AI and ambiguities found, with decisions](#6-questions-asked-by-the-ai-and-ambiguities-found-with-decisions)

---

## 1. Problem summary

PayLink is a payment company in Egypt, in the same space as Fawry or Vodafone Cash. Its customers pay recurring bills (electricity, water, mobile top-up, internet) from a digital wallet, either through the mobile app or at an agent, which is a small shop with a PayLink terminal. Customers save the trip to the biller's office, billers get paid faster, and PayLink earns a small fee on every payment, part of which it shares with the agent as commission.

The hard part is that PayLink keeps other people's money. A payment is not one action but a chain: identify the customer, check limits and fraud rules, ask the biller what is owed, add the fee, reserve (hold) the money, send the payment to the biller, and only when the biller confirms turn the hold into a final charge. Then the customer is notified, and at night PayLink compares its records with the biller's settlement file. Each link can fail, and the billers do not behave alike: ElectroCo answers at once in JSON, AquaCo is slower and speaks XML, TopUpNet says "accepted" and confirms minutes later through a callback, and NetCo only works with daily batch files.

The failures that matter most are charging a customer twice, charging for a payment the biller never received, and letting a balance go negative. They destroy trust and attract the regulator. The system therefore has to keep every money movement in a ledger, hold money before spending it, treat repeated requests as one, and follow a strict payment life cycle in which a timed-out payment becomes *Unknown* and its money is returned only once PayLink is sure the biller did not get it.

We are building the **backend** that makes this safe: wallets and ledger, biller catalog, payment processing, one integration adapter per biller, fees and commissions, notifications, fraud checks and reconciliation. It must also be easy to extend (a new biller should only add an integration and configuration), able to sustain the busiest day of the month (100 payments per second for one minute against mock billers), and fully traceable (who did what, when and why). Phase 1 delivers the requirements, the design and a working Docker/CI skeleton; the business features are built in Phase 2.

---

## 2. Stakeholders

"Direct" stakeholders use the system and appear as actors in the use-case diagrams. "External system" stakeholders are connected through an interface. "Indirect" stakeholders never log in; they depend on what the system produces, for example reports and the audit log, which they read through Admin or Support.

| # | Stakeholder | Type | What they need from PayLink | Main FRs / modules | Interest | Influence |
|---|---|---|---|---|---|---|
| 1 | **Customer** | Direct | Pay bills quickly from a wallet; never be charged twice or for a payment the biller did not get; see available and held balance; be told clearly when a payment is processing, failed or done | FR-1, 3, 4, 7, 8, 9, 10, 22, 27 / Accounts and Wallet, Payment Processing, Notifications | High | Medium |
| 2 | **Agent** | Direct | Pay or top up for walk-in customers from the agent's own wallet; earn the commission (40% of the fee) when the payment completes; see the result at once | FR-4, 17 / Accounts and Wallet, Fees and Commissions | High | Low |
| 3 | **Biller** (ElectroCo, AquaCo, TopUpNet, NetCo) | External system | Receive each payment once, with a unique reference; get a clean settlement; PayLink must cope with their different protocols, delays and failures | FR-13, 14, 15, 26 / Biller Integration, Reconciliation | High | Medium |
| 4 | **Admin** | Direct | Manage billers and services, fee and limit values, customer verification and daily totals, without redeploying | FR-2, 6, 24, 25, 28 / Biller Catalog, Fees and Commissions | High | High |
| 5 | **Support employee** | Direct | Find a payment by reference and see its whole history; block or unblock accounts; review reconciliation differences; approve refunds | FR-20, 21, 26, 27 / Payment Processing, Reconciliation | High | Medium |
| 6 | **Regulator** | Indirect | Customer money is safe, every money movement is traceable, and incidents can be explained from records | FR-5, 25; NFR Correctness and Auditability | Medium | High |
| 7 | **PayLink management** | Indirect | Fee revenue, no financial losses, new billers added quickly, readiness for peak days | FR-15, 16, 28; NFR Performance and Modifiability | High | High |
| 8 | **SMS provider** (also push and email gateways) | External system | Valid message requests; PayLink must not depend on it: if it is down, payments still complete and messages are retried | FR-22, 23 / Notifications | Low | Low |

---

## 3. User stories summary

| Story      | Source FR    | Title                                                    | Priority                     | Module                                                                     |
| ---------- | ------------ | -------------------------------------------------------- | ---------------------------- | -------------------------------------------------------------------------- |
| 1) US-01   | FR-1         | Register as a customer                                   | Must                         | Accounts and Wallet                                                        |
| 2) US-02   | FR-2         | Upgrade a customer to verified                           | Should                       | Accounts and Wallet                                                        |
| 3) US-03a  | FR-3         | View wallet balance (available and held)                 | Must                         | Accounts and Wallet                                                        |
| 4) US-03b  | FR-3         | View transaction history                                 | Must                         | Accounts and Wallet                                                        |
| 5) US-04a  | FR-4         | Top up the wallet by simulated card                      | Must                         | Accounts and Wallet                                                        |
| 6) US-04b  | FR-4         | Cash top-up through an agent                             | Must                         | Accounts and Wallet                                                        |
| 7) US-05a  | FR-5         | Record every balance change as an immutable ledger entry | Must                         | Accounts and Wallet                                                        |
| 8) US-05b  | FR-5         | Compute balances from the ledger                         | Must                         | Accounts and Wallet                                                        |
| 9) US-06a  | FR-6         | Add billers and services                                 | Must                         | Biller Catalog                                                             |
| 10) US-06b | FR-6         | Edit and disable billers and services                    | Must                         | Biller Catalog                                                             |
| 11) US-07  | FR-7         | See billers and the input fields each requires           | Must                         | Biller Catalog                                                             |
| 12) US-08   | FR-8         | Bill inquiry before paying                               | Must                         | Payment Processing                                                         |
| 13) US-09   | FR-9         | Pay a bill from the wallet                               | Must                         | Payment Processing                                                         |
| 14) US-10  | FR-10        | Repeated request is charged once                         | Must                         | Payment Processing                                                         |
| 15) US-11  | FR-11        | Payment follows the life cycle and nothing else          | Must                         | Payment Processing                                                         |
| 16) US-12  | FR-12        | Hold the money before calling the biller                 | Must                         | Accounts and Wallet                                                        |
| 17) US-13  | FR-13        | Slow biller makes the payment Unknown, never lost        | Must                         | Biller Integration                                                         |
| 18) US-14  | FR-14        | TopUpNet callback is accepted once                       | Must                         | Biller Integration                                                         |
| 19) US-15  | FR-15        | Support billers with different formats                   | Must                         | Biller Integration                                                         |
| 20) US-16  | FR-16        | Calculate fees, including promotions                     | Must                         | Fees and Commissions                                                       |
| 21) US-17  | FR-17        | Agent pays for a customer and earns commission           | Should                       | Fees and Commissions (commission), with Accounts and Wallet (agent wallet) |
| 22) US-18  | FR-18        | Reject payments over the limits with a clear reason      | Must                         | Fraud Checks                                                               |
| 23) US-19  | FR-19        | Block an account after too many fast payments            | Should                       | Fraud Checks                                                               |
| 24) US-20  | FR-20        | Support searches a payment by reference                  | Must                         | Payment Processing                                                         |
| 25) US-21  | FR-21        | Support blocks and unblocks an account                   | Should                       | Accounts and Wallet                                                        |
| 26) US-22  | FR-22, FR-23 | Receive Payment Notifications                            | Must (FR-22); Should (FR-23) | Notifications                                                              |
| 27) US-24  | FR-24        | Update Fees and Payment Limits                           | Should                       | Fees and Commissions / Fraud Checks                                        |
| 28) US-25  | FR-25        | Record Financial and Administrative Activities           | Must                         | Accounts and Wallet / relevant modules performing Admin actions            |
| 29) US-26  | FR-26        | Generate a Daily Reconciliation Report                   | Should                       | Reconciliation                                                             |
| 30) US-27  | FR-27        | Request a Refund for a Completed Payment                 | Could                        | Accounts and Wallet                                                        |
| 31) US-28  | FR-28        | View Daily Totals for Each Biller                        | Could                        | Reconciliation                                                             |

---

## 4. User stories

**Numbering:** story **US-nn** covers requirement **FR-nn**. When one FR holds two different goals it is split into two stories with a letter: **US-03a** and **US-03b**. Two FRs may have been merged (FR-22 and FR-23 are combined because they describe one  
related customer-facing capability). Priorities are copied from the brief's FR table. Assumptions point to the decisions in (AMB-n).

---

### Conventions used in the criteria

- Amounts are in EGP with 2 decimals. Timestamps are stored in UTC.
- All numbers come from brief sections 2.4 to 2.7
- A ledger entry has a **bucket** (AVAILABLE or HELD) and a signed amount (credit +, debit −). Balance = sum of entries per bucket (AMB-5).
- HTTP status codes and error codes (for example `CARD_DECLINED`) are indicative: they show the observable outcome.
- All names, phone numbers and passwords in the examples are made-up test data.

---

### US-01: Register as a customer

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

### US-02: Upgrade a customer to verified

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

### US-03a: View wallet balance (available and held)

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

### US-03b: View transaction history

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

### US-04a: Top up the wallet by simulated card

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

### US-04b: Cash top-up through an agent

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

### US-05a: Record every balance change as an immutable ledger entry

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

**Notes / assumptions:** AMB-5 (buckets), AMB-6 (append-only, compensating entries, zero-sum, system wallets), AMB-9 (decimals), AMB-25 (every ledger entry is audited). Supports NFR-01 and NFR-05; hard case 4. Computing balances from the entries is US-05b.

---

### US-05b: Compute balances from the ledger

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

### US-06a: Add billers and services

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

### US-06b: Edit and disable billers and services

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
- **Then** AquaCo's services disappear from the customer catalog, a new inquiry or payment for them is refused with `422 BILLER_DISABLED`, the payment already SentToBiller still receives its answer, retries and reconciliation, and an audit record is written.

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

### US-07: See billers and the input fields each requires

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
- **Then** she gets 2 billers without AquaCo, and an inquiry for an AquaCo service is refused with `422 BILLER_DISABLED`.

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

---

### US-08: Bill inquiry before paying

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
- **Then** the system answers `400 INVALID_INPUT` naming the field `meter_number`, and the biller is not called

**AC-5 (edge, bill outside the payable range):**

- **Given** the biller reports a bill of 12,500.00 EGP (above the 10,000.00 maximum), or 3.00 EGP (below the 5.00 minimum)
- **When** the customer runs the inquiry
- **Then** the response shows the amount with `payable = false` and the reason `AMOUNT_ABOVE_MAXIMUM` or `AMOUNT_BELOW_MINIMUM`

**AC-6 (failure, disabled service):**

- **Given** an admin has disabled the water service
- **When** a customer runs an inquiry for it
- **Then** the system answers `422 SERVICE_DISABLED` and the biller is not called

**Notes / assumptions:** AMB-13, AMB-24, AMB-33, AMB-34. A promotion shows fee 0.00 (see US-16).

---

### US-09: Pay a bill from the wallet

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
- **When** the request has no `meter_number`, a non-positive or malformed amount (for example `-5.00` or `"abc"`), or a disabled service
- **Then** the system answers `400` (or `422 SERVICE_DISABLED`) and creates no payment record and no hold

**AC-4 (failure, not logged in):**

- **Given** a request without a valid token
- **When** it calls the pay endpoint
- **Then** the system answers `401` and nothing is created

**Notes / assumptions:** AMB-5, AMB-14, AMB-17 (an agent pays from the agent's own wallet), AMB-18, AMB-32, AMB-35. Fraud checks are in US-18 and US-19; the fee in US-16.

---

### US-10: Repeated request is charged once (idempotency)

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

**Notes / assumptions:** AMB-21, AMB-16 (a replay is not counted by the velocity rule), AMB-36, AMB-37. Hard case #1.

---

### US-11: Payment follows the life cycle and nothing else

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

**Notes / assumptions:** AMB-18, AMB-19, AMB-38. This story is the basis of the state diagram and the State pattern.

---

### US-12: Hold the money before calling the biller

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

### US-13: Slow biller makes the payment Unknown, never lost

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

- **Given** the application restarts while a payment is `Unknown` with re-queries still to come, while a synchronous biller payment is `SentToBiller` past its 10-second timeout, or while an asynchronous biller payment (TopUpNet) is `SentToBiller` past its 15-minute callback wait timeout
- **When** the application starts again
- **Then** the stored re-queries still run at their due times, and any overdue `SentToBiller` payment becomes `Unknown` (never lost, never refunded); an asynchronous payment still within its callback wait window remains `SentToBiller`

**Notes / assumptions:** AMB-19, AMB-22, AMB-26, AMB-39, AMB-45. The retry delays and the timeout are configuration values.

---

### US-14: TopUpNet callback is accepted once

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

**Notes / assumptions:** AMB-22, AMB-40, AMB-41. Hard case #6.

---

### US-15: Support billers with different formats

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

**Notes / assumptions:** AMB-29, AMB-22. NetCo batch is optional and not covered here. Adding a fourth biller is covered by NFR-04.

---

### US-16: Calculate fees, including promotions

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

**Notes / assumptions:** AMB-15, AMB-9. Fee values are edited without redeploying under FR-24.

---

### US-17: Agent pays for a customer and earns commission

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

- **Given** agent `A-100` at a terminal has an available wallet balance of 500.00 EGP, and pays an electricity bill of 350.00 EGP (fee 2.50) for meter `12345678`; the customer has no PayLink account and is identified only by the meter number
- **When** ElectroCo confirms and the payment becomes `Completed`
- **Then** the hold of 352.50 EGP was taken from the agent's wallet and is captured, the agent's wallet receives a commission of 1.00 EGP (40% of 2.50) as a ledger entry of type `COMMISSION`, the commission record is `CREDITED`, and PayLink keeps 1.50 EGP of the fee

**AC-2 (failure, no commission without completion):**

- **Given** the same payment
- **When** the biller refuses and the payment becomes `Failed`, or it is `Unknown` after a timeout
- **Then** no commission is credited to the agent's wallet (it is credited only if the payment later becomes `Completed`)

**AC-3 (edge, zero fee):**

- **Given** an agent payment during a promotion where the fee is 0.00 EGP
- **When** the payment completes
- **Then** the commission is 0.00 EGP and no ledger entry is created

**Notes / assumptions:** AMB-17 (the agent's own wallet). Commission rate (40%) is configuration.

---

### US-18: Reject payments over the limits with a clear reason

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

**Notes / assumptions:** AMB-10, AMB-11, AMB-12. Rule order in the chain: BlockedAccount, AmountRange, DailyLimit, Velocity; the first failing rule gives the reason.

---

### US-19: Block an account after too many fast payments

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

**Notes / assumptions:** AMB-16. The 5, 60 s and 10 min values are configuration.

---

### US-20: Support searches a payment by reference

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

**Notes / assumptions:** AMB-30, AMB-3.

---

### US-21: Support blocks and unblocks an account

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
- **When** `S-7` unblocks the account with the reason "fraud check cleared, case 42"
- **Then** the status is `ACTIVE`, an audit log entry records who (`S-7`), when and why, and the next valid payment is accepted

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

**Notes / assumptions:** AMB-16, AMB-31.

---

### US-22: Receive Payment Notifications

| Field         | Value                        |
| ------------- | ---------------------------- |
| **Story ID**  | US-22                        |
| **Source FR** | FR-22, FR-23                 |
| **Priority**  | Must (FR-22); Should (FR-23) |
| **Module**    | Notifications                |

**Story:** As a Customer, I want to receive SMS and push notifications
when my payment is completed or fails, so that I know the result of my
payment.

**Acceptance criteria:**

**AC-1 (successful payment):**

- **Given** a customer's payment has reached the `Completed` state
- **When** the system processes the confirmed payment result
- **Then** the system queues and sends the customer an SMS and a push notification stating that the payment was completed.

**AC-2 (failed payment):**

- **Given** a customer's payment has reached the `Failed` state
- **When** the system processes the confirmed payment result
- **Then** the system queues and sends the customer an SMS and a push notification stating that the payment failed.

**AC-3 (unknown / timed-out payment):**

- **Given** a customer's payment has reached the `Unknown` state after a biller timeout
- **When** the timeout occurs
- **Then** the system queues and sends the customer a push notification stating that the payment is still being processed.

**AC-4 (notification delivery failure):**

- **Given** a notification cannot be delivered because its provider is
unavailable
- **When** the initial delivery attempt fails
- **Then** the system retries sending that notification three times
and marks it as `Undelivered` if all three retries fail, while the payment status remains unchanged (for example, `Completed`).

**Notes / assumptions:**

- The retry rule is applied to failed notifications as stated in
FR-23. The initial delivery attempt is followed by three retry
attempts.
- A notification delivery failure does not change the payment status.
For example, a payment that has completed remains `Completed` even
if its SMS cannot be delivered. This follows Hard Case 5 in the
brief.
- The story does not add a new notification channel or change the
payment lifecycle.

---

### US-24: Update Fees and Payment Limits

| Field         | Value                               |
| ------------- | ----------------------------------- |
| **Story ID**  | US-24                               |
| **Source FR** | FR-24                               |
| **Priority**  | Should                              |
| **Module**    | Fees and Commissions / Fraud Checks |

**Story:** As an Admin, I want to edit fee and payment limit values
without redeploying the application, so that business rules can be
updated without requiring a new software deployment.

**Acceptance criteria:**

**AC-1 (successful configuration update):**

- **Given** an Admin is logged in and the electricity fee is 2.50 EGP
- **When** the Admin updates the fee to 3.00 EGP with the reason "updated tariff" and saves the change
- **Then** the system saves the new value, applies 3.00 EGP to subsequent payments without redeploying (in-progress payments keep their original fee), and writes an audit record with the Admin's id, timestamp, reason, old value (2.50) and new value (3.00).

**AC-2 (invalid value or missing reason):**

- **Given** an Admin is logged in
- **When** the Admin submits a negative fee, a minimum limit greater than the maximum limit, or omits the reason
- **Then** the system answers `400`, rejects the update, and keeps the last saved configuration value.

**AC-3 (only an admin):**

- **Given** a logged-in user with role CUSTOMER, AGENT or SUPPORT
- **When** the user tries to update fees or payment limits
- **Then** the system answers `403` and nothing changes.

**Notes / assumptions:**

- The configurable values must remain consistent with the business
rules in Section 2.6 of the brief.
- This story does not introduce new fee rules or payment limits.

---

### US-25: Record Financial and Administrative Activities

| Field         | Value                                                           |
| ------------- | --------------------------------------------------------------- |
| **Story ID**  | US-25                                                           |
| **Source FR** | FR-25                                                           |
| **Priority**  | Must                                                            |
| **Module**    | Accounts and Wallet / relevant modules performing Admin actions |

**Story:** As an authorized Admin, I want every money movement and
administrative action to be recorded in an audit log, so that system
activities can be traced and reviewed.

**Acceptance criteria:**

**AC-1 (financial movement):**

- **Given** a money movement occurs in the system, such as a wallet
top-up, payment charge, hold release, refund, or agent commission
credit
- **When** the system records the financial movement
- **Then** an audit log record is created containing the movement
details, its date and time, and the responsible actor or system
process.

**AC-2 (Admin action):**

- **Given** an Admin performs an action, such as editing a fee or
payment limit or managing a biller
- **When** the system successfully applies the action
- **Then** an audit log record is created containing the Admin
responsible, the action performed, the affected item, and the date
and time.

**Notes / assumptions:**

- The audit log supports traceability and does not replace the
financial ledger.
- The ledger remains the record used to calculate wallet balances, as
required by FR-5.
- The Auditability quality target in the brief requires every money
movement to have an audit record containing who, when, and why.

---

### US-26: Generate a Daily Reconciliation Report

| Field         | Value          |
| ------------- | -------------- |
| **Story ID**  | US-26          |
| **Source FR** | FR-26          |
| **Priority**  | Should         |
| **Module**    | Reconciliation |

**Story:** As a Support Employee, I want the system to produce a daily
reconciliation report using a biller's settlement file and PayLink's
payment records, so that I can identify and review differences between
them.

**Acceptance criteria:**

**AC-1 (daily report generation):**

- **Given** a settlement file for the day is available
- **When** the system runs the daily reconciliation process
- **Then** the system compares the settlement file with PayLink's
payment records and produces a report showing any differences found.

**AC-2 (mismatch found):**

- **Given** the settlement file lists a payment as successful while
PayLink records the same payment as `Failed`
- **When** the reconciliation process compares the two records
- **Then** the system flags the difference in the reconciliation
report for Support to review and does not automatically change the
payment status.

**AC-3 (resolving Unknown payments):**

- **Given** two payments are still in `Unknown` status for the reconciled day: payment P1 appears as paid in the biller's settlement file, and payment P2 is absent from the settlement file
- **When** the daily reconciliation process runs
- **Then** P1 transitions to `Completed` (hold captured) and P2 transitions to `Failed` and then `Refunded` (hold released), with both transitions recorded in the payment history and audit log.

**Notes / assumptions:**

- The mismatch behavior follows Hard Case 7 in the brief.
- Resolving `Unknown` payments follows AMB-27; all other mismatches (such as a payment marked `Failed` in PayLink but successful in the settlement file) are only flagged for Support and move no money.
- The report is produced from the settlement file and PayLink's records; no additional report format or export feature is assumed.

---

### US-27: Request a Refund for a Completed Payment

| Field         | Value               |
| ------------- | ------------------- |
| **Story ID**  | US-27               |
| **Source FR** | FR-27               |
| **Priority**  | Could               |
| **Module**    | Accounts and Wallet |

**Story:** As a Customer, I want to request a refund for a completed
payment, so that Support can review my request and approve the refund
when appropriate.

**Acceptance criteria:**

**AC-1 (submit refund request):**

- **Given** the customer has a payment with status `Completed`
- **When** the customer submits a refund request for that payment with a reason
- **Then** the system creates a separate refund request record in `REQUESTED` status linked to the original payment and makes it available to Support for review; the original payment stays `Completed`.

**AC-2 (refund approved):**

- **Given** a refund request in `REQUESTED` status is available for review
- **When** a Support Employee approves the request with a reason (at least 5 characters)
- **Then** the refund request becomes `APPROVED`, compensating ledger entries credit the customer's available balance, the original payment remains `Completed`, and an audit record is written with who, when and why.

**AC-3 (refund rejected):**

- **Given** a refund request in `REQUESTED` status is available for review
- **When** a Support Employee rejects the request with a reason (at least 5 characters)
- **Then** the refund request becomes `REJECTED`, no ledger entry is written, and an audit record is written with who, when and why.

**AC-4 (ineligible payment or wrong role):**

- **Given** a payment is not in `Completed` status (for example `Unknown` or `Failed`), or a non-Support user attempts to approve or reject a refund request
- **When** the request is submitted
- **Then** the system answers `422` for an ineligible payment or `403` for an unauthorized role, and nothing changes.

**Notes / assumptions:**

- FR-27 concerns a refund request for a payment that has already
reached `Completed`. It is different from the automatic release of a
hold when a payment reaches `Failed`.
- **Design decision:** `Completed` remains a final state of the
original payment, as specified in Section 2.5. An approved FR-27
refund is recorded as a separate refund transaction linked to the
original completed payment, rather than adding an unlisted
transition out of `Completed`. This allows the refund capability
without violating the payment state lifecycle.
- The refund must be approved by Support before it is processed, as
required by FR-27.

---

### US-28: View Daily Totals for Each Biller

| Field         | Value          |
| ------------- | -------------- |
| **Story ID**  | US-28          |
| **Source FR** | FR-28          |
| **Priority**  | Could          |
| **Module**    | Reconciliation |

**Story:** As an Admin, I want to view daily payment totals, fees
earned, commissions paid, and failures for each biller, so that I can
monitor the daily activity and financial results of each biller.

**Acceptance criteria:**

**AC-1 (view biller totals):**

- **Given** payment, fee, commission, and failure records are
available for the selected day
- **When** the Admin requests the daily totals
- **Then** the system displays the daily payment totals, fees earned,
commissions paid, and failures for each biller.

**AC-2 (totals separated by biller):**

- **Given** records are available for more than one biller on the
selected day
- **When** the Admin views the daily totals
- **Then** the system displays each biller's figures separately and
does not combine figures from different billers.

**Notes / assumptions:**

- The report contains the four measures explicitly listed in FR-28.
- No additional dashboard, chart, export, or filtering requirements
are introduced.

---

## 5. Non-functional requirements

---

#### NFR-01: Correctness

| Field                 | Value       |
| --------------------- | ----------- |
| **NFR ID**            | NFR-01      |
| **Quality attribute** | Correctness |
| **Priority**          | Must        |

**Requirement:** PayLink never charges one payment more than once and never lets any wallet balance (available or held) go below zero, even with duplicate requests, simultaneous requests and repeated biller callbacks.

**Target (number):** **0 double charges and 0 negative balances** in **100% of the duplicate and concurrency test runs**, with each scenario below repeated **100 times**. A single double charge or negative balance in any run means the NFR fails.

The target is split into these measurable checks:

| Check                         | What is measured                                                                                              | Target                                                                                                                                                                                                                                                  |
| ----------------------------- | ------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **C1 Duplicate requests**     | Payments, holds and charges created for one idempotency key                                                   | Exactly 1 of each (0 extra) in 100 runs of: 2 sequential sends, and 50 simultaneous sends of the same request                                                                                                                                           |
| **C2 Simultaneous spending**  | Wallet with 1,000.00 EGP; 50 simultaneous payments of 50.00 plus fee 2.50 (total 52.50 each)                  | Exactly **19** payments reach Completed and 31 are Rejected; final available **2.50**, held **0.00**, BILLER_PAYABLE **950.00**, FEE_INCOME **47.50** (19 × 52.50 = 997.50); no balance below 0.00 at any moment; in 100 runs                           |
| **C3 Ledger consistency**     | Balance shown by the API versus the sum of ledger entries per bucket; sum of all ledger entries of the system | Difference **0.00 EGP** for every wallet, and whole-ledger sum **0.00 EGP**, after every test                                                                                                                                                           |
| **C4 Duplicate callbacks**    | TopUpNet "success" callback sent twice, and 10 times at once                                                  | Exactly 1 transition to Completed, 1 capture, 1 fee credit; the others are ignored and logged                                                                                                                                                           |
| **C5 Exact money arithmetic** | Money types and rounding                                                                                      | 0 floating-point fields in money code; 100% of test vectors pass (for example 0.10 + 0.20 = 0.30 exactly; 1.5% of 333.33 = 4.99995, which rounds half-up to 5.00)                                                                                       |
| **C6 Life cycle**             | Allowed payment transitions                                                                                   | Of the 64 pairs of the 8 states, only the 9 transitions of brief section 2.5 are accepted and the other **55** are refused; an Unknown payment with no biller answer for 24 simulated hours is still Unknown with its hold intact (0 automatic refunds) |

**Measurement method:**

- **Test or tool:** Unit 5 integration tests with a concurrency harness (parallel threads/executors), run against the **real database engine** started as a service container, not an in-memory fake. A shared test helper runs two SQL invariants after each test: (a) per wallet, balance from API equals the sum of its entries per bucket; (b) the sum of all ledger entries is 0.00. A static check (ArchUnit or lint rule) fails the build if a `float` or `double` type is used for money.
- **Scenario:** C1 to C6 as described in the table. In C2 the velocity rule is set high by test configuration, so that only the funds check is tested (otherwise 50 payments in 60 seconds would trigger the velocity block). The mock billers answer "paid" immediately; in C4 the mock TopUpNet is told to send duplicate callbacks.
- **Where it runs:** CI pipeline. One run of each scenario on every push; the 100-run loops in the CI job on `main` and before the `final` tag (so the push pipeline stays fast).
- **Pass condition:** every assertion passes in every run, both SQL invariants hold after every test, and the static check finds 0 floating-point money fields. Any double charge, negative balance, non-zero difference or extra transition fails the NFR.

**Related stories / hard cases:** US-04a and US-04b (top-up idempotency), US-05a and US-05b (ledger), US-10 (idempotency key), US-11 (life cycle), US-12 (holds), US-14 (duplicate callbacks), US-16 (fee rounding); hard cases #1, #4, #6 (and #2 and #3, which check that the hold stays or is released). Decisions: AMB-5 to AMB-9, AMB-19, AMB-21.

---

#### NFR-02: Performance (busiest day of the month)

| Field | Value |
|---|---|
| **NFR ID** | NFR-02 |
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

**Related stories / hard cases:** US-09, US-10, US-12, hard cases #1 and #4, NFR Correctness (NFR-01), AMB-7 (stored balance cache), AMB-42, AMB-43, AMB-44.

---

#### NFR-03: Resilience (one biller down, others keep working)

| Field                 | Value      |
| --------------------- | ---------- |
| **NFR ID**            | NFR-03     |
| **Quality attribute** | Resilience |
| **Priority**          | Must       |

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

**Related stories / hard cases:** US-13, US-12, hard case #2 (timeout) and #3 (refusal), US-15 (different billers), NFR-04 (Modifiability), AMB-45.

---

#### NFR-04: Modifiability (adding a biller)

| Field                 | Value         |
| --------------------- | ------------- |
| **NFR ID**            | NFR-04        |
| **Quality attribute** | Modifiability |
| **Priority**          | Must          |

**Requirement:** Adding a new biller, or changing an existing biller's API, changes only the Biller Integration module and configuration, and no other module.

**Target (number):**

- **0** modified files in the other 7 modules (Accounts and Wallet, Biller Catalog, Payment Processing, Fees and Commissions, Notifications, Fraud Checks, Reconciliation)
- **0** compile-time references from any class outside the Biller Integration module to a concrete adapter class (such as `ElectroCoAdapter`)
- **0** failing existing tests after the change
- Allowed changed paths only: `src/main/java/com/paylink/billers/**`, `src/test/java/com/paylink/billers/**`, `src/main/resources/application*.yml` (or `.properties`), at most 1 new Flyway seed migration for the catalog row, and `mock-billers/**`

**Measurement method:**

- **Test or tool:** (1) a CI script that applies a prepared patch adding a dummy biller `DummyCo` (one adapter class, one config block, one mock server) and runs `git diff --name-only`; (2) an ArchUnit test for the dependency rule; (3) an integration test paying a bill through `DummyCo`
- **Scenario:** add `DummyCo` from a clean `main`, run the full test suite, then run the path check. In Phase 2 the same check is run for the ElectroCo API v2 change (new field names, amounts in piasters, signed requests)
- **Where it runs:** CI pipeline on every pull request (script and ArchUnit), plus locally with `./mvnw test`
- **Pass condition:** every changed file matches the allowed paths, the ArchUnit rule has 0 violations, the `DummyCo` payment ends `Completed`, and all other tests stay green

**Related stories / hard cases:** US-15, FR-15, hard case #8 (new biller), Phase 2 ElectroCo v2 change.

---

#### NFR-05: Auditability

| Field                 | Value        |
| --------------------- | ------------ |
| **NFR ID**            | NFR-05       |
| **Quality attribute** | Auditability |
| **Priority**          | Must         |

**Requirement:** Every money movement, and every admin, support or automatic action that changes accounts, configuration or payments, is permanently recorded with who did it, when and why, and the record cannot be changed afterwards.

**Target (number):** **100% of money movements and privileged actions have a complete audit record** (0 missing, 0 incomplete), and **0 audit records can be updated or deleted**.

The target is split into these measurable checks:

| Check                     | What is measured                                                                                                                                                                                                                                                                           | Target                                                                                                                       |
| ------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ---------------------------------------------------------------------------------------------------------------------------- |
| **A1 Money movements**    | Ledger entries with no linked audit record, counted after every payment scenario and after the full test suite                                                                                                                                                                             | **0 of N** entries without a record (100% coverage)                                                                          |
| **A2 Privileged actions** | The 15 actions: create / edit / disable biller (3); create / edit / disable service (3); change fee value; change limit value; upgrade verification level; block account; unblock account; approve refund; reject refund; create agent account; automatic velocity block                   | Each action produces **exactly 1** audit record (15 of 15)                                                                   |
| **A3 Field completeness** | Fields **who** (account id and role, or `SYSTEM` plus component), **when** (UTC timestamp in milliseconds), **why** (reason code; free text of at least 5 characters for manual actions), **what** (action, entity type, entity id, and before and after values for configuration changes) | **100%** of audit records have every field filled; 0 incomplete                                                              |
| **A4 Immutability**       | Attempts to update and to delete an audit record, through the application and with the application's database user                                                                                                                                                                         | **2 of 2** attempts refused; 0 successful changes                                                                            |
| **A5 Atomicity**          | A fault injected after the ledger entry is written but before commit                                                                                                                                                                                                                       | In 100 runs: 0 ledger entries without an audit record and 0 audit records without a ledger entry (both rolled back together) |
| **A6 Traceability**       | For each of the 8 hard cases, rebuild who, when and why of every money movement from the audit log and ledger alone                                                                                                                                                                        | **8 of 8** scenarios fully reconstructed                                                                                     |

**Measurement method:**

- **Test or tool:** integration tests with the team's test framework against the real database, plus SQL checks run by a shared test helper (for example `SELECT count(*) FROM ledger_entries le LEFT JOIN audit_log a ON a.ledger_entry_id = le.id WHERE a.id IS NULL` must return 0). The immutability test connects as the application's database user and tries `UPDATE` and `DELETE` on the audit table. A table-driven test calls each of the 15 actions once and counts the new audit records.
- **Scenario:** run each of the 15 actions once; run the 8 hard-case scenarios of brief section 2.7 (duplicate payment, ElectroCo timeout, AquaCo refusal, simultaneous payments, SMS provider down, duplicate callback, settlement difference, new biller); run the fault-injection test A5 100 times.
- **Where it runs:** CI pipeline on every push (A1 to A4 and A6); the 100-run loop for A5 in the CI job on `main` and before the `final` tag.
- **Pass condition:** every count equals its target (0 missing, 0 incomplete, 15 of 15, 2 of 2, 8 of 8) and the A5 loop has 0 mismatches. One missing or editable record fails the NFR.

**Related stories / hard cases:** US-02 (verification upgrade), US-05a (ledger), US-06a and US-06b (catalog admin), US-20 (support history), US-21 (block and unblock), US-24 (fee and limit edits), US-25 (audit log), US-27 (refund approval); all 8 hard cases, in particular #3 (refusal and refund) and #7 (reconciliation difference). Decision: AMB-25.

---

#### NFR-06: Testability (Domain Logic Test Coverage)

| Field                 | Value       |
| --------------------- | ----------- |
| **NFR ID**            | NFR-06      |
| **Quality attribute** | Testability |
| **Priority**          | Must        |

**Requirement:** The PayLink system provides automated tests for its Domain Logic (payment processing rules, wallet balance and money-movement rules, fees and commissions, payment status handling, and refund rules) and maintains high line coverage measured automatically in CI.

**Target (number):** At least **70% line coverage** on Domain Logic (`Line Coverage = (Executed lines / Total coverable lines) × 100`). Infrastructure code, external service adapters, and presentation/API layers are excluded from this specific threshold.

**Measurement method:**

- **Test or tool:** The team's automated test runner and code-coverage tool (for example JaCoCo) configured to report line coverage on the Domain Logic packages.
- **Scenario:** Execute the full automated unit and domain test suite on every code change.
- **Where it runs:** CI pipeline on every push and pull request (implemented and enforced in Phase 2).
- **Pass condition:** The CI pipeline generates the coverage report automatically and Domain Logic line coverage is **70% or higher**; any drop below 70% fails the check.

**Related stories / hard cases:** All core domain stories (US-05a, US-05b, US-10 to US-19, US-27); supports NFR-01 (Correctness).

---

## 6. Questions asked by the AI and ambiguities found, with decisions

The brief is precise on money rules but leaves gaps. Each row is one question, the decision we made. Wherever a value below is a number, it goes into configuration, not code (brief section 2.6).

### 6.1 Accounts, access and wallet

| ID        | Question / ambiguity                                                                                                         | Decision                                                                                                                                                                                                                                                                                                                                                                                                                             | Status / affects                      |
| --------- | ---------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------- |
| **AMB-1** | How does a customer register, and what identifies them? FR-1 only says "register".                                           | A customer registers with full name, an Egyptian mobile number (11 digits starting 010, 011, 012 or 015) and a password (at least 8 characters, with a letter and a digit). The phone number is unique and is the login name. Email is optional. No real OTP or identity document in Phase 1. The password is stored only as a salted hash. A new customer gets level **BASIC** and one empty wallet in EGP.                         | Decided. US-01                        |
| **AMB-2** | How is a customer upgraded to *verified* (FR-2), and by whom?                                                                | An **admin** performs the upgrade after a simulated identity check (no documents are uploaded). It is recorded in the audit log with a reason. Downgrading is not required in Phase 1. A customer self-service request flow is a possible later extension.                                                                                                                                                                           | Decided. US-02                        |
| **AMB-3** | Which roles exist, and where do accounts other than customers come from?                                                     | Four roles: CUSTOMER, AGENT, SUPPORT, ADMIN. Only customers self-register. Agents are created by an admin. Admin and support accounts are seeded by configuration or migration. Every API call is authorised by role.                                                                                                                                                                                                                | Decided (US-01, 02, 06, 20, 21)       |
| **AMB-4** | Login and authentication are step 1 of the payment (section 2.2) but are not in any FR.                                      | Login with phone number and password returns a token that identifies the account and role. MFA and password reset are out of scope. Login is treated as supporting infrastructure, not as a separate user story.                                                                                                                                                                                                                     | Decided. No need for extra story      |
| **AMB-5** | How can one ledger give both an *available* and a *held* balance (FR-3, FR-5)?                                               | Every ledger entry has a **bucket** (AVAILABLE or HELD) and a signed amount (credit +, debit −). Available balance is the sum of the wallet's AVAILABLE entries; held balance is the sum of its HELD entries. A hold creates two entries (AVAILABLE −X, HELD +X); a release reverses them; a capture removes X from HELD and credits the biller payable and fee income. Neither bucket may become negative.                          | Decided in stories; diagrams to match |
| **AMB-6** | Is the ledger append-only? What about corrections and the other side of each movement?                                       | Entries are **never updated or deleted**; a mistake is fixed by a compensating entry that references the original. All entries of one operation commit together in one database transaction and have the same transaction id. Entries of one operation add up to 0.00 across wallets, using system wallets (EXTERNAL_FUNDS, BILLER_PAYABLE per biller, FEE_INCOME), so the sum of the whole ledger is always 0.00.                   | Decided (US-05a, US-27)               |
| **AMB-7** | FR-5 says balances are computed from the ledger, but summing at 100 payments per second may be slow. May we store a balance? | The ledger is the only source of truth. A stored balance may exist only as a **derived cache**, updated in the same transaction as the ledger insert and never written on its own; an automated check compares it with the ledger sum. Whether to build the cache is a Phase 2 decision.                                                                                                                                             | Decided                               |
| **AMB-8** | What are the top-up rules (FR-4)?                                                                                            | Amount from 5.00 to 10,000.00 EGP per top-up (same bounds as a payment); no fee; no commission. The card is simulated: the fake gateway approves or declines, and no card number is stored beyond the last 4 digits. **Agent cash top-up:** the agent's wallet is debited and the customer's wallet is credited by the same amount in one transaction; the agent needs enough available balance. Top-ups require an idempotency key. | Decided. US-04                        |
| **AMB-9** | Money representation and rounding?                                                                                           | EGP only, exact decimal with 2 places (never floating point). Rounding is **half-up** to 2 decimals. Inside PayLink an amount is always in pounds; the Phase 2 ElectroCo v2 piaster format (1 EGP = 100 piasters) is converted only inside the ElectroCo adapter.                                                                                                                                                                    | Decided                               |

### 6.2 Limits, fees and fraud rules

| ID         | Question / ambiguity                                                                             | Decision                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       | Status / affects     |
| ---------- | ------------------------------------------------------------------------------------------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------------------- |
| **AMB-10** | What is "a day" for the daily limit?                                                             | The calendar day in Egypt time (Africa/Cairo, 00:00:00 to 23:59:59). Timestamps are stored in UTC and converted for this rule. It is not a rolling 24 hours.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                   | Decided              |
| **AMB-11** | What counts toward the daily limit? Does it include the fee?                                     | The sum of the **bill amounts, without the fee,** of the account's payments of that day that are FundsHeld, SentToBiller, Unknown or Completed. Rejected, Failed and Refunded payments do not count, so the limit is freed once the money is back. A payment is allowed when *daily total + new amount ≤ limit* (exactly 5,000.00 is allowed for BASIC).                                                                                                                                                                                                                                                                                                       | Decided (US-18)      |
| **AMB-12** | How do the single-payment limits (5 to 10,000 EGP) and the daily limit interact?                 | Both apply and the stricter one wins; a BASIC account therefore can never pay more than 5,000.00 in one payment. The rejection reason names the rule broken (for example `AMOUNT_ABOVE_MAXIMUM`, `DAILY_LIMIT_EXCEEDED`).                                                                                                                                                                                                                                                                                                                                                                                                                                      | Decided              |
| **AMB-13** | May a customer pay part of a bill, or choose the amount? AquaCo rejects payments above the bill. | For billers with an inquiry (ElectroCo, AquaCo) the payment amount **equals the amount due** from the inquiry; partial and over-payments are not supported. Only services with a customer-entered amount (TopUpNet) let the customer choose, within 5.00 to 10,000.00. A bill below 5.00 or above 10,000.00 cannot be paid and is rejected with a reason.                                                                                                                                                                                                                                                                                                      | Decided              |
| **AMB-14** | What exactly is held, and what happens to the fee if the payment fails?                          | The hold is **amount + fee** (352.50 in the brief's example), and the wallet must cover the whole total. The fee is credited to PayLink only when the payment is Completed. If the payment is Failed, the whole hold, fee included, returns to the customer.                                                                                                                                                                                                                                                                                                                                                                                                   | Decided              |
| **AMB-15** | Edge cases in the fee rules (section 2.6)?                                                       | Electricity and water: fixed 2.50. Mobile top-up: 1.5% of the amount, rounded half-up to 2 decimals, then at least 1.00. Internet: a **flat** fee by band, not cumulative: 2.00 for amounts up to and including 200.00, 4.00 above 200.00. Promotion: fee 0.00 for one chosen biller (all its services) between a configurable start and end date, both days inclusive, Egypt time. Commission is 40% of the fee **actually charged**, rounded half-up, so it is 0.00 during a promotion. The payment stores its amount and fee when created and they never change afterwards.The fee is always recomputed on the server; a fee sent by the client is ignored. | Decided (US-16, 17); |
| **AMB-16** | Details of the velocity rule (more than 5 payments in 60 seconds)?                               | A sliding 60-second window per account counts every payment request that passed validation (including ones later Rejected, but not idempotent replays). The **6th** within 60 seconds is Rejected (`VELOCITY_EXCEEDED`) and the account's payments are blocked for 10 minutes. Attempts during the block are Rejected and do not extend it. Login, balance and top-up stay available. A support **unblock** clears both a manual and a velocity block. A manual block (FR-21) has no expiry.                                                                                                                                                                   | Decided (US-19, 21)  |
| **AMB-17** | Agent payments (FR-17): whose wallet pays, which limits, which commission?                       | The agent pays from the **agent's own wallet** (the agent collects cash from the customer, amount plus fee). The customer is identified only by the biller reference (meter or phone number); no PayLink account is needed. Agent accounts are treated as VERIFIED (30,000 EGP per day), and all fraud rules apply to the agent's account. The 40% commission goes to the agent's wallet when the payment completes.                                                                                                                                                                                                                                           | Decided (US-17)      |

### 6.3 Payment life cycle, idempotency and billers

| ID         | Question / ambiguity                                                                                                               | Decision                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           | Status / affects       |
| ---------- | ---------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------- |
| **AMB-18** | Is a Payment record created when a payment is Rejected? Is *Failed → Refunded* automatic?                                          | Yes to both. A payment that reaches fraud checks gets a record, so Rejected has history for support; a request that fails basic validation (malformed, missing field) creates no payment. *Failed → Refunded* is automatic and immediate: the hold is released through ledger entries, and both transitions are saved in the payment history. A Rejected payment never had a hold, so nothing is refunded.                                                                                                                                                                                                                                                                                                                         | Decided (US-18, 27)    |
| **AMB-19** | What happens to money while a payment is Unknown, and when are the retries?                                                        | The hold stays; it counts toward the daily limit and the customer cannot spend it. Re-queries happen **1, 5 and 15 minutes after the payment became Unknown** (measured from that moment). After that it waits for reconciliation. There is **no automatic expiry and no automatic refund on timeout**: it leaves Unknown only by biller confirmation or settlement-file match (Completed), or by biller refusal, "no payment found", or absence from the biller's daily settlement file during reconciliation (Failed, then Refunded; see AMB-27). Any Unknown payment that cannot be reconciled (for example if the biller's settlement file is missing) is flagged on the support report.                                       | Decided (US-13, US-26) |
| **AMB-20** | FR-27 lets a customer ask for a refund of a *completed* payment, but section 2.5 says Completed is final.                          | The payment stays **Completed** forever. A refund is a separate *refund request* record (requested, approved or rejected by support). If approved, the money moves back through compensating ledger entries. The payment state diagram has no transition out of Completed. FR-27 is *Could*, and recovering money from the biller is out of scope.                                                                                                                                                                                                                                                                                                                                                                                 | Decided (US-27)        |
| **AMB-21** | Rules of the idempotency key (FR-10, hard case 1)?                                                                                 | The client generates a unique key (for example a UUID) and sends it in the `Idempotency-Key` header on every money-moving request (pay, top-up). Keys belong to the authenticated account and are kept 24 hours (configurable) with a hash of the request. Same key and same request: the original result is returned and nothing runs again. Same key with a *different* request: error, nothing runs. Same key while the first request is still running: the current state of the **same** payment is returned, never a second payment.                                                                                                                                                                                          | Decided for top-ups    |
| **AMB-22** | TopUpNet answers "accepted" and calls back minutes later. What is the 10-second timeout there, and what if two callbacks disagree? | The 10 s timeout applies to the initial "accepted" reply (no reply means Unknown). After "accepted" the payment stays SentToBiller; if no callback arrives within a configurable wait (default 15 minutes) it becomes Unknown and follows AMB-19. A repeated callback with the same result is ignored and logged (hard case 6). A callback that **contradicts** an earlier one is ignored, logged, and flagged for support.                                                                                                                                                                                                                                                                                                        | Decided (US-15, US-14) |
| **AMB-23** | Is NetCo (daily batch CSV) in scope?                                                                                               | No. It is optional in FR-15 and is deferred. If added later, a NetCo payment stays SentToBiller until the next morning's result file; the 10-second timeout does not apply to batch billers.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       | Decided                |
| **AMB-24** | How far can an admin change the catalog (FR-6)?                                                                                    | There is **no deletion**, only disabling, because payments refer to billers. A biller can only be created if its integration adapter already exists in the code (the adapter key must be known), so a catalog row alone never creates a working biller; this keeps "add a biller = new integration + configuration". Each service defines its input fields (name, label, type, pattern), whether it has an inquiry, whether the amount comes from the inquiry or the customer, and its min and max (which can only narrow the global 5.00 to 10,000.00). Edits apply to payments started afterwards. Disabling stops new inquiries and payments; payments already in progress still receive callbacks, retries and reconciliation. | Decided. US-06, US-07  |

### 6.4 Notifications, reconciliation, audit and process

| ID         | Question / ambiguity                                                                        | Decision                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | Status / affects       |
| ---------- | ------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ---------------------- |
| **AMB-25** | What do "who, when and why" mean in the audit log (FR-25), including for automatic actions? | **Who:** account id and role, or `SYSTEM` plus the component name (for example `ElectroCoAdapter`, `RetryScheduler`) for automatic actions. **When:** UTC timestamp in milliseconds. **Why:** a reason code from a fixed list, plus free text that is mandatory for manual admin and support actions. **What:** the action, the entity and its id, and before and after values for configuration changes. The audit record is written in the same transaction as the action. Audit records are append-only. All ledger entries and these actions are audited: create, edit and disable biller or service; change fee or limit values; upgrade verification; block and unblock; approve or reject refund; create agent; automatic velocity block. | Decided; US-25, NFR-05 |
| **AMB-26** | Which events notify the customer, on which channel, and with what retry (FR-22, 23)?        | Completed and Failed: SMS and push. Unknown: push only, saying the payment is being processed (hard case 2); the API response says the same. A failed message is retried 3 times (default after 1, 5 and 15 minutes, configurable), then marked *undelivered*. A failing channel never blocks the payment (hard case 5). Templates are English in Phase 1, stored by key and language so Arabic can be added.                                                                                                                                                                                                                                                                                                                                    | Decided (US-22)        |
| **AMB-27** | Reconciliation (FR-26): when does it run, and what may it change?                           | It runs nightly (default 02:00 Africa/Cairo) for the previous day, matching on the PayLink payment reference. Differences are flagged in a report: missing at biller, missing at PayLink, status mismatch (for example the file lists a payment PayLink has as Failed, hard case 7), amount mismatch. It **changes no money** except for payments in Unknown: listed in the file means Completed; not listed means Failed, then the automatic refund. Every other difference only goes to support. Each biller adapter parses its own file format into one common format.                                                                                                                                                                        | Decided (US-26)        |
| **AMB-28** | What personal data may be stored and logged (regulator, course rule)?                       | Passwords only as hashes; card numbers never stored beyond the last 4 digits; phone numbers masked in logs (for example `010****5678`); only fake data in tests and in the repository; ledger and audit records are never deleted.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               | Decided                |

### 6.5 Additional questions raised by team members

| ID         | Question / ambiguity                                                                                                                                       | Decision                                                                                                                                                                                                                                                                                                                                                                                                                                                       | Status / affects      |
| ---------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------- |
| **AMB-29** | How does AquaCo send XML errors?                                                                                                                           | Each error code is mapped inside the AquaCo adapter to REFUSED with a PayLink reason code. No XML or AquaCo-specific code is exposed outside the adapter. The payment becomes Failed and then Refunded (AMB-18).                                                                                                                                                                                                                                               | Decided. US-15        |
| **AMB-30** | What is the format of the payment reference number? | `PL-YYYYMMDD-NNNNNN` (for example `PL-20261124-000123`, where `NNNNNN` is a 6-digit sequence). PayLink generates the reference, sends it to the biller, and Support searches using the exact reference number. | Decided. US-20 |
| **AMB-31** | What happens if an account is blocked while a payment is in progress?                                                                                      | The payment that has already started continues until it reaches its final state. The block only rejects new payments.                                                                                                                                                                                                                                                                                                                                          | Decided. US-21        |
| AMB-32     | The Overview says the amount equals the amount due (AMB-13). Does the pay request carry the amount, and does PayLink ask the biller again at payment time? | The pay request carries the amount shown at inquiry. PayLink does **not** re-inquire. If the bill changed, the biller refuses (AquaCo rejects amounts above the bill), the payment becomes `Failed` and is refunded. A stored inquiry id is a possible later improvement.                                                                                                                                                                                      | Decided               |
| AMB-33     | What does an inquiry create or count?                                                                                                                      | An inquiry is read-only: no payment record, no hold, no idempotency key, not counted by the velocity rule or the daily limit. It returns `payable = false` with a reason when the bill is outside 5.00 to 10,000.00.                                                                                                                                                                                                                                           | Decided. US-08        |
| AMB-34     | What happens when the biller fails during an inquiry?                                                                                                      | The same 10 s timeout applies. The answer is `503 BILLER_UNAVAILABLE`, no payment is created (no money moved, so there is nothing to make `Unknown`).                                                                                                                                                                                                                                                                                                          | Decided. US-08        |
| AMB-35     | Which HTTP answers does "pay" return?                                                                                                                      | `200` for `Completed` and for `Failed` / `Refunded` (since `Failed` transitions immediately to `Refunded`, returning status `Refunded` with the failure reason); `202` for `SentToBiller` and `Unknown` ("being processed"); `422` for `Rejected` with a reason code; `400` for invalid input; `401` or `403` for authentication or role; `409` for a reused key.                                                                                              | Decided.US-09         |
| AMB-36     | Rules for the idempotency header (the Overview says "error" without a code)                                                                                | The header is required on pay and top-up, 8 to 64 characters (a UUID is recommended); missing gives `400 IDEMPOTENCY_KEY_REQUIRED`; same key with a different request gives `409 IDEMPOTENCY_KEY_REUSED`. A request is "the same" when the hash of the operation/endpoint, request parameters (service and input fields for payments, or target customer phone for agent top-ups), and amount is equal. After 24 hours the key can be used again as a new key. | Decided.US-04, US-10  |
| AMB-37     | Two identical first-time requests with one key arrive at the same moment                                                                                   | A unique constraint on (account, key) lets exactly one create the payment; the other returns the same payment's current state.                                                                                                                                                                                                                                                                                                                                 | Decided. US-10        |
| AMB-38     | A biller answer arrives after the payment is `Completed`, `Failed`, `Refunded` or `Rejected` (late callback, retry result, settlement file)                | The answer is ignored, logged and flagged for support, and no money moves. Settlement-file differences go to the reconciliation report (AMB-27).                                                                                                                                                                                                                                                                                                               | Decided.              |
| AMB-39     | Do retries survive a restart? Does an answer of "still processing" count as an attempt?                                                                    | Re-queries are stored in the database with a due time and survive a restart. Every attempt counts, whatever the answer; after the third, the payment waits for reconciliation. At start-up, a synchronous biller payment found in `SentToBiller` past the 10 s timeout, or an asynchronous biller payment (TopUpNet) past its 15 min callback wait timeout, becomes `Unknown`.                                                                                 | Decided. US-13, US-14 |
| AMB-40     | How is the TopUpNet callback protected?                                                                                                                    | The callback endpoint needs a shared secret in a header, read from an environment variable (never committed). A wrong or missing secret gives `401`; an unknown reference gives `404`; both are logged and change nothing.                                                                                                                                                                                                                                     | Decided.              |
| **AMB-41** | Which reference goes to the biller? | The PayLink payment reference (`PL-YYYYMMDD-NNNNNN`, see AMB-30) is sent unchanged to every biller on payment and on re-query. It is also the reconciliation key (AMB-27). | Decided. US-13, US-26 |
| AMB-42     | How can the load test reach 100 payments/s when the velocity rule allows only 5 payments per 60 s per account?                                             | The test needs at least 1,200 pre-funded accounts (6,000 payments divided by 5) with small amounts (50.00) so the daily limit is not reached either.                                                                                                                                                                                                                                                                                                           | Decided. NFR-03       |
| AMB-43     | What does "100 payments per second sustained for 1 minute" measure?                                                                                        | The arrival rate of `POST /payments` (inquiries are not counted), 6,000 requests in 60 s, with no dropped requests and the success and latency targets of NFR-03.                                                                                                                                                                                                                                                                                              | Decided. NFR-03       |
| AMB-44     | The brief gives no latency target.                                                                                                                         | Proposed: p95 at most 1.5 s for ElectroCo and for the TopUpNet "accepted" reply (the contract says under 1 s plus 0.5 s for PayLink), and at most 5 s for AquaCo (2 to 4 s plus 1 s).                                                                                                                                                                                                                                                                          | Decided.              |
| AMB-45     | During an outage, may PayLink reject payments early (for example with a circuit breaker)?                                                                  | Phase 1 adds **no** new rejection reason or transition, because section 2.5 is complete: payments to a down biller follow the normal states (timeout, then `Unknown`). Isolation is done with separate timeouts and concurrency limits per biller. A circuit breaker may only protect resources, never change a payment's state.                                                                                                                               | Decided.              |

### 6.6 Summary

45 questions are recorded (AMB-1 to AMB-45) and every one has a decision