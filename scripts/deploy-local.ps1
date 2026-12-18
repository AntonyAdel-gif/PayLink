<#
.SYNOPSIS
  Deploys the full PayLink stack locally with docker compose, checks its health and rolls back on failure.

.DESCRIPTION
  Run by the CI "deploy" job on the team's self-hosted runner after every push to main,
  or by hand from the repository root.

  Steps:
    1. Keep the image that is running now as paylink-app:previous (the rollback target).
    2. Build all images (app + mock billers) and tag the new app image with the version (Git SHA).
    3. Start or update the stack with docker compose up -d. The database and RabbitMQ volumes are kept,
       so wallets, ledger and payments survive a deployment.
    4. Run scripts/health-check.ps1.
    5. If the health check fails, run scripts/rollback.ps1 automatically and exit with an error,
       so the pipeline run turns red.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File .\scripts\deploy-local.ps1 -Version (git rev-parse --short HEAD)
#>
param(
    [string]$Version = "local",
    [int]$HealthTimeoutSeconds = 240
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
Set-Location $repoRoot

function Invoke-Docker {
    param([string[]]$Arguments)
    Write-Host ">> docker $($Arguments -join ' ')"
    & docker @Arguments
    if ($LASTEXITCODE -ne 0) { throw "docker $($Arguments -join ' ') failed with exit code $LASTEXITCODE" }
}

function Test-ImageExists {
    param([string]$Image)
    & docker image inspect $Image *> $null
    return ($LASTEXITCODE -eq 0)
}

Write-Host "=== PayLink local deployment, version $Version ==="

# 1. Remember the running version so it can be restored.
if (Test-ImageExists "paylink-app:latest") {
    Invoke-Docker @("tag", "paylink-app:latest", "paylink-app:previous")
    Write-Host "Current image saved as paylink-app:previous (rollback target)."
} else {
    Write-Host "No earlier image found: this is the first deployment, there is nothing to roll back to."
}

# 2. Build the new images.
Invoke-Docker @("compose", "build", "app", "electroco", "aquaco", "topupnet")
Invoke-Docker @("tag", "paylink-app:latest", "paylink-app:$Version")

# 3. Start or update the stack (volumes are kept: no "down -v").
Invoke-Docker @("compose", "up", "-d", "--remove-orphans")

# 4. Health check.
& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot "health-check.ps1") -TimeoutSeconds $HealthTimeoutSeconds
if ($LASTEXITCODE -eq 0) {
    Write-Host "=== Deployment of $Version succeeded ==="
    Invoke-Docker @("compose", "ps")
    exit 0
}

# 5. Automatic rollback.
Write-Host "=== Deployment of $Version is NOT healthy: rolling back ==="
Invoke-Docker @("compose", "logs", "--no-color", "--tail", "100", "app")
& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot "rollback.ps1") -HealthTimeoutSeconds $HealthTimeoutSeconds
if ($LASTEXITCODE -eq 0) {
    Write-Host "Rolled back to the previous version. The failed version was $Version."
} else {
    Write-Host "Rollback did not restore a healthy stack. Follow the manual steps in docs/reports/local-deployment.md."
}
exit 1
