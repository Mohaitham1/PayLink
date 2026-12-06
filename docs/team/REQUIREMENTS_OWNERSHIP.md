# Requirement Ownership and Shared Work Backlog

Use this matrix alongside the official Phase 2 allocation. It closes the cross-cutting gaps that do not belong to one implementation module. If the official allocation names a different owner, keep the official owner and use this document only for shared coordination.

## Existing four-person module allocation

| Teammate | Primary responsibility |
|---|---|
| Person 1 | Accounts & Wallet; Fees & Commissions; concurrent wallet payments / no negative balance |
| Person 2 | Biller Catalog; Biller Integration; biller timeout/refusal/new-biller/callback integration cases |
| Person 3 | Payment Processing; Fraud Checks; duplicate payment and performance-test coordination |
| Person 4 | Notifications; Reconciliation; Docker Compose/deployment coordination and settlement/notification hard cases |

## Work that was not clearly assigned in the module split

| Work / requirement | Recommended owner | Required collaboration | Notes |
|---|---|---|---|
| Shared audit infrastructure | Shared foundation is provided in `com.paylink.shared.audit` | Every module owner | Each module must call `AuditLogService` inside its own transaction; service is not automatically wired into every operation |
| Login and token issuance | P4 (Integration Lead) owns shared login/token endpoints and role policy | P1 owns customer/agent registration and credential lookup | `TokenService` and `PasswordService` exist; login API, credential lookup, config-seeded ADMIN/SUPPORT accounts, refresh-token endpoint/rotation, and auth tests are still unimplemented. Resolve the Phase 1 phone-login vs `AGENTS.terminal_id` mismatch first |
| Role matrix and endpoint protection | P4 (Integration Lead) defines shared policy; each module owner applies annotations | All owners | Use the four Phase 1 roles CUSTOMER, AGENT, SUPPORT, and ADMIN; protect every private endpoint |
| FR-20 payment lookup by reference and payment history | P3 | P4 for reconciliation/support visibility; P1 for customer ownership checks | Keep lookup/read access rules explicit; don't expose another customer's payment |
| FR-21 support block/unblock | P1 owns account state | P3 for fraud-triggered blocks; P4 (Integration Lead) for SUPPORT authorization | Use `ACCOUNT_BLOCKS`; audit both block and unblock |
| FR-24 runtime fee/limit configuration | P1 owns fee/commission config; limits remain Accounts owner | P3 consumes approved fee quote; P4 (Integration Lead) reviews admin authorization | Changes must take effect without redeploy; audit each config change |
| FR-27 refund request and support approval | P1 owns wallet/ledger refund movement; P3 owns payment state/refund lifecycle | P4 notifications; Support role policy from P4 (Integration Lead) | Keep request, approval, and actual refund as distinct states; enforce one refund per eligible payment |
| FR-28 daily totals/reporting | P4 | P1 supplies wallet/fee/commission facts; P3 supplies payment/failure facts | Define source-of-truth query and cutoff/timezone before coding |
| CI workflow, branch protection, integration gate | P4 (Integration Lead) | All owners | CI runs Maven verification, uploads JaCoCo, builds/starts Compose, and checks health/OpenAPI/RabbitMQ; add module-level coverage gates and mock-biller tests as modules land. Never make deployment secrets mandatory for pull-request verification |
| Docker Compose / local deployment and RabbitMQ topology | P4 (Integration Lead) coordinates | All owners provide mock-biller, broker, and app requirements | Compose must start DB, initialize app DB login/schema, then app; add mock billers as P2 supplies them |
| Performance test (100 payments/s for 60 seconds) | P3 coordinates | P1 supplies concurrency-safe wallet flow; P2 supplies mock billers; P4 provides test environment | Use the Phase 1 ambiguity decision: load is measured on payment creation and requires a sufficient pool of pre-funded accounts |
| Event bus / message broker and event-consumer reliability | P4 (Integration Lead) owns RabbitMQ; P1/P3 publish their domain events | All event producers/consumers agree versioned payloads and idempotency |
| Resilience and biller isolation tests | P2 + P3 | P4 for environment; P1 for wallet consistency | Include slow/unavailable provider behavior and prove one provider outage does not stop others |
| OpenAPI and API contract registry | Each module owner maintains its APIs; P4 (Integration Lead) checks consistency | All consumers | Keep one canonical contract per endpoint and update it in the same PR |
| ADRs and architecture quality analysis | P4 (Integration Lead) coordinates ADR completion; all owners contribute and approve | Entire team | ADRs require team review; record context, options, decision, consequences, and status |
| Final report, demo, prompt log | P1 (Design & Documentation coordinator) tracks completeness | Every owner contributes module evidence and a truthful Phase 2 prompt entry | Capture evidence during development, not at the deadline |
| Deployment comparison | P4 (Integration Lead) | All owners provide operational facts; compare two cloud options as required by the brief | Do not invent cloud prices; record region, sizing, and date for any estimate |

## Shared acceptance checklist

- [ ] All 28 functional requirements have an owner and acceptance test.
- [ ] All 6 NFRs have measurable verification evidence.
- [ ] Eight hard cases have a named test owner and demo evidence.
- [ ] Each database table has exactly one owning module.
- [ ] Each migration version is reserved before coding.
- [ ] Every money movement and admin/security-sensitive action creates an audit record.
- [ ] Login, access-token validation, refresh-token behavior, and role authorization are explicitly tested.
- [ ] Every endpoint has a request/response/error contract and OpenAPI entry.
- [ ] CI checks compilation, tests, style, and publishes coverage.
- [ ] Local deployment and rollback instructions are tested by a teammate other than the author.
- [ ] Final report/demo/prompt log evidence is collected throughout the project.
