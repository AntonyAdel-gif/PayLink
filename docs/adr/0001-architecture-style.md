# ADR-0001: Architecture style – Hexagonal modular monolith

| Field      | Value |
|------------|-------|
| Status     | Accepted |
| Date       | 2026-12-10 |
| Deciders   | PayLink team (architecture lead, product lead, quality and DevOps lead) |
| Supersedes | – |
| Related    | [ADR-0002](0002-module-communication.md), [ADR-0003](0003-data-ownership.md) |

## 1. Context

PayLink is a bill-payment and digital-wallet backend. It holds customer money, calls four
external billers that speak different protocols, and must be built, tested and deployed
locally by a three-person team in about three weeks (Phase 2: 18 December 2026).

The forces that shape the structure of the system are:

- **Money correctness.** A hold, a ledger entry and a payment-state change must succeed or
  fail together. Hard cases 1 and 4 require zero double charges and zero negative balances.
- **Heterogeneous, changing integrations.** ElectroCo (REST/JSON), AquaCo (SOAP-style XML,
  2–4 s), TopUpNet (asynchronous with callback), NetCo (daily CSV). In Phase 2 ElectroCo
  ships API v2 (renamed fields, piasters instead of pounds, signed requests). The brief requires
  that this change touch *only* the ElectroCo integration.
- **Extensibility.** Hard case 8 and the individual discussion ask for a new biller, a new fee
  rule or a new notification channel to be added without changing existing modules.
- **Testability.** At least 70 % line coverage on domain logic, TDD evidence, and one
  automated test for each of the eight hard cases.
- **Course constraint.** The brief mandates "a layered or hexagonal modular monolith" first,
  then an event-driven or service-based evolution of Notifications and Reconciliation.
- **Technology.** Java 25, Spring Boot 4.2, SQL Server 2022, Flyway, Docker Compose,
  GitHub Actions (fixed in Phase 1).

### Decision drivers (from the Phase 1 non-functional requirements)

| ID | Quality attribute | Measure |
|----|-------------------|---------|
| D1 | Correctness | 0 double charges, 0 negative balances in concurrency and duplicate tests |
| D2 | Modifiability | Adding or changing a biller touches only Biller Integration + configuration |
| D3 | Testability | ≥ 70 % line coverage on domain logic, measured in CI |
| D4 | Resilience | An outage of one biller does not stop payments to other billers |
| D5 | Performance | 100 payments/s sustained for 1 minute against the mock billers |
| D6 | Auditability | 100 % of money movements have an audit record (who, when, why) |
| D7 | Delivery risk | Deliverable and explainable by a 3-person team before the deadline |

## 2. Options considered

### Option A – Layered modular monolith

One deployable unit, split into modules. Inside each module the classic layers
*Presentation → Business → Data Access*, each layer calling only the layer below.

- **Pros:** the simplest style; taught in Lab 8 and the Week 6 lecture; every team member
  already knows the Controller → Service → Repository shape; one ACID database transaction.
- **Cons:** the business layer depends *downwards* on data access and, in practice, on
  infrastructure (JPA, HTTP clients). Biller-specific details (XML, piasters, signatures) tend
  to leak into services, which threatens D2. The domain cannot be unit-tested without the
  layers below or heavy mocking (D3). Week 6 also names the "sinkhole" anti-pattern:
  requests that pass through layers with no logic.

### Option B – Hexagonal (ports and adapters) modular monolith

One deployable unit, split into business modules. Each module has a pure **domain** core,
**ports** (interfaces) that the core owns, and **adapters** that plug the outside world
(HTTP, database, billers, SMS, message broker) into those ports. All dependencies point inward.

- **Pros:** the biller problem *is* a ports-and-adapters problem: one `BillerGateway` port,
  one adapter per biller, so ElectroCo v2 is a single-adapter change (D2). The domain has no
  framework dependencies and is unit-tested with fake adapters (D3); hard cases 2, 3 and 5 become
  plain unit tests with a slow, refusing or failing fake. It is the Dependency Inversion
  Principle (Week 3, *Clean Architecture*) applied at system scale. It keeps the single ACID
  transaction of a monolith (D1) and a single deployable (D7).
- **Cons:** more interfaces and mapping code than layered; the team must learn and keep the
  dependency rule; a pure domain needs mapping between domain and persistence models.

### Option C – Microservices

Each module (Wallet, Payment, Catalog, Fees, Fraud, Biller Integration, Notifications,
Reconciliation) is an independently deployable service with its own database.

- **Pros:** independent scaling and deployment; strong fault isolation; matches how large
  payment companies eventually evolve.
- **Cons:** the payment flow (fraud → fee → hold → biller → capture) becomes a *distributed*
  transaction that needs sagas and compensations, which directly threatens D1. Week 2's First Law
  example applies in full: "network latency, distributed transaction failures, and extreme
  deployment complexity". Eight services, eight Dockerfiles, eight pipelines and eight databases
  are not deliverable by three people in three weeks (D7). Lab 8: microservices fit
  "several teams, clear domains", not "small team, early product".

### Comparison

| Driver | A – Layered monolith | B – Hexagonal monolith | C – Microservices |
|--------|:---:|:---:|:---:|
| D1 Correctness (ACID money path) | ✅ one transaction | ✅ one transaction | ❌ sagas, eventual consistency |
| D2 Modifiability (biller change isolated) | ⚠️ depends on discipline | ✅ enforced by ports | ✅ but costly |
| D3 Testability of domain | ⚠️ needs lower layers | ✅ pure domain + fakes | ⚠️ many contract tests |
| D4 Resilience (biller isolation) | ⚠️ | ✅ per-adapter timeout/bulkhead | ✅ |
| D5 Performance (100 TPS) | ✅ in-process calls | ✅ in-process calls | ⚠️ network hops |
| D6 Auditability | ✅ | ✅ audit port in same transaction | ⚠️ distributed audit |
| D7 Delivery risk | ✅ lowest | ✅ low | ❌ high |

## 3. Decision

**We adopt a hexagonal (ports and adapters) modular monolith** as the base architecture,
deployed as one Spring Boot application with one SQL Server database. Notifications and
Reconciliation are then evolved to event-driven communication through RabbitMQ
(see [ADR-0002](0002-module-communication.md)).

This is a deliberately *heterogeneous* architecture (Week 6: "a single style for the whole
system is the wrong answer"): hexagonal organises the code inside the deployable unit,
client-server handles the synchronous API, and publish/subscribe messaging handles the side
effects.

### 3.1 Modules

| Module | Package | Responsibility |
|--------|---------|----------------|
| Accounts and Wallet | `com.paylink.wallet` | Customers, agents, verification, wallets, ledger, holds, top-ups, refunds |
| Biller Catalog | `com.paylink.catalog` | Billers, services, required input fields, limits, enable/disable |
| Payment Processing | `com.paylink.payment` | Payment life cycle (State), idempotency, orchestration, retries (Command) |
| Biller Integration | `com.paylink.billerintegration` | One adapter per biller (Adapter + Factory), timeouts, callbacks |
| Fees and Commissions | `com.paylink.fees` | Fee strategies (Strategy), promotion, agent commission |
| Fraud Checks | `com.paylink.fraud` | Limit, velocity and blocked-account rules (Chain of Responsibility) |
| Notifications | `com.paylink.notifications` | SMS / push / email with retry (Observer → events) |
| Reconciliation | `com.paylink.reconciliation` | Settlement-file comparison and difference report |
| Audit | `com.paylink.audit` | Append-only audit log of money movements and admin actions |

### 3.2 Internal structure of every module

```
<module>/
  domain/            entities, value objects, State / Strategy / Chain classes – no Spring
  port/in/           use-case interfaces + request/response records (the module's public API)
  port/out/          interfaces the module needs (repositories, BillerGateway, EventPublisher, NotificationSender)
  application/       services implementing port/in, orchestrating domain + port/out
  adapter/in/        REST controllers, callback endpoints, schedulers, message listeners
  adapter/out/       JPA persistence, HTTP/XML biller clients, SMS, RabbitMQ publisher
```

### 3.3 Dependency rules

1. **Dependencies point inward:** `adapter → port → application → domain`. The domain never
   depends on application, ports, adapters or `org.springframework`.
2. **Ports are owned by the core that uses them.** `BillerGateway` and `PaymentEventPublisher`
   live in `payment.port.out`, not in Biller Integration or Notifications.
3. **Modules talk only through another module's `port/in`.** `port/in` methods return
   records/DTOs, never domain entities.
4. **No module refers to a concrete biller adapter.** Adapters are discovered by Spring
   component scanning and selected through `BillerGateway.supports(billerCode)`.
5. **Pragmatic exception (recorded trade-off):** domain classes may carry `jakarta.persistence`
   mapping annotations to avoid a separate persistence model and mapper for 25 tables. They may
   not use Spring annotations or Spring types. We accept slightly less purity in exchange for
   delivery time (D7); if this becomes a problem, persistence models move to `adapter/out`.

### 3.4 Supporting tactics

- **Virtual threads** (`spring.threads.virtual.enabled=true`, Java 25) so that slow billers
  (AquaCo 2–4 s, timeout 10 s) do not exhaust platform threads at 100 TPS (D5).
- **Per-adapter timeout and bulkhead/circuit breaker** in each biller adapter, so a slow or
  down biller cannot consume capacity needed by the others (D4).
- **Audit port in the same transaction** as every money movement (D6, see ADR-0003).

## 4. Consequences

### Positive

- The ElectroCo v2 change request is confined to `billerintegration/electroco/**` and its
  configuration; the report can show a diff that proves it.
- New billers, fee rules and notification channels are added as new adapters or strategies
  without editing existing modules (hard case 8, open/closed principle).
- Domain logic (states, fees, fraud rules, ledger arithmetic) is tested without Spring or a
  database, which makes TDD fast and the 70 % coverage target realistic.
- One deployable and one database keep Docker Compose, CI/CD and the local deployment simple.
- Module boundaries and owned data (ADR-0003) keep a later split into services possible.

### Negative / costs

- More types (ports, records, adapters) than a layered design; some boilerplate.
- All modules scale together; the whole application must be redeployed for any change.
- A defect such as a memory leak in one module can affect the whole process.
- The dependency rule must be enforced continuously, or the structure silently decays into
  layered spaghetti.

### Risks and mitigations

| Risk | Mitigation |
|------|------------|
| Developers bypass ports "just this once" | ArchUnit fitness functions in CI (section 5) fail the build |
| Domain entities leak across modules | `port/in` returns records only; ArchUnit rule per module pair |
| One slow biller exhausts threads | Virtual threads + per-adapter timeout and bulkhead |
| Monolith becomes a bottleneck later | Owned data and event contracts allow extraction of a module into a service (see 6) |

## 5. Compliance (fitness functions)

`src/test/java/com/paylink/ArchitectureTest.java` (ArchUnit) runs on every push:

1. Classes in `..domain..` do not depend on `org.springframework..`, `..adapter..` or `..application..`.
2. Classes in `..port..` and `..application..` do not depend on `..adapter..`.
3. No class outside `com.paylink.billerintegration..` depends on it.
4. A module depends on another module only through that module's `port.in` package.
5. `com.paylink.payment..` does not depend on `notifications` or `reconciliation`.

In addition, the ElectroCo v2 change is verified by `git diff --stat` between the
pre-change and post-change commits: only ElectroCo adapter files and configuration may appear.

## 6. When to revisit

This decision should be reconsidered (and this ADR superseded) if any of the following occurs:

- one module needs to scale independently, for example bill inquiry traffic grows 10× while
  payments do not;
- separate teams take ownership of separate modules and block each other's releases;
- the 100 TPS target rises beyond what a single instance plus database can sustain.

The first candidates to extract are Notifications and Reconciliation, which by ADR-0002 already
communicate only through events. Wallet and Payment stay together because they share
the money-path transaction (ADR-0003).

## 7. References

- PayLink Year Work Project – Student Brief, sections 2.4, 2.7, 3.1, 3.3, 3.4
- CS352 Week 2 – Laws of software architecture; Week 3 – SOLID, Dependency Inversion;
  Week 6 – Architecture styles case study (Layered, Messaging, "one style for everything" mistake)
- Lab 8 – Monolith to microservices, event-driven architecture
- R. C. Martin, *Clean Architecture* (2017); A. Cockburn, *Hexagonal Architecture* (2005);
  M. Richards & N. Ford, *Fundamentals of Software Architecture* (2020)
