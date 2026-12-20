# Backs up the STMS PostgreSQL database (Windows PowerShell).
# Usage:  .\database\backup.ps1 [-Out file.dump]
# Requires the PostgreSQL bin folder (pg_dump) on PATH, e.g. C:\Program Files\PostgreSQL\16\bin
param([string]$Out = "stms-backup-$(Get-Date -Format yyyyMMdd-HHmmss).dump")
if (-not $env:PGHOST) { $env:PGHOST = "localhost" }
if (-not $env:PGUSER) { $env:PGUSER = "stms" }
if (-not $env:PGDATABASE) { $env:PGDATABASE = "stms" }
pg_dump --format=custom --no-owner --file="$Out"
Write-Host "Backup written to $Out"
