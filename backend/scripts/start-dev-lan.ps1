[CmdletBinding()]
param([string]$LanAddress = $env:PAYMENTALERT_LAN_ADDRESS, [string]$CaddyPath)

$ErrorActionPreference = 'Stop'
$backend = Split-Path -Parent $PSScriptRoot
$runtime = Join-Path $backend 'build/dev-lan'
$state = Join-Path $runtime 'processes.json'
$config = Join-Path $PSScriptRoot 'Caddyfile.dev-lan'
$entry = Join-Path $backend 'dist/src/standalone.js'
$node = (Get-Command node.exe -CommandType Application).Source
$probe = Join-Path $PSScriptRoot 'probe-dev-lan.mjs'
if (-not $LanAddress) { throw 'Pass -LanAddress with the private IPv4 address of the Wi-Fi or LAN interface.' }
$url = & $node $probe url $LanAddress
if ($LASTEXITCODE -ne 0) { throw 'LAN address must be a private IPv4 address.' }
$addresses = [Net.NetworkInformation.NetworkInterface]::GetAllNetworkInterfaces() | ForEach-Object {
    $_.GetIPProperties().UnicastAddresses | ForEach-Object { $_.Address.IPAddressToString }
}
if ($LanAddress -notin $addresses) { throw 'The selected LAN address is not assigned to this computer.' }

if (-not $CaddyPath) {
    $installed = Get-ChildItem "$env:LOCALAPPDATA/Microsoft/WinGet/Packages/CaddyServer.Caddy*/caddy.exe" -ErrorAction SilentlyContinue |
        Select-Object -First 1
    if ($installed) { $CaddyPath = $installed.FullName }
    else { $CaddyPath = (Get-Command caddy.exe -CommandType Application -ErrorAction Stop).Source }
}
$CaddyPath = (Resolve-Path -LiteralPath $CaddyPath).Path
if (-not (Test-Path -LiteralPath $entry -PathType Leaf)) {
    throw 'Build the backend first with npm ci and npm run build:prod in backend/.'
}

New-Item -ItemType Directory -Force -Path $runtime | Out-Null
$lock = [IO.File]::Open((Join-Path $runtime 'operation.lock'), 'OpenOrCreate', 'ReadWrite', 'None')
$started = @()
$envOverrides = @{
    PAYMENTALERT_ENV = 'development'; FIREBASE_PROJECT_ID = 'paymentalert-dfcad'; GCLOUD_PROJECT = 'paymentalert-dfcad'
    HOST = '127.0.0.1'; PORT = '8788'; PAYMENTALERT_API_BASE_URL = $url; PAYMENTALERT_LAN_ADDRESS = $LanAddress
    PAYMENTALERT_TRUST_PROXY = 'true'
    PAYMENTALERT_ACCOUNT_DELETION_QUEUE = 'false'; XDG_DATA_HOME = $runtime; XDG_CONFIG_HOME = $runtime
}
$previous = @{}
try {
    if (Test-Path -LiteralPath $state) { throw 'Run stop-dev-lan.ps1 before starting again.' }
    $listeners = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    if ($listeners.Port -contains 8443 -or $listeners.Port -contains 8788) { throw 'TCP 8443 or 8788 is already in use.' }

    foreach ($name in $envOverrides.Keys) {
        $previous[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
        [Environment]::SetEnvironmentVariable($name, $envOverrides[$name], 'Process')
    }
    & $CaddyPath validate --config $config --adapter caddyfile
    if ($LASTEXITCODE -ne 0) { throw 'Caddy configuration validation failed.' }

    $started += Start-Process -FilePath $node -ArgumentList 'dist/src/standalone.js' -WorkingDirectory $backend `
        -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $runtime 'node.log') `
        -RedirectStandardError (Join-Path $runtime 'node-error.log')
    $started += Start-Process -FilePath $CaddyPath -ArgumentList "run --config `"$config`" --adapter caddyfile" `
        -WorkingDirectory $runtime -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $runtime 'caddy.log') `
        -RedirectStandardError (Join-Path $runtime 'caddy-error.log')

    $rootCa = Join-Path $runtime 'caddy/pki/authorities/local/root.crt'
    $caDir = Join-Path $runtime 'android-res/raw'
    $ca = Join-Path $caDir 'dev_lan_ca.pem'
    $healthy = $false
    for ($attempt = 0; $attempt -lt 20; $attempt++) {
        if ($started.HasExited -contains $true) { throw "A service exited. Check logs in $runtime." }
        if (Test-Path -LiteralPath $rootCa -PathType Leaf) {
            & $node $probe health $LanAddress $rootCa
            if ($LASTEXITCODE -eq 0) { $healthy = $true; break }
        }
        Start-Sleep -Milliseconds 500
    }
    if (-not $healthy) { throw "HTTPS health check failed. Check logs in $runtime." }
    New-Item -ItemType Directory -Force -Path $caDir | Out-Null
    Copy-Item -LiteralPath $rootCa -Destination $ca -Force
    Set-Content -LiteralPath (Join-Path $runtime 'lan-address.txt') -Value $LanAddress -Encoding ASCII
    $identities = foreach ($service in $started) {
        @{ id = $service.Id; ticks = $service.StartTime.ToUniversalTime().Ticks.ToString(); path = $service.Path }
    }
    ConvertTo-Json -InputObject @($identities) | Set-Content -LiteralPath $state -Encoding UTF8
} catch {
    for ($index = $started.Count - 1; $index -ge 0; $index--) {
        if (-not $started[$index].HasExited) { $started[$index].Kill() }
    }
    throw
} finally {
    foreach ($name in $previous.Keys) { [Environment]::SetEnvironmentVariable($name, $previous[$name], 'Process') }
    $lock.Dispose()
}

Write-Host "HTTPS health OK: $url/health"
Write-Host "Android CA: $ca"
& $node $probe ready $LanAddress $ca
if ($LASTEXITCODE -ne 0) {
    throw "HTTPS is running, but Firebase readiness failed. Check ADC and logs in $runtime, then retry /ready."
}
Write-Host "Firebase readiness OK: $url/ready"
