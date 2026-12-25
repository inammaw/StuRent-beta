# CamBuzz 1.0.0 verification

[Downloads](../downloads/v1.0.0) · [Build guide](MOBILE.md) · [Lifecycle](DEVELOPMENT.md)

## Coverage

| Area | Result and scope |
| --- | --- |
| Web app | Production build passed. Svelte reported zero errors and warnings. The dependency audit found no known production vulnerabilities at test time. |
| User journeys | The automated suite covered sign-in, registration, college requests, role changes, desktop and narrow layouts, messaging, clubs, event passes, marketplace exchanges, Campus Desk and offline shell reload. Browser accounts and provider responses were simulated. |
| Mobile web | Chromium and WebKit checked the Vercel deployment and local build for the Home Screen instructions, manifest, association endpoint and different OAuth redirects. The native iPhone request included a PKCE S256 challenge. |
| Access and data | Six rollback-only SQL tests passed against the migrated Supabase project. They covered campus isolation, administrator expiry and handover, academic rollover, registration, community activity, groups, desk features and trades. |
| Android | The signed release APK passed signature scheme v2 and v3 checks, alignment, archive inspection and fingerprint matching. It targets API 35 with a minimum of 26. [Android 15 installed and launched both a fresh build and the published APK](https://github.com/inammaw/StuRent-beta/actions/runs/51711378927). |
| iPhone | [The macOS build and simulator launch passed](https://github.com/inammaw/StuRent-beta/actions/runs/51677078500). The ARM64 device IPA targets iOS 16+ and has no signature. The simulator ZIP contains a separate ARM64 simulator executable. |
| Integrity | All three files were downloaded again from the public release and matched their checksums. Each download has a [SHA-256 digest](../downloads/v1.0.0/SHA256SUMS). Run `python scripts/check-mobile-release.py v1.0.0` from the repo root. Set `APKSIGNER` to the SDK executable to check the signing certificate as well. |

## Before a wider rollout

- Test a signed iPhone build and the APK on physical phones. Confirm Google and other enabled provider callbacks, email delivery, notification permissions, live chat and uploads using two authorised test accounts.
- Add the native callback described in [sign-in setup](../AUTH-SETUP.md#cambuzz-iphone-client) to the Supabase redirect allowlist. Verify the custom scheme in the signed app.
- Check browser verification of the Android origin on a real device. Changing the production hostname or certificate requires an updated association.
- Review data retention, backups and attachment scanning with the college. See [security limits](../SECURITY.md). Automated regression checks cannot certify production security or store acceptance.
