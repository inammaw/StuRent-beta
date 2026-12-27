# CamBuzz for iOS

This is the native iPhone app for CamBuzz. It uses Swift and SwiftUI.
It talks to the same CamBuzz services as the web and Android apps:
Supabase Auth for sign-in and the CamBuzz campus API for campus data.

## What is included

- Welcome, email and password sign-in, email code sign-in, account creation, password reset link, Google sign-in
- College request form
- Student ID registration and approval status
- Bottom navigation with a floating bar: My Hive, Events, Clubs, Market, Messages
- Campus feed with Latest, For you and My department tabs, boards and polls
- Event RSVP, reminder and RSVP pass; club pages with join or approval, announcements and club chat
- Marketplace buy, wanted, sell and requests views, offers, decisions and ratings
- Direct and group chat with replies, photos, reactions, search and new groups
- Profiles with details, links and tabs for posts, listings, clubs and events
- Create and edit posts, events, clubs and listings
- Settings: appearance, change password, sign out, delete account

The app refreshes campus data every 25 seconds while it is open.

## Not included yet

- Campus Desk: timetable, tasks, attendance, SGPA and CGPA
- Campus admin and main administrator consoles
- Edit profile screen
- Voice messages, PDF attachments and message starring
- QR code on the event pass and profile QR
- Push notifications

## Google sign-in

The app uses the same Supabase Google provider as the web app. It opens Google
sign-in in a secure system sheet and returns through the link
`com.cambuzz.app://auth-callback`. This is the same redirect URL that the
Supabase dashboard already has for the Android app.

## Configure

The defaults match the hosted web app. To use another Supabase project, edit
the values in `CamBuzz/ApiClient.swift`:

- `supabaseURL`
- `supabaseKey`
- `apiBase` (the web deployment that serves `/api`)

## Build on a Mac

Use Xcode 16 or newer and [XcodeGen](https://github.com/yonaskolb/XcodeGen).

```sh
brew install xcodegen
cd ios
xcodegen generate
open CamBuzz.xcodeproj
```

Select the `CamBuzz` scheme and an iPhone simulator or a device. To run on a
real iPhone you need a signing team in the target Signing & Capabilities tab.

The project is generated from `project.yml`. Do not edit `CamBuzz.xcodeproj`
by hand; change `project.yml` or the Swift files instead.

## Build in the cloud (no Mac needed)

The workflow `.github/workflows/ios.yml` builds the app on a GitHub macOS
runner and uploads an unsigned IPA file as an artifact:

1. Open the repository on GitHub.
2. Go to **Actions → iOS build → Run workflow**.
3. Wait for the run to finish.
4. Open the run and download the `CamBuzz-ios-unsigned` artifact.
5. Unzip it to get `CamBuzz-1.0.0-unsigned.ipa`.

An unsigned IPA cannot open by itself on an iPhone. Sign it first:

- With a free Apple ID: use Sideloadly or AltStore on Windows. The app works
  for 7 days, then you sign it again.
- With a paid Apple Developer account: use a signing service, or add a
  certificate and provisioning profile to the workflow to produce a signed
  IPA for the App Store or TestFlight.

Add this redirect URL in the Supabase dashboard under **Authentication → URL
Configuration → Redirect URLs** if it is not there yet:

`com.cambuzz.app://auth-callback`

## App icon

The icon at `CamBuzz/Assets.xcassets/AppIcon.appiconset/AppIcon.png` is made
from `static/icon-512.png`. Replace it with a 1024 × 1024 PNG to change it.
