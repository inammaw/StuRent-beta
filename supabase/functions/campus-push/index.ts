// Only a campus member may register a browser. A wake-up has no private payload.
import { createClient } from "npm:@supabase/supabase-js@2.121.0";
import push from "npm:web-push@3.6.7";
const headers = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers":
    "authorization, apikey, x-client-info, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Cache-Control": "no-store",
};
const respond = (data: object = { ok: true }, status = 200) =>
  Response.json(data, { status, headers });
const db = createClient(
  Deno.env.get("SUPABASE_URL")!,
  Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
  { auth: { persistSession: false, autoRefreshToken: false } },
);
async function signingKeys() {
  const read = () =>
    db
      .from("buzz_signing_keys")
      .select("credentials")
      .eq("id", true)
      .maybeSingle();
  const first = await read();
  if (first.error) throw first.error;
  if (first.data) return first.data.credentials;
  const credentials = push.generateVAPIDKeys();
  const saved = await db.from("buzz_signing_keys").insert({ credentials });
  if (!saved.error) return credentials;
  const retry = await read();
  if (!retry.data) throw saved.error;
  return retry.data.credentials;
}
Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response(null, { headers });
  if (req.method !== "POST") return respond({}, 405);
  try {
    const token = req.headers
      .get("authorization")
      ?.match(/^Bearer (.+)$/i)?.[1];
    if (!token) return respond({}, 401);
    const user = (await db.auth.getUser(token)).data.user;
    if (!user) return respond({}, 401);
    const student = user.id;
    const profile = await db
      .from("profiles")
      .select("college_id")
      .eq("id", student)
      .maybeSingle();
    if (!profile.data) return respond({}, 403);
    const { action, endpoint, quiet, message } = await req.json();
    if (action === "key")
      return respond({ publicKey: (await signingKeys()).publicKey });
    if (action === "subscribe" || action === "remove") {
      if (
        typeof endpoint !== "string" ||
        !/^https:\/\/(fcm\.googleapis\.com|updates\.push\.services\.mozilla\.com|web\.push\.apple\.com)\/[a-zA-Z0-9_:\/.=-]{12,1700}$/.test(
          endpoint,
        )
      )
        return respond({}, 400);
      const devices = db.from("buzz_devices");
      if (action === "remove") {
        const r = await devices
          .delete()
          .eq("student", student)
          .eq("endpoint", endpoint);
        return respond({}, r.error ? 500 : 200);
      }
      const { count, error } = await devices
        .select("student", { head: true, count: "exact" })
        .eq("student", student)
        .neq("endpoint", endpoint);
      if (error || count === null || count >= 8) return respond({}, 409);
      const result = await devices.upsert({
        student,
        endpoint,
        quiet: quiet === true,
        updated_at: new Date().toISOString(),
      });
      return respond({}, result.error ? 500 : 200);
    }
    if (action !== "notify" || typeof message !== "string")
      return respond({}, 400);
    const sent = await db
      .from("messages")
      .select("recipient_id")
      .eq("id", message)
      .eq("sender_id", student)
      .eq("college_id", profile.data.college_id)
      .is("seen_at", null)
      .gt("created_at", new Date(Date.now() - 60000).toISOString())
      .maybeSingle();
    const to = sent.data?.recipient_id;
    if (!to) return respond();
    const claim = await db.from("buzz_deliveries").insert({ message });
    if (claim.error) return respond();
    const recipient = await db
      .from("profiles")
      .select("id")
      .eq("id", to)
      .eq("college_id", profile.data.college_id)
      .maybeSingle();
    if (!recipient.data) return respond();
    const muted = await db
      .from("activity")
      .select("id")
      .eq("actor", to)
      .eq("target", student)
      .in("kind", ["mute", "block"])
      .limit(1);
    if (muted.error || muted.data.length) return respond();
    const { data } = await db
      .from("buzz_devices")
      .select("endpoint,quiet")
      .eq("student", to)
      .limit(8);
    if (!data?.length) return respond();
    const keys = await signingKeys();
    const minutes =
      (new Date().getUTCHours() * 60 + new Date().getUTCMinutes() + 330) % 1440;
    await Promise.allSettled(
      data.map(async (device) => {
        if (device.quiet && (minutes < 420 || minutes >= 1320)) return;
        // No sender, conversation or message data leaves the project.
        const details = push.generateRequestDetails(
          { endpoint: device.endpoint },
          null,
          {
            TTL: 90,
            vapidDetails: {
              subject: "https://sturent-beta.vercel.app",
              ...keys,
            },
          },
        );
        const response = await fetch(device.endpoint, {
          method: "POST",
          headers: details.headers,
          redirect: "error",
          signal: AbortSignal.timeout(4500),
        });
        await response.body?.cancel();
        if ([404, 410].includes(response.status))
          await db
            .from("buzz_devices")
            .delete()
            .eq("student", to)
            .eq("endpoint", device.endpoint);
      }),
    );
    return respond();
  } catch {
    return respond({}, 500);
  }
});
