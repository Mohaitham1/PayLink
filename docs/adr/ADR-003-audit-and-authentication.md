# ADR-003: Shared Authentication and Audit Conventions

- Status: Accepted (implemented; config-provisioned SUPPORT/ADMIN auth added)
- Date: 2026-12-06 (updated 2026-12-18)
- Decision owners: Integration Lead and all module owners

## Context

Authentication, authorization, and audit logging are cross-cutting concerns used by multiple PayLink modules.

Implementing these concerns independently in each module could result in inconsistent token handling, duplicated security logic, and inconsistent audit records. The project therefore needs shared security and audit components with consistent conventions for module owners.

## Decision

PayLink uses shared security and audit components from the `com.paylink.shared` package.

The shared security functionality includes:

- `TokenService` for token-related operations.
- `PasswordService` for password-related operations.
- `EncryptionService` for encryption-related operations.
- `@Authenticated` and `@AuthorizedRole` for endpoint-level authentication and authorization rules.

Authentication and authorization are applied at controller or method level according to the endpoint's access requirements. Public registration and login endpoints remain accessible without prior authentication.

Modules use the shared `AuditLogService` when recording auditable business or administrative actions. Audit records must not contain passwords, tokens, encryption keys, or other raw credentials.

Each module is responsible for applying the shared conventions to the endpoints and business operations it owns.

## Alternatives Considered

1. **Separate security and audit implementations in each module:** Rejected because it would duplicate logic and make consistent policy enforcement harder.
2. **Shared security and audit components (chosen):** Centralizes common functionality while allowing modules to apply it at their own entry points and business operations.

## Consequences

- Modules reuse shared security and audit services instead of creating independent implementations.
- Endpoint access rules remain explicit at controller or method level.
- Public endpoints must be intentionally identified and kept public.
- Module owners are responsible for applying authentication, authorization, and audit logging to their respective functionality.
- Audit data must be reviewed to ensure it does not expose secrets or raw credentials.
- Changes to shared token or authorization conventions must be coordinated across affected modules.
