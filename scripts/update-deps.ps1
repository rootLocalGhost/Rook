# Updates all dependencies in gradle/libs.versions.toml and checks the Gradle wrapper.
param(
    [switch]$UpdateWrapper
)

$ErrorActionPreference = "Stop"

if (-not $env:JAVA_HOME) {
    $studioJbr = "C:\Program Files\Android\Android Studio\jbr"
    if (Test-Path $studioJbr) {
        $env:JAVA_HOME = $studioJbr
    }
}

Write-Host "Updating version catalog dependencies..." -ForegroundColor Green
.\gradlew.bat versionCatalogUpdate --no-daemon

if ($UpdateWrapper) {
    Write-Host "Updating Gradle wrapper to latest stable..." -ForegroundColor Green
    .\gradlew.bat wrapper --gradle-version latest --no-daemon
}

Write-Host "Done. Run '.\gradlew.bat :app:testDebugUnitTest :app:assembleRelease' to verify." -ForegroundColor Cyan
