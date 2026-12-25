<div align="center">
  <img src="static/bee-animated.svg" alt="The CamBuzz bee in flight" width="315">
  <h1>CamBuzz</h1>
  <p><strong>Find your campus hive.</strong></p>
  <p>Catch the next match. Start a club. Give last semester’s books a second life.</p>
  <p>
    <a href="https://sturent-beta.vercel.app/"><strong>Open CamBuzz</strong></a> &nbsp; · &nbsp;
    <a href="https://github.com/inammaw/StuRent-beta/releases/tag/v1.0.0">Mobile downloads</a> &nbsp; · &nbsp;
    <a href="docs/DEVELOPMENT.md">The story so far</a> &nbsp; · &nbsp;
    <a href="docs/DEVELOPMENT.md#next-releases">Roadmap</a>
  </p>
</div>

---

CamBuzz is a private community for each college. Students choose a campus, verify their email and submit their student ID for review. Once approved, they can find classmates by username, organise events and trade with people at their college.

<p align="center">
  <img src="docs/hive.jpg" width="31%" alt="Campus feed with Indie Night Live and student tools">
  &nbsp;
  <img src="docs/clubs.jpg" width="31%" alt="Club directory with the Shutter Club recruiting">
  &nbsp;
  <img src="docs/market.jpg" width="31%" alt="Student marketplace with a mathematics textbook">
</p>
<p align="center"><sub>My Hive &nbsp; · &nbsp; Clubs &nbsp; · &nbsp; Marketplace &nbsp; — &nbsp; Sample data from a fictional college</sub></p>

## Get CamBuzz

| Device | Installation |
| --- | --- |
| Android 8+ | [Download the signed APK](https://github.com/inammaw/StuRent-beta/releases/download/v1.0.0/CamBuzz.apk). A current browser is required. |
| iPhone | Open [CamBuzz in Safari](https://sturent-beta.vercel.app/), tap **Share → Add to Home Screen → Add**. Enable **Open as Web App** if available. |
| iOS developers | [Unsigned IPA](https://github.com/inammaw/StuRent-beta/releases/download/v1.0.0/CamBuzz-unsigned.ipa) for signing or [Apple silicon simulator build](https://github.com/inammaw/StuRent-beta/releases/download/v1.0.0/CamBuzz-Simulator.zip). The IPA requires Apple signing before device installation. |
| Desktop | [Use the web app](https://sturent-beta.vercel.app/). No installation needed. |

[Build instructions and checksums](docs/MOBILE.md) · [Release verification](docs/RELEASE-CHECKS.md)

## A day on campus

| When you need to… | Open |
| --- | --- |
| Check a timetable, plan exams or estimate attendance | **Campus Desk** for classes, tasks, grades and attendance targets |
| Find tryouts or organise a fest | **Events** for sports, RSVPs, reminders, calendar exports and QR check-in |
| Recruit a team or meet other photographers | **Clubs** for discovery, membership, announcements and group chat |
| Buy a textbook or offer a service | **Marketplace** for photo listings, wanted posts, requests and ratings |
| Find a lab partner or a missing ID | **Boards** for study groups, lost items, mentoring, polls and projects |
| Contact a classmate | **Messages** for direct and group conversations, private attachments and moderation |

**Missing college?** Choose **Request a college** on the sign-in or registration page. A main administrator reviews requests and appoints campus administrators for one-year terms. Campus administrators review applications and moderate their own college. [How access works](docs/OPERATIONS.md#main-administration)

## Under the hood

SvelteKit and Tailwind power the interface. Hono handles server requests. Supabase provides Auth, PostgreSQL, row-level security and Realtime. Private media uses Backblaze B2 with a Supabase Storage fallback for supported images. Android uses a Trusted Web Activity and iPhone uses WebKit. Both clients share the hosted app, so they need a connection for live data.

## Run locally

Use Node 24.5+ and npm. For a separate deployment, configure your own Supabase project using the [operating guide](docs/OPERATIONS.md) before building. The default public connection points at the hosted project.

```sh
npm ci
cp .env.example .env
# Configure .env before connecting a development database.
npm run build
npm start
```

Open [localhost:3000](http://localhost:3000). For local development use `npm run dev`. The test suite uses Python Playwright and Chromium. Run `npm test` for build, type, API and browser checks.

## Project guide

- [Development history, release cycle and roadmap](docs/DEVELOPMENT.md)
- [Mobile builds, signing and updates](docs/MOBILE.md)
- [Database setup, storage and campus administration](docs/OPERATIONS.md)
- [Email codes and provider setup](AUTH-SETUP.md)
- [Campus feature guide](CAMPUS-RELEASE.md)
- [Security and privacy boundaries](SECURITY.md)

CamBuzz began as a Java Swing project called StuRent. The repository and deployment URL retain that earlier name.
