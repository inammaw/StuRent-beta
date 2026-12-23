# StuRent security and verification report

## Scope and result

The final build passed the local Chromium and API regression suite in verify.py using three accounts across two colleges and a temporary SQLite database. This report covers defensive checks and source review. An independent penetration test and production infrastructure audit remain outstanding.

| Check | Observed result |
| --- | --- |
| College separation | College B saw no College A posts or messages. Cross-college direct messaging returned 403. A membership request for another college's club returned 404. |
| Invitation and session | Reusing a redeemed invitation returned 400. Anonymous publishing returned 401. Logout cleared account state and login restored the account. The cookie had HttpOnly set. |
| Club membership | A nonmember could not write to club chat. A joined member could send and the leader could read. The former member lost room history on leaving. |
| Ownership | A second student could not delete the creator's club. The creator could delete it. |
| Browser boundaries | A request with an unrelated origin returned 403. The homepage included Content Security Policy. |
| Product checks | Tested home widths of 1280, 390 and 360 pixels, sample RSVPs, publishing in all four categories and direct replies appearing through polling. |

## Source review

The server assigns college membership from a hashed single-use invitation inside a transaction. Registration uses salted scrypt. Session identifiers are random, hashed in SQLite and expire in seven days. HTTPS origin configuration enables Secure cookies. Database queries bind student values. The frontend escapes student text. Private API responses use no-store and noindex. The public homepage includes search metadata and a canonical URL when configured. The preview allows embedding and normal hosting adds X-Frame-Options DENY.

## Remaining risks before campus deployment

- **High priority — enrollment.** Anyone holding a valid unused code can redeem it. An operator must verify students before issuing invitations. Email addresses are self-reported. College SSO, recovery and revocation workflows are pending.
- **High priority — abuse response.** Students can contact any member in their hive. Blocking, reporting and administrative moderation are pending. Club chat history is visible to new members. Members can see participation in their hive.
- **Privacy.** Messages are stored in SQLite and accessible to database operators. Closing a club deletes its room history. Set retention rules, restrict database access, protect backups and test restoration.
- **Capacity.** Clients poll every five seconds and fetch full account state. Limits are in memory and login quotas use the immediate peer IP. Test with expected campus traffic, paginate history and configure proxy-aware limits before scaling. Disable demos for production.
- **Deployment.** Verify the production domain, TLS, secure cookies, backup policy and proxy settings separately. The tests used local HTTP. The hosted preview listener and its configured origin were checked from the workspace.
