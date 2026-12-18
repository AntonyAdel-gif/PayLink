<#
.SYNOPSIS
  Health check after a local deployment: waits until PayLink and its dependencies are UP.

.DESCRIPTION
  Used by scripts/deploy-local.ps1, scripts/rollback.ps1 and the CI "deploy" job.
  It passes only when all of these are true before the timeout:
    1. /actuator/health answers "status":"UP" (this includes SQL Server and RabbitMQ),
    2. /api/v1/status answers 200,
    3. /v3/api-docs answers 200 (the OpenAPI documentation is served),
    4. the mock billers answer on their health endpoints (they are needed for the demo).
  Exit code 0 = healthy, 1 = not healthy in time.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File .\scripts\health-check.ps1
  powershell -ExecutionPolicy Bypass -File .\scripts\health-check.ps1 -TimeoutSeconds 300
#>
param(
    [string]$BaseUrl = "http://localhost:8080",
    [string[]]$MockBillerUrls = @("http://localhost:8081", "http://localhost:8082", "http://localhost:8083"),
    [int]$TimeoutSeconds = 240,
    [int]$IntervalSeconds = 5
)

$ErrorActionPreference = "Stop"

function Test-Url {
    param([string]$Url, [string]$MustContain)
    try {
        $response = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 5 -Headers @{ Accept = "application/json" }
        if ($response.StatusCode -ne 200) { return $false }
        if (-not $MustContain) { return $true }
        # Windows PowerShell 5.1 returns some JSON content types (e.g. actuator's
        # application/vnd.spring-boot.actuator.v3+json) as a byte array, so read the raw body as UTF-8.
        $body = [System.Text.Encoding]::UTF8.GetString($response.RawContentStream.ToArray())
        return ($body -match [regex]::Escape($MustContain))
    } catch {
        return $false
    }
}

$checks = @(
    @{ Name = "PayLink health (database + RabbitMQ)"; Url = "$BaseUrl/actuator/health"; MustContain = '"status":"UP"' },
    @{ Name = "PayLink status endpoint";               Url = "$BaseUrl/api/v1/status";   MustContain = $null },
    @{ Name = "OpenAPI documentation";                 Url = "$BaseUrl/v3/api-docs";     MustContain = $null }
)
foreach ($mock in $MockBillerUrls) {
    $checks += @{ Name = "Mock biller $mock"; Url = "$mock/actuator/health"; MustContain = '"status":"UP"' }
}

$deadline = (Get-Date).AddSeconds($TimeoutSeconds)
$pending = [System.Collections.ArrayList]@($checks)

Write-Host "Health check: waiting up to $TimeoutSeconds s for $($checks.Count) checks..."
while ($pending.Count -gt 0 -and (Get-Date) -lt $deadline) {
    foreach ($check in @($pending)) {
        if (Test-Url -Url $check.Url -MustContain $check.MustContain) {
            Write-Host ("  [ OK ] {0}  ({1})" -f $check.Name, $check.Url)
            [void]$pending.Remove($check)
        }
    }
    if ($pending.Count -gt 0) { Start-Sleep -Seconds $IntervalSeconds }
}

if ($pending.Count -gt 0) {
    foreach ($check in $pending) {
        Write-Host ("  [FAIL] {0}  ({1})" -f $check.Name, $check.Url)
    }
    Write-Host "Health check FAILED."
    exit 1
}

Write-Host "Health check passed: PayLink is UP."
exit 0
