# One-time setup for running PayLink against a LOCAL SQL Server Express (no Docker).
# Java's JDBC driver can only connect over TCP, and the app logs in with a SQL login,
# but a fresh SQL Server Express install has TCP disabled and Windows-only authentication.
#
# This script (run in PowerShell AS ADMINISTRATOR):
#   1. enables TCP on port 1433 for the SQLEXPRESS instance
#   2. enables "SQL Server and Windows Authentication" (mixed mode)
#   3. restarts the SQL Server service
#
# Not needed when you use docker compose (step 2): the container is already configured.

param(
    [string]$InstanceName = 'SQLEXPRESS',
    [int]$Port = 1433
)

$ErrorActionPreference = 'Stop'

$isAdmin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole(
    [Security.Principal.WindowsBuiltInRole]::Administrator)
if (-not $isAdmin) { throw 'Run this script in PowerShell opened "As Administrator".' }

$root = 'HKLM:\SOFTWARE\Microsoft\Microsoft SQL Server'
$instanceId = (Get-ItemProperty "$root\Instance Names\SQL").$InstanceName
if (-not $instanceId) { throw "SQL Server instance '$InstanceName' not found." }
$server = "$root\$instanceId\MSSQLServer"

Write-Host "Enabling TCP on port $Port for $InstanceName ($instanceId)..."
Set-ItemProperty "$server\SuperSocketNetLib\Tcp" -Name Enabled -Value 1
Set-ItemProperty "$server\SuperSocketNetLib\Tcp\IPAll" -Name TcpPort -Value "$Port"
Set-ItemProperty "$server\SuperSocketNetLib\Tcp\IPAll" -Name TcpDynamicPorts -Value ''

Write-Host 'Enabling SQL Server and Windows Authentication mode...'
Set-ItemProperty $server -Name LoginMode -Value 2

$service = "MSSQL`$$InstanceName"
Write-Host "Restarting service $service..."
Restart-Service -Name $service -Force

Write-Host "Done. SQL Server now listens on localhost:$Port and accepts SQL logins."
