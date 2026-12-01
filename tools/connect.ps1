<#
.SYNOPSIS
  Connect to the phone over Wireless debugging.

.DESCRIPTION
  First pairing (once per phone/PC pair):
    On the phone: Settings > Developer options > Wireless debugging > on >
    "Pair device with pairing code". Then:
      .\tools\connect.ps1 -Pair 192.168.1.23:37123 -Code 123456

  Later sessions (the debug port changes whenever Wireless debugging is switched on):
      .\tools\connect.ps1
  The phone is found through mDNS, or pass it explicitly:
      .\tools\connect.ps1 -Address 192.168.1.23:41234
#>
param(
    [string]$Pair,
    [string]$Code,
    [string]$Address
)

$ErrorActionPreference = 'Stop'
$adb = 'D:\Projects\Tools\android-sdk\platform-tools\adb.exe'
if (-not (Test-Path $adb)) { throw "adb not found at $adb" }

if ($Pair) {
    if (-not $Code) { throw 'Pass -Code with the six-digit pairing code shown on the phone.' }
    & $adb pair $Pair $Code
    if ($LASTEXITCODE -ne 0) { throw 'Pairing failed. Check the IP:port and code on the phone, and that both are on the same Wi-Fi.' }
}

if (-not $Address) {
    Write-Host 'Looking for the phone on the network (mDNS)...'
    $services = & $adb mdns services 2>$null
    $line = $services | Select-String '_adb-tls-connect\._tcp' | Select-Object -First 1
    if ($line) {
        $Address = ($line.Line -split '\s+' | Where-Object { $_ -match '^\d+\.\d+\.\d+\.\d+:\d+$' } | Select-Object -First 1)
    }
    if (-not $Address) {
        throw 'Phone not found. Make sure Wireless debugging is on and the phone is on the same Wi-Fi, or pass -Address IP:port from the Wireless debugging screen.'
    }
}

& $adb connect $Address
& $adb devices -l
