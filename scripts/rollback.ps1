<#
.SYNOPSIS
  Rolls the local PayLink deployment back to the previous application image.

.DESCRIPTION
  scripts/deploy-local.ps1 tags the image that was running before each deployment as paylink-app:previous.
  This script puts that image back as paylink-app:latest, recreates only the app container
  (database, RabbitMQ and mock billers keep running, with their data), and runs the health check.

  Run automatically by deploy-local.ps1 when a deployment is unhealthy, by the manual
  "Rollback local deployment" workflow (.github/workflows/rollback.yml), or by hand:

    powershell -ExecutionPolicy Bypass -File .\scripts\rollback.ps1

  To go back to a specific version instead, pass its tag (deploy-local.ps1 tags every image with its Git SHA):

    powershell -ExecutionPolicy Bypass -File .\scripts\rollback.ps1 -ToImage paylink-app:3b67d7e

  Note: Flyway migrations only go forward. An older app version still starts on a newer schema as long as
  migrations only add tables or columns (our rule); a migration that drops or renames something needs a
  database backup restore instead (see docs/reports/local-deployment.md).
#>
param(
    [string]$ToImage = "paylink-app:previous",
    [int]$HealthTimeoutSeconds = 240
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
Set-Location $repoRoot

& docker image inspect $ToImage *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Host "Image $ToImage does not exist: there is no earlier version to roll back to."
    exit 1
}

Write-Host "=== Rolling back the app to $ToImage ==="
& docker tag $ToImage "paylink-app:latest"
if ($LASTEXITCODE -ne 0) { throw "docker tag failed" }

# --no-build: use the restored image, do not rebuild from the current source.
# --no-deps: recreate only the app; the database, RabbitMQ and mock billers keep running.
& docker compose up -d --no-build --no-deps --force-recreate app
if ($LASTEXITCODE -ne 0) { throw "docker compose up failed" }

& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot "health-check.ps1") -TimeoutSeconds $HealthTimeoutSeconds
if ($LASTEXITCODE -ne 0) {
    Write-Host "Rollback finished but the stack is still not healthy."
    exit 1
}

Write-Host "=== Rollback to $ToImage succeeded ==="
exit 0
