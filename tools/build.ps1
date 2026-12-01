<#
.SYNOPSIS
  Runs Gradle with this PC's JDK and Gradle home.

.DESCRIPTION
  On Windows a changed library jar is sometimes still held open by the Gradle daemon ("being used
  by another process"). The build is retried once after stopping the daemon.

.EXAMPLE
  .\tools\build.ps1 test :app:assembleDebug
#>
$env:JAVA_HOME = 'D:\Projects\Tools\jdk17'
$env:GRADLE_USER_HOME = 'D:\Projects\Tools\.gradle'
Set-Location (Split-Path $PSScriptRoot)
$out = & .\gradlew @args -q 2>&1
if ($LASTEXITCODE -ne 0 -and ($out -join "`n") -match 'being used by another process') {
    & .\gradlew --stop -q | Out-Null
    Start-Sleep 2
    $out = & .\gradlew @args -q 2>&1
}
$out | Where-Object { $_ -notmatch 'warning:|^w: ' }
exit $LASTEXITCODE
