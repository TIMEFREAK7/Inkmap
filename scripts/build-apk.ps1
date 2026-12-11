# Builds this app's APK with the SSD's shared build script (build-apk.ps1 at the SSD root).
# Inkmap's build.gradle reads KEYSTORE_FILE, KEYSTORE_PASSWORD, KEY_ALIAS and KEY_PASSWORD; the script sets them from home\keys\inkmap\keystore.properties.
#   powershell -ExecutionPolicy Bypass -File scripts\build-apk.ps1            # signed release -> apps\Android app\Inkmap\
#   powershell -ExecutionPolicy Bypass -File scripts\build-apk.ps1 -DebugApk  # debug build
#   powershell -ExecutionPolicy Bypass -File scripts\build-apk.ps1 -Check     # shows what it would do
# Don't build with a hand-typed "Start-Process -Wait": it waits for Gradle's daemon and never returns.
param([switch]$DebugApk, [switch]$KeepDaemon, [switch]$Check)
$shared = Join-Path $PSScriptRoot "..\..\..\build-apk.ps1"
if (-not (Test-Path $shared)) { throw "Shared build script not found at $shared (this repo must sit in <SSD>\github\)." }
& $shared -Project (Join-Path $PSScriptRoot "..") -App "Inkmap" -Signing env-vars -KeysName inkmap -DebugApk:$DebugApk -KeepDaemon:$KeepDaemon -Check:$Check
exit $LASTEXITCODE