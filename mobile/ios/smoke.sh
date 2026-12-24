#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/build"
device=$(xcrun simctl list -j devices available | python3 -c 'import sys,json
print(next(d["udid"] for runtime,devices in json.load(sys.stdin)["devices"].items() if "iOS" in runtime for d in devices if d["name"].startswith("iPhone")))')
xcrun simctl bootstatus "$device" -b
dir="$(mktemp -d "$PWD/test.XXXXXXXX")"
ditto -x -k CamBuzz-Simulator.zip "$dir"
xcrun simctl install "$device" "$dir/CamBuzz.app"
xcrun simctl launch "$device" app.cambuzz.campus
sleep 6
xcrun simctl terminate "$device" app.cambuzz.campus
