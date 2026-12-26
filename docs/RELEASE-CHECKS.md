# CamBuzz web verification

[Web app](https://sturent-beta.vercel.app/) · [Operating guide](OPERATIONS.md) · [Lifecycle](DEVELOPMENT.md)

## Coverage

| Area | Result and scope |
| --- | --- |
| Web app | Production build passed. Svelte reported zero errors and warnings. The dependency audit found no known production vulnerabilities at test time. |
| User journeys | The automated suite covered sign-in, registration, college requests, role changes, desktop and narrow layouts, messaging, clubs, event passes, marketplace exchanges, Campus Desk and offline shell reload. Browser accounts and provider responses were simulated. |
| Mobile web | The browser tests check the Home Screen instructions, manifest, narrow layouts and sign-in redirects to the site. |
| Android package | The Trusted Web Activity built and signed successfully (minSdk 24, targetSdk 36, package `app.cambuzz.campus`). Its signing fingerprint is listed in `static/.well-known/assetlinks.json`, but that file is not deployed yet, so the app currently opens with Chrome's address bar. No phone or emulator was available here, so installation on a device is still unverified. |
| Access and data | Six rollback-only SQL tests passed against the migrated Supabase project. They covered campus isolation, administrator expiry and handover, academic rollover, registration, community activity, groups, desk features and trades. |

## Before a wider rollout

- Test the web app in Safari and Chrome on physical phones. Confirm Google and other enabled provider callbacks, email delivery, notification permissions, live chat and uploads using two authorised test accounts.
- Review data retention, backups and attachment scanning with the college. See [security limits](../SECURITY.md). Automated regression checks cannot certify production security.
