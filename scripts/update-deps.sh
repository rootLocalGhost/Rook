#!/usr/bin/env bash
set -euo pipefail

# Updates all dependencies in gradle/libs.versions.toml.
# Pass --wrapper to also update the Gradle wrapper.
chmod +x ./gradlew
./gradlew versionCatalogUpdate --no-daemon

if [[ "${1:-}" == "--wrapper" ]]; then
  ./gradlew wrapper --gradle-version latest --no-daemon
fi

echo "Done. Run './gradlew :app:testDebugUnitTest :app:assembleRelease' to verify."
