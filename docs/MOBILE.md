# Android app (Trusted Web Activity)

`mobile/android` is a Trusted Web Activity: an Android package that opens
`https://sturent-beta.vercel.app/` inside Chrome instead of a separate WebView. The web
app stays the product — the APK is the launcher, the icon and the Play Store listing. Because
it loads the real HTTPS origin, sign-in redirects, the service worker, the CSP nonces and the
API origin checks all keep working exactly as they do in a browser.

It was generated with [Bubblewrap](https://github.com/GoogleChromeLabs/bubblewrap) 1.23.0 from
`static/manifest.webmanifest`, and keeps the package id this project used before:
`app.cambuzz.campus`.

## Files

| Path | What it is |
| --- | --- |
| `mobile/android/` | The Gradle project. Generated once; safe to edit for app-specific tweaks. |
| `mobile/android/twa-manifest.json` | Bubblewrap's own manifest (host, icon, version, signing key). |
| `mobile/android/app-release-signed.apk` | The installable package. Build output, git-ignored. |
| `mobile/android/app-release-bundle.aab` | The format Play Store upload requires. Build output, git-ignored. |
| `static/.well-known/assetlinks.json` | The site → app association. Must be **deployed** for the app to open without browser UI. |
| `~/.cambuzz-signing/cambuzz-dev.keystore` | Throwaway development signing key. Outside the repo, never committed. |

`*.apk`, `*.aab`, `*.idsig`, `*.keystore`, `.gradle/` and `local.properties` are git-ignored, so
build outputs and keys never enter history.

## Toolchain

- Node 24.5+ (Bubblewrap runs on it) and a JDK — Bubblewrap stores its JDK and SDK paths in
  `~/.bubblewrap/config.json`.
- An Android SDK containing `platforms;android-36` and `build-tools;36.1.0`. Bubblewrap also wants
  a `bin` or `tools` directory directly under the SDK; on a modern SDK, point
  `<sdk>/bin` at `<sdk>/cmdline-tools/latest/bin`.
- Gradle itself arrives through the project's wrapper (8.11.1) into `~/.gradle`.

No emulator ships with this repository. There is no Android device or system image on the
development machine, so the APK was verified with the build tools and must be installed on a real
phone to be tried.

## Build

One command does the whole thing — Gradle, zipalign, APK signing and the Play bundle:

```bash
cd mobile/android
export BUBBLEWRAP_KEYSTORE_PASSWORD="$(cat "$HOME/.cambuzz-signing/dev-key-password.txt")"
export BUBBLEWRAP_KEY_PASSWORD="$BUBBLEWRAP_KEYSTORE_PASSWORD"
npx -y @bubblewrap/cli@1.23.0 build
```

On Windows add the project directory to `PATH` first (`export PATH=".:$PATH"`) so the CLI can find
`gradlew.bat`. The passwords must be read from the environment: Bubblewrap prompts for them
otherwise, and an empty one produces a signature failure.

Outputs land in `mobile/android`: `app-release-signed.apk` (installs on any Android 7+ phone with
Chrome) and `app-release-bundle.aab`.

Read the signing fingerprint whenever the key changes:

```bash
BT="$LOCALAPPDATA/Android/Sdk/build-tools/36.1.0"
java -jar "$BT/lib/apksigner.jar" verify --print-certs app-release-signed.apk
```

## Making the app open full-screen

A Trusted Web Activity hides all browser UI only when the site proves it owns the app. That
proof is `static/.well-known/assetlinks.json`, served from the same host the APK opens, with
the APK's signing certificate in it.

1. Build and sign the APK.
2. Put its SHA-256 fingerprint in `static/.well-known/assetlinks.json`.
3. **Deploy the site.** The file is only read from the live origin.
4. Install the APK. Confirm the association at
   `https://sturent-beta.vercel.app/.well-known/assetlinks.json`, or with Google's
   [Digital Asset Links tool](https://developers.google.com/digital-asset-links/tools/generator).

Until step 3 lands, the app still runs — it just shows Chrome's address bar. As of this writing the
file exists in the repository but returns 404 on the deployed site, so the current APK opens with
browser UI.

The file must be served with `Content-Type: application/json`, publicly readable, no redirect
and no `X-Robots-Tag: noindex` — those are the requirements the association check enforces. The
server keeps it: the asset packager drops dot-directories except `.well-known/`.

## Keys: read this before shipping

The key in `~/.cambuzz-signing/` is a **development** key. It is self-signed and its
fingerprint is what `static/.well-known/assetlinks.json` currently names.

- Never publish that association as the production one, and never use a development key for a
  Play Store release.
- When you make the real release key, back it up offline. If it is lost, Play cannot publish a
  newer version over the old installs, and a replacement key cannot update phones that already
  have the app.
- To cut a release build: generate a release keystore, point `signingKey` in
  `twa-manifest.json` at it, build again, then replace the fingerprint in
  `static/.well-known/assetlinks.json` (or list both fingerprints while the old installs are still
  live) and deploy again.

## Re-generating the project

`bubblewrap update` rewrites `app/build.gradle`, `AndroidManifest.xml` and the Java sources from
Bubblewrap's templates. It reads `twa-manifest.json`, so host, colours, icon and version survive.
It does not touch `static/.well-known/assetlinks.json`, and it overwrites local edits to the
templated files — this project replaces Bubblewrap's retired `jcenter()` repository with
`mavenCentral()` and adds `-Djava.net.preferIPv4Stack=true` to `org.gradle.jvmargs`. Re-apply them
after an update.

## iPhone

There is no iPhone package. CamBuzz on iPhone is the web app added to the Home Screen
(**Share → Add to Home Screen**); the manifest, icons and service worker that the Android app
reuses are what make that install work.
