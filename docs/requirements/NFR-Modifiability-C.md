# Non-functional requirement (Modifiability)

## NFR-05: Modifiability (adding a biller)

| Field | Value |
|---|---|
| **NFR ID** | NFR-05 (proposed; Person A renumbers when merging) |
| **Quality attribute** | Modifiability |
| **Priority** | Must |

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
