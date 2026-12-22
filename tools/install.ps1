<#
.SYNOPSIS
  Installs the debug APK on the connected phone, launches it and optionally saves a screenshot.

.EXAMPLE
  .\tools\install.ps1 -Shot .shots\batch0.png
#>
param([string]$Shot)

$ErrorActionPreference = 'Stop'
$adb = 'D:\Projects\Tools\android-sdk\platform-tools\adb.exe'
$root = Split-Path $PSScriptRoot
$apk = Join-Path $root 'app\build\outputs\apk\debug\app-debug.apk'
if (-not (Test-Path $apk)) { throw "Build first: .\tools\build.ps1 :app:assembleDebug" }

# The phone can appear twice (mDNS auto-connect + explicit connect); use the first ready device.
if (-not $env:ANDROID_SERIAL) {
    $serial = & $adb devices | Select-Object -Skip 1 | Where-Object { $_ -match '\tdevice$' } |
        ForEach-Object { ($_ -split '\t')[0] } | Select-Object -First 1
    if (-not $serial) { throw 'No device connected. Run .\tools\connect.ps1, or start the Braindance emulator.' }
    $env:ANDROID_SERIAL = $serial
}

& $adb install -r --user 0 $apk
if ($LASTEXITCODE -ne 0) { throw 'Install failed (is the device connected?)' }
& $adb shell am start -n app.mirudex.debug/app.mirudex.MainActivity | Out-Null

if ($Shot) {
    Start-Sleep 2
    $path = Join-Path $root $Shot
    New-Item -ItemType Directory -Force (Split-Path $path) | Out-Null
    & $adb shell screencap -p /sdcard/mirudex_shot.png
    & $adb pull /sdcard/mirudex_shot.png $path | Out-Null
    & $adb shell rm /sdcard/mirudex_shot.png
    Write-Host "Screenshot: $path"
}
