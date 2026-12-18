# Quality analysis: performance, availability, modifiability

Brief Phase 2, item 4: a one-page analysis of our architecture choice
(hexagonal modular monolith + RabbitMQ events for Notifications and Reconciliation,
[ADR-0001](../adr/0001-architecture-style.md), [ADR-0002](../adr/0002-module-communication.md),
[ADR-0003](../adr/0003-data-ownership.md)).
Numbers marked *measured* come from the code, the configuration (`src/main/resources/application.yml`) or a test run
on 18 December 2026; numbers marked *to measure* still need the load test.

## 1. Performance — target: 100 payments/s for 1 minute (NFR)

| Tactic | Where | Effect |
|---|---|---|
| In-process calls on the money path | `PaymentService` → wallet, fees, fraud, audit ports | No network hop between modules; one SQL Server transaction per step (TX-1, TX-2) |
| Biller call **outside** the database transaction | `PaymentService` / `PaymentCompletionService` | A 2–4 s AquaCo call never holds a wallet row lock |
| Short row lock on one wallet only | `WalletRepository` (pessimistic lock) | Payments from *different* wallets do not wait for each other |
| Side effects are asynchronous | Outbox → RabbitMQ → Notifications / Reconciliation | SMS and reconciliation never add time to the customer's response |
| Outbox relay capacity | `paylink.outbox`: batch 100 every 500 ms | *measured config*: up to 200 events/s, above the ~100 events/s that 100 payments/s produce |

**Analysis.** The slowest part of a payment is the biller, not PayLink. ElectroCo answers in < 1 s, AquaCo in
2–4 s (mock). With a bulkhead of **20 concurrent calls per biller** (*measured config*), AquaCo alone can complete
about 20 ÷ 3 s ≈ **7 payments/s**; extra AquaCo payments are **not sent** and fail cleanly with `BILLER_BUSY`
(the hold is released). So 100 payments/s is reachable for a mix dominated by ElectroCo and TopUpNet
(TopUpNet answers "accepted" at once), but not for 100 AquaCo payments/s.

**Risks and next steps.** (1) *To measure:* run a k6 or JMeter test of 100 payments/s for 60 s against the compose
stack and record p95 latency and errors. (2) Request threads are platform threads (Tomcat default 200); enabling
virtual threads (`spring.threads.virtual.enabled: true`, Java 25) removes the thread limit for slow billers.
(3) Raise AquaCo's bulkhead only if AquaCo agrees to more parallel calls.

## 2. Availability — target: a biller outage does not stop payments to other billers (NFR)

| Failure | What happens | Evidence |
|---|---|---|
| One biller slow or down | Its calls time out after 10 s (Unknown, money held, re-queried after 1, 5, 15 min) or the bulkhead rejects them; **other billers keep their own 20 slots** | `BillerConnection` per biller; hard case 2 test |
| SMS provider down | Payment still completes; SMS retried 3 times, then UNDELIVERED | `HardCase5SmsProviderDownIT` |
| RabbitMQ down | Payments still complete; events wait in `payment.outbox_events` and are sent when RabbitMQ is back (publisher confirms) | `OutboxDeliveryIT` |
| PayLink restarts mid-payment | Unknown payments are found again by `UnknownPaymentRequeryJob`; nothing is refunded automatically | state rules, hard case 2 |
| Bad deployment | Health check fails → automatic rollback to `paylink-app:previous` | `scripts/deploy-local.ps1`, `scripts/rollback.ps1` |
| **SQL Server or the app container down** | **PayLink is down** (single instance) | known limitation |

**Analysis.** Failures *outside* PayLink (billers, SMS, broker) are isolated by timeouts, bulkheads, asynchronous
events and the outbox. The remaining single points of failure are the one app container and the one database: the
monolith is one deployable unit (ADR-0001 trade-off). Containers restart automatically (`restart: unless-stopped`)
and have Docker health checks. In the cloud, the next step is two app instances behind a load balancer (the app is
stateless; all state is in SQL Server and RabbitMQ) and a managed database with failover
(see [deployment-comparison.md](deployment-comparison.md)).

## 3. Modifiability — target: adding a biller touches only Biller Integration + configuration (NFR)

| Change | Files changed | Evidence |
|---|---|---|
| ElectroCo API v2 (renamed fields, piasters, signed requests) | 6 files in `billerintegration/electroco/` + 1 setting in `docker-compose.yml`; **no other module** | `docs/change-request-electroco-v2.md`, `ElectroCoV2ChangeRequestIT` |
| New biller | 1 new adapter class (+ configuration and a catalog row) | `HardCase8NewBillerIT` |
| New fee formula | 1 new `FeeStrategy` record + 1 mapper case | `docs/patterns/02-strategy.md` |
| New fraud rule | 1 new `FraudRule` subclass + 1 `linkWith` line | `docs/patterns/03-chain-of-responsibility.md` |
| New notification consumer | 1 new queue binding + listener; Payment unchanged | ADR-0002 |

**Analysis.** The hexagonal structure turns the likely changes of the brief (new billers, biller API versions, fee
rules, channels) into *additions* of adapters or strategies. The rules are enforced, not only documented: 5 ArchUnit
rules in `ArchitectureTest` fail the build if, for example, Payment imports a biller adapter or Notifications.
Testability supports change: **369 unit tests** and **97.9 % line coverage on domain logic** (*measured*, gate ≥ 70 %
in CI), plus 8 hard-case integration tests against real SQL Server and RabbitMQ.

**Cost of this quality.** More interfaces and DTO records than a layered design, and a shared money-path
transaction that keeps Wallet and Payment in one deployable unit (ADR-0003, rule 4).
