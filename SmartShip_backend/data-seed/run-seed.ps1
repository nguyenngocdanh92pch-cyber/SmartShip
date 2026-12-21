# ==============================================================================
# SmartShip Backend — One-Command Database Seeder (Windows PowerShell)
# Usage: .\data-seed\run-seed.ps1
# ==============================================================================
$ErrorActionPreference = "Stop"
$Utf8NoBom = New-Object System.Text.UTF8Encoding($false)
[Console]::OutputEncoding = $Utf8NoBom
$OutputEncoding = $Utf8NoBom

$SeedDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RootDir = Split-Path -Parent $SeedDir

# Load POSTGRES_USER and GATEWAY_PORT from .env if present
$PostgresUser = "smartship"
$GatewayPort = "8080"
$EnvFile = Join-Path $RootDir ".env"
if (Test-Path $EnvFile) {
    Get-Content $EnvFile | ForEach-Object {
        if ($_ -match '^POSTGRES_USER=(.+)$') { $PostgresUser = $Matches[1].Trim() }
        if ($_ -match '^GATEWAY_PORT=(.+)$')  { $GatewayPort  = $Matches[1].Trim() }
    }
}

function Wait-TableReady {
    param([string]$Database, [string]$TableName, [string]$ContainerName)
    for ($i = 1; $i -le 60; $i++) {
        $exists = docker exec smartship-postgres-core psql -U $PostgresUser -d $Database -tAc "SELECT to_regclass('public.$TableName');" 2>$null
        if ($exists -and $exists.Trim() -eq $TableName) {
            return
        }
        if ($i -eq 1) {
            Write-Host "  ... Waiting for $ContainerName to finish initializing [$Database.$TableName]..." -ForegroundColor Yellow
        }
        Start-Sleep -Seconds 2
    }
    Write-Host "`n[ERROR] Table '$TableName' in '$Database' was not created after 120s. Recent logs of ${ContainerName}:" -ForegroundColor Red
    docker logs --tail 30 $ContainerName
    throw "Service $ContainerName did not initialize table $TableName in time."
}

function Invoke-PostgresSeed {
    param([string]$Database, [string]$SqlFile)
    Write-Host "  -> Seeding PostgreSQL [$Database] from $(Split-Path -Leaf $SqlFile)..." -ForegroundColor Cyan
    $sqlContent = [System.IO.File]::ReadAllText($SqlFile, $Utf8NoBom).TrimStart([char]0xFEFF)
    $sqlContent | docker exec -i smartship-postgres-core psql -v ON_ERROR_STOP=1 -U $PostgresUser -d $Database | Out-Null
    if ($LASTEXITCODE -ne 0) {
        throw "Failed to seed database $Database from $SqlFile"
    }
}

Write-Host "`n=== SmartShip Data Seeder ===" -ForegroundColor Green

# 1. Verify Docker containers are running
$pgRunning = docker inspect -f '{{.State.Running}}' smartship-postgres-core 2>$null
if ($pgRunning -ne "true") {
    throw "Container 'smartship-postgres-core' is not running. Please run 'docker compose up -d' first!"
}

# 2. Wait for Spring Boot services to finish creating JPA tables
Wait-TableReady -Database "user_db"                 -TableName "users"             -ContainerName "smartship-auth-service"
Wait-TableReady -Database "user_profiles_db"        -TableName "user_profiles"     -ContainerName "smartship-user-service"
Wait-TableReady -Database "shipment_service_db"     -TableName "system_settings"   -ContainerName "smartship-shipment-service"
Wait-TableReady -Database "notification_service_db" -TableName "notification_logs" -ContainerName "smartship-notification-service"

# 3. Seed PostgreSQL Core databases
Invoke-PostgresSeed -Database "user_db"                 -SqlFile (Join-Path $SeedDir "01-auth-seed.sql")
Invoke-PostgresSeed -Database "user_profiles_db"        -SqlFile (Join-Path $SeedDir "02-user-seed.sql")
Invoke-PostgresSeed -Database "shipment_service_db"     -SqlFile (Join-Path $SeedDir "03-shipment-seed.sql")
Invoke-PostgresSeed -Database "notification_service_db" -SqlFile (Join-Path $SeedDir "04-notification-seed.sql")

# 3. Seed MongoDB (location-service)
Write-Host "  -> Seeding MongoDB [smartship_location] from 05-location-seed.js..." -ForegroundColor Cyan
$mongoJs = [System.IO.File]::ReadAllText((Join-Path $SeedDir "05-location-seed.js"), $Utf8NoBom).TrimStart([char]0xFEFF)
$mongoJs | docker exec -i smartship-mongodb sh -c 'mongosh --quiet -u "$MONGO_INITDB_ROOT_USERNAME" -p "$MONGO_INITDB_ROOT_PASSWORD" --authenticationDatabase admin' | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw "Failed to seed MongoDB smartship_location"
}

# 4. Seed Chatbot RAG Knowledge via API Gateway (generates pgvector embeddings automatically)
Write-Host "  -> Seeding Chatbot RAG knowledge via API Gateway (http://localhost:$GatewayPort)..." -ForegroundColor Cyan
try {
    $loginBody = '{"phoneNumber":"0901000001","password":"SmartShip@123"}'
    $loginRes = Invoke-RestMethod -Method Post -Uri "http://localhost:$GatewayPort/auth/login" `
        -ContentType "application/json; charset=utf-8" -Body $loginBody
    $adminToken = $loginRes.token
    $headers = @{ Authorization = "Bearer $adminToken" }

    $existing = Invoke-RestMethod -Method Get -Uri "http://localhost:$GatewayPort/chatbot/knowledge" -Headers $headers
    $existingTitles = @()
    if ($existing) { $existingTitles = $existing | ForEach-Object { $_.title } }

    $rulesJson = [System.IO.File]::ReadAllText((Join-Path $SeedDir "06-chatbot-knowledge.json"), $Utf8NoBom).TrimStart([char]0xFEFF)
    $rules = $rulesJson | ConvertFrom-Json
    $addedCount = 0
    foreach ($rule in $rules) {
        if ($existingTitles -notcontains $rule.title) {
            $payload = [System.Text.Encoding]::UTF8.GetBytes(($rule | ConvertTo-Json -Compress))
            Invoke-RestMethod -Method Post -Uri "http://localhost:$GatewayPort/chatbot/knowledge" `
                -Headers $headers -ContentType "application/json; charset=utf-8" -Body $payload | Out-Null
            $addedCount++
        }
    }
    Write-Host "     Chatbot knowledge synced (+$addedCount new rules indexed into pgvector)." -ForegroundColor Green
} catch {
    Write-Host "  [WARN] Could not seed Chatbot RAG via API Gateway (chatbot-service or api-gateway may still be starting): $($_.Exception.Message)" -ForegroundColor Yellow
    Write-Host "         SQL & MongoDB data succeeded. You can re-run .\data-seed\run-seed.ps1 once api-gateway is ready." -ForegroundColor Yellow
}

Write-Host "`n=== SEED COMPLETED SUCCESSFULLY ===" -ForegroundColor Green
Write-Host "Swagger UI: http://localhost:$GatewayPort/swagger-ui.html" -ForegroundColor White
Write-Host "`nDemo Accounts (Password for all: SmartShip@123):" -ForegroundColor White
Write-Host "  - ADMIN  (ACTIVE)  : 0901000001" -ForegroundColor Gray
Write-Host "  - SENDER (DIAMOND) : 0902000001" -ForegroundColor Gray
Write-Host "  - SENDER (SILVER)  : 0902000002" -ForegroundColor Gray
Write-Host "  - DRIVER (ACTIVE)  : 0903000001  (Wallet: 250,000 VND)" -ForegroundColor Gray
Write-Host "  - DRIVER (PENDING) : 0903000002  (Test 403 PENDING & Admin approve)" -ForegroundColor Gray
Write-Host "  - DRIVER (LOCKED)  : 0903000003  (Test 403 LOCKED)" -ForegroundColor Gray
Write-Host "Demo Vouchers: WELCOME15K, SMARTSHIP30 (active) | EXPIRED2025 (expired) | SOLDOUT10K (exhausted)`n" -ForegroundColor Gray
