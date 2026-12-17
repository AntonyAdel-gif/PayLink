# Mock billers

Small stand-in servers for the billers of brief section 2.4. PayLink's biller adapters call them
in local runs, in the demo and in CI. Each mock is its own Spring Boot app; `mock-common` holds the
parts they share.

| Mock | Style | Container / host port | What makes it hard |
| --- | --- | --- | --- |
| `electroco` | REST/JSON, under 1 s | `electroco:8080` / `localhost:8081` | API v2 (change request): renamed fields, piasters, signed requests |
| `aquaco` | SOAP-style XML over HTTP | `aquaco:8080` / `localhost:8082` | 2–4 s per call, its own error codes, refuses overpayments |
| `topupnet` | REST/JSON, asynchronous | `topupnet:8080` / `localhost:8083` | Answers "accepted"; the result comes minutes later by callback |

NetCo (daily CSV batch) is optional in the brief and is not built.

## Run

With the whole stack:

```powershell
docker compose up --build
```

Only the mocks, without Docker (from the repository root):

```powershell
./mvnw -f mock-billers/pom.xml package -DskipTests
```
```powershell
java -jar mock-billers/electroco/target/electroco.jar --server.port=8081
```

Lint and test all mocks:

```powershell
./mvnw -f mock-billers/pom.xml verify
```

## Test data

Bills never change, so a demo can be repeated. Restarting a mock forgets every payment it received.

| Biller | Account | Customer | Amount due (EGP) |
| --- | --- | --- | --- |
| ElectroCo | meter `1234567890` | Sara Ahmed | 350.00 |
| ElectroCo | meter `2345678901` | Omar Hassan | 120.50 |
| ElectroCo | meter `3456789012` | Mona Ali | 1250.75 |
| AquaCo | account `AQ-100200` | Karim Mostafa | 85.40 |
| AquaCo | account `AQ-100201` | Nour Samir | 212.00 |
| AquaCo | account `AQ-100202` | Youssef Adel | 47.25 |
| TopUpNet | any number matching `01[0125]` + 8 digits | | any amount |

The names are made up.

## Failure switches (every mock)

These are test controls, not part of a biller's API.

| Request | Effect |
| --- | --- |
| `PUT /admin/behaviour` `{"mode":"SLOW","delayMs":12000}` | Every call waits 12 s (hard case 2: PayLink's timeout is 10 s) |
| `PUT /admin/behaviour` `{"mode":"REFUSE","errorCode":"E305"}` | Every new payment is refused with that biller code (hard case 3) |
| `PUT /admin/behaviour` `{"mode":"DOWN"}` | Every call fails at once with 503 (one biller down) |
| `PUT /admin/behaviour` `{"mode":"NORMAL"}` | Back to normal |
| `GET /admin/behaviour` | Current mode |
| `POST /admin/reset` | Back to normal and forget every payment |
| `GET /admin/payments/{reference}` | What the biller recorded for a payment |
| `GET /admin/settlements/{yyyy-MM-dd}` | That day's settlement file (CSV) |
| `POST /admin/settlement-records` `{"paymentReference":"PL-9","account":"1234567890","amount":350.00}` | Adds a line to the settlement file without a payment (hard case 7) |

TopUpNet also has callback switches, which apply to the **next** top-ups:

| Request | Effect |
| --- | --- |
| `PUT /admin/callbacks` `{"duplicate":true}` | Each callback is sent twice (hard case 6) |
| `PUT /admin/callbacks` `{"outcome":"FAILED","failureCode":"NUMBER_NOT_ELIGIBLE"}` | Top-ups fail |
| `PUT /admin/callbacks` `{"suppress":true}` | No callback is sent; PayLink must re-query |
| `PUT /admin/callbacks` `{"delayMs":5000}` | Callback after 5 s instead of the configured delay |

PowerShell example:

```powershell
Invoke-RestMethod -Method Put -Uri http://localhost:8081/admin/behaviour -ContentType application/json -Body '{"mode":"SLOW","delayMs":12000}'
```

The settlement file has the columns `payment_reference,biller_reference,account,amount,paid_at`.
Amounts are in pounds, `paid_at` is UTC, and the day is the biller's day in Cairo.

## ElectroCo

Every payment is confirmed at once. Sending the same `reference` again returns the first answer and
does not pay twice.

### API v1 (pounds, no signing)

| Call | Answer |
| --- | --- |
| `GET /api/v1/bills/{meterNumber}` | `200` `{"meterNumber","customerName","amountDue","billNumber","dueDate"}`; `404` `METER_NOT_FOUND` |
| `POST /api/v1/payments` `{"reference":"PL-1","meterNumber":"1234567890","amount":350.00}` | `200` `{"status":"PAID","receiptNumber":"EC-000001",...}`; `422` `{"status":"REFUSED","errorCode":...}` |
| `GET /api/v1/payments/{reference}` | Same as the payment answer; `404` `PAYMENT_NOT_FOUND` |

Errors look like `{"errorCode":"METER_NOT_FOUND","message":"..."}`. Status `503` means ElectroCo is down.

### API v2 (the Phase 2 change request)

Same rules as v1, with three differences:

1. **Field names** are snake_case and renamed: `meter_id`, `holder_name`, `due_amount_piasters`,
   `invoice_no`, `payment_ref`, `state` (`SETTLED` or `DECLINED`), `receipt_no`, `decline_code`.
2. **Amounts are whole piasters** (1 EGP = 100 piasters): 350.00 EGP is `35000`.
3. **Every request is signed.** Add two headers:
   - `X-ElectroCo-Timestamp`: Unix time in seconds. More than 5 minutes off is refused.
   - `X-ElectroCo-Signature`: lowercase hex HMAC-SHA256 with the shared secret (`ELECTROCO_V2_SECRET`) of
     `METHOD + "\n" + PATH_AND_QUERY + "\n" + TIMESTAMP + "\n" + BODY`.

   A bad or missing signature gets `401` `{"error":{"code":"INVALID_SIGNATURE",...}}`.

| Call | Answer |
| --- | --- |
| `GET /api/v2/bills?meter_id=1234567890` | `200` `{"meter_id","holder_name","due_amount_piasters":35000,"invoice_no","due_date"}` |
| `POST /api/v2/payments` `{"payment_ref":"PL-1","meter_id":"1234567890","amount_piasters":35000}` | `200` `SETTLED`; `422` `DECLINED` |
| `GET /api/v2/payments/{payment_ref}` | Same as the payment answer |

Errors look like `{"error":{"code":"UNKNOWN_METER","detail":"..."}}`.

## AquaCo

One endpoint: `POST /soap/billing` with `Content-Type: text/xml`. The element inside `soap:Body`
picks the operation. Each call takes 2–4 s (`AQUACO_MIN_DELAY_MS`, `AQUACO_MAX_DELAY_MS`).

```xml
<soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/" xmlns:aq="http://aquaco.example/billing">
  <soap:Body>
    <aq:PayBillRequest>
      <aq:TransactionId>PL-1</aq:TransactionId>
      <aq:AccountNo>AQ-100200</aq:AccountNo>
      <aq:PaidAmount>85.40</aq:PaidAmount>
    </aq:PayBillRequest>
  </soap:Body>
</soap:Envelope>
```

| Operation | Request fields | Response fields |
| --- | --- | --- |
| `GetBillRequest` | `AccountNo` | `ResultCode`, `ResultMessage`, `AccountNo`, `SubscriberName`, `OutstandingAmount`, `InvoiceRef`, `DueDate` |
| `PayBillRequest` | `TransactionId`, `AccountNo`, `PaidAmount` | `ResultCode`, `ResultMessage`, `TransactionId`, `PaymentStatus` (`COMPLETED`/`REJECTED`), `ConfirmationNo`, `PaidAmount`, `ProcessedAt` |
| `GetPaymentStatusRequest` | `TransactionId` | Same as `PayBillResponse` |

Business answers, refusals included, are HTTP 200 with a `ResultCode`:

| Code | Meaning |
| --- | --- |
| `A000` | OK |
| `E101` | Account not found |
| `E102` | Amount exceeds outstanding balance (AquaCo refuses overpayments) |
| `E103` | Invalid amount |
| `E104` | Transaction not found |
| `E999` | Payment rejected (REFUSE mode with no code given) |

A request AquaCo cannot read gets a SOAP Fault with HTTP 500 and `detail/aq:ErrorCode` `E200`.
When AquaCo is down, it is a Fault with HTTP 503 and `E900`. XML with a DOCTYPE is refused (no XXE).

## TopUpNet

| Call | Answer |
| --- | --- |
| `POST /api/topups` `{"requestId":"PL-1","msisdn":"01012345678","amount":50.00,"callbackUrl":"optional"}` | `202` `{"status":"ACCEPTED","transactionId":"TUN-000001",...}`; `422` `REJECTED` in REFUSE mode; `400` `INVALID_MSISDN` / `INVALID_AMOUNT` |
| `GET /api/topups/{requestId}` | `{"status":"ACCEPTED"\|"SUCCESS"\|"FAILED"\|"REJECTED",...}`; `404` `REQUEST_NOT_FOUND` |

After `TOPUPNET_CALLBACK_DELAY_MS` (2 minutes by default), TopUpNet POSTs the result to `callbackUrl`, or
to `TOPUPNET_CALLBACK_URL` (in compose: `http://app:8080/api/v1/callbacks/topupnet`):

```json
{"requestId":"PL-1","transactionId":"TUN-000001","status":"SUCCESS","msisdn":"01012345678",
 "amount":50.00,"failureCode":null,"completedAt":"2026-12-17T10:02:00Z"}
```

The callback has the header `X-TopUpNet-Token` (`TOPUPNET_CALLBACK_TOKEN`), so PayLink can check that it
came from TopUpNet. If PayLink does not answer 2xx, TopUpNet tries 3 times, 10 s apart. Sending the same
`requestId` again does not top up twice and does not send a second callback.
