#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build
out="$(mktemp -d "$PWD/build/work.XXXXXXXX")"
for sdk in iphoneos iphonesimulator; do
  bundle="$out/$sdk/Payload/CamBuzz.app"
  mkdir -p "$bundle"
  target=arm64-apple-ios16.0
  if [[ "$sdk" == iphonesimulator ]]; then target="$(uname -m)-apple-ios16.0-simulator"; fi
  xcrun --sdk "$sdk" clang -target "$target" -isysroot "$(xcrun --sdk "$sdk" --show-sdk-path)" \
    -fobjc-arc -fmodules -Oz -Wall -Werror=implicit-function-declaration -framework UIKit -framework Foundation \
    -framework WebKit -framework AuthenticationServices main.m -o "$bundle/CamBuzz"
  cp Info.plist "$bundle/"
  plutil -lint "$bundle/Info.plist"
  sips -z 120 120 ../../static/icon-512.png --out "$bundle/Icon@2x.png"
  sips -z 180 180 ../../static/icon-512.png --out "$bundle/Icon@3x.png"
  if [[ "$sdk" == iphonesimulator ]]; then
    codesign --force --sign - "$bundle"
    ditto -ck --keepParent "$bundle" "$out/CamBuzz-Simulator.zip"
  else
    xcrun vtool -show-build "$bundle/CamBuzz"
    ditto -ck --keepParent "$out/$sdk/Payload" "$out/CamBuzz-unsigned.ipa"
  fi
done
unzip -t "$out/CamBuzz-unsigned.ipa"
mv "$out"/CamBuzz-* build/
