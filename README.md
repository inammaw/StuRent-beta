# StuRent

Run `node server.mjs` with Node.js 24 in the project directory. Open http://localhost:3000. SQLite creates hive.sqlite locally. For a hosted site set ORIGIN to the exact HTTPS origin without a trailing slash, use a TLS proxy, and set DB to a writable persistent path. Keep that file private. The server listens on PORT (default 3000).

## College access

First-time visitors get an isolated sample college. Select the college name or avatar to sign in or redeem an invitation. Demo activity is temporary. Set DEMO=0 to disable the demo for new visitors.

From the same directory with the same DB setting, an operator can issue one invitation per student.

    node server.mjs invite "Example College"

Deliver the printed code privately to a verified student. It expires after seven days and works once. The exact college name identifies the hive, so use a consistent, unique name including city or campus. A new hive begins empty. Members can publish events, start clubs, offer supplies and request scribes. Select Messages to reach other members or open a joined club room. The avatar menu contains saved posts.

## Verification

Run `python verify.py` with Python Playwright and /usr/bin/chromium. The suite runs on port 3062 with an isolated database. See SECURITY.md for scope and deployment considerations.

## Assets

DM Sans and Lucide license files accompany the bundled assets. The bee is original SVG artwork. Sample images are from Unsplash. The following IDs correspond to the numbered WebP files at https://images.unsplash.com/photo-ID.

- 0 1506157786151-b8491531f063
- 1 1546519638-68e109498ffc
- 4 1517466787929-bc90951d0974
- 5 1455390582262-044cdead277a
- 6 1500648767791-00dcc994a43e
- 7 1494790108377-be9c29b29330
- 8 1516035069371-29a1b244cc32
- 9 1519389950473-47ba0277781c
