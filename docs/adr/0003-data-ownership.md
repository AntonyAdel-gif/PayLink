# ADR-0003: Data ownership – One database, one schema per module, cross-module references by ID

| Field      | Value |
|------------|-------|
| Status     | Accepted |
| Date       | 2026-12-10 |
| Deciders   | PayLink team (architecture lead, product lead) |
| Supersedes | – |
| Related    | [ADR-0001](0001-architecture-style.md), [ADR-0002](0002-module-communication.md) |

## 1. Context

The Phase 1 ER diagram (`docs/design/er-diagram.puml`) defines 25 tables in one SQL Server
2022 database, with foreign keys drawn freely between modules (for example
`payments → wallets`, `payments → holds`, `notifications → payments`,
`reconciliation_differences → payments`).

ADR-0001 requires modules with clear boundaries, and ADR-0002 moves Notifications and
Reconciliation behind a message broker. If any module can read or join any table, those
boundaries exist only on paper: a change to `payments` could silently break Reconciliation
queries, and extracting a module later would be impossible.

At the same time, the money path (hold + ledger entry + payment state + audit record) must be
**atomic**, and the system runs on one laptop in Docker Compose.

### Decision drivers

| ID | Driver |
|----|--------|
| D1 | Correctness: money-path writes are atomic (ACID) |
| D2 | Modifiability: a module can change its tables without breaking other modules |
| D3 | Auditability: every money movement has an audit record committed with it |
| D4 | Evolvability: Notifications and Reconciliation can later be extracted without data surgery |
| D5 | Operability: one database container, one migration pipeline, simple backups |
| D6 | Delivery risk: deliverable before the deadline |

## 2. Options considered

### Option A – Shared database, shared tables (classic monolith)

All tables in `dbo`; any module's repository may read, write or join any table; foreign keys
everywhere.

- **Pros:** simplest; full referential integrity enforced by the database; easy reporting joins.
- **Cons:** no ownership. The database becomes the hidden integration point and the main source of
  coupling (D2). Modules cannot be extracted (D4). Cross-module joins defeat the ports in
  ADR-0001.

### Option B – One database, one schema per module, owner-only access, references by ID *(chosen)*

One SQL Server database. Each module owns a SQL Server **schema** (`wallet`, `payment`, …).
Only the owning module's persistence adapter touches its tables. Other modules hold plain ID or
reference columns and obtain data through the owner's `port/in` or through events.

- **Pros:** clear ownership visible in the database itself; module-local foreign keys are kept;
  one local ACID transaction can still span the money path (D1, D3); one container and one
  migration pipeline (D5); each schema can later move to its own database (D4).
- **Cons:** no database-enforced integrity across modules; no convenient cross-module SQL joins
  for reports; discipline required, so automated checks are needed.

### Option C – Database per service

Each module has its own database (or instance), as in microservices.

- **Pros:** strongest isolation; independent scaling and technology choice per module.
- **Cons:** the hold, ledger entry, payment state and audit record can no longer commit together.
  They need distributed transactions or sagas with compensations, which breaks D1 and D3. Eight
  databases in Docker Compose and CI are heavy (D5, D6). It only makes sense together with a
  microservices style, which ADR-0001 rejected.

### Comparison

| Driver | A – Shared tables | B – Schema per module | C – DB per service |
|--------|:---:|:---:|:---:|
| D1 Atomic money path | ✅ | ✅ one local transaction | ❌ saga |
| D2 Change isolation | ❌ | ✅ | ✅ |
| D3 Audit committed with movement | ✅ | ✅ | ⚠️ eventual |
| D4 Extractable later | ❌ | ✅ | ✅ already split |
| D5 Operability | ✅ | ✅ | ❌ |
| D6 Delivery risk | ✅ | ✅ | ❌ |

## 3. Decision

**Option B: one SQL Server database, one schema per module, owner-only access, cross-module
references by ID.**

### 3.1 Ownership map

| Schema (owner module) | Tables it owns |
|-----------------------|----------------|
| `wallet` (Accounts and Wallet) | `users`, `customer_profiles`, `agent_profiles`, `wallets`, `ledger_entries`, `holds`, `refund_requests` |
| `catalog` (Biller Catalog) | `billers`, `services`, `required_fields` |
| `fees` (Fees and Commissions) | `fee_rules`, `promotions` |
| `fraud` (Fraud Checks) | `limit_configs` |
| `payment` (Payment Processing) | `payments`, `payment_events`, `payment_retries`, `biller_callbacks`, `outbox_events` |
| `notify` (Notifications) | `notification_templates`, `notifications`, `processed_events` |
| `recon` (Reconciliation) | `settlement_files`, `settlement_records`, `reconciliation_reports`, `reconciliation_differences`, `payment_outcomes` (read model), `processed_events` |
| `audit` (Audit) | `audit_logs` |
| `config` (shared configuration) | `system_settings` |

`outbox_events`, `processed_events` (×2) and `payment_outcomes` are added by ADR-0002.
Biller Integration owns no tables: it is a set of adapters for Payment's `BillerGateway` port.

### 3.2 Rules

1. **Single writer and reader.** Only the owning module's `adapter/out/persistence` classes
   read or write its schema. No other module has a repository or entity for those tables.
2. **References across modules are IDs, not foreign keys.** For example `payment.payments.wallet_id`,
   `payment.payments.hold_id`, `wallet.holds.payment_reference`, `notify.notifications.payment_reference`
   and `recon.reconciliation_differences.payment_reference` are plain, indexed columns with
   **no** cross-schema `FOREIGN KEY` constraint. Foreign keys **inside** a schema are kept
   (for example `wallet.ledger_entries → wallet.wallets`).
3. **No cross-schema joins.** Data from another module is obtained:
   - synchronously through that module's `port/in` (e.g. Payment asks Catalog for a service's min/max), or
   - asynchronously by keeping a local read model fed by events (Reconciliation's `payment_outcomes`, ADR-0002).
4. **The money-path transaction is the one deliberate exception.** TX-1 and TX-2 (ADR-0002)
   write to the `payment`, `wallet` and `audit` schemas in **one local transaction**. Each module
   still writes only its own tables through its own port; only the transaction boundary is
   shared. Because of this, Wallet and Payment are not candidates for separate databases.
5. **Audit is written synchronously.** Every money movement and admin action calls
   `RecordAuditUseCase` inside the same transaction, so "100 % of money movements have an audit
   record" holds even if the process crashes immediately after commit.
6. **Balances are derived, never stored.** `availableBalance = Σ ledger_entries`, and ledger
   entries are append-only (no `UPDATE` or `DELETE`). This is owned and enforced by the `wallet` schema.
7. **Reporting (FR-28 daily totals)** is built from each module's query port or from events,
   not from a cross-schema SQL view.

### 3.3 Migrations

- Flyway stays the single migration tool with one history table, so there is one ordered pipeline.
- `V2__create_module_schemas.sql` creates all schemas; each later migration touches **one
  schema only** and names it: `V3__wallet_create_tables.sql`, `V4__payment_create_tables.sql`, …
- Every table name in SQL is schema-qualified (`wallet.wallets`), and JPA entities declare
  `@Table(schema = "wallet")`.

### 3.4 Optional hardening (stretch goal)

Give each module its own database user with `GRANT` only on its schema, and route each module's
repositories through its own data source. This turns rule 1 from a convention into a database
guarantee. It is deferred because one data source is simpler to deliver, and the automated
checks below catch violations in CI.

## 4. Consequences

### Positive

- Ownership is explicit and visible in the database, the code and the diagrams.
- A module can rename or restructure its tables while keeping its port stable, with no ripple effect.
- Notifications and Reconciliation can move to their own database by changing a connection
  string and a migration location, because nothing else touches their schemas.
- The money path stays ACID; audit and ledger are never out of step with payments.

### Negative / costs

- Referential integrity across modules is enforced by the application, not the database. An
  orphan ID is possible in theory. Mitigations: IDs are only created by the owner's `port/in`;
  the nightly reconciliation and a support search (FR-20) expose inconsistencies.
- Reports that would be one SQL join now need port calls or a read model.
- The ER diagram must be updated: cross-module relationships are drawn as dashed
  "reference by ID" links, not foreign keys.
- The shared money-path transaction couples Wallet, Payment and Audit at the database level.
  This is accepted on purpose (rule 4).

## 5. Compliance and verification

| Check | How |
|-------|-----|
| Only the owner touches its tables | ArchUnit: classes annotated `@Entity` or extending `JpaRepository` in module *X* reside in `com.paylink.X.adapter.out.persistence` or `com.paylink.X.domain`; no other module depends on them |
| No cross-schema foreign keys | Integration test (Testcontainers / Compose DB) runs `SELECT … FROM sys.foreign_keys` and asserts that the referencing and referenced schemas are always equal |
| Ledger is append-only | Unit test on the wallet repository adapter, plus a code-review rule: no `UPDATE`/`DELETE` on `wallet.ledger_entries` |
| Audit completeness | Hard-case tests assert one `audit.audit_logs` row per ledger entry and admin action |

## 6. When to revisit

- A module is extracted into its own service: move its schema to its own database (Option C for
  that module only) and supersede this ADR for it.
- Reporting needs grow beyond what ports and read models can serve: add a dedicated reporting
  database fed by events, rather than reintroducing cross-schema joins.

## 7. References

- PayLink Student Brief, sections 2.3 (ledger), 3.3 (auditability), 3.4 (≥ 10 tables, migrations in repository), 4 (ADR "who owns which data")
- `docs/design/er-diagram.puml` (Phase 1)
- CS352 Week 6 – derived constraint "Services own their data. No shared databases between subsystems"; Lab 8 – one database per service vs one database
- S. Newman, *Building Microservices* (2nd ed., 2021) – shared database anti-pattern, splitting the monolith's data
- C. Richardson, *Microservices Patterns* – Database per Service, Shared Database
