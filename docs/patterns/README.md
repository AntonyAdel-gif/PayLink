# Design pattern catalogue

Brief Phase 2, item 3: at least five different patterns, each applied for a real reason. Each note gives the
problem, the code before, the AI refactoring prompt and answer, our critique of the answer, and the final code.

## Pattern → code map

| # | Pattern | Problem it solves in PayLink | Folder(s) | Key types | Introduced in |
|---|---------|------------------------------|-----------|-----------|---------------|
| 1 | [State](01-state.md) | A payment may only follow the life cycle of brief 2.5 | `src/main/java/com/paylink/payment/domain/state/` | `PaymentState`, `InitiatedState` … `RefundedState`, `Payment` | `d81dffc` (failing tests) → `47d58f5` (refactor) |
| 2 | [Strategy](02-strategy.md) | Four fee rules (fixed, %, tiered, promotion) that admins change without a redeploy | `src/main/java/com/paylink/fees/domain/` | `FeeStrategy`, `FixedFee`, `PercentageFee`, `TieredFee`, `FeeCalculator` | `302bdd9` (failing tests) → `36f0dea` |
| 3 | [Chain of Responsibility](03-chain-of-responsibility.md) | Fraud checks run in a fixed order and stop at the first failure | `src/main/java/com/paylink/fraud/domain/` | `FraudRule`, `BlockedAccountRule`, `AmountLimitRule`, `DailyLimitRule`, `VelocityRule`, `FraudChain` | `4305977` (failing tests) → `876d715` |
| 4 | [Adapter](04-adapter.md) | Every biller has its own protocol (REST, SOAP XML, async callback) | `src/main/java/com/paylink/billerintegration/{electroco,aquaco,topupnet}/` | `BillerGateway` (port), `ElectroCoAdapter`, `AquaCoAdapter`, `TopUpNetAdapter` | `80a0a82`, `c1230d0`, `1ce1a4c` |
| 5 | [Factory](05-factory.md) | Payment must get the right adapter for a biller code without knowing any adapter | `src/main/java/com/paylink/billerintegration/BillerAdapterFactory.java` | `BillerGatewayProvider` (port), `BillerAdapterFactory` | `34310dd` |

### Also used (not counted in the five)

| Pattern | Where | Why |
|---------|-------|-----|
| Observer / Publish–Subscribe | `payment/port/out/PaymentEventPublisher` → `payment/adapter/out/events/` (outbox → RabbitMQ) → `notifications/adapter/in/messaging/PaymentEventListener`, `reconciliation/adapter/in/messaging/PaymentOutcomeListener` | Notifications and Reconciliation react to payment events without Payment knowing them (ADR-0002) |
| Strategy (second use) | `billerintegration/electroco/ElectroCoApi` with `ElectroCoV1Api` / `ElectroCoV2Api` | The ElectroCo v2 change request is a configuration switch (`docs/change-request-electroco-v2.md`) |
| Transactional Outbox | `payment/adapter/out/events/OutboxPaymentEventPublisher`, `OutboxRelay` | An event exists if and only if the payment change committed (ADR-0002) |
| Ports and Adapters (architecture) | every module's `port/` and `adapter/` packages | ADR-0001 |

## How the patterns work together in one payment

```
PaymentController ─► PaymentService
                        ├─ FraudChain.evaluate(...)            Chain of Responsibility
                        ├─ FeeCalculator.calculate(strategy…)  Strategy
                        ├─ payment.holdFunds() / sendToBiller() State
                        ├─ BillerGatewayProvider.forBiller()   Factory
                        │     └─ ElectroCoAdapter.pay(...)     Adapter
                        └─ PaymentEventPublisher.publish(...)  Observer (via outbox + RabbitMQ)
```

## Prompts used in Phase 2

Every prompt follows the structure from the course: the five parts of Lab 6 (**Context, Task, Input, Constraints,
Output**) plus the **Role** and **Example** that brief section 5 asks for. Each prompt names its exact inputs, forbids
inventing anything, and asks for a fixed output format, so the answer can be checked line by line. The answers and
our verdicts are in [`docs/prompt-log.md`](../prompt-log.md).

### Prompt 1: Module build order and work split

> **ROLE:** Act as a technical lead who plans work for a team of 3 students.
> **CONTEXT:** PayLink is a hexagonal modular monolith with 9 modules (wallet, catalog, payment, billerintegration,
> fees, fraud, notifications, reconciliation, audit), a `common` package and 3 mock billers. We have 3 weeks and a
> midterm on 12 December.
> **TASK:** Order the modules by dependency and split them between 3 people, so nobody waits for another person's code.
> **INPUT:** The brief's module list (section 2), the 8 hard cases (section 2.7), and our ADR-0002 (modules talk only
> through `port/in`).
> **CONSTRAINTS:** A module can start only when the ports it calls exist. Fees, fraud and the payment states must be
> built test-first (TDD), because the brief asks for TDD evidence on 3 features. Every hard-case test must have an
> owner. Do not create modules that the brief does not have.
> **OUTPUT:** A dependency list ("X needs Y"), then a table with columns Person, Level 0–1, Level 2–3, Level 4–5.
> **EXAMPLE row:** `| A | skeleton, common, contracts, then wallet + audit | payment application and web | ... |`

### Prompt 2: Design-pattern notes

> **ROLE:** Act as a software design reviewer who grades design-pattern use.
> **CONTEXT:** PayLink already uses State (payment life cycle), Strategy (fees), Chain of Responsibility (fraud
> checks), Adapter (3 billers) and Factory (choosing the biller adapter). They were introduced in known commits, for
> example `d81dffc` → `47d58f5` for State.
> **TASK:** Write one short note per pattern, plus a table that maps each pattern to its folders.
> **INPUT:** The packages `payment/domain/state`, `fees/domain`, `fraud/domain` and `billerintegration`, and `git log`
> for those folders.
> **CONSTRAINTS:** Every note follows brief Phase 2 item 3: problem, code before, AI prompt and answer, critique,
> final code. Copy method signatures exactly from the code. Take the "code before" from the commit before the
> refactor. Do not invent our prompts or our critique; leave a marked placeholder for them.
> **OUTPUT:** `docs/patterns/README.md` (the table) and `01-state.md` … `05-factory.md`.

### Prompt 3: Local deploy pipeline, coverage gate and reports

> **ROLE:** Act as a DevOps engineer and quality reviewer.
> **CONTEXT:** PayLink runs with Docker Compose (app, SQL Server, RabbitMQ, 3 mock billers) and has a GitHub Actions
> workflow that builds, lints and tests. The team laptop runs Windows with PowerShell 5.1.
> **TASK:** (1) Add a job that deploys to the laptop on every push to `main`, then runs a health check and rolls back
> if the check fails. (2) Make the build fail if domain line coverage is below 70%. (3) Write a one-page quality
> analysis and a one-page deployment comparison.
> **INPUT:** `.github/workflows/ci.yml`, `pom.xml`, `docker-compose.yml`, and brief Phase 2 items 2, 4, 6 and 7.
> **CONSTRAINTS:** Use a self-hosted runner, not the cloud. Rollback must use the previous Docker image, not a
> rebuild. Use only numbers we measured; mark anything not measured as "to measure". Scripts must work in Windows
> PowerShell 5.1.
> **OUTPUT:** The changed YAML and XML, three `.ps1` scripts (deploy, health check, rollback), and two Markdown reports
> of one page each.
