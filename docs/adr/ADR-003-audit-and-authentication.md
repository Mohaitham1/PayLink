# ADR-003: Shared Authentication and Audit Conventions

- Status: Proposed — team approval required
- Date: 2026-12-06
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

## Consequences

- The Integration Lead coordinates login/refresh and role policy.
- Each module owner protects its own endpoints and emits audit records.
- Team approval is required before adding roles or changing token policy.
