# PayLink

**A bill-payment and wallet backend.** Customers pay electricity, water, mobile and internet bills from a digital wallet, through the app or through an agent's terminal.

Year-work project for **Software Design & Architecture**.
Instructor: Dr. Desoky Abd el Qawy · TA: Sara Abu Sena

> **Status: Phase 1 (requirements, design, DevOps foundation).**
> The application is an empty Spring Boot skeleton connected to SQL Server. The business modules (wallet, payments, billers, fees, notifications) are built in Phase 2.

---

## Contents

- [Team](#team)
- [Tech stack](#tech-stack)
- [Quick start (Docker)](#quick-start-docker)
- [Run without Docker](#run-without-docker)
- [Project structure](#project-structure)
- [Documentation](#documentation)
- [CI pipeline](#ci-pipeline)
- [How we work](#how-we-work)
- [Roadmap](#roadmap)

## Team

| Member | Student ID | Phase 1 role |
| --- | --- | --- |
| Tony Michael | 20246030 | Requirements and product lead: [`docs/requirements.md`](docs/requirements.md) |
| Philopateer Bassem | 20245042 | Architecture lead: design diagrams in [`docs/design/`](docs/design/) |
| Antony Adel | 20246023 | Quality and DevOps lead: application skeleton, Docker, CI pipeline |

Roles rotate between phases, as the project brief requires.

## Tech stack

| Area | Choice |
| --- | --- |
| Language and framework | Java 25, Spring Boot 4.2 |
| Database | Microsoft SQL Server 2022 (Express works locally) |
| Schema migrations | Flyway (`src/main/resources/db/migration`) |
| Build | Maven, run through the Maven wrapper (`mvnw`), so no Maven install is needed |
| API docs | springdoc OpenAPI / Swagger UI |
| Tests, lint, coverage | JUnit 5, Checkstyle, JaCoCo |
| Containers | Docker, docker compose |
| CI | GitHub Actions |
| Design diagrams | PlantUML |

## Quick start (Docker)

You need Docker Desktop (or Docker Engine with the compose plugin). No JDK or SQL Server is needed.

```powershell
git clone https://github.com/AntonyAdel-gif/PayLink.git
```
```powershell
cd PayLink; docker compose up --build
```

When the `app` container is healthy, open:

| URL | What it shows |
| --- | --- |
| http://localhost:8080/api/v1/status | Application status |
| http://localhost:8080/actuator/health | Health check, including the database |
| http://localhost:8080/swagger-ui.html | OpenAPI documentation |

The compose stack has six services:

| Service | What it does |
| --- | --- |
| `db` | SQL Server 2022. Data is kept in the `mssql-data` volume and exposed on host port `14330`, so it doesn't clash with a local SQL Server on 1433 |
| `db-init` | One-shot job: runs `db/init/*.sql` to create the `paylink` database and the `paylink_app` login, then exits |
| `app` | PayLink, built from the `Dockerfile` and served on port 8080. Flyway migrates the schema on startup |
| `electroco` | Mock ElectroCo biller (REST/JSON, API v1 and signed v2), host port 8081 |
| `aquaco` | Mock AquaCo biller (SOAP-style XML, 2-4 s per call), host port 8082 |
| `topupnet` | Mock TopUpNet biller (asynchronous, calls back the app), host port 8083 |

The mock billers, their test data and their failure switches are described in [`mock-billers/README.md`](mock-billers/README.md).

The passwords in `docker-compose.yml` are dev-only defaults. To change them, copy `.env.example` to `.env`, which is git-ignored.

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

`down -v` also deletes the database volume, for a fresh start.

## Run without Docker

You need JDK 25 and SQL Server (Express is fine). The wrapper (`mvnw`) downloads Maven for you.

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

Database settings come from environment variables (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`), with local defaults in `application.yml`. That's why the same jar runs on a laptop and in Docker.

## Project structure

```text
PayLink/
├── .github/workflows/ci.yml        CI pipeline
├── config/
│   ├── checkstyle/checkstyle.xml   Lint rules
│   └── application-local.example.yml
├── db/init/                        Creates the database and app login (used by docker compose)
├── docs/
│   ├── requirements.md             Requirements pack
│   ├── PayLink_Requirements.pdf    Requirements pack (PDF)
│   ├── design/                     PlantUML diagrams (use case, class, sequence, state, ER)
│   └── phase1.pdf                  Phase 1 report
├── scripts/enable-sqlserver-tcp.ps1
├── src/
│   ├── main/java/com/paylink/      Application code
│   ├── main/resources/
│   │   ├── application.yml
│   │   └── db/migration/           Flyway migrations (V1__baseline.sql, ...)
│   └── test/java/com/paylink/      Tests
├── Dockerfile                      Multi-stage build: JDK to build, JRE to run, non-root user, health check
├── docker-compose.yml
└── pom.xml
```

## Documentation

| Document | Contents |
| --- | --- |
| [`docs/requirements.md`](docs/requirements.md) | Problem summary, stakeholders, 29 user stories with Given/When/Then criteria, 6 measurable NFRs, priorities, ambiguities and decisions |
| [`docs/design/`](docs/design/) | Use-case diagrams, domain class diagrams, sequence diagrams ("pay a bill", "refund a failed payment"), payment state diagram, ER diagram |
| [`docs/phase1.pdf`](docs/phase1.pdf) | Phase 1 report: requirements, design and DevOps foundation in one document |

To render the diagrams yourself, use the PlantUML extension in VS Code or IntelliJ, or the command line:

```powershell
java -jar plantuml.jar -tpng docs/design/*.puml
```

## CI pipeline

[`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs on every push to any branch, on pull requests to `main`, and on tags such as `phase-1`.

| Job | Steps |
| --- | --- |
| **Build, lint, test** | Compile, Checkstyle lint, JUnit tests with JaCoCo coverage (summary on the run page), upload the test reports, coverage report and jar |
| **Docker image and compose smoke test** | Build the image, `docker compose up`, wait for the app health check, call `/actuator/health`, `/api/v1/status` and `/v3/api-docs`, then tear down |

The coverage report is written to `target/site/jacoco/index.html`.

## How we work

- `main` is the stable branch. Work happens on short-lived branches named by type, such as `build/...`, `ci/...`, `docs/...` and `fix/...`.
- Changes reach `main` through pull requests.
- Every push runs the CI pipeline.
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
- [ ] Modules: Accounts and Wallet, Biller Catalog, Payment Processing, Biller Integration, Fees and Commissions, Notifications
- [x] Mock billers (ElectroCo, AquaCo, TopUpNet) in docker compose
- [ ] Tests for the 8 hard cases, and at least 70% coverage on domain logic enforced in CI
- [ ] 5 design patterns, ADRs in `docs/adr/`, event-driven Notifications and Reconciliation
- [ ] ElectroCo API v2 change request
- [ ] Local deployment from `main` with a health check and a rollback step
