#!/usr/bin/env bash
# Build APK debug Siobi Monitor dengan Gradle (UI Jetpack Compose Material 3).
# Di GitHub, workflow .github/workflows/build.yml menjalankan build yang sama
# lalu menerbitkan release "terbaru" untuk pembaruan dalam aplikasi.
set -euo pipefail
cd "$(dirname "$0")/.."
GRADLE="${GRADLE:-gradle}"
"$GRADLE" --no-daemon testDebugUnitTest assembleDebug
cp app/build/outputs/apk/debug/app-debug.apk SiobiMonitor.apk
echo "APK: $(pwd)/SiobiMonitor.apk"
