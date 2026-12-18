# PayLink

**A bill-payment and wallet backend.** Customers pay electricity, water, mobile and internet bills from a digital wallet, through the app or through an agent's terminal.

Year-work project for **Software Design & Architecture**.
Instructor: Dr. Desoky Abd el Qawy · TA: Sara Abu Sena

> **Status: Phase 2 (final system).**
> All modules run against SQL Server, RabbitMQ and three mock billers: Accounts and Wallet, Biller Catalog, Payment Processing, Biller Integration, Fees and Commissions, Fraud Checks, Notifications, Reconciliation and Audit. The 8 hard cases and the ElectroCo v2 change request have automated tests, and every push to `main` is deployed locally with a health check and rollback.

---

## Contents

- [Run PayLink in two commands](#run-paylink-in-two-commands)
- [Try a payment](#try-a-payment)
- [Team](#team)
- [Tech stack](#tech-stack)
- [Architecture](#architecture)
- [Run without Docker](#run-without-docker)
- [Tests and coverage](#tests-and-coverage)
- [CI/CD pipeline and local deployment](#cicd-pipeline-and-local-deployment)
- [Project structure](#project-structure)
- [Documentation](#documentation)
- [How we work](#how-we-work)
- [Roadmap](#roadmap)

## Run PayLink in two commands

You need Docker Desktop (or Docker Engine with the compose plugin). No JDK, Maven or SQL Server is needed.

```powershell
git clone https://github.com/AntonyAdel-gif/PayLink.git
```
```powershell
cd PayLink; docker compose up --build
```

The first build takes a few minutes. When `docker compose ps` shows `app` as **healthy**, open:

| URL | What it shows |
| --- | --- |
| http://localhost:8080/swagger-ui.html | All REST endpoints (OpenAPI). Use it to try the system |
| http://localhost:8080/actuator/health | Health check, including SQL Server and RabbitMQ |
| http://localhost:8080/api/v1/status | Application status |
| http://localhost:15672 | RabbitMQ management UI (dev login in `docker-compose.yml`) |
| http://localhost:8081 / 8082 / 8083 | Mock ElectroCo / AquaCo / TopUpNet |

The compose stack has seven services:

| Service | What it does |
| --- | --- |
| `db` | SQL Server 2022. Data is kept in the `mssql-data` volume and exposed on host port `14330`, so it doesn't clash with a local SQL Server on 1433 |
| `db-init` | One-shot job: runs `db/init/*.sql` to create the `paylink` database and the `paylink_app` login, then exits |
| `rabbitmq` | RabbitMQ 4 with the management UI. Carries payment events to Notifications and Reconciliation (ADR-0002) |
| `app` | PayLink, built from the `Dockerfile`, on port 8080. Flyway migrates the schema on startup |
| `electroco` | Mock ElectroCo biller (REST/JSON, API v1 and signed v2), host port 8081 |
| `aquaco` | Mock AquaCo biller (SOAP-style XML, 2-4 s per call), host port 8082 |
| `topupnet` | Mock TopUpNet biller (asynchronous, calls back the app), host port 8083 |

Useful commands:

```powershell
docker compose ps
```
```powershell
docker compose logs -f app
```
```powershell
docker compose down
```
```powershell
docker compose down -v
```

`down -v` also deletes the database and RabbitMQ volumes, for a fresh start. The passwords in `docker-compose.yml` are dev-only defaults; to change them, copy `.env.example` to `.env` (git-ignored).

## Try a payment

In Swagger UI (every call that changes data needs the `X-User-Id` header):

1. `POST /api/v1/customers`: register a customer; note the `userId` and `walletId`.
2. `POST /api/v1/wallets/{walletId}/top-ups`: add 500.00 EGP.
3. `GET /api/v1/billers`, then `GET /api/v1/billers/{billerId}/services`: find the ElectroCo service.
4. `POST /api/v1/services/{serviceId}/inquiry` with meter `1234567890`: 350.00 + 2.50 fee = 352.50.
5. `POST /api/v1/payments` with headers `X-User-Id` and `Idempotency-Key`: the payment is **Completed**.
6. `GET /api/v1/payments/{reference}`: the full status history. The SMS is in `docker compose logs app`.

To see a **failed payment refunded**, make AquaCo refuse every payment, then pay AquaCo account `AQ-100200`:

```powershell
Invoke-RestMethod -Method Put -Uri http://localhost:8082/admin/behaviour -ContentType "application/json" -Body '{"mode":"REFUSE","errorCode":"E305"}'
```

The payment goes **Failed → Refunded** and the wallet balance comes back. More test accounts and failure switches (slow biller, duplicate callbacks, settlement lines) are in [`mock-billers/README.md`](mock-billers/README.md). To switch ElectroCo to API v2 (the change request), set `ELECTROCO_API_VERSION=v2` in `.env` and run `docker compose up -d`.

## Team

| Member | Student ID | Phase 1 role | Phase 2 role |
| --- | --- | --- | --- |
| Tony Michael | 20246030 | Requirements and product lead: [`docs/requirements.md`](docs/requirements.md) |  *Mock billers & biller integration, reconciliation module, v2 API, HC2, 3, 6, 7, 8 & Docker Compose* |
| Philopateer Bassem | 20245042 | Architecture lead: design diagrams in [`docs/design/`](docs/design/) |  *fees, ,fraud (TDD & Module), payment states (TDD), notification module, HC5* |
| Antony Adel | 20246023 | Quality and DevOps lead: application skeleton, Docker, CI pipeline |  *skelton, common, contracts & payment module & RabbitMQ & HC1, HC4* |

Roles rotate between phases, as the project brief requires.

## Tech stack

| Area | Choice |
| --- | --- |
| Language and framework | Java 25, Spring Boot 4.2 |
| Database | Microsoft SQL Server 2022, one schema per module |
| Schema migrations | Flyway (`src/main/resources/db/migration`, V1-V11) |
| Messaging | RabbitMQ 4 (Spring AMQP), transactional outbox |
| Build | Maven, run through the Maven wrapper (`mvnw`) |
| API docs | springdoc OpenAPI / Swagger UI |
| Tests | JUnit 5, Spring test slices, Testcontainers (SQL Server + RabbitMQ) for the hard cases |
| Architecture rules | ArchUnit (`ArchitectureTest`) |
| Lint, coverage | Checkstyle, JaCoCo (build fails below 70% line coverage on domain logic) |
| Containers | Docker, docker compose |
| CI/CD | GitHub Actions, self-hosted runner for the local deployment |
| Design diagrams | PlantUML |

## Architecture

A **hexagonal modular monolith**: one Spring Boot application, nine modules, each with a pure-Java `domain`, `port/in` (its public API), `port/out` (what it needs), `application` and `adapter` packages. The money path (fraud → fee → hold → biller → capture) runs in-process in SQL Server transactions; **Notifications and Reconciliation are event-driven through RabbitMQ**, fed by a transactional outbox.

| Decision | Record |
| --- | --- |
| Architecture style | [ADR-0001](docs/adr/0001-architecture-style.md) |
| How modules communicate | [ADR-0002](docs/adr/0002-module-communication.md) |
| Who owns which data | [ADR-0003](docs/adr/0003-data-ownership.md) |

Diagrams: [`docs/design/architecture-hexagonal.puml`](docs/design/architecture-hexagonal.puml) (components, ports, RabbitMQ) and [`docs/design/deployment.puml`](docs/design/deployment.puml) (containers). Design patterns (State, Strategy, Chain of Responsibility, Adapter, Factory): [`docs/patterns/`](docs/patterns/README.md).

## Run without Docker

You need JDK 25, SQL Server (Express is fine) and RabbitMQ. The wrapper (`mvnw`) downloads Maven for you.

1. **One time, in PowerShell as Administrator:** enable TCP and SQL logins on SQL Server Express.
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\scripts\enable-sqlserver-tcp.ps1
   ```
2. **One time:** create the `paylink` database (`db/init/01-create-database.sql`) and a SQL login that owns it. Then copy `config/application-local.example.yml` to `config/application-local.yml` and put the login's username and password in it. That file is git-ignored.
3. **Build, lint and test:**
   ```powershell
   .\mvnw.cmd checkstyle:check
   ```
   ```powershell
   .\mvnw.cmd clean verify
   ```
4. **Run:**
   ```powershell
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"
   ```

Settings come from environment variables (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `RABBITMQ_HOST`, biller URLs), with local defaults in `application.yml`, so the same jar runs on a laptop and in Docker.

## Tests and coverage

| Kind | Where | Runs with |
| --- | --- | --- |
| Unit and slice tests (369) | `src/test/java/com/paylink/<module>/` | `.\mvnw.cmd test` |
| Architecture rules (5 ArchUnit rules) | `src/test/java/com/paylink/ArchitectureTest.java` | `.\mvnw.cmd test` |
| 8 hard cases + ElectroCo v2 + outbox, against real SQL Server and RabbitMQ | `src/test/java/com/paylink/hardcases/*IT.java` | `.\mvnw.cmd verify` (needs Docker; skipped without it) |
| Mock billers | `mock-billers/` | `.\mvnw.cmd -f mock-billers/pom.xml verify` |

Line coverage on domain logic (`com.paylink.*.domain`) is **97.9%**; `verify` fails the build below **70%**. The report is in `target/site/jacoco/index.html`, and the CI run page shows the numbers per package.

## CI/CD pipeline and local deployment

[`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs on every push, on pull requests to `main` and on tags.

| Job | Steps |
| --- | --- |
| **Build, lint, test** | Compile, Checkstyle, unit tests, hard-case integration tests, JaCoCo coverage with the 70% domain gate, coverage summary on the run page, mock billers lint and test, upload reports and jar |
| **Docker image and compose smoke test** | Build all images, `docker compose up`, wait until every service is healthy, call the health, status, OpenAPI and mock biller endpoints, tear down |
| **Deploy locally** (push to `main` only) | On the team laptop (self-hosted runner, label `paylink-local`): [`scripts/deploy-local.ps1`](scripts/deploy-local.ps1) keeps the running image as `paylink-app:previous`, builds and starts the stack, runs [`scripts/health-check.ps1`](scripts/health-check.ps1), and rolls back automatically if the check fails |

**Rollback:** automatic on a failed health check; manual with *Actions → Rollback local deployment → Run workflow* ([`rollback.yml`](.github/workflows/rollback.yml)) or `powershell -ExecutionPolicy Bypass -File .\scripts\rollback.ps1`. Runner setup and rollback details: [`docs/reports/local-deployment.md`](docs/reports/local-deployment.md).

## Project structure

```text
PayLink/
├── .github/workflows/
│   ├── ci.yml                      Build, test, coverage gate, images, local deploy
│   └── rollback.yml                Manual rollback of the local deployment
├── config/                         Checkstyle rules, local settings example
├── db/init/                        Creates the database and app login (docker compose)
├── docs/
│   ├── requirements.md             Requirements pack
│   ├── adr/                        Architecture decision records 0001-0003
│   ├── design/                     PlantUML: use case, class, sequence, state, ER, architecture, deployment
│   ├── patterns/                   Five design-pattern notes + pattern-to-folder table
│   ├── reports/                    Quality analysis, deployment comparison, local deployment, final report
│   ├── change-request-electroco-v2.md
│   └── prompt-log.md
├── mock-billers/                   ElectroCo, AquaCo, TopUpNet mock servers (one Dockerfile)
├── scripts/                        deploy-local, health-check, rollback, SQL Server setup
├── settlement-files/               Nightly settlement CSVs read by Reconciliation
├── src/main/java/com/paylink/
│   ├── common/                     Money, integration events, RabbitMQ topology, web errors
│   ├── wallet/  catalog/  payment/  billerintegration/  fees/
│   └── fraud/  notifications/  reconciliation/  audit/
│       (each: domain/ port/in/ port/out/ application/ adapter/in/ adapter/out/)
├── src/main/resources/db/migration Flyway migrations V1-V11
├── src/test/java/com/paylink/      Unit tests per module, ArchitectureTest, hardcases/
├── Dockerfile                      Multi-stage build: JDK to build, JRE to run, non-root user, health check
├── docker-compose.yml
└── pom.xml
```

## Documentation

| Document | Contents |
| --- | --- |
| [`docs/requirements.md`](docs/requirements.md) | Problem summary, stakeholders, 29 user stories with Given/When/Then, 6 measurable NFRs, priorities, ambiguities and decisions |
| [`docs/design/`](docs/design/) | Use-case, class (overview + 5 detail), sequence ("pay a bill", "refund a failed payment"), payment state, ER, architecture and deployment diagrams |
| [`docs/adr/`](docs/adr/README.md) | Architecture style, module communication, data ownership |
| [`docs/patterns/`](docs/patterns/README.md) | State, Strategy, Chain of Responsibility, Adapter, Factory |
| [`docs/change-request-electroco-v2.md`](docs/change-request-electroco-v2.md) | The ElectroCo API v2 change and exactly which files changed |
| [`docs/reports/quality-analysis.md`](docs/reports/quality-analysis.md) | Performance, availability, modifiability |
| [`docs/reports/deployment-comparison.md`](docs/reports/deployment-comparison.md) | Local vs cloud VM vs managed containers |
| [`docs/reports/local-deployment.md`](docs/reports/local-deployment.md) | Self-hosted runner, deploy, health check, rollback |
| [`docs/reports/final-report.md`](docs/reports/final-report.md) | Phase 2 final report |
| [`docs/prompt-log.md`](docs/prompt-log.md) | AI prompts, answers and our verdicts |

To render the diagrams, use the PlantUML extension in VS Code or IntelliJ, or:

```powershell
java -jar plantuml.jar -tpng docs/design/*.puml
```

## How we work

- `main` is protected. Work happens on short-lived branches (`feat/...`, `fix/...`, `docs/...`) and reaches `main` through reviewed pull requests, merged with a merge commit so the TDD history (failing test → code → refactor) stays visible.
- Every push runs the CI pipeline; every push to `main` is deployed locally.
- Each phase is tagged (`phase-1`, `final`), and the tagged version is the one graded.
- When AI wrote more than half of a change, the commit message names the AI tool, as the project brief requires.

## Roadmap

**Phase 1 (due 25 November):**
- [x] Requirements pack
- [x] Design pack
- [x] Application skeleton with SQL Server
- [x] Dockerfile and docker compose
- [x] CI pipeline

**Phase 2 (due 18 December):**
- [x] Modules: Accounts and Wallet, Biller Catalog, Payment Processing, Biller Integration, Fees and Commissions, Notifications (plus Fraud Checks, Reconciliation, Audit)
- [x] Mock billers (ElectroCo, AquaCo, TopUpNet) in docker compose
- [x] Tests for the 8 hard cases, and at least 70% coverage on domain logic enforced in CI
- [x] 5 design patterns, ADRs in `docs/adr/`, event-driven Notifications and Reconciliation through RabbitMQ
- [x] ElectroCo API v2 change request
- [x] Local deployment from `main` with a health check and a rollback step
- [ ] Final report PDF, 8-minute demo video, Phase 2 prompt-log entries, tag `final`
