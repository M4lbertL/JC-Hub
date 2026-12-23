param([string]$SdkPath = $env:ANDROID_HOME)
$ErrorActionPreference = "Stop"
if (-not $SdkPath) { $SdkPath = Join-Path $env:LOCALAPPDATA "Android\Sdk" }
if (-not (Test-Path $SdkPath)) { throw "Set ANDROID_HOME or pass -SdkPath pointing to Android SDK 36." }
$env:ANDROID_HOME = $SdkPath
if (-not $env:JAVA_HOME) {
    $studioJdk = "C:\Program Files\Android\Android Studio\jbr"
    if (Test-Path (Join-Path $studioJdk "bin\javac.exe")) { $env:JAVA_HOME = $studioJdk }
}
Push-Location $PSScriptRoot
try {
    if (-not (Test-Path "signing\preview-debug.keystore")) { throw "Original signing keystore is missing. Do not generate a replacement." }
    & .\gradlew.bat --no-daemon :app:assembleDebug :tools:budget:assembleDebug :tools:budget-standalone:assembleDebug :tools:passwords:assembleDebug
    if ($LASTEXITCODE -ne 0) { throw "Build failed." }
    & .\gradlew.bat --no-daemon :app:testDebugUnitTest :budget-feature:testDebugUnitTest :passwords-feature:testDebugUnitTest
    if ($LASTEXITCODE -ne 0) { throw "Tests failed." }
} finally { Pop-Location }
