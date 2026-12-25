# CamBuzz security review

## Checks completed

- Production build and Svelte diagnostics passed. npm audit reported zero known dependency vulnerabilities at review time.
- Browser checks covered desktop and mobile demo workflows, offline shell reload, authentication forms and rejection of anonymous state requests.
- A rollback-only PostgreSQL test used three fixture identities at two colleges. A club member could read club and direct messages. Leaving removed club chat access. The second college saw zero posts, zero messages and only its own profile.
- The media integration test used simulated authentication, database and object storage responses. A 3000-pixel image became a 1440-pixel WebP, the post referenced the object key, and a text file with a PNG filename was rejected.

## Controls and limits

Hono validates bearer tokens with Supabase Auth and queries with the student's permissions. PostgreSQL row-level security enforces membership. Student enrollment requires a confirmed address, an application to an open college and campus administrator approval. Invitations are optional. A main administrator can appoint campus administrators independently. Only the publishable key belongs in the browser. Keep all B2 credentials server-side.

The service worker excludes API and cross-origin requests. Private image links are bearer URLs valid for ten minutes. Treat them as sensitive. The upload request limit is 8 MiB including form overhead. Inputs are limited to 25 megapixels and JPEG, PNG or WebP.

These are defensive regression checks. See [release verification](docs/RELEASE-CHECKS.md) for scope and remaining device tests. Live SMTP delivery, simultaneous authenticated Realtime clients and a real B2 bucket remain unverified. Before a campus rollout, test those integrations, enforce rate limits on both Supabase and the web host, review moderation and retention, and verify backups. State refresh retrieves all visible records in pages of 200. Measure performance at campus scale before a large rollout. Profile fields marked Only me are kept in a separate owner-only table. The SQL fixture tests private-field isolation, blocked direct messages, pending membership, approval, leaving, and comment replies. Account deletion cascades through student records, authored clubs and their chat history. Uploaded objects in a private B2 bucket require separate lifecycle cleanup.
