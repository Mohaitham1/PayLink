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

The endpoint `POST /api/v1/payments/callbacks/biller` belongs to Payment Processing. It
checks the `X-Biller-Secret` header and calls `BillerCallbackPort.register(...)`, which
Biller Integration implements in `BillerCallbackPortAdapter`. Events are stored in
`BILLER_CALLBACK_EVENTS` (unique per biller and callback reference).

| Situation | Result | What happens |
|---|---|---|
| Reference already stored, same payload hash | `DUPLICATE` | Ignored, logged, event marked DUPLICATE. Payment unchanged. |
| Reference already stored, different payload | `CONFLICT` | Event marked CONFLICT, flagged for support. Payment unchanged. |
| New reference | `REGISTERED` | Payment Processing applies the state change once. |

Test: `BillerCallbackPortAdapterTest.hardCase6SecondIdenticalCallbackIsADuplicateAndInsertsNothing`.