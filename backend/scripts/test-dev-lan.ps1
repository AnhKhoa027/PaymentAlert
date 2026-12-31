[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$backend = Split-Path -Parent $PSScriptRoot
$runtime = Join-Path $backend 'build/dev-lan'
$ca = Join-Path $runtime 'android-res/raw/dev_lan_ca.pem'
$addressFile = Join-Path $runtime 'lan-address.txt'
$node = (Get-Command node.exe -CommandType Application).Source
if (-not (Test-Path -LiteralPath $ca -PathType Leaf) -or -not (Test-Path -LiteralPath $addressFile -PathType Leaf)) {
    throw 'Start the dev LAN services first.'
}
$lanAddress = (Get-Content -LiteralPath $addressFile -Raw).Trim()

$listeners = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
$nodeListeners = @($listeners | Where-Object Port -eq 8788)
$caddyListeners = @($listeners | Where-Object Port -eq 8443)
if ($nodeListeners.Count -ne 1 -or $nodeListeners[0].Address.ToString() -ne '127.0.0.1' -or
    $caddyListeners.Count -ne 1 -or $caddyListeners[0].Address.ToString() -ne $lanAddress) {
    throw 'Unexpected listen addresses for Node or Caddy.'
}

& $node (Join-Path $PSScriptRoot 'probe-dev-lan.mjs') test $lanAddress $ca
if ($LASTEXITCODE -ne 0) { throw 'Dev LAN HTTPS integration test failed.' }

Write-Host 'PASS: listen addresses, verified HTTPS, Firebase readiness, unauthenticated 401, wrong hostname rejected.'
