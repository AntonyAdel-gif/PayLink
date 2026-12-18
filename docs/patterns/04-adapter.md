# Pattern 4 – Adapter: one adapter per biller

**Folder:** `src/main/java/com/paylink/billerintegration/{electroco,aquaco,topupnet}/`
**Target interface (port):** `src/main/java/com/paylink/payment/port/out/biller/BillerGateway.java`
**Tests:** `src/test/java/com/paylink/billerintegration/{electroco,aquaco,topupnet}/`, hard cases 2, 3, 6, 8
**Commits:** `80a0a82` ElectroCo v1 + v2 · `c1230d0` AquaCo SOAP · `1ce1a4c` TopUpNet + callback

## 1. Problem

Brief 2.4: every biller speaks differently.

| Biller | Protocol | Amounts | Answers |
|---|---|---|---|
| ElectroCo v1 | REST/JSON | pounds | `PAID` / `REFUSED` |
| ElectroCo v2 (change request) | REST/JSON, signed (HMAC) | **piasters** | `SETTLED` / `DECLINED` |
| AquaCo | SOAP-style XML, 2–4 s | pounds | own result codes (`A000`, `E305` …) |
| TopUpNet | REST/JSON, asynchronous | pounds | "accepted", then a callback minutes later |

The payment flow must be the same for all of them, and the Modifiability NFR says adding a biller or changing its
API touches **only** Biller Integration and configuration.

## 2. Code before

The Phase 1 design (`docs/design/class-3-billers-fees.puml`, tag `phase-1`) already had adapters, but the
interface lived in Biller Integration and took the domain entity:

```java
// Phase 1 design – what we changed
package com.paylink.billerintegration;
public interface BillerAdapter {
    BillInfo inquire(String accountRef);
    BillerResult pay(Payment payment);          // Payment entity leaks into every adapter
    BillerResult queryStatus(String reference);
}
// and PaymentService depended on billerintegration.BillerAdapterFactory directly
```

**Why it had to change:** (1) every adapter depended on `payment.domain.Payment`, so a change to the entity could
break four adapters; (2) Payment depended on the Biller Integration package — the dependency pointed outward,
against ADR-0001; (3) adapters could read or change payment fields they should never see.

## 3. AI prompt and answer

> ✏️ **Team to complete.** Paste the exact prompt and a 2–3 line summary of the answer. A prompt matching the final
> code: *"Write `AquaCoAdapter` implementing our `BillerGateway` port (pasted). AquaCo contract (pasted): SOAP-style
> XML over HTTP, 2–4 s, result codes A000 = OK, E3xx = refused. Map: OK → `BillerResult` PAID; refused → REFUSED
> with a customer-readable reason; HTTP timeout → TIMEOUT (never REFUSED); 5xx → TIMEOUT. Use only the JDK
> `HttpClient` through our `BillerConnection` (timeout + bulkhead). Amounts are `Money`, never double."*

## 4. Critique of the AI answer

**What the AI got wrong or added without need** — ✏️ *team to complete with what really happened*.
Points we checked, because they are the usual mistakes here:

- **A timeout mapped to REFUSED (or an exception that marks the payment Failed).** Hard case 2: a timeout must make
  the payment **Unknown** and keep the money held; only a clear refusal from the biller may release it.
- **Biller-specific types leaking out** (an `AquaCoErrorCode` or ElectroCo DTO in the port). The port only has
  `BillInfo`, `BillerResult`, `BillerOutcome` and `Money`.
- **Piasters/pounds conversion with `double`** or integer division (v2: 352.50 EGP must be exactly 35250).
- **Signature over the wrong string** for v2 (must be `METHOD\nPATH_AND_QUERY\nTIMESTAMP\nBODY`).
- **A heavy SOAP library** (JAX-WS/CXF) for two small messages; we build and parse the XML in `AquaCoSoap`.

## 5. Final code

```java
// payment/port/out/biller/BillerGateway.java – the target interface, owned by Payment
public interface BillerGateway {
    String billerCode();
    BillInfo inquire(BillInquiryRequest request);
    BillerResult pay(BillerPaymentRequest request);   // plain request record, no entity
    BillerResult queryStatus(String paymentReference);
}

// billerintegration/electroco/ElectroCoAdapter.java – the adaptee is the ElectroCo HTTP API
@Component
public class ElectroCoAdapter implements BillerGateway {
    public static final String CODE = "ELECTROCO";
    private final BillerConnection connection;   // per-biller timeout + bulkhead
    private final ElectroCoApi api;              // ElectroCoV1Api or ElectroCoV2Api, chosen from configuration

    public BillInfo inquire(BillInquiryRequest request) {
        ElectroCoApi.Bill bill = api.inquire(connection, accountOf(request.fields()));
        return new BillInfo(bill.meterNumber(), bill.customerName(), bill.amountDue(), bill.billNumber());
    }
    ...
}
```

`AquaCoAdapter` (XML + `AquaCoErrorCodes`) and `TopUpNetAdapter` (+ `TopUpNetCallbackController`, which calls
Payment's `HandleBillerCallbackUseCase`) implement the same port.

## 6. Result

- **ElectroCo v2 change request:** only files under `billerintegration/electroco/` and the compose setting changed
  (`docs/change-request-electroco-v2.md`, test `ElectroCoV2ChangeRequestIT`).
- **Hard case 8:** `HardCase8NewBillerIT` registers a new adapter and pays through it with no change elsewhere.
- ArchUnit rule: no class outside `billerintegration` depends on it.
