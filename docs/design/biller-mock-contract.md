# Mock biller contracts (team-defined; the brief gives behaviour only)

Reference sent to every biller = the PayLink payment reference (e.g. PL-20261216-000001).
Timeout: 10 s (`paylink.billers.timeout-seconds`).

## ElectroCo (port 9101), JSON
v1 (old, replaced): GET /api/bills/{meter}, POST /api/payments, GET /api/payments/{ref}
v2 (current): every request has header `X-Signature` = hex HMAC-SHA256(secret,
`METHOD\nPATH_AND_QUERY\nBODY`). Amounts are integer piasters.
- GET  /api/v2/bills?meter_no=  -> 200 {"meter_no","amount_due_piasters"} | 404
- POST /api/v2/payments {"payment_ref","meter_no","amount_piasters"}
       -> 200 {"result":"PAID","txn_id"} | 422 {"result":"REFUSED","error_code"}
- GET  /api/v2/payments/{ref} -> 200 {"result":"PAID","txn_id"} | 404
Test data: meter 12345678 = 350.00, 99999999 = not found, others 50.00.
Error codes: AMOUNT_MISMATCH, METER_NOT_FOUND.

## AquaCo (port 9102), XML, always HTTP 200 (faults are in the body)
- POST /aquaco/inquiry  <InquiryRequest><AccountNumber/></InquiryRequest>
- POST /aquaco/payment  <PaymentRequest><Reference/><AccountNumber/><Amount/></PaymentRequest>
- POST /aquaco/status   <StatusRequest><Reference/></StatusRequest>
- Success: <InquiryResponse>/<PaymentResponse> with <Status>PAID</Status>
- Fault:   <Fault><Code/><Message/></Fault>
  AQ-101 account not found, AQ-201 amount above bill, AQ-202 already paid,
  AQ-301 payment not found.
Test data: account 123456 = 120.00, 999999 = not found, others 50.00. Answers in 2-4 s.

## TopUpNet (port 9103), JSON, asynchronous
- POST /api/topups {"reference","phoneNumber","amount","callbackUrl"}
       -> 202 {"status":"ACCEPTED","topupId"} | 422 {"status":"REFUSED","errorCode"}
- GET  /api/topups/{ref} -> {"status":"PENDING|SUCCESS|FAILED"} | 404
- Callback (TopUpNet -> PayLink): POST /api/v1/payments/callbacks/biller, header
  `X-Biller-Secret`, body {"billerId","callbackReference":"CB-<ref>","paymentReference",
  "result":"SUCCESS|FAILED","providerReference"}. The endpoint belongs to Payment Processing.

## PayLink reason codes produced by adapters
ACCOUNT_NOT_FOUND, AMOUNT_ABOVE_BILL, AMOUNT_MISMATCH, BILL_ALREADY_PAID,
INVALID_NUMBER, BILLER_REFUSED (default).