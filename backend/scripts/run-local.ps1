# Chạy standalone backend cục bộ trên Windows với cấu hình demo-* (KHÔNG dùng dự án thật)
[CmdletBinding()]
param(
  [ValidateSet("local", "emulator")]
  [string]$Mode = "emulator",
  [string]$ProjectId = "demo-paymentalert-local",
  [int]$Port = 8787,
  [string]$FirestoreEmulatorHost = "127.0.0.1:8080",
  [string]$AuthEmulatorHost = "127.0.0.1:9099",
  [switch]$EnableDeletionQueue,
  [string]$AllowedOrigins = "http://localhost:5173,http://127.0.0.1:5173"
)

$ErrorActionPreference = "Stop"

if ($ProjectId -notmatch '^demo-[a-z0-9-]+$') {
  throw "ProjectId cục bộ phải bắt đầu bằng 'demo-' để tránh chạm dữ liệu thật."
}

$conflicts = @($FirestoreEmulatorHost, $AuthEmulatorHost) | Where-Object {
  $_ -match "^(127\.0\.0\.1|localhost):$Port$"
}
if ($conflicts.Count -gt 0) {
  throw "Cổng standalone backend ($Port) trùng với cổng emulator ($($conflicts -join ', ')). Hãy chọn cổng khác (mặc định 8787)."
}

$backendDir = Split-Path -Parent $PSScriptRoot
Push-Location $backendDir
try {
  if (-not (Test-Path "node_modules")) {
    Write-Host "Đang cài đặt phụ thuộc backend..."
    npm.cmd ci --no-audit --no-fund
    if ($LASTEXITCODE -ne 0) { throw "npm ci thất bại." }
  }

  Write-Host "Đang build backend..."
  npm.cmd run build
  if ($LASTEXITCODE -ne 0) { throw "npm run build thất bại." }

  $env:PAYMENTALERT_ENV = $Mode
  $env:FIREBASE_PROJECT_ID = $ProjectId
  $env:GCLOUD_PROJECT = $ProjectId
  $env:PORT = "$Port"
  $env:HOST = "127.0.0.1"
  $env:PAYMENTALERT_API_BASE_URL = "http://127.0.0.1:$Port"
  $env:PAYMENTALERT_ADMIN_WEB_ORIGINS = $AllowedOrigins
  $env:PAYMENTALERT_ACCOUNT_DELETION_QUEUE = $EnableDeletionQueue.IsPresent.ToString().ToLowerInvariant()

  $env:FIRESTORE_EMULATOR_HOST = $FirestoreEmulatorHost
  $env:FIREBASE_AUTH_EMULATOR_HOST = $AuthEmulatorHost

  Write-Host "Khởi động PaymentAlert standalone backend ($Mode) tại http://127.0.0.1:$Port (project: $ProjectId)..."
  npm.cmd start
} finally {
  Pop-Location
}
