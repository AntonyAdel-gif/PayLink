# Architecture Decision Records

Each ADR records one architecturally significant decision: its context, the options compared,
the decision, and its trade-offs. ADRs are never edited after acceptance. A changed decision
gets a new ADR that supersedes the old one.

| ADR | Title | Status | Date |
|-----|-------|--------|------|
| [0001](0001-architecture-style.md) | Architecture style – Hexagonal modular monolith | Accepted | 2026-12-10 |
| [0002](0002-module-communication.md) | Module communication – In-process ports for the money path, RabbitMQ events for Notifications and Reconciliation | Accepted | 2026-12-10 |
| [0003](0003-data-ownership.md) | Data ownership – One database, one schema per module, references by ID | Accepted | 2026-12-10 |

## Template

```
# ADR-NNNN: <decision title>
Status | Date | Deciders | Supersedes | Related
1. Context (forces, decision drivers)
2. Options considered (at least 2, pros/cons, comparison table)
3. Decision
4. Consequences (positive, negative, risks)
5. Compliance and verification (how we check it in CI or tests)
6. When to revisit
7. References
```
