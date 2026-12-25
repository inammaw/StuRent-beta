#!/bin/bash
set -euo pipefail
for apk in mobile/android/build/CamBuzz.apk downloads/v1.0.0/CamBuzz.apk; do
  adb install "$apk"
  adb shell am start -W -n app.cambuzz.campus/.Launcher | grep 'Status: ok'
  sleep 6
  adb logcat -d -b crash > "$RUNNER_TEMP/crashes.txt"
  if grep 'Process: app.cambuzz.campus' "$RUNNER_TEMP/crashes.txt"; then
    cat "$RUNNER_TEMP/crashes.txt"
    exit 1
  fi
  adb uninstall app.cambuzz.campus
done
