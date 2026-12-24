# CamBuzz campus release

## What students can do

Open **Campus desk** from My Hive or use the magnifying glass. Search people, clubs, events, posts and marketplace listings in the current college. Save a search to repeat it later.

| Area | Included | Limits |
|---|---|---|
| Academics | Weekly classes, tasks and exams, attendance forecasts, configurable targets, SGPA and CGPA, event conflict warnings | Manual records, ten-point grades and same-day classes. Estimates do not replace the college register. |
| Boards | Lost & Found, Find a team, Study library, Study groups, Opportunities, Campus directory, Mentorship, Polls, Sports, Giveaways, Projects, Carpool and Questions | Post-based boards. Contact happens in private chat. Lost and found matches use the category. Resources are links. Poll votes are identifiable. |
| Home | Latest, interest-based and department feeds, daily counts, mobile bottom navigation, dark and system themes | Filters personalise discovery. They do not make posts department-private. |
| Profiles | Skills, languages, projects, achievements, certifications, volunteering, availability, QR sharing, profile and planner export, sign out other sessions | Portfolio fields are visible to the college. Export covers the profile, planner and posts. |
| Messaging | Reactions, starred excerpts, archives, private PDF downloads, opt-in direct message push, device quiet hours | Archived chats are device-specific. Stars save an excerpt. PDF header validation is not malware scanning. Push is best effort and limited to supported providers. |
| Events | RSVP passes, QR photo check-in, attendance CSV, links to external registration and maps, selectable reminder timing | Scan from a photo or paste a code. External forms are independent. Event reminders are in-app. |
| Clubs | Recruitment and resource links, upcoming events linked by owner, existing membership approvals and leader tools | Club-specific forms are hosted externally. |
| Marketplace | Offer amounts, counteroffers in chat, estimated inclusive-day rental costs, related listings and additional categories | The price and dates are proposals. There is no automatic reservation calendar, payment or escrow. |
| Admin | Insights based on visible campus posts, recent counts, event registrations and club membership | No individual browsing or retention tracking. |

## Verification scope

The repository tests cover the production build, Svelte diagnostics, Chromium workflows, simulated authentication, media and chat services, and academic calculations. The database checks use temporary records rolled back at the end. A successful build cannot guarantee an error-free release.

Before broad rollout, verify push between two consenting physical devices, test a real provider login and a private document transfer, and review file retention and malware scanning. No live student accounts or private messages are needed for the automated browser tests.

## Roadmap still open

- **Safety and operations** — admin MFA, active-device inventory, expanded moderation and appeals, operational monitoring, retention jobs, backup restoration drills and document scanning.
- **Community** — managed team applications with automatic rooms, verified lost-item claims, advanced club roles, department-managed courses, library uploads and voting, opportunity verification, alumni permissions and mentorship matching.
- **Events** — native registration forms, capacities, waitlists, volunteers, sports brackets, scores, feedback, certificates and galleries.
- **Communication** — voice notes, scheduled messages and posts, editing, forwarding, mentions, group polls, enhanced privacy controls, more notification categories and digest delivery.
- **Trading** — negotiated offer state, rental availability, returns, disputes, seller tools, price alerts and listing expiry.
- **Expansion** — self-service institution onboarding, approved college integrations, multilingual support, native apps, AI search and recommendations, reservations, food orders, official passes and election systems.

These items require separate development and testing. Institutional data and services also require approval and integration details from the college.
