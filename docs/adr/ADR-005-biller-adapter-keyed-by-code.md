# ADR-005: Biller Adapters Selected by Biller Code

- Status: Proposed, team approval required
- Date: 2026-12-16
- Decision owner: Person 2

## Context
New billers must need only a new integration plus configuration. The catalog (admin data)
and the integration code must stay in sync.

## Options
1. Store an `adapter_key` column in BILLERS. More flexible, but one more field that can disagree with `code`.
2. Use the biller `code` as the adapter key (chosen).
3. Hard-code a switch on biller code in Payment Processing. Rejected: breaks modifiability.

## Decision
Spring injects all `BillerAdapter` beans into `BillerAdapterFactory`, keyed by `billerCode()`.
The catalog refuses to create a biller whose code has no adapter (`400 UNKNOWN_ADAPTER`).

## Consequences
- Adding a biller = new adapter + config + seed migration; no other module changes.
- Two adapters with the same code fail at startup.
- A biller code cannot be renamed after creation.