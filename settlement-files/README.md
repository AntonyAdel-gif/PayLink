# Settlement files

Reconciliation (FR-26, hard case 7) reads each biller's daily settlement file from this folder.
docker compose mounts it into the app as `/settlement-files`.

A file is named `<biller>-<yyyy-MM-dd>.csv`, for example `electroco-2026-12-15.csv`, and looks like this:

```csv
payment_reference,biller_reference,account,amount,paid_at
PL-20261215-000123,ELC-000001,12345678,350.00,2026-12-15T08:42:07Z
```

The mock billers produce it. To reconcile ElectroCo for a day:

```powershell
curl.exe -o settlement-files/electroco-2026-12-15.csv http://localhost:8081/admin/settlements/2026-12-15
curl.exe -X POST http://localhost:8080/api/v1/reconciliation/runs -H "Content-Type: application/json" -d '{\"billerCode\":\"ELECTROCO\",\"settlementDate\":\"2026-12-15\"}'
```

The nightly job does the same at 02:30 (Cairo time) for the day before, for every biller whose file is here.
The CSV files are not committed (see `.gitignore`).
