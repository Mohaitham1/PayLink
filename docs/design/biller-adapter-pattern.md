# Biller Integration: Adapter and Factory Patterns

**Problem.** Four billers speak different protocols (REST/JSON, SOAP-style XML, async
REST with callbacks, batch CSV). Payment Processing must not know any of them.

**Adapter.** `BillerAdapter` (`billers/domain/port`) is the one interface the system
uses: `inquire`, `pay`, `queryStatus`, `parseCallback`. `ElectroCoAdapter`,
`AquaCoAdapter` and `TopUpNetAdapter` (`billers/infrastructure/adapter`) translate
between that interface and each biller's protocol, field names, amount units and error
codes into the neutral types in `BillerContracts`.

**Factory.** `BillerAdapterFactory` (`billers/application/service`) collects every
`BillerAdapter` bean and returns the right one by biller code. The biller `code` in the
catalog is the adapter key.

**Why.** Adding a biller = one new adapter class + configuration + a catalog seed
(Hard Case 8, tested in `BillerAdapterFactoryTest`). The ElectroCo v2 change touched
only `ElectroCoAdapter`, its test, and a new `ElectroCoRequestSigner`.

**Safety rule.** A payment call never throws for biller problems. Timeouts, I/O errors,
5xx and unreadable answers become `TIMED_OUT` (payment becomes Unknown, money stays
held). Only an explicit refusal becomes `REFUSED`.

| Pattern | Folders |
|---|---|
| Adapter | `billers/domain/port`, `billers/infrastructure/adapter` |
| Factory | `billers/application/service/BillerAdapterFactory.java` |


## Callback de-duplication (Hard Case 6)

TopUpNet confirms payments asynchronously by calling PayLink back. Networks and billers
can repeat a callback, so `BillerCallbackService` (`billers/application/service`) makes
sure the same result is never applied twice.

**How it works.**
1. The shared secret in the `X-Callback-Secret` header is checked (wrong or missing: 401).
2. `BillerAdapter.parseCallback` turns the raw body into a neutral `BillerCallback`.
3. An event key is built from the PayLink payment reference and the result:
   `<reference>:SUCCESS` or `<reference>:FAILED`. It is stored in
   `BILLER_CALLBACK_EVENTS.callback_reference`.
4. The service decides:

| Situation | Example | Result | What happens |
|---|---|---|---|
| Same key already stored | `SUCCESS` arrives twice | `DUPLICATE` | Ignored and logged. No state change, no notification. |
| Opposite key already stored | `SUCCESS` stored, then `FAILED` arrives | `CONFLICT` | Stored with status `CONFLICT`, logged, flagged for support (AMB-22). Payment unchanged. |
| Neither key stored | First callback for the payment | `NEW` | Payment Processing applies the state change. |

**Concurrency.** The table has `UNIQUE (biller_id, callback_reference)` in V1. If two
identical callbacks arrive at the same moment, the second insert fails and is treated as
`DUPLICATE`, so the payment still completes exactly once.

**Responsibility split.** Biller Integration (this module) checks the secret, parses and
de-duplicates. Payment Processing owns the HTTP endpoint and applies the payment state
change only when the result is `NEW`. The endpoint should still answer `200` for
`DUPLICATE` so TopUpNet stops retrying.

**Test.** `BillerCallbackServiceTest` (`hardCase6SecondSuccessCallbackIsADuplicateAndStoresNothing`).