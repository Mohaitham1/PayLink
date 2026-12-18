# ADR-003: Shared Authentication and Audit Conventions

- Status: Accepted (implemented; config-provisioned SUPPORT/ADMIN auth added)
- Date: 2026-12-06 (updated 2026-12-18)
- Decision owners: Integration Lead and all module owners

## Context

Registration, login, role-based access, and auditability are cross-cutting requirements. Implementing separate versions in each module would cause inconsistent token handling and missing audit records.

## Proposed decision

- Reuse `TokenService`, `PasswordService`, `EncryptionService`, `@Authenticated`, and `@AuthorizedRole` from `com.paylink.shared.security`.
- Keep authentication opt-in at controller/method level; public registration and login remain public.
- Define one role matrix before protecting admin/support endpoints.
- Reuse `AuditLogService` from `com.paylink.shared.audit`.
- Every business/admin action that changes money, identity, payment state, access, or configuration writes an audit row in the same transaction.
- Audit records must not contain secrets or raw credentials.
- Audit records enforce append-only immutability via Hibernate (`@Immutable`, `updatable = false`) and SQL Server trigger `TR_AUDIT_LOG_ENTRIES_IMMUTABLE`.

## Alternatives Considered

1. **JPA entity listeners or database polling without explicit service calls (Rejected):** Cannot require mandatory free-text `reason` for Support/Admin actions or guarantee atomic `Propagation.MANDATORY` rollback with business mutations.
2. **Public `/register` endpoint accepting an arbitrary `role` parameter (Rejected):** Exposes trivial privilege escalation to `ADMIN`/`SUPPORT`; privileged staff accounts remain strictly configuration-provisioned (`PrivilegedAccountAuthProvider`), disabled by default unless configured.

## Consequences

- The Integration Lead coordinates login/refresh and role policy.
- Each module owner protects its own endpoints and emits audit records.
- Team approval is required before adding roles or changing token policy.
