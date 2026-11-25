# Non-Functional Requirements: Person A (Correctness and Auditability)

**Author:** Student A, Requirements and Product lead

The brief asks for at least 6 measurable NFRs in Phase 1. Person A owns two of them.

---

## NFR-01: Correctness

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

- **Test or tool:** the team's unit and integration test framework (JUnit, xUnit, Jest or pytest, depending on the declared stack) with a concurrency harness (threads or parallel async calls), run against the **real database engine** started as a service container, not an in-memory fake. A shared test helper runs two SQL invariants after each test: (a) per wallet, balance from API equals the sum of its entries per bucket; (b) the sum of all ledger entries is 0.00. A static check (lint rule or search) fails the build if a float or double type is used for money.
- **Scenario:** C1 to C6 as described in the table. In C2 the velocity rule is set high by test configuration, so that only the funds check is tested (otherwise 50 payments in 60 seconds would trigger the velocity block). The mock billers answer "paid" immediately; in C4 the mock TopUpNet is told to send duplicate callbacks.
- **Where it runs:** CI pipeline. One run of each scenario on every push; the 100-run loops in the CI job on `main` and before the `final` tag (so the push pipeline stays fast).
- **Pass condition:** every assertion passes in every run, both SQL invariants hold after every test, and the static check finds 0 floating-point money fields. Any double charge, negative balance, non-zero difference or extra transition fails the NFR.

**Related stories / hard cases:** US-04a and US-04b (top-up idempotency), US-05a and US-05b (ledger), US-10 (idempotency key), US-11 (life cycle), US-12 (holds), US-14 (duplicate callbacks), US-16 (fee rounding); hard cases #1, #4, #6 (and #2 and #3, which check that the hold stays or is released). Decisions: AMB-5 to AMB-9, AMB-19, AMB-21.

---

## NFR-02: Auditability

| Field                 | Value        |
| --------------------- | ------------ |
| **NFR ID**            | NFR-02       |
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

**Related stories / hard cases:** **:** US-02 (verification upgrade), US-05a (ledger), US-06a and US-06b (catalog admin), US-20 (support history), US-21 (block and unblock), US-24 (fee and limit edits), US-25 (audit log), US-27 (refund approval); all 8 hard cases, in particular #3 (refusal and refund) and #7 (reconciliation difference). Decision: AMB-25.
