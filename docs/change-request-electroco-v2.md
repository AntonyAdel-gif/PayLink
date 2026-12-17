# Change request: ElectroCo API v2

Brief section 2.4: ElectroCo announces a new API version. Field names change, amounts move from pounds to
piasters, and every request must be signed. The architecture must absorb this by changing only the ElectroCo
integration.

## 1. What changed in v2

| | v1 | v2 |
|---|---|---|
| Bill inquiry | `GET /api/v1/bills/{meterNumber}` | `GET /api/v2/bills?meter_id=...` |
| Payment | `POST /api/v1/payments` `{reference, meterNumber, amount}` | `POST /api/v2/payments` `{payment_ref, meter_id, amount_piasters}` |
| Status | `GET /api/v1/payments/{ref}` | `GET /api/v2/payments/{payment_ref}` |
| Amounts | pounds, `350.00` | piasters, `35000` |
| Answer | `status` `PAID` / `REFUSED`, `receiptNumber` | `state` `SETTLED` / `DECLINED`, `receipt_no`, `decline_code` |
| Security | none | headers `X-ElectroCo-Timestamp` and `X-ElectroCo-Signature`: HMAC-SHA256 (hex) of `METHOD\nPATH_AND_QUERY\nTIMESTAMP\nBODY` with a shared secret |

## 2. How the architecture absorbs it

- **Adapter pattern:** `ElectroCoAdapter` implements Payment's `BillerGateway` port. Payment only ever sees
  `BillInfo`, `BillerResult` and `Money` in pounds. Piasters, field names and signatures never leave the adapter.
- **Strategy pattern:** inside the adapter, `ElectroCoApi` has two strategies, `ElectroCoV1Api` and `ElectroCoV2Api`.
  `ElectroCoAdapter` picks one from configuration (`paylink.billers.electroco.api-version`).
- **Configuration switch:** changing the API version does not need a code change or a new build.

## 3. Exactly which files changed

All in commit `80a0a82` (`feat(billers): ElectroCo adapter for API v1 and the signed v2`). Paths are under
`src/main/java/com/paylink/billerintegration/electroco/` unless a full path is given.

| File | Why | v2 only? |
|---|---|---|
| `ElectroCoV2Api.java` | v2 paths, field names, piasters to pounds and back, signs every request | yes |
| `ElectroCoSigner.java` | HMAC-SHA256 signature and the two headers | yes |
| `ElectroCoAdapter.java` | chooses v1 or v2 from configuration; same answer translation for both | shared |
| `ElectroCoApi.java` | the strategy interface both versions implement | shared |
| `ElectroCoV1Api.java` | the original API, kept so the switch can be undone | v1 |
| `ElectroCoCallException.java` | an ElectroCo error answer (both versions) | shared |
| `src/test/java/.../electroco/ElectroCoAdapterTest.java` | 15 tests, including v2 piasters, signature and decline | tests |
| `docker-compose.yml` | passes `ELECTROCO_API_VERSION` to the app | configuration |
| `.env.example` | `ELECTROCO_API_VERSION=v1` | configuration |

The `application.yml` keys (`paylink.billers.electroco.api-version` and `v2-secret`) were added with the biller
adapter factory in commit `34310dd`.

To see the list from Git:

```powershell
git show --stat --format= 80a0a82
```

## 4. What did not change

No file in `payment`, `wallet`, `fees`, `fraud`, `catalog`, `notifications`, `reconciliation`, `audit` or `common`.
This is checked automatically, not only by reading the diff:

| Check | Where |
|---|---|
| No class outside `billerintegration` depends on a class in it | `ArchitectureTest` rule 3, and `HardCase8NewBillerIT` |
| A full payment through ElectroCo v2 with the unchanged Payment, Wallet and Fees modules: `COMPLETED`, 350.00 + 2.50 charged, request body in piasters (`35000`), signature recomputed by the test and equal | `ElectroCoV2ChangeRequestIT` |
| v2 inquiry, payment, decline, unknown meter, piaster conversion and signature, against a stub server | `ElectroCoAdapterTest` |

## 5. Switching to v2 (and back)

In `.env`:

```properties
ELECTROCO_API_VERSION=v2
ELECTROCO_V2_SECRET=electroco-dev-secret
```

Then restart only the app:

```powershell
docker compose up -d app
```

The mock ElectroCo serves both versions, so nothing else restarts. **Rollback:** set `ELECTROCO_API_VERSION=v1`
and run the same command.
