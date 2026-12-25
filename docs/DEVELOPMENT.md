# How CamBuzz grew

[Get the app](../README.md) · [Operating guide](OPERATIONS.md) · [Mobile builds](MOBILE.md) · [Roadmap](#next-releases)

## The original problem

A student might hear about football tryouts after the last registration date, need a secondhand textbook, or want to join a photography club without knowing the organiser. CamBuzz gives these activities a shared home inside one college. The original StuRent project used Java Swing. This repository starts with the first web preview. The earlier desktop work predates its Git history.

## Development timeline

The links point to the changes that introduced or revised each feature. Earlier deployment and login methods appear here for historical context. Use the operating guide for the current configuration.

| Stage | What changed | Source |
| --- | --- | --- |
| 01 · Desktop to web | The first StuRent preview moved the campus idea into the browser. Events, student clubs, listings and messages shared an invite-only campus. | [Preview](https://github.com/inammaw/StuRent-beta/commit/87eca88) · [Hives](https://github.com/inammaw/StuRent-beta/commit/97f9f00) |
| 02 · Membership | Supabase introduced shared PostgreSQL storage and row-level security. The welcome, loading and login illustrations established the bee theme. | [Database](https://github.com/inammaw/StuRent-beta/commit/b4a67c5) · [Welcome](https://github.com/inammaw/StuRent-beta/commit/6c20fa4) |
| 03 · Web architecture | SvelteKit, Tailwind, Hono and private media replaced the prototype stack. Vercel gained a server-aware deployment configuration. | [Migration](https://github.com/inammaw/StuRent-beta/commit/cd53b6a) · [Adapter](https://github.com/inammaw/StuRent-beta/commit/04216cf) · [Framework](https://github.com/inammaw/StuRent-beta/commit/6834732) |
| 04 · Identity and conversations | Social login and email links arrived alongside richer profiles, chats and moderation. Private image storage moved from R2 to Backblaze B2. | [Auth](https://github.com/inammaw/StuRent-beta/commit/04beaa1) · [Community](https://github.com/inammaw/StuRent-beta/commit/4bb2491) · [Storage](https://github.com/inammaw/StuRent-beta/commit/f4dc051) |
| 05 · Campus exchange | Photos, categories, sorting and acquisition requests led to separate buyer and seller views. Clubs gained their own pages and leader announcements. | [Listings](https://github.com/inammaw/StuRent-beta/commit/bf9a748) · [Tabs](https://github.com/inammaw/StuRent-beta/commit/cdde49c) · [Clubs](https://github.com/inammaw/StuRent-beta/commit/368c4c1) |
| 06 · Administration | The campus console, private groups and atomic reservations added moderation and prevented competing exchanges. Sign-in feedback and photo handling improved. | [Administration](https://github.com/inammaw/StuRent-beta/commit/553132a) · [Loading](https://github.com/inammaw/StuRent-beta/commit/cc0fcc7) · [Photos](https://github.com/inammaw/StuRent-beta/commit/f5b149d) |
| 07 · CamBuzz | Campus review and usernames became part of registration. The app adopted the CamBuzz name and changed from email links to one-time codes. | [Review](https://github.com/inammaw/StuRent-beta/commit/33cc0fe) · [Rename](https://github.com/inammaw/StuRent-beta/commit/cf6b261) · [OTP](https://github.com/inammaw/StuRent-beta/commit/d9ad9ea) |
| 08 · Academic identity | Four years and eight semesters, private roll numbers, social links and password setup. The corrected calendar advances both year and semester on May 31, then semester alone on December 1. | [Profiles](https://github.com/inammaw/StuRent-beta/commit/bc41462) · [Terms](https://github.com/inammaw/StuRent-beta/commit/c11a93a) · [Correction](https://github.com/inammaw/StuRent-beta/commit/fecbf2c) |
| 09 · Reliability | Event status and mobile layouts improved. A successful message send now survives a failed refresh without inviting duplicate sends. | [UI](https://github.com/inammaw/StuRent-beta/commit/4236801) · [Recovery](https://github.com/inammaw/StuRent-beta/commit/0f4a8f8) |
| 10 · Campus Desk | Timetables, grade estimates, attendance planning, community boards, polls and QR event passes expanded the student toolkit. | [Campus Desk](https://github.com/inammaw/StuRent-beta/commit/f745127) |
| 11 · Multiple colleges | Public college requests, a staffed college picker, a main administrator and one-year campus leadership terms. Membership stays tied to the college ID. | [College control](https://github.com/inammaw/StuRent-beta/commit/a969674) |
| 12 · Mobile release | Android Trusted Web Activity, WebKit for iPhone, Apple Home Screen instructions, mobile authentication checks, build automation and release checksums. | [iOS](https://github.com/inammaw/StuRent-beta/commit/31bfab4) · [Android](https://github.com/inammaw/StuRent-beta/commit/2356890) · [v1.0.0](https://github.com/inammaw/StuRent-beta/releases/tag/v1.0.0) |

## How an update ships

1. **Define the student task.** Record the campus role, current behaviour and one observable acceptance test. For example, when an organiser cancels a match, a student with an RSVP must see the cancellation in My events.
2. **Design for the smallest screen.** Check the action with a keyboard, a touch screen, reduced motion, large text and a slow connection. Include an empty state, a loading state, a retry and a success state.
3. **Decide who can read and write.** For every new table or RPC, identify the owner, campus and allowed roles. Include a second college in the test. Keep sensitive fields out of public profile responses.
4. **Build on a branch.** Add a forward migration for database changes. Preserve compatibility with the deployed app during rollout. Keep test fixtures on loopback and use a separate Supabase project for development.
5. **Verify.** Run `npm ci`, `npm test` and `npm audit`. Run the six transaction-based SQL fixtures under `tests/` on a migrated staging database. Check a successful action and its failure path. For phone updates run both [mobile workflows](../.github/workflows) and the [device checklist](MOBILE.md#release-checklist).
6. **Review and release.** Record data retention changes and back up before migrations. Apply compatible migrations, deploy functions and the web app, then test the deployed origin. Bump native build numbers for new packages. Sign, verify and attach the binaries and SHA-256 sums to a versioned GitHub release.
7. **Monitor and recover.** Watch sign-in failures, upload errors, message delays and cross-campus access reports. For regressions restore the last compatible web deployment and pause a problematic release. Use a reviewed corrective migration for data changes. Mobile fixes need a newer build number and the original signing identity.
8. **Close the loop.** Record the shipped change and evidence in this timeline, update [release checks](RELEASE-CHECKS.md), and move completed proposals out of the roadmap.

## Next releases

These are proposals, with no committed dates.

| Priority | Proposed update | What would count as done |
| --- | --- | --- |
| First | Signed iOS beta and Android distribution | Register the identifiers, sign with owner-controlled credentials, pass a real-device pilot, publish privacy disclosures and test an upgrade without losing access. |
| First | End-to-end access checks | Verify email delivery, each enabled provider, password recovery and session revocation on physical phones at two test colleges. |
| First | Attachment safety and retention | Scan PDFs, clean up orphaned objects and document deletion and backup windows. Verify removal without affecting another campus. |
| Next | Leadership reminders | Alert the main administrator before a term ends and confirm the handover without duplicate reminders. |
| Next | Native notifications and deep links | Add opt-in APNs and Android notification delivery, respect quiet hours and recheck campus membership before opening a link. |
| Next | Accessibility and language | Test VoiceOver and TalkBack, then pilot English and Malayalam with students. |
| Later | Large campus performance | Measure feed and chat latency against a staging dataset, tune paging and load images on demand. Keep private content out of shared caches. |

[Suggest an improvement](https://github.com/inammaw/StuRent-beta/issues/new) with a use case and expected result. Remove student IDs, messages and credentials before attaching screenshots.
