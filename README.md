# PayLink

Bill-payment and wallet backend (Java 25, Spring Boot 4, Microsoft SQL Server, Flyway).

> Phase 1: empty application skeleton. Business modules are built in Phase 2.

## Project layout

| Path | What it is |
| --- | --- |
| `src/main/java/com/paylink` | Application code (`PayLinkApplication` is the entry point) |
| `src/main/resources/application.yml` | Configuration; DB settings come from env vars (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`) |
| `src/main/resources/db/migration` | Flyway schema migrations (`V1__...sql`, `V2__...sql`) |
| `src/test/java` | Tests |
| `db/init` | Script that creates the `paylink` database on a fresh SQL Server |
| `config/application-local.example.yml` | Template for your local DB credentials |
| `scripts/enable-sqlserver-tcp.ps1` | One-time setup for a local SQL Server Express |

## Run locally (without Docker)

Requirements: JDK 25, SQL Server (Express is fine). Maven is **not** needed: the wrapper (`mvnw`) downloads it.

1. One time, in PowerShell **as Administrator**: enable TCP and SQL logins on SQL Server Express.
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\scripts\enable-sqlserver-tcp.ps1
   ```
2. One time: create the `paylink` database (`db/init/01-create-database.sql`) and a SQL login that owns it,
   then copy `config/application-local.example.yml` to `config/application-local.yml` and put the login's
   username and password in it. That file is git-ignored.
3. Build and run the tests:
   ```powershell
   .\mvnw.cmd clean verify
   ```
4. Start the application:
   ```powershell
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"
   ```
   or run the built jar:
   ```powershell
   java -jar target\paylink.jar --spring.profiles.active=local
   ```

Then open:

- http://localhost:8080/api/v1/status - application status
- http://localhost:8080/actuator/health - health check (includes the database)
- http://localhost:8080/swagger-ui.html - OpenAPI documentation

## Run with Docker

Coming in the DevOps step 2 branch (`docker compose up`).
