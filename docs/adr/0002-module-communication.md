# ADR-0002: Module communication – In-process ports for the money path, RabbitMQ events for Notifications and Reconciliation

| Field      | Value |
|------------|-------|
| Status     | Accepted |
| Date       | 2026-12-10 |
| Deciders   | PayLink team (architecture lead, quality and DevOps lead) |
| Supersedes | – |
| Related    | [ADR-0001](0001-architecture-style.md), [ADR-0003](0003-data-ownership.md) |

## 1. Context

ADR-0001 makes PayLink a hexagonal modular monolith. This ADR decides **how the modules talk
to each other at runtime**: synchronously or asynchronously, in-process or through a broker.

The interactions fall into two groups with opposite needs:

| Group | Interactions | What matters most |
|-------|--------------|-------------------|
| **Money path** | Payment → Fraud, Fees, Wallet (hold / capture / release), Biller Integration, Audit | Atomicity, an immediate answer to the customer, no double charge (hard cases 1, 4) |
| **Side effects** | Payment → Notifications (SMS, push), Payment → Reconciliation, Reconciliation → Payment (settlement confirms an Unknown payment) | The payment must not wait for or fail because of them (hard case 5); tolerate duplicates (hard case 6); eventual consistency is acceptable |

The brief requires "one asynchronous flow (events inside the application first, then through a
broker in Phase 2)" and that Notifications and Reconciliation evolve "through a message broker
or event bus … running in docker compose".

### Decision drivers

| ID | Driver |
|----|--------|
| D1 | Correctness: the money path is all-or-nothing |
| D2 | Resilience: an SMS-provider or Reconciliation outage never blocks or fails a payment |
| D3 | Modifiability: adding a consumer (new channel, analytics) does not change Payment |
| D4 | Reliability: no event is lost, duplicates are harmless |
| D5 | Performance: 100 payments/s; customer response not delayed by side effects |
| D6 | Simplicity: runnable in Docker Compose, understandable by every team member |

## 2. Options considered

### Option A – Everything synchronous and in-process

Payment calls `NotificationService.send()` and Reconciliation directly.

- **Pros:** simplest; easy to debug; one call stack.
- **Cons:** temporal coupling. If the SMS provider is slow, the customer waits; if it throws,
  the payment may roll back, which **violates hard case 5**. Payment depends on Notifications, which
  breaks D3 and the dependency rule of ADR-0001.

### Option B – Synchronous ports for the money path, in-process Spring events for side effects

Payment publishes domain events through `ApplicationEventPublisher`; Notifications and
Reconciliation listen with `@TransactionalEventListener(phase = AFTER_COMMIT)` + `@Async`.

- **Pros:** decouples Payment from listeners (D3); no extra infrastructure; the first step the
  brief asks for (Lab 8 refactoring).
- **Cons:** events live only in memory. If the application crashes after commit but before
  a listener runs, the event is **lost** (D4). Listeners share the process, so there is no
  independent restart or scaling, and the brief's "through a broker" requirement is not met.

### Option C – Synchronous ports for the money path, RabbitMQ events for side effects *(chosen)*

As B, but the `PaymentEventPublisher` port gets a RabbitMQ adapter, fed by a transactional
outbox. Notifications and Reconciliation consume from durable queues.

- **Pros:** money path stays atomic and fast (D1, D5); side effects survive crashes and outages
  (D2, D4); new consumers subscribe without touching Payment (D3); meets the brief.
- **Cons:** one more container to run and monitor; at-least-once delivery means consumers must
  deduplicate; eventual consistency for notifications and reports; harder end-to-end tracing.

### Option D – Event choreography for everything, including the money path

Fraud, Fees, Wallet and Payment exchange events through the broker (saga).

- **Pros:** maximum decoupling; ready for microservices.
- **Cons:** the hold–charge–state change is no longer one transaction. It needs compensations,
  correlation and timeouts for every step, and introduces windows where money is in an
  inconsistent state, which **directly threatens D1**. It is much harder to test and to explain. Rejected.

### Broker sub-decision – RabbitMQ vs Apache Kafka

| Criterion | RabbitMQ | Kafka |
|-----------|----------|-------|
| Fit to need (a few event types, work queues with retry) | ✅ queues, routing keys, dead-letter queues built in | ⚠️ log-oriented; retry/DLQ must be built |
| Docker Compose footprint | ✅ one small container + management UI | ⚠️ broker + KRaft/controller config, heavier |
| Spring support | ✅ Spring AMQP, mature | ✅ Spring Kafka, mature |
| Replay / very high throughput | ⚠️ limited | ✅ strong |
| Team familiarity / learning cost | ✅ low | ⚠️ higher |

Our volume (≈ 100 payments/s → a few hundred events/s) does not need Kafka's throughput or
replay. **RabbitMQ is chosen for fit and simplicity, not popularity** (Week 6, mistake #5).

## 3. Decision

**Option C.** Communication is split by *what the interaction needs*.

### 3.1 Money path – synchronous, in-process, through ports

`PaymentService` calls other modules only through their `port/in` interfaces
(`CheckFraudUseCase`, `CalculateFeeUseCase`, `HoldFundsUseCase`, `CaptureHoldUseCase`,
`ReleaseHoldUseCase`, `RecordAuditUseCase`) and calls billers through its own
`port/out/BillerGateway`.

The external biller call is **never made inside an open database transaction**:

```
TX-1 (one SQL Server transaction)
  find by idempotency key → create Payment(Initiated) → fraud checks → fee
  → lock wallet row (UPDLOCK / PESSIMISTIC_WRITE) → hold funds + ledger entry + audit
  → state FundsHeld → SentToBiller → write outbox row(s)
COMMIT
        │
        ▼  BillerGateway.pay(...)  (outside any transaction, 10 s timeout, per-biller bulkhead)
        │
TX-2
  PAID     → capture hold, fee income, agent commission, audit → Completed  → outbox PaymentCompleted
  REFUSED  → Failed → release hold → Refunded                               → outbox PaymentFailed / PaymentRefunded
  TIMEOUT  → Unknown (money stays held), schedule RetryCommand 1/5/15 min   → outbox PaymentUnknown
COMMIT
```

This keeps every money movement atomic while preventing a slow biller from holding database
locks for up to 10 seconds.

TopUpNet callbacks and Unknown re-queries enter through `adapter/in` and run as their own TX-2,
deduplicated by `(payment_reference, callback_id)` (hard case 6).

### 3.2 Side effects – asynchronous events through RabbitMQ

**Port and adapters**

- `payment.port.out.PaymentEventPublisher`: owned by Payment (ADR-0001 rule 2).
- Step 1 adapter: `SpringPaymentEventPublisher` (in-process, `AFTER_COMMIT` + `@Async`), used
  to build and test the listeners early.
- Step 2 adapter: `OutboxPaymentEventPublisher` + `OutboxRelay` → RabbitMQ. Switching from step 1
  to step 2 changes **only adapters and configuration**, which demonstrates the hexagon.

**Transactional outbox**

1. Inside TX-1/TX-2 the event is inserted into `payment.outbox_events` (same transaction as the
   state change), so an event exists **if and only if** the state change committed.
2. `OutboxRelay` (scheduled, every 500 ms) publishes unsent rows to RabbitMQ with publisher
   confirms, then marks them sent.
3. If RabbitMQ is down, rows accumulate and are sent when it returns. Payments are unaffected.

**Topology**

| Element | Name |
|---------|------|
| Exchange (topic, durable) | `paylink.events` |
| Routing keys | `payment.completed`, `payment.failed`, `payment.refunded`, `payment.unknown`, `payment.rejected`, `settlement.matched` |
| Queue | `notifications.payment-events` ← `payment.*` |
| Queue | `reconciliation.payment-events` ← `payment.completed`, `payment.failed`, `payment.unknown`, `payment.refunded` |
| Queue | `payment.settlement-events` ← `settlement.matched` |
| Dead-letter | each queue has `<queue>.dlq` after 5 failed deliveries |

**Event contract (JSON, versioned)**

```json
{
  "eventId": "7f3c…-uuid",
  "eventType": "PaymentCompleted",
  "schemaVersion": 1,
  "occurredAt": "2026-12-15T10:42:07Z",
  "paymentReference": "PL-20261215-000123",
  "payerUserId": "uuid",
  "billerCode": "ELECTROCO",
  "amount": "350.00",
  "fee": "2.50",
  "currency": "EGP",
  "reason": null
}
```

Amounts are decimal strings, never floating point. Fields are added only in a
backward-compatible way; breaking changes increase `schemaVersion`.

**Consumers**

- **Notifications:** renders a template, calls `NotificationSender` (SMS, push adapters). The
  business rule "retry 3 times, then UNDELIVERED" is implemented in the Notifications domain with
  a persisted attempt counter, not left to broker redelivery, so it is visible and testable.
- **Reconciliation:** keeps its own read model of payment outcomes (ADR-0003). When the
  nightly settlement file lists an Unknown payment as paid, it publishes `settlement.matched`.
  Payment consumes it and performs the only automatic reconciliation transition,
  Unknown → Completed. Every other difference is only flagged for support.
- **Idempotency:** every consumer records `eventId` in its own `processed_events` table in the
  same transaction as its effect; a duplicate delivery is acknowledged and ignored
  ("at-least-once + dedupe = effectively once", Week 6).

### 3.3 Summary

| From → To | Style | Mechanism |
|-----------|-------|-----------|
| Payment → Fraud / Fees / Wallet / Audit | Sync, in-process | `port/in` interfaces, same DB transaction |
| Payment → Billers | Sync with timeout (ElectroCo, AquaCo), async callback (TopUpNet), batch file (NetCo) | `BillerGateway` port + adapters |
| Payment → Notifications | Async | Outbox → RabbitMQ `payment.*` |
| Payment → Reconciliation | Async | Outbox → RabbitMQ `payment.*` |
| Reconciliation → Payment | Async | RabbitMQ `settlement.matched` |

## 4. Consequences

### Positive

- Hard case 5 holds by construction: the payment commits before any notification is attempted.
- A new channel (email, WhatsApp) or a new consumer (daily totals, FR-28) is a new adapter or
  queue binding; Payment is unchanged.
- Notifications and Reconciliation can be restarted, or later extracted into their own
  containers, without touching the money path.
- No lost events after a crash or broker outage (outbox); no double side effects (dedupe).

### Negative / costs

- RabbitMQ adds a container, a health check and configuration to Docker Compose and CI.
- Two extra tables per consumer pattern (`outbox_events`, `processed_events`) and a relay job.
- Notifications and reconciliation data are eventually consistent (normally under a second).
- Debugging spans the broker, so every event and log line carries `paymentReference` as a
  correlation ID.
- Event schemas become a contract that must be versioned.

## 5. Compliance and verification

| Check | How |
|-------|-----|
| Payment does not depend on Notifications or Reconciliation | ArchUnit rule 5 (ADR-0001) |
| Hard case 5 – SMS provider down | Test: fake `NotificationSender` always fails → payment `Completed`; notification `UNDELIVERED` after 3 attempts |
| Hard case 6 – duplicate callback / event | Test: deliver the same callback/event twice → one state change, second logged and ignored |
| Broker outage | Demo: `docker compose stop rabbitmq` → payments still complete, outbox grows; start it → outbox drains, SMS sent |
| No event without commit | Test: force rollback in TX-2 → no outbox row, no message |
| Biller isolation (D4 of ADR-0001) | Test: AquaCo fake hangs → ElectroCo payments keep completing within SLA |

## 6. When to revisit

- Event volume or replay needs (for example audit streaming, analytics) outgrow RabbitMQ → consider Kafka.
- Notifications or Reconciliation are extracted into separate deployables. The contracts in this
  ADR already allow that; only deployment changes.
- A requirement appears that needs the money path to span services. That would require a saga
  and a new ADR superseding the "money path is in-process" rule.

## 7. References

- PayLink Student Brief, sections 2.2, 2.5, 2.6, 2.7 (hard cases 1, 2, 4, 5, 6), 3.4
- CS352 Week 6 – Messaging (publish/subscribe) style, trade-offs, rejected synchronous alternative
- Lab 8 – Event-driven refactor with `ApplicationEventPublisher`, `@Async` pitfall
- C. Richardson, *Microservices Patterns* – Transactional Outbox, Idempotent Consumer
- G. Hohpe & B. Woolf, *Enterprise Integration Patterns* – Dead Letter Channel, Message Channel
