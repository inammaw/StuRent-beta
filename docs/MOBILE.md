# CamBuzz on mobile

[Release downloads](https://github.com/inammaw/StuRent-beta/releases/tag/v1.0.0) · [Files in this repository](../downloads/v1.0.0) · [SHA-256 checksums](../downloads/v1.0.0/SHA256SUMS)

Both clients load **https://sturent-beta.vercel.app/**. The packages contain platform code and artwork. Live student records, authentication and the interface come from the hosted service. A connection is required to use campus features.

## Android

Download **CamBuzz.apk** on Android 8 or later. Verify the checksum, then open the file. If Android asks, permit installs from the browser or file manager you are using. Turn that permission back off afterwards. Keep Chrome or another compatible browser updated.

A Trusted Web Activity uses the browser's secure storage, system file picker and sign-in support. The site publishes the certificate fingerprint at [assetlinks.json](https://sturent-beta.vercel.app/.well-known/assetlinks.json). Browsers that cannot verify the relationship may display browser controls. A browser without Trusted Web Activity support can open the regular HTTPS site.

**Build** on Linux with a JDK supporting Java 8 source, Android SDK Platform 35, Build Tools 35.0.0, zip, unzip and curl. Set `ANDROID_HOME` to the SDK root. The build checks the AndroidX dependencies against pinned digests.

```sh
# New development identity only. Preserve the original key for updates.
export KEYSTORE="$HOME/cambuzz-dev.p12"
keytool -genkeypair -alias cambuzz -storetype PKCS12 -keystore "$KEYSTORE" \
  -keyalg RSA -keysize 3072 -validity 10950 -dname "CN=CamBuzz Development"
read -rs -p "Keystore password " STORE_PASS
export STORE_PASS
bash mobile/android/build.sh
unset STORE_PASS
```

The APK is in `mobile/android/build/`. Use a unique version code on every update. Securely back up the release keystore and password separately. A replacement key cannot normally update an existing installation. Forks must change the origin, package identity and site association. Never publish a development certificate as the production association. [Android CI](../.github/workflows/android.yml) generates a temporary key for a fresh build and also checks the published APK separately.

## iPhone Home Screen

1. Open [CamBuzz](https://sturent-beta.vercel.app/) in Safari.
2. Choose **Share → Add to Home Screen**. If necessary, scroll the actions or choose **Edit Actions**.
3. Keep **Open as Web App** enabled where offered. Tap **Add**.
4. Launch CamBuzz from its icon and sign in. The standalone app may have its own session. On supported iOS versions, enable direct message notifications in Settings if desired.

## iPhone developer builds

**CamBuzz-unsigned.ipa** contains an ARM64 device app for iOS 16+. Apple signing and a matching provisioning profile are required for a physical device. This download is intended for developers. The Safari option above is available without a developer account.

For an Apple silicon Mac with Xcode, boot an iPhone simulator and extract **CamBuzz-Simulator.zip**. The simulator and device executables target different platforms.

```sh
ditto -x -k CamBuzz-Simulator.zip ./sim
xcrun simctl install booted ./sim/CamBuzz.app
xcrun simctl launch booted app.cambuzz.campus
```

To build from source on macOS, select a full Xcode installation with an iPhone simulator runtime. From the repository root run `bash mobile/ios/build.sh`, then `bash mobile/ios/smoke.sh`. Outputs are in `mobile/ios/build/`. The app uses WebKit, Apple system authentication sessions, native confirmation dialogs, file sharing and back navigation gestures. Web Push support is browser-dependent. This build does not implement APNs.

For managed signing, create an iOS app target in Xcode, choose your team, set your registered bundle identifier and deployment target, and use [main.m](../mobile/ios/main.m) and [Info.plist](../mobile/ios/Info.plist) in place of the generated app entry point and scene settings. Include the icon resources and link WebKit and AuthenticationServices. Use **Signing & Capabilities** to provision the target. Build on a registered device or export a signed archive for the appropriate distribution method. Configure the [Supabase OAuth return URL](../AUTH-SETUP.md#cambuzz-iphone-client) and test it before distribution. Store distribution requires additional work including a full app icon set, privacy disclosures and review.

## Release checklist

- Run the web, database and mobile checks described in [the release report](RELEASE-CHECKS.md).
- Verify a new installation and an upgrade on real phones. Check sign-in, provider cancellation, account deletion confirmation, photo selection, PDF export, back navigation, external links, offline recovery and sign-out.
- Verify the Android certificate using `apksigner verify --verbose --print-certs CamBuzz.apk`. Compare the certificate SHA-256 digest with the website association. Check the IPA for the device target and absence of an embedded developer profile.
- Put the reviewed packages under `downloads/vX.Y.Z/`. From that directory run `sha256sum CamBuzz-Simulator.zip CamBuzz-unsigned.ipa CamBuzz.apk > SHA256SUMS`. Anyone with the four files can run `sha256sum -c SHA256SUMS` or `shasum -a 256 -c SHA256SUMS` on macOS.
- Create a release draft, then push the matching version tag for the reviewed commit. [Release automation](../.github/workflows/release.yml) verifies and attaches the files to the draft. Compare the uploaded digests before publishing. Keep future versions in separate directories.
