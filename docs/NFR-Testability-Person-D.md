# PayLink – Non-Functional Requirement
## Person D Deliverable: Testability

### NFR-TEST-01 – Domain Logic Test Coverage

| Field | Description |
|---|---|
| **NFR ID** | NFR-TEST-01 |
| **Category** | Testability |
| **Priority** | Must |
| **Related Quality Target** | At least 70% line coverage on Domain Logic |
| **Verification Method** | Automated tests and a coverage report generated in the CI pipeline |

### Requirement

The PayLink system shall provide automated tests for its Domain Logic and maintain at least **70% line coverage**. The coverage percentage shall be measured automatically and reported as part of the Continuous Integration (CI) pipeline.

### Measurement

Line coverage is calculated as:

`Line Coverage = (Number of executed lines / Total coverable lines) × 100`

The measurement applies to the Domain Logic code, which contains the core business rules. Examples include payment processing rules, wallet balance and money-movement rules, fees and commissions, payment status handling, and refund rules.

It does not mean that 70% of every file or the entire project must be covered. Infrastructure code, external service adapters, and presentation/API layers are not the target of this specific coverage requirement.

### Acceptance Criteria

- Automated tests are included for the Domain Logic.
- The CI pipeline runs the automated tests and generates a line-coverage report.
- The reported Domain Logic line coverage is **70% or higher**.
- If coverage is below 70%, the requirement is not met and the team must add or improve tests.

### Rationale

Testing the Domain Logic helps the team detect defects in important business rules before changes are integrated. Measuring coverage in CI makes the result repeatable and visible to the team instead of relying on a manual estimate.

### Scope Note

This requirement defines the testability target for Phase 1. The actual test suite, coverage configuration, and evidence that the target has been achieved will be implemented and demonstrated during development.

---

**Source:** PayLink project brief – Quality Targets (Testability): at least 70% line coverage on Domain Logic, measured in CI.

**Owner:** Person D – Design & Documentation Lead
