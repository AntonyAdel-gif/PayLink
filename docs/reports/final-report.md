# PayLink – Phase 2 Final Report

Software Design & Architecture, year-work project · Instructor: Dr. Desoky Abd el Qawy · TA: Sara Abu Sena
Repository tag graded: `final` · Date: 18 December 2026


## 1. Team and roles

| Member | Student ID | Phase 2 role
|---|---|---|---|
| Tony Michael | 20246030 | Mock billers & biller integration, reconciliation module, v2 API, HC2, 3, 6, 7, 8 & Docker Compose |
| Philopateer Bassem | 20245042 | fees, ,fraud (TDD & Module), payment states (TDD), notification module, HC5 |
| Antony Adel | 20246023 | skelton, common, contracts & payment module & RabbitMQ & HC1, HC4 |

## 2. What we built

PayLink is a bill-payment and wallet backend. A customer (or an agent for a customer) asks a biller for the
amount due, sees the fee and total, and pays from a wallet. Money is held first, the biller is called, and the hold
becomes a final charge or is released. Every movement is a ledger entry and an audit record.

| Item | Delivered |
|---|---|
| Modules | 9: Accounts and Wallet, Biller Catalog, Payment Processing, Biller Integration, Fees and Commissions, Fraud Checks, Notifications, Reconciliation, Audit |
| Billers | ElectroCo (REST/JSON, v1 and signed v2), AquaCo (SOAP-style XML, 2–4 s), TopUpNet (async with callback); each a mock server in docker compose |
| REST API | 35 endpoints under `/api/v1`, documented with OpenAPI (`/swagger-ui.html`) |
| Database | SQL Server 2022, 26 tables in 8 schemas, 11 Flyway migrations |
| Asynchronous flow | Transactional outbox → RabbitMQ → Notifications and Reconciliation; settlement matches flow back to Payment |
| Tests | 369 unit/slice tests, 5 ArchUnit rules, 10 integration tests (8 hard cases, ElectroCo v2, outbox) against real SQL Server and RabbitMQ |
| Coverage | 97.9 % line coverage on domain logic (gate: 70 %, enforced in CI) |
| Pipeline | build → lint → tests → coverage gate → images → compose smoke test → local deploy on `main` with health check and automatic rollback |

## 3. Architecture overview

**Style: hexagonal modular monolith, with event-driven Notifications and Reconciliation**
([ADR-0001](../adr/0001-architecture-style.md)). One Spring Boot application holds nine modules. Each module has a
pure-Java `domain`, a `port/in` package that is its public API, a `port/out` package with the interfaces it needs,
an `application` package implementing `port/in`, and `adapter` packages for HTTP, persistence, billers, SMS and
RabbitMQ. Dependencies point inward; ArchUnit fails the build if they do not.

Diagram: `docs/design/architecture-hexagonal.puml` (components, ports, RabbitMQ) and `docs/design/deployment.puml`.

**Communication** ([ADR-0002](../adr/0002-module-communication.md)).

- *Money path, synchronous and in-process:* TX-1 (idempotency, limits, fraud chain, fee, wallet row lock, hold,
  SentToBiller) commits **before** the biller is called; TX-2 applies the answer (capture + fee + commission,
  or release + refund, or Unknown). No database lock is held during a 10-second biller call.
- *Side effects, asynchronous:* each state change writes an event to `payment.outbox_events` in the same
  transaction. `OutboxRelay` publishes to the `paylink.events` topic exchange with publisher confirms.
  Notifications and Reconciliation consume from their own durable queues and ignore duplicate event IDs.
  Reconciliation sends `settlement.matched` back; Payment moves Unknown → Completed.

**Data ownership** ([ADR-0003](../adr/0003-data-ownership.md)). One database, one schema per module; only the owner's
persistence adapter touches its tables. Foreign keys exist only inside a schema; between modules there are ID
columns. Reconciliation keeps its own copy of payment outcomes, built from events.

**Why not the alternatives.** A plain layered monolith lets biller details leak into services, which threatens the
ElectroCo v2 requirement. Microservices would turn hold–charge–audit into a distributed transaction (sagas),
which threatens zero double charges, and is too much to operate for a three-person team.

**Quality analysis** (one page): [`quality-analysis.md`](quality-analysis.md).

## 4. Design pattern catalogue

Full notes (problem, code before, AI prompt and answer, critique, final code): [`docs/patterns/`](../patterns/README.md).

| Pattern | Problem | Folder |
|---|---|---|
| State | Only the transitions of brief 2.5; Unknown never refunded automatically | `payment/domain/state/` |
| Strategy | Fixed, percentage and tiered fees, changeable at run time | `fees/domain/` |
| Chain of Responsibility | Blocked → amount → daily limit → velocity, stop at first failure | `fraud/domain/` |
| Adapter | One adapter per biller protocol behind Payment's `BillerGateway` port | `billerintegration/{electroco,aquaco,topupnet}/` |
| Factory | Pick the adapter by biller code without Payment knowing any adapter | `billerintegration/BillerAdapterFactory.java` |
| *Also:* Observer/publish-subscribe, Transactional Outbox, Strategy for ElectroCo v1/v2 | | see `docs/patterns/README.md` |

## 5. Change request: ElectroCo API v2

ElectroCo v2 renames fields, moves amounts to piasters and signs every request (HMAC-SHA256). We added
`ElectroCoV2Api` and `ElectroCoSigner` behind an `ElectroCoApi` strategy inside the adapter; the version is chosen by
configuration (`ELECTROCO_API_VERSION`). **Only files in `billerintegration/electroco/` and one compose setting
changed**; no other module was touched. The file list and test are in
[`docs/change-request-electroco-v2.md`](../change-request-electroco-v2.md) and `ElectroCoV2ChangeRequestIT`.

## 6. Tests, TDD and coverage

### 6.1 Results (run on 18 December 2026)

| Suite | Count | Result |
|---|---|---|
| Unit and slice tests (`mvnw test`) | 369 | all pass |
| Architecture rules (ArchUnit) | 5 rules | pass |
| Hard-case integration tests (`*IT`, Testcontainers SQL Server + RabbitMQ) | 8 + ElectroCo v2 + outbox | ✏️ *paste the CI result of the `final` run* |
| Line coverage, domain logic | 784 / 801 lines | **97.9 %** (gate 70 %) |
| Line coverage, whole application (unit tests only) | 2861 / 3471 lines | 82.4 % |

Domain coverage by package: audit 100 %, catalog 96.2 %, common 97.4 %, fees 100 %, fraud 98.8 %,
notifications 97.9 %, payment 98.2 %, payment.state 100 %, reconciliation 100 %, wallet 95.7 %.

### 6.2 The 8 hard cases

| # | Situation | Test | Required outcome checked |
|---|---|---|---|
| 1 | Same payment sent twice | `HardCase1DuplicateRequestIT` | one payment, one charge, same answer |
| 2 | ElectroCo takes 12 s | `HardCase2SlowElectroCoIT` | Unknown, money held, re-query scheduled |
| 3 | AquaCo refuses | `HardCase3AquaCoRefusesIT` | Failed → Refunded, hold released, SMS with reason |
| 4 | Two payments at once, money for one | `HardCase4ConcurrentPaymentsIT` | one Completed, one Rejected, balance ≥ 0 |
| 5 | SMS provider down | `HardCase5SmsProviderDownIT` | payment Completed; SMS retried 3×, UNDELIVERED |
| 6 | TopUpNet callback twice | `HardCase6DuplicateCallbackIT` | completed once, duplicate ignored and logged |
| 7 | Settlement lists a Failed payment | `HardCase7SettlementListsFailedPaymentIT` | difference flagged, status unchanged |
| 8 | New biller | `HardCase8NewBillerIT` | only a new adapter + configuration |

### 6.3 TDD evidence (failing test first, then code, then cleanup)

| Feature | Failing test (RED) | Code (GREEN) | Cleanup (REFACTOR) |
|---|---|---|---|
| Fee strategies | `302bdd9` test(fees): failing tests for fee strategies… | `36f0dea` feat(fees): fee strategies… | ✏️ *no separate refactor commit yet* |
| Fraud chain | `4305977` test(fraud): failing tests for the fraud rules chain | `876d715` feat(fraud): fraud rules as a Chain… | `c1fafe3` style(fraud): remove an unused import |
| Payment states | `d81dffc` test(payment): failing tests for the payment states | `47d58f5` refactor(payment): State pattern classes… (makes the tests pass while keeping all existing payment tests green) | (same commit) |

Further RED → GREEN pairs: `fb28db9` → `3768def`, `18711ee` → `076ccc6` (fees), `966e0ea` → `ecaa7ff`,
`19570bd` → `bfdee0b` (fraud).

> ✏️ The brief asks for "the failing test first, then the code, then the cleanup" for three features. For fees there
> is no cleanup commit; add a small `refactor(fees): …` commit (for example extracting shared rounding in `FeeRules`)
> before tagging, or explain here why none was needed.

## 7. Pipeline and local deployment

| Stage | What runs | Fails when |
|---|---|---|
| Build, lint, test | compile, Checkstyle, unit tests, integration tests, JaCoCo, coverage summary, mock billers | a test fails, a lint rule is broken, domain coverage < 70 % |
| Docker smoke test | build all images, `docker compose up`, all services healthy, call health/status/OpenAPI/mocks | a service is not healthy |
| Deploy (push to `main`) | self-hosted runner on the team laptop: `scripts/deploy-local.ps1` | health check fails (automatic rollback to `paylink-app:previous`) |
| Rollback (manual) | `.github/workflows/rollback.yml` or `scripts/rollback.ps1` | the restored version is not healthy |

Details: [`local-deployment.md`](local-deployment.md). The deploy script was run end to end on the team laptop on
18 December 2026. A first run with a faulty health check timed out and **rolled back automatically**; after the fix,
the deployment passed all 6 health checks.

Deployment comparison with two cloud options (cost, scaling, risk): [`deployment-comparison.md`](deployment-comparison.md).

## 8. Lessons about AI

> ✏️ **Team to complete with your own numbers** from `docs/prompt-log.md` (the brief asks for numbers). Phase 1 has
> 9 entries: none was accepted unchanged, 2 were accepted after one change, and 7 were fixed or rejected. Add the
> Phase 2 entries (at least 5, including at least 5 suggestions you rejected or fixed) and update these numbers.

| | Phase 1 | Phase 2 | Total |
|---|---|---|---|
| Prompt-log entries | 9 | ✏️ | ✏️ |
| Accepted unchanged | 0 | ✏️ | ✏️ |
| Accepted after a change | 2 | ✏️ | ✏️ |
| Fixed or rejected | 7 | ✏️ | ✏️ |

**Where AI helped** (✏️ confirm or edit): first drafts of user stories and PlantUML diagrams; boilerplate (DTO
records, JPA entities, controllers); test cases from Given/When/Then criteria; the change-request analysis.

**Where AI failed** (✏️ confirm or edit, with prompt-log references): wording copied from the brief instead of our
own; invented facts presented as coming from the brief (FR-17 wallet); a ledger design that counted holds twice;
a state-diagram label that contradicted US-27. In Phase 2, add the coding mistakes you caught, for example in the
pattern notes' "What the AI got wrong" sections.

**What we learned:** give the AI the exact constraints (money as exact decimals, which transitions are forbidden,
which module may depend on which), ask it to cite the brief, and check every answer against the tests. The ArchUnit
rules and the hard-case tests caught mistakes that looked correct when read.

## 9. Demo video

8 minutes: pay a bill through a mock biller, show a failed payment being refunded, then show the pipeline deploying.
Script: [`demo-script.md`](demo-script.md). Link: ✏️
