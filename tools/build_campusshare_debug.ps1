param(
    [ValidateSet("firebase", "local")]
    [string]$Backend = "firebase"
)
$ErrorActionPreference = "Stop"
if (-not (Test-Path "settings.gradle.kts")) {
    throw "Run from the CampusShare repo root (where settings.gradle.kts exists)."
}
if ($Backend -eq "firebase" -and -not (Test-Path "app/google-services.json")) {
    throw "Missing app/google-services.json. Download the matching Android configuration from Firebase Console."
}
Write-Host "Step 1/4: JVM unit tests with explicit local backend"
& .\gradlew.bat :app:testDebugUnitTest -PcampusshareBackend=local
if ($LASTEXITCODE -ne 0) { throw "LOCAL unit tests failed" }
Write-Host "Step 2/4: Build APK with backend=$Backend"
& .\gradlew.bat :app:assembleDebug "-PcampusshareBackend=$Backend"
if ($LASTEXITCODE -ne 0) { throw "APK build failed" }
Write-Host "Step 3/4: Lint using the same backend"
& .\gradlew.bat :app:lintDebug "-PcampusshareBackend=$Backend"
if ($LASTEXITCODE -ne 0) { throw "Lint failed" }
Write-Host "Step 4/4: Output"
$apk = "app/build/outputs/apk/debug/app-debug.apk"
if (-not (Test-Path $apk)) { throw "Gradle reported success but $apk is missing" }
Get-Item $apk | Select-Object FullName, Length, LastWriteTime
Write-Host "APK build does not prove Firebase runtime integration. Test on two real devices."
Write-Host "Then: adb devices ; adb install -r $apk"
