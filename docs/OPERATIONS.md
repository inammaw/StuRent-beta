# Running CamBuzz

[Overview](../README.md) · [Browser access](../README.md#get-cambuzz) · [Sign-in](../AUTH-SETUP.md) · [Security](../SECURITY.md)

## Run

Use Node 24.5+ and npm. Copy .env.example to .env and set ORIGIN to the exact browser origin without a trailing slash. Run these commands from the project root.

    npm ci
    npm run build
    npm start

Open http://localhost:3000. For development use npm run dev. Campus content requires sign-in and an approved membership. Only the loopback test runner uses synthetic data. The service worker caches the application shell and bundled assets. Live accounts require connectivity.

## Enable student access

The included project defaults point at the existing CamBuzz Supabase instance. Its migrations have already been applied. For an independent Supabase project set both VITE_SUPABASE variables before building, then apply supabase/migrations in timestamp order. Skip the second migration if public.rls_auto_enable() does not exist. Keep campus_private outside the exposed schemas.

Enable email confirmation in Supabase Auth, set the Site URL and allow the exact application root URL including its trailing slash in redirect URLs. Configure SMTP for student delivery. Check a real email code before rollout. See AUTH-SETUP.md for Google, Apple, Microsoft and email OTP configuration.

Supabase Cron checks academic terms daily at midnight in India. May 31 advances both year and semester. December 1 advances only the semester. Values stop at Year 4 and Semester 8. Missed dates are applied once, including dates between application and approval. Students without a saved term can set it once in Edit profile. On a rollover date, enter the new term.

Create a college and reserve its administrator as described under Campus administration. Only colleges with an active administrator appear in registration. A confirmed student account applies with a globally unique username, full name, roll number, department, year, semester and student ID. Invitations are optional. Neither invitations nor matching email domains bypass review.

Campus admin → Applications → Review ID opens the private ID for one applicant. Approval creates membership in that campus. Rejection allows a fresh application. Both decisions clear the ID photo and academic fields from the application. Approval copies department, year and semester to the campus profile and roll number to owner-only storage. Students may edit these fields. Unreviewed applications retain these details until a decision or account deletion. Set a campus review schedule and disclose backup retention to applicants. Existing members can claim a username once in Edit profile.

Create a single-use student invitation from Campus admin. Share the code privately with the intended applicant. It expires after seven days.

## Media

Create a private Backblaze B2 bucket in the `eu-central-003` region and a bucket-scoped application key with read and write access. Set `B2_BUCKET`, `B2_KEY_ID`, `B2_APPLICATION_KEY`, `B2_ENDPOINT` and `B2_REGION` in the server environment, then restart. Keep the bucket private. Without B2 credentials, profile and post images use the private Supabase campus-images bucket created by the campus_images migration. Chat attachments require B2. Verify an upload and retrieval with a real account before rollout. The B2 bucket name is separate from the application key name.

Marketplace listings support product photos. Listings are grouped into offers and requests, categorized by student need, and sorted by date or price. The acquisition button records a request visible to both the student and listing owner. The owner can accept or decline it. It does not process payment or complete a transaction automatically.

## Campus operations

Students can share links from post details. Access still requires membership. Set profiles.official to true in the Supabase dashboard only for college-approved publishers. Only their pinned posts are promoted. Club owners control recruitment and membership, and appointed leaders can remove club messages.

Review student reports in the campus admin console. Only the reporting student, authorised campus moderators and database operators should see report details. Blocking stops direct messages in both directions. It does not remove a student's contributions to shared clubs.

Set the site root and the password recovery redirect ending in /?recover=1 in Supabase Auth. In-app reminders default to 30 minutes before an event. Settings also offers 10 minutes, 60 minutes or one day. Download the calendar file for an external alarm. Events without an end time export with a one-hour duration.

## Tests

Run `npm test` with Python Playwright installed; the browser tests use Playwright's own Chromium, or `/usr/bin/chromium` on CI, or a path you set in `CHROMIUM_EXECUTABLE`. Keep loopback ports 3062, 3066, 3068, 3071, 3072, 3084, 3085, 3089, 3093, 3095 and 3096 available. The suite includes simulated campus pagination, startup with storage blocked, recovery after a successful message send followed by a refresh failure, a mobile marketplace exchange, college requests, registration selection and annual appointments.

Run verify-access.sql as an administrator in a disposable migrated Supabase project for rollback-only membership checks. The final query should return 0 messages, 0 posts and 1 profile. See SECURITY.md for coverage.

## Android package

`mobile/android` builds the Trusted Web Activity with `npx -y @bubblewrap/cli@1.23.0 build`; it needs a JDK, an Android SDK with `build-tools;36.1.0`, and the signing key referenced by `twa-manifest.json`. Signing keys stay outside the repository and are never committed. Publishing a release requires the APK's signing fingerprint to be listed in `static/.well-known/assetlinks.json` and deployed to the site first — otherwise the app opens with Chrome's address bar. See the Android guide for the full procedure and the key-backup warning.

## Assets

Social icons from Font Awesome Free by Fonticons, Inc. are licensed under CC BY 4.0 (static/fontawesome-license.txt). DM Sans and Lucide license files accompany the bundled assets. The bee is original SVG artwork. Sample images are from Unsplash. The following IDs correspond to the numbered WebP files at https://images.unsplash.com/photo-ID.

- 0 1506157786151-b8491531f063
- 1 1546519638-68e109498ffc
- 4 1517466787929-bc90951d0974
- 5 1455390582262-044cdead277a
- 6 1500648767791-00dcc994a43e
- 7 1494790108377-be9c29b29330
- 8 1516035069371-29a1b244cc32
- 9 1519389950473-47ba0277781c

## Main administration

Apply migrations through `20261230090000_college_control.sql` in order. Keep email confirmation enabled. To bootstrap a separate installation, confirm the intended owner's identity, copy their account UUID from Supabase Auth, then run this privately as a database operator. Check that it returns exactly one account.

```sql
insert into campus_private.platform_owners(account)
select id from auth.users
where id = 'VERIFIED_ACCOUNT_UUID'::uuid and email_confirmed_at is not null
returning account;
```

The role follows the verified account UUID, independently of any campus role. Revoke by deleting that specific row from `campus_private.platform_owners`. Sign in again and open **Main admin** from My Hive, your own profile or registration.

- Select **Add college** or review a submission under **Requests**. Anyone can request a college from sign-in, sign-up or registration. Verify the institution and contact independently. Approval creates a college without granting any role to the requester.
- Choose a member of that college for an immediate appointment, or reserve the role for a verified email. Contact the nominee separately. Reservations send no email and expire in 14 days. Sign-in with that verified address activates the appointment and replaces any current administrator. Members and pending applicants of other colleges cannot be appointed.
- **Term review** lists vacancies and terms ending within 30 days. Each appointment or renewal starts a year from activation. Expiry or revocation closes admissions until a replacement takes office. Existing campuses start with a year from migration. The main administrator has no annual expiry.
- **Pause admissions** keeps the campus available to existing members. **Suspend campus** blocks campus access until reopened. Suspension preserves records. **Activity** shows the latest 100 management actions. Resolved college requests are purged after 90 days.
- Students select an open, staffed campus by name and location. Membership and approval are bound to the campus UUID. Main administration grants access to institutional details, counts and a campus-specific candidate search. It does not grant access to other campuses' messages, ID photos or feeds.

Run `tests/college-control.sql` against a migrated staging project for rollback-only lifecycle and isolation checks.

## Campus administration

Campus admin appears in My Hive and Account. The dashboard provides one-use student invitations, publisher verification, report resolution, reversible content hiding and an audit trail. A verified publisher can pin an announcement but has no campus administrator privileges. Private rooms and direct messages are outside the campus content dashboard.

Use Messages → New group, then Conversation options → Manage room to add students. Room creators control admin appointments. Room admins can moderate messages, approve join requests, remove regular members, and switch posting to admins only. Club leaders have the same chat controls.

The public build ignores the old DEMO variable. Production requires working Supabase Auth email delivery. Test the confirmation and redirect before inviting students. Never set STURENT_TEST_FIXTURES in a deployment.

## Campus experience

The admin Students tab allows confirmation of graduation for Year 4, Semester 8 and reversal of that decision. This updates the badge only. Verified student badges require a recorded campus approval. Use the private admin log for recent moderation reasons.

Room owners can transfer ownership to an existing admin and remain an admin. A room has one pinned announcement. Direct typing signals carry no text, expire from view after six seconds and are cleaned up every minute. Message windows retain unread messages and announcements. Opening search requests longer history for the selected conversation.

Listings support a cover and two additional photos. After accepting a request, the owner confirms the exchange before the requester can rate it once. Seller averages cover rated, visible listings on the same campus. Removing a listing also removes its associated feedback.

The rollback-only checks in `tests/community.sql` and `tests/registration.sql` exercise the new database behavior with temporary records. Verify real-time delivery on two signed-in staging devices before a campus-wide release.

## Campus Desk release

Deploy `supabase/functions/campus-push/index.ts` to the same project as `campus-push`. The function validates each bearer token with Supabase Auth and requires an approved campus profile before any operation. Its hosted service credentials must stay in the function runtime. Never put them in Vite variables. When moving deployments, update the VAPID subject in the function.

Students can open **Campus desk** from My Hive or the search icon. Planner entries are self-reported and private to that account. The GPA calculator assumes credit-weighted grade points on a ten-point scale. Department and interest filters are for discovery. Posts on boards are visible throughout the college, including links to external resources. Votes are identifiable. For a student election use a separate approved voting system.

After an RSVP, open **My QR pass** from the event. The organiser opens **Attendance sheet**, takes or uploads a photo of the code or pastes it, and confirms **Check in**. Photos are decoded on the device. Cancelling an RSVP removes its pass and any linked check-in. Export the attendance sheet before removing registrations. External registration forms have their own records.

Direct message push is opt-in under Settings. Browsers must support Web Push and have an active service worker. Delivery uses the sender's app to request a single wake-up for a recent, unread direct message. Quiet hours are 22:00–07:00 India time. Event reminders remain in-app. Verify a real delivery on two opted-in devices, including mute and sign-out behavior, before relying on push.

Private PDFs use the `campus-documents` Supabase Storage bucket and have a 3 MiB limit. Upload validation checks size and the PDF header. This does not certify the file as safe. Access follows chat membership or file ownership. Set a retention policy for orphaned files, and add malware scanning before permitting untrusted document distribution at scale.

Run `npm test` for the browser and simulated-service suite. Run `tests/desk.sql` in a disposable migrated database to check planner isolation, document access, voting, reactions, and event passes with temporary records. These tests roll back their data.
