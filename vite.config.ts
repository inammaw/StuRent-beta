import { sveltekit } from "@sveltejs/kit/vite";
import type { Config } from "@sveltejs/kit/vite";
import tailwind from "@tailwindcss/vite";
import { defineConfig } from "vite";
import nodeAdapter from "@sveltejs/adapter-node";
import vercelAdapter from "@sveltejs/adapter-vercel";

// Vercel gets its native serverless output. Local builds keep the Node adapter
// so `npm start` remains available for the preview and self-hosted deployments.
const adapter = process.env.VERCEL ? vercelAdapter() : nodeAdapter();

// Hosts the app is allowed to talk to. These must match the project defaults in
// src/lib/project.ts and the storage endpoint in src/lib/server/media.ts.
const supabase =
  process.env.VITE_SUPABASE_URL || "https://fflzxjtlrknrpyxndvfk.supabase.co";
// S3 links use a bucket subdomain (bucket.s3.region.backblazeb2.com).
// Allow both the bare endpoint host and any bucket subdomain of it.
const b2Host = (
  process.env.B2_ENDPOINT || "s3.eu-central-003.backblazeb2.com"
)
  .replace(/^https?:\/\//, "")
  .replace(/\/.*$/, "");
const b2 = ("https://" + b2Host) as Source;
const b2Files = ("https://*." + b2Host) as Source;
const realtime = supabase.replace(/^http/, "ws");

// SvelteKit's own directive vocabulary: unquoted keywords (`self`, `none`) and
// scheme hosts (`blob:`). Kit adds the CSP quotes around the keywords itself.
type Directives = NonNullable<Config["csp"]>["directives"];
type Source = NonNullable<NonNullable<Directives>["connect-src"]>[number];

const connect = [supabase, realtime, b2, b2Files] as Source[];

export default defineConfig({
  plugins: [
    tailwind(),
    sveltekit({
      adapter,
      // The native Android and iOS apps post multipart data with a Bearer token
      // and no browser Origin. Every /api write already checks that token, so
      // the browser-only origin check is not needed here.
      csrf: { trustedOrigins: ["*"] },
      csp: {
        mode: "auto",
        directives: {
          "default-src": ["self"],
          // Nonces are added automatically to SvelteKit's inline bootstrap and
          // to the theme script in src/app.html.
          "script-src": ["self"],
          "style-src": ["self", "unsafe-inline"],
          "img-src": [
            "self",
            "blob:",
            "data:",
            supabase as Source,
            b2,
            b2Files,
          ],
          "font-src": ["self"],
          "connect-src": ["self", ...connect],
          "worker-src": ["self"],
          "manifest-src": ["self"],
          // Documents download rather than render, and nothing embeds frames.
          "object-src": ["none"],
          "frame-src": ["none"],
          "base-uri": ["self"],
          "form-action": ["self"],
          "frame-ancestors": ["none"],
        },
      },
    }),
  ],
});
