# Mock billers

Run with the whole stack: `docker compose up --build -d` (service `mock-billers`).
Run alone: `javac MockBillers.java && java MockBillers`.

| Biller | Port | Modes (`POST /control?mode=...`) |
|---|---|---|
| ElectroCo | 9101 | normal, slow (12 s, Hard Case 2), error (500) |
| AquaCo | 9102 | normal (2-4 s), fast, slow, error |
| TopUpNet | 9103 | normal, fail, duplicate (Hard Case 6), nocallback, error |

Example: `curl -X POST "http://localhost:9101/control?mode=slow"`

Test data and API contracts: `docs/design/biller-mock-contract.md`.