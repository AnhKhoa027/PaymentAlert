[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$runtime = Join-Path (Split-Path -Parent $PSScriptRoot) 'build/dev-lan'
if (-not (Test-Path -LiteralPath $runtime -PathType Container)) { return }
$state = Join-Path $runtime 'processes.json'
$lock = [IO.File]::Open((Join-Path $runtime 'operation.lock'), 'OpenOrCreate', 'ReadWrite', 'None')
try {
    if (-not (Test-Path -LiteralPath $state -PathType Leaf)) { return }
    $identities = Get-Content -LiteralPath $state -Raw | ConvertFrom-Json
    $services = @($identities)
    [array]::Reverse($services)
    foreach ($service in $services) {
        $process = Get-Process -Id $service.id -ErrorAction SilentlyContinue
        if ($process -and $process.StartTime.ToUniversalTime().Ticks.ToString() -eq $service.ticks -and
            $process.Path -eq $service.path) {
            $process.Kill()
            if (-not $process.WaitForExit(5000)) { throw "Process $($process.Id) did not stop." }
        }
    }
    Remove-Item -LiteralPath $state
    Write-Host 'PaymentAlert dev LAN stopped.'
} finally {
    $lock.Dispose()
}
