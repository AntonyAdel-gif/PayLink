# Local deployment: pipeline, health check and rollback

Brief Phase 2, item 6: "On main it deploys the full stack locally (self-hosted runner or compose on a team laptop),
runs a health check, and documents a rollback step."

## 1. How it works

```
push / merge to main
   │
   ▼  GitHub Actions (.github/workflows/ci.yml)
build-test  ──►  docker (smoke test on GitHub's runner)  ──►  deploy  (team laptop, self-hosted runner)
compile, lint,    build images, compose up,                    scripts/deploy-local.ps1
tests, 70% domain health + endpoint checks,                      1. tag running image as paylink-app:previous
coverage gate     compose down                                   2. build images, tag paylink-app:<sha>
                                                                 3. docker compose up -d   (volumes kept)
                                                                 4. scripts/health-check.ps1
                                                                 5. unhealthy → scripts/rollback.ps1, job fails
```

| File | Purpose |
|---|---|
| `.github/workflows/ci.yml` (job `deploy`) | Runs only on a push to `main`, after `build-test` and `docker` pass |
| `.github/workflows/rollback.yml` | Manual rollback button (Actions → *Rollback local deployment* → *Run workflow*) |
| `scripts/deploy-local.ps1` | Deploys, checks health, rolls back automatically on failure |
| `scripts/health-check.ps1` | Waits for `/actuator/health` = UP (database + RabbitMQ), `/api/v1/status`, `/v3/api-docs` and the 3 mock billers |
| `scripts/rollback.ps1` | Restores `paylink-app:previous` (or a given `paylink-app:<sha>`), recreates only the app, runs the health check |

## 2. One-time setup of the self-hosted runner (team laptop)

1. Install **Docker Desktop** and start it. Check: `docker compose version`.
2. On GitHub: repository **Settings → Actions → Runners → New self-hosted runner → Windows**. Follow the commands
   shown there (download, `config.cmd`), and when asked for labels add **`paylink-local`**.
3. Start the runner (`run.cmd`, or install it as a service so it survives a restart).
4. The runner account must be able to run `docker` (Docker Desktop's `docker-users` group).
5. Optional: create a `.env` file in the runner's work folder to override the dev passwords
   (copy `.env.example`); it is git-ignored.

The `deploy` job waits in the queue until the runner is online, so the laptop must be on when merging to `main`.

## 3. Deploy by hand (same steps as the pipeline)

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\deploy-local.ps1 -Version (git rev-parse --short HEAD)
```

## 4. Rollback step

**Automatic:** if the health check fails after a deployment, `deploy-local.ps1` runs `rollback.ps1` and the
pipeline run turns red.

**Manual, from GitHub:** Actions → *Rollback local deployment* → *Run workflow*. Leave `paylink-app:previous` to undo
the last deployment, or enter `paylink-app:<short SHA>` to go back to a specific version.

**Manual, on the laptop:**

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\rollback.ps1
```
```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\rollback.ps1 -ToImage paylink-app:3b67d7e
```

List the versions you can roll back to:

```powershell
docker images paylink-app
```

**Database note.** Flyway migrations only go forward, and a rollback does not undo them. Our rule is that
migrations only *add* tables or columns, so an older app version still starts on a newer schema. If a migration
ever drops or renames something, take a backup first and restore it on rollback:

```powershell
docker compose exec db /opt/mssql-tools18/bin/sqlcmd -C -S localhost -U sa -P "<sa password>" -Q "BACKUP DATABASE paylink TO DISK='/var/opt/mssql/paylink.bak'"
```

## 5. Checking a deployment

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\health-check.ps1
```
```powershell
docker compose ps
```

Then open http://localhost:8080/swagger-ui.html.
