# CamBuzz for Android

This is the native Android app for CamBuzz. It uses Kotlin and Jetpack Compose.
It is not a WebView or a browser shortcut. It talks to the same CamBuzz services
as the web app:

- Supabase Auth for email and one-time-code sign-in
- the CamBuzz campus API (`https://sturent-beta.vercel.app/api`) for campus state and writes
- Supabase tables and RPCs for private study entries, reactions, polls, trade and club actions

The web app and this app share the same accounts, campuses, posts, clubs, events,
marketplace listings, messages and stored images.

## What is included

- Welcome, Google sign-in, sign-in with password or email code, account creation, password reset link
- College request form
- Student ID registration and approval status
- Bottom navigation: My Hive, Events, Clubs, Market, Messages
- Campus feed with Latest, For you and My department tabs
- Boards (Lost & Found, Find a team, Polls, and more) with polls
- Event RSVP, reminders and an RSVP pass card
- Club pages with join or approval, announcements, leaders, members and club chat
- Marketplace buy, wanted, sell and requests views with photo galleries, offers and decisions
- Direct and group chat with replies, photos, PDF attachments, reactions, stars, pinning, archive, mute, block, report, message search and shared-photo filter
- Phone notifications for direct messages, group messages, new posts, comments, RSVPs, joins, market requests, cancelled events and event reminders. A small background service checks for new items every 15 seconds while notifications are on.
- Profiles with details tiles, labelled profile links, classmate preview, portfolio fields, profile editing and photo upload
- Campus admin console and main administrator console, opened from your own profile
- Campus Desk: timetable, tasks, attendance forecast, SGPA and CGPA, saved searches, starred messages
- Saved posts, notifications, appearance (system, light, dark), export and account actions

The app refreshes campus data every 25 seconds while it is open.

## Google sign-in

The app uses the same Supabase Google provider as the web app. It opens Google
sign-in in a secure browser tab, then returns to the app through the link
`com.cambuzz.app://auth-callback`.

Add this redirect URL in the Supabase dashboard before you use it:

1. Open your Supabase project (`fflzxjtlrknrpyxndvfk`).
2. Go to **Authentication → URL Configuration → Redirect URLs**.
3. Add `com.cambuzz.app://auth-callback` and save.

No Google Cloud change is needed. Google still sends the result to the Supabase
callback that the web app already uses. Without this redirect URL, Supabase sends
the result to the web app instead of the Android app.

If Google stops with "Access blocked" in the browser, the Google Cloud consent
screen is in Testing mode and your Google account is not on the test user list.
Add the account as a test user, or publish the consent screen.

## Email codes are not delivered

Supabase's built-in email service only sends to team members of the Supabase
project and has a very small hourly limit. The web project notes the same limit
in `AUTH-SETUP.md`. To send codes to real students, turn on custom SMTP:

1. Create an account at Resend (https://resend.com) and verify a sending domain.
2. In Supabase: **Authentication → SMTP Settings → Enable Custom SMTP**.
3. Host `smtp.resend.com`, port `465`, username `resend`, password = your Resend
   API key. Sender email = an address on your verified domain, sender name
   `CamBuzz`.
4. Save, then send yourself a sign-in code from the app.

Brevo (https://www.brevo.com) also works: host `smtp-relay.brevo.com`, port
`587`, username = your Brevo login, password = a Brevo SMTP key.

SMTP settings and the redirect URL live in the Supabase dashboard. They are not
part of the app code.

## Not included yet

- Typing indicators from other devices
- QR code image on the event pass (the pass card is shown)

## Configure

The defaults match the hosted web app. To use another Supabase project, edit the
values in `app/src/main/java/com/cambuzz/app/data/ApiClient.kt`:

- `SUPABASE_URL`
- `SUPABASE_KEY`
- `API_BASE` (the web deployment that serves `/api`)

## Build

Use JDK 17 or newer and the Android SDK (platform 35).

```sh
cd android
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Release build

Version 1.0.0 is published on GitHub:
[CamBuzz-1.0.0.apk](https://github.com/inammaw/StuRent-beta/releases/download/v1.0.0/CamBuzz-1.0.0.apk).
See all releases on the [releases page](https://github.com/inammaw/StuRent-beta/releases).

The release build is minified and resource-shrunk. It is signed with the
release key when `android/keystore.properties` exists. That file is not
committed. It holds:

```properties
storeFile=C:/path/to/cambuzz-release.jks
storePassword=...
keyAlias=cambuzz
keyPassword=...
```

Keep the keystore file and its passwords safe. You need the same key for every
update of the app on Google Play or GitHub. Without `keystore.properties`, the
release build falls back to the debug key and must not be published.

```sh
cd android
./gradlew assembleRelease
```

The signed APK is written to `app/build/outputs/apk/release/app-release.apk`.
Copy it to `CamBuzz-<version>.apk`, then attach it to a new GitHub release.
Increase `versionCode` for every new release.

Open the `android` folder in Android Studio to run it on a device or emulator.
`local.properties` is created locally and is not committed. Set `sdk.dir` there,
or set the `ANDROID_HOME` environment variable.

## Assets

The app reuses the web assets:

- `static/icon-512.png` as the launcher icon
- `static/bee.svg` and `static/bee-animated.svg` in `app/src/main/assets`
- `static/0.webp`, `1.webp`, `4.webp`, `5.webp`, `6.webp`, `7.webp`, `8.webp`, `9.webp`
  as default covers and avatars in `res/drawable-nodpi`
- the same cream `#fbfaf6`, yellow `#ffd549` and ink `#1f1e1a` colors
