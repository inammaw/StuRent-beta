import { boardInfo, safeLink } from "../../../lib/desk";
import { academicTerm, extraDetails } from "../../../lib/profile";
import sharp from "sharp";
import { Hono } from "hono";
import { HTTPException } from "hono/http-exception";
import { bodyLimit } from "hono/body-limit";
import { createClient } from "@supabase/supabase-js";
import { url, key, sections, type Section } from "../../../lib/project";
import {
  signCovers,
  enabled,
  readImage,
  removeImage,
  upload,
} from "../../../lib/server/media";
import type { RequestHandler } from "./$types";
const api = new Hono().basePath("/api");
const tables = {
  save: "post_saves",
  like: "likes",
  join: "club_members",
  going: "event_rsvps",
} as const;
function reject(
  message: string,
  status: 400 | 401 | 403 | 404 | 409 = 400,
): never {
  throw new HTTPException(status, { message });
}
function check(error: { message: string } | null) {
  if (error)
    reject(
      "Could not complete this action. Check your membership and try again.",
    );
}
function extraPaths(info?: Record<string, unknown>) {
  return [info?.photo2, info?.photo3].filter(
    (path): path is string =>
      typeof path === "string" &&
      /^[^/]+\/[^/]+\/(sb-)?[a-f0-9-]{36}\.webp$/.test(path),
  );
}
function field(v: unknown, length: number) {
  if (typeof v !== "string" || !v.trim() || v.length > length)
    reject("Check the form fields.");
  return v.trim();
}
function option(v: unknown, allowed: readonly string[]) {
  if (v === undefined || v === null || v === "") return undefined;
  if (typeof v !== "string" || !allowed.includes(v))
    reject("Check the form fields.");
  return v;
}
function priceValue(v: unknown) {
  if (v === undefined || v === null || v === "") return undefined;
  if (typeof v !== "string") reject("Enter a valid non-negative price.");
  const trimmed = v.trim();
  if (!trimmed) return undefined;
  if (
    trimmed.length > 20 ||
    !/^\d+(\.\d{1,2})?$/.test(trimmed) ||
    !Number.isFinite(Number(trimmed))
  )
    reject("Enter a valid non-negative price.");
  return trimmed;
}
function sameMinute(a: string, b?: string | null) {
  const ta = Date.parse(a);
  const tb = b ? Date.parse(b) : NaN;
  return (
    Number.isFinite(ta) &&
    Number.isFinite(tb) &&
    Math.floor(ta / 60000) === Math.floor(tb / 60000)
  );
}
async function shapeMessage(
  m: Record<string, string>,
  college_id: string,
  urls?: Map<string, string>,
) {
  return {
    reply: m.reply,
    audio:
      m.attachment?.startsWith(m.sender_id + "/") &&
      /^[a-f0-9-]{36}\/[a-f0-9-]{36}\.m4a$/.test(m.attachment)
        ? m.attachment
        : undefined,
    document:
      m.attachment?.startsWith(m.sender_id + "/") &&
      /^[a-f0-9-]{36}\/[a-f0-9-]{36}\.pdf$/.test(m.attachment)
        ? m.attachment
        : undefined,
    image: await readImage(
      m.attachment,
      college_id + "/" + m.sender_id + "/chat",
      urls,
    ),
    id: m.id,
    sender: m.sender_id,
    announcement: m.announcement,
    recipient: m.recipient_id,
    club: m.club_id,
    time: Date.parse(m.created_at),
    body: m.body,
    seen: !!m.seen_at,
  };
}
api.use(
  "*",
  bodyLimit({
    maxSize: 8 * 1024 * 1024,
    onError: (c) =>
      c.json({ error: "Choose a smaller image (under 8 MB)." }, 413),
  }),
);
api.onError((err, c) =>
  c.json(
    {
      error:
        err instanceof HTTPException
          ? err.message
          : "Service unavailable. Please retry.",
    },
    err instanceof HTTPException ? err.status : 503,
  ),
);
api.on(["GET", "POST"], "/:action", async (c) => {
  const auth = c.req.header("authorization");
  if (!auth?.startsWith("Bearer ")) reject("Please sign in.", 401);
  const token = auth.slice(7);
  const db = createClient(url, key, {
    global: { headers: { Authorization: auth } },
    auth: { persistSession: false, autoRefreshToken: false },
  });
  const {
    data: { user },
    error,
  } = await db.auth.getUser(token);
  if (error || !user) reject("Please sign in again.", 401);
  const uid = user.id;
  const action = c.req.param("action");
  const writing = c.req.method === "POST";
  if (!writing && action !== "state" && action !== "thread")
    reject("Unknown action", 404);
  const b: Record<string, unknown> = writing
    ? ["post", "profile", "message", "enroll"].includes(action)
      ? Object.fromEntries(await c.req.formData())
      : await c.req.json<Record<string, unknown>>()
    : {};
  if (!b || typeof b !== "object") reject("Invalid form");
  if (action === "enroll") {
    if (!academicTerm(b.year, b.semester))
      reject("Choose a matching year and semester.");
    if (!(b.image instanceof File) || !b.image.size)
      reject("Choose a student ID photo.");
    const input = sharp(Buffer.from(await b.image.arrayBuffer()), {
      limitInputPixels: 25000000,
    });
    const meta = await input.metadata().catch(() => null);
    if (!meta || !["jpeg", "png", "webp"].includes(meta.format))
      reject("Choose a JPEG, PNG or WebP ID photo.");
    const bytes = await input
      .rotate()
      .resize(1400, 1400, { fit: "inside", withoutEnlargement: true })
      .webp({ quality: 83 })
      .toBuffer()
      .catch(() => null);
    if (!bytes || bytes.length > 525000)
      reject("Choose a smaller, clear photo of your student ID.");
    const { error } = await db.rpc("student_review", {
      op: "submit",
      payload: {
        name: field(b.name, 80),
        roll: field(b.roll, 40),
        department: field(b.department, 100),
        year: field(b.year, 1),
        semester: field(b.semester, 2),
        college: field(b.college, 36),
        username: field(b.username, 24),
        invite: String(b.invite || ""),
        photo: bytes.toString("base64"),
      },
    });
    if (error) {
      if (error.code === "23505")
        reject("Username unavailable. Choose a different username.", 409);
      if (error.message === "College unavailable")
        reject(
          "This college is not accepting applications. Refresh the list and try again.",
          409,
        );
      if (error.message === "Invalid invitation")
        reject("This invite is invalid or expired. Remove it to continue.");
      reject(
        "Check your registration details and verified email, then try again.",
      );
    }
    return c.json({ ok: true });
  }
  if (action === "state") {
    const offset = Number(c.req.query("offset") ?? 0);
    if (!Number.isSafeInteger(offset) || offset < 0 || offset % 200)
      reject("Invalid page.");
    // Only continue collections that filled their previous page. A missing
    // parts parameter preserves the response shape for older web clients.
    const parts = offset && c.req.query("parts");
    const wanted = parts ? new Set(parts.split(",")) : null;
    const needs = (key: string) => !wanted || wanted.has(key);
    const empty = { data: [], error: null };
    const noDetails = { data: null, error: null };
    const markTables = Object.values(tables);
    const [
      profile,
      hidden,
      college,
      people,
      posts,
      messages,
      activity,
      requests,
      ...marks
    ] = await Promise.all([
      // These reads share the authenticated RLS context. Only the user's college is visible.
      db
        .from("profiles")
        .select("college_id,seen_at,campus_admin,admin_until")
        .eq("id", uid)
        .maybeSingle(),
      wanted
        ? noDetails
        : db
            .from("private_details")
            .select("fields")
            .eq("profile_id", uid)
            .maybeSingle(),
      wanted ? noDetails : db.from("colleges").select("name").maybeSingle(),
      !needs("people")
        ? empty
        : db
            .from("profiles")
            .select(
              "id,name:display_name,username,details,official,avatar_path,alumni_year,student_verified",
            )
            .order("id")
            .range(offset, offset + 200),
      !needs("posts")
        ? empty
        : db
            .from("posts")
            .select("*")
            .order("created_at", { ascending: false })
            .order("id")
            .range(offset, offset + 200),
      !needs("messages")
        ? empty
        : db
            .rpc("chat_window", {
              active_thread: c.req.query("thread") || null,
              depth: Math.min(
                1000000,
                Math.max(60, Math.floor(Number(c.req.query("depth")) || 60)),
              ),
            })
            .order("created_at", { ascending: false })
            .order("id")
            .range(offset, offset + 200),
      !needs("activity")
        ? empty
        : db
            .from("activity")
            .select("*")
            .order("created_at", { ascending: false })
            .order("id")
            .range(offset, offset + 200),
      !needs("requests")
        ? empty
        : db
            .from("market_requests")
            .select("*")
            .order("created_at", { ascending: false })
            .order("id")
            .range(offset, offset + 200),
      ...markTables.map((t) =>
        !needs(t)
          ? empty
          : db
              .from(t)
              .select("*")
              .order(t === "club_members" ? "club_id" : "post_id")
              .order("profile_id")
              .range(offset, offset + 200),
      ),
    ]);
    check(profile.error);
    if (!profile.data) {
      const registration = await db.rpc("student_review", { op: "status" });
      check(registration.error);
      return c.json({ enroll: true, application: registration.data });
    }
    const college_id = profile.data.college_id;
    check(hidden.error);
    check(college.error);
    const pending: string[] = [];
    // Supabase ranges are inclusive. The extra record avoids an empty final
    // request on exact multiples of the page size.
    function trimPage(
      name: string,
      result: { data: unknown[] | null; error: { message: string } | null },
    ) {
      check(result.error);
      if (result.data && result.data.length > 200) {
        pending.push(name);
        result.data.pop();
      }
    }
    trimPage("people", people);
    trimPage("posts", posts);
    trimPage("messages", messages);
    trimPage("activity", activity);
    trimPage("requests", requests);
    marks.forEach((result, i) => trimPage(markTables[i], result));
    const covers = await signCovers(db, [
      ...(people.data || []).map((p) => p.avatar_path),
      ...(posts.data || []).flatMap((p) => [
        p.image_path,
        ...extraPaths(p.info),
      ]),
      ...(messages.data || []).map(
        (m: Record<string, string>) => m.attachment,
      ),
    ]);
    return c.json({
      privateFields: hidden.data?.fields || {},
      admin:
        profile.data.campus_admin &&
        Date.parse(profile.data.admin_until) > Date.now(),
      me: uid,
      hive: college.data?.name,
      demo: false,
      media: enabled,
      seen: Date.parse(profile.data.seen_at) || 0,
      people: await Promise.all(
        (people.data || []).map(async (p) => ({
          ...p,
          avatar: await readImage(
            p.avatar_path,
            college_id + "/" + p.id + "/avatars",
            covers,
          ),
        })),
      ),
      activity: activity.data,
      requests: requests.data,
      more: pending.length > 0,
      pending,
      posts: await Promise.all(
        (posts.data || []).map(async (p) => ({
          id: p.id,
          spotlight: p.spotlight,
          gallery:
            p.kind === "market"
              ? (
                  await Promise.all(
                    extraPaths(p.info).map((path) =>
                      readImage(path, college_id + "/" + p.author_id, covers),
                    ),
                  )
                ).filter(Boolean)
              : [],
          privateGroup: p.private_group,
          locked: p.locked,
          owner: p.author_id,
          info: p.info,
          kind: Object.keys(sections).find(
            (k) => sections[k as Section] === p.kind,
          ),
          title: p.title,
          body: p.body,
          tag: p.category,
          place: p.location || "",
          start: Date.parse(p.starts_at) || 0,
          created: Date.parse(p.created_at),
          pic: Number(p.image_path) || 0,
          image: await readImage(
            p.image_path,
            p.kind === "club" &&
              p.inherited_cover &&
              p.inherited_cover === p.image_path
              ? college_id + "/" + p.inherited_cover.split("/")[1]
              : college_id + "/" + p.author_id,
            covers,
          ),
        })),
      ),
      messages: await Promise.all(
        (messages.data || [])
          .reverse()
          .map((m: Record<string, string>) =>
            shapeMessage(m, college_id, covers),
          ),
      ),
      marks: marks.flatMap((result, i) =>
        (result.data || []).map((m) => ({
          uid: m.profile_id,
          post: m.post_id || m.club_id,
          kind: m.role === "pending" ? "pending" : Object.keys(tables)[i],
          role: m.role,
          time: Date.parse(m.created_at || m.joined_at),
        })),
      ),
    });
  }
  if (action === "thread") {
    // Small live read for one open chat: latest messages of that thread only.
    const peer = c.req.query("peer") || "";
    const room = c.req.query("room") || "";
    const uuid = /^[a-f0-9-]{36}$/;
    if ((!peer && !room) || (room ? !uuid.test(room) : !uuid.test(peer)))
      reject("Choose a conversation.");
    const owner = await db
      .from("profiles")
      .select("college_id")
      .eq("id", uid)
      .maybeSingle();
    check(owner.error);
    if (!owner.data) reject("Campus approval required.", 403);
    const campus = owner.data.college_id;
    // One indexed read for this conversation only. RLS still filters rows.
    const base = db
      .from("messages")
      .select("*")
      .order("created_at", { ascending: false })
      .order("id", { ascending: false })
      .limit(60);
    const rows = room
      ? await base.eq("club_id", room)
      : await base
          .is("club_id", null)
          .or(
            "and(sender_id.eq." +
              uid +
              ",recipient_id.eq." +
              peer +
              "),and(sender_id.eq." +
              peer +
              ",recipient_id.eq." +
              uid +
              ")",
          );
    check(rows.error);
    const list = (rows.data || []).slice().reverse();
    const chatUrls = await signCovers(
      db,
      list.map((m: Record<string, string>) => m.attachment),
    );
    return c.json({
      messages: await Promise.all(
        list.map((m: Record<string, string>) =>
          shapeMessage(m, campus, chatUrls),
        ),
      ),
    });
  }
  const profile = await db
    .from("profiles")
    .select("college_id,seen_at,campus_admin,details,official,avatar_path")
    .eq("id", uid)
    .maybeSingle();
  check(profile.error);
  if (!profile.data) reject("Campus approval required.", 403);
  const college_id = profile.data.college_id;
  const folder = college_id + "/" + uid;
  if (action === "profile") {
    const details: Record<string, string> = {},
      fields: Record<string, string> = {};
    for (const k of ["bio", "course", "interests"]) {
      const value =
        typeof b[k] === "string" ? String(b[k]).trim().slice(0, 200) : "";
      if (b[k + "Private"]) fields[k] = value;
      else details[k] = value;
    }
    try {
      Object.assign(details, extraDetails(b, profile.data.details));
    } catch (e) {
      reject(e instanceof Error ? e.message : "Check the profile links.");
    }
    if (typeof b.roll === "string") fields.roll = b.roll.trim().slice(0, 40);
    const display_name = field(b.name, 80);
    if (JSON.stringify(details).length > 2800)
      reject("Shorten your portfolio or profile links.");
    const previousAvatar = profile.data.avatar_path;
    const avatar_path =
      b.image instanceof File && b.image.size
        ? await upload(db, b.image, folder + "/avatars")
        : undefined;
    const profileUpdate = await db
      .from("profiles")
      .update({
        display_name,
        avatar_path,
        details,
      })
      .eq("id", uid);
    if (profileUpdate.error) {
      if (avatar_path)
        await removeImage(db, avatar_path, folder + "/avatars").catch(() =>
          console.warn("Avatar cleanup failed"),
        );
      check(profileUpdate.error);
    }
    if (avatar_path && previousAvatar && previousAvatar !== avatar_path)
      await removeImage(db, previousAvatar, folder + "/avatars").catch(() =>
        console.warn("Old avatar cleanup failed"),
      );
    check(
      (await db.from("private_details").upsert({ profile_id: uid, fields }))
        .error,
    );
  } else if (action === "post") {
    if (typeof b.kind !== "string" || !Object.hasOwn(sections, b.kind))
      reject("Select a section");
    const kind = sections[b.kind as Section];
    let boardFields = {};
    if (kind === "hive")
      try {
        boardFields = boardInfo(b);
      } catch {
        reject("Invalid board details.");
      }
    const starts_at = kind === "event" ? field(b.start, 40) : null;
    if (starts_at && !Number.isFinite(Date.parse(starts_at)))
      reject("Choose a valid date and time.");
    const gallery: Record<string, string> = {};
    let previousPhotos: string[] = [];
    let previousCover: string | null = null;
    let previousStart: string | null = null;
    const editId = b.edit ? field(b.edit, 36) : null;
    if (editId) {
      const old = await db
        .from("posts")
        .select("info,image_path,starts_at")
        .eq("id", editId)
        .eq("author_id", uid)
        .eq("kind", kind)
        .single();
      check(old.error);
      previousCover = old.data?.image_path || null;
      previousStart = old.data?.starts_at || null;
      if (kind === "market") {
        previousPhotos = extraPaths(old.data?.info);
        for (const key of ["photo2", "photo3"])
          if (old.data?.info?.[key] && !b["remove" + key])
            gallery[key] = old.data.info[key];
      }
    }
    if (
      starts_at &&
      !(Date.parse(starts_at) > Date.now()) &&
      !(editId && sameMinute(starts_at, previousStart))
    )
      reject("Choose a future time.");
    let endAt: string | undefined;
    if (kind === "event" && b.end) {
      const rawEnd = field(b.end, 40);
      const parsedEnd = Date.parse(rawEnd);
      if (
        !Number.isFinite(parsedEnd) ||
        !starts_at ||
        parsedEnd <= Date.parse(starts_at)
      )
        reject("End must follow start.");
      endAt = new Date(parsedEnd).toISOString();
    }
    const status =
      kind === "market"
        ? option(b.status, ["Available", "Reserved", "Sold"])
        : kind === "event"
          ? option(b.status, ["Scheduled", "Cancelled"])
          : undefined;
    const pinned =
      kind === "hive" &&
      profile.data.official &&
      (b.pinned === "on" || b.pinned === "true" || b.pinned === "1")
        ? "on"
        : undefined;
    const rawMarketCategory =
      kind === "market" && typeof b.marketCategory === "string"
        ? b.marketCategory.trim()
        : "";
    if (rawMarketCategory.length > 40) reject("Check the form fields.");
    const row = {
      kind,
      info: {
        ...boardFields,
        ...Object.fromEntries(
          ["applicationUrl", "resourcesUrl", "mapUrl"]
            .filter((k) => b[k])
            .map((k) => [k, safeLink(field(b[k], 300))]),
        ),
        organiser:
          kind === "event" && b.organiser ? field(b.organiser, 36) : undefined,
        listingType:
          kind === "market"
            ? option(b.listingType, ["Selling", "Renting", "Service", "Wanted"])
            : undefined,
        marketCategory: rawMarketCategory || undefined,
        price: kind === "market" ? priceValue(b.price) : undefined,
        condition:
          kind === "market"
            ? option(b.condition, ["New", "Good", "Worn", "Service"])
            : undefined,
        status,
        access:
          kind === "club"
            ? option(b.access, ["Open", "Approval", "Closed"])
            : undefined,
        meeting:
          kind === "club" &&
          typeof b.meeting === "string" &&
          Number.isFinite(Date.parse(b.meeting))
            ? new Date(b.meeting).toISOString()
            : undefined,
        cancelledAt:
          kind === "event" && status === "Cancelled"
            ? new Date().toISOString()
            : undefined,
        end: endAt,
        pinned,
      },
      author_id: uid,
      college_id,
      title: field(b.title, 95),
      body: field(b.body, 1800),
      category: field(b.tag, 32),
      location: kind === "hive" ? null : field(b.place, 100),
      starts_at,
    };
    const saved: string[] = [];
    let replacedCover = false;
    async function storePhoto(file: File) {
      const key = await upload(db, file, folder);
      saved.push(key);
      return key;
    }
    try {
      if (kind === "market") {
        for (const key of ["photo2", "photo3"]) {
          const photo = b[key];
          if (photo instanceof File && photo.size)
            gallery[key] = await storePhoto(photo);
        }
        if (!gallery.photo2 && gallery.photo3) {
          gallery.photo2 = gallery.photo3;
          delete gallery.photo3;
        }
        Object.assign(row.info, gallery);
      }
      const image_path =
        b.image instanceof File && b.image.size
          ? await storePhoto(b.image)
          : String(
              [0, 1, 4, 5, 8, 9].includes(Number(b.pic)) ? Number(b.pic) : 5,
            );
      replacedCover =
        !!editId && ((b.image instanceof File && b.image.size > 0) || !!b.coverChanged);
      const { author_id, kind: section, college_id: campus, ...editable } = row;
      const result = editId
        ? await db
            .from("posts")
            .update({
              ...editable,
              image_path: replacedCover ? image_path : undefined,
            })
            .eq("id", editId)
            .eq("author_id", uid)
            .eq("kind", kind)
            .select("id")
            .single()
        : await db.from("posts").insert({ ...row, image_path });
      check(result.error);
    } catch (error) {
      await Promise.allSettled(
        saved.map((path) => removeImage(db, path, folder)),
      );
      throw error;
    }
    if (replacedCover && previousCover && !/^\d+$/.test(previousCover))
      await removeImage(db, previousCover, folder).catch(() =>
        console.warn("Old post cover cleanup failed"),
      );
    await Promise.allSettled(
      previousPhotos
        .filter((path) => !Object.values(gallery).includes(path))
        .map((path) => removeImage(db, path, folder)),
    );
  } else if (action === "mark") {
    if (typeof b.kind !== "string" || !Object.hasOwn(tables, b.kind))
      reject("Invalid selection");
    const table = tables[b.kind as keyof typeof tables];
    const row = {
      profile_id: uid,
      [b.kind === "join" ? "club_id" : "post_id"]: field(b.post, 36),
    };
    const result = await (b.active
      ? db
          .from(table)
          .insert(
            b.pending && table === "club_members"
              ? { ...row, role: "pending" }
              : row,
          )
      : db.from(table).delete().match(row));
    if (result.error?.code !== "23505") check(result.error);
  } else if (action === "delete") {
    const result = await db
      .from("posts")
      .delete()
      .eq("id", field(b.post, 36))
      .eq("author_id", uid)
      .select("image_path,info,kind")
      .single();
    check(result.error);
    if (result.data?.kind === "market")
      await Promise.allSettled(
        extraPaths(result.data.info).map((path) =>
          removeImage(db, path, folder),
        ),
      );
    // The row is already deleted. A storage outage must not invite a repeat deletion.
    if (result.data?.image_path)
      await removeImage(db, result.data.image_path, folder).catch(() =>
        console.warn("Post cover cleanup failed"),
      );
  } else if (action === "message") {
    const body = field(b.body, 1400);
    const announcement = b.announcement ? field(b.announcement, 100) : null;
    let attachment: string | null = null;
    const docs = db.storage.from("campus-documents");
    if (b.audio instanceof File && b.audio.size) {
      if (
        b.audio.size > 3145728 ||
        (await b.audio.slice(4, 8).text()) !== "ftyp"
      )
        reject("Voice message is too long.");
      attachment = uid + "/" + crypto.randomUUID() + ".m4a";
      check(
        (
          await docs.upload(attachment, b.audio, {
            contentType: "audio/mp4",
            upsert: false,
          })
        ).error,
      );
    } else if (b.image instanceof File && b.image.type === "application/pdf") {
      if (
        b.image.size > 3145728 ||
        (await b.image.slice(0, 5).text()) !== "%PDF-"
      )
        reject("Choose a valid PDF up to 3 MB.");
      attachment = uid + "/" + crypto.randomUUID() + ".pdf";
      check(
        (
          await docs.upload(attachment, b.image, {
            contentType: "application/pdf",
            upsert: false,
          })
        ).error,
      );
    } else
      attachment =
        b.image instanceof File && b.image.size
          ? await upload(db, b.image, folder + "/chat")
          : null;
    const sent = await db
      .from("messages")
      .insert({
        sender_id: uid,
        announcement,
        reply: b.reply || null,
        attachment,
        college_id,
        recipient_id: b.peer || null,
        club_id: b.post || null,
        body,
      })
      .select("*")
      .single();
    if (sent.error) {
      if (attachment && sent.status >= 400 && sent.status < 600)
        await (
                      attachment.endsWith(".pdf") || attachment.endsWith(".m4a")
              ? docs.remove([attachment])
            : removeImage(db, attachment, folder + "/chat")
        ).catch(() => console.warn("Attachment cleanup failed"));
      check(sent.error);
    }
    return c.json({
      ok: true,
      message: b.peer ? sent.data?.id : undefined,
      record: sent.data
        ? await shapeMessage(
            sent.data as Record<string, string>,
            college_id,
            await signCovers(db, [
              (sent.data as Record<string, string>).attachment,
            ]),
          )
        : undefined,
    });
  } else if (action === "read") {
    check(
      (
        await db
          .from("messages")
          .update({ seen_at: new Date().toISOString() })
          .eq("recipient_id", uid)
          .eq("sender_id", field(b.peer, 36))
          .is("seen_at", null)
      ).error,
    );
  } else if (action === "seen") {
    check(
      (
        await db
          .from("profiles")
          .update({ seen_at: new Date().toISOString() })
          .eq("id", uid)
      ).error,
    );
  } else reject("Unknown action", 404);
  return c.json({ ok: true });
});
export const GET: RequestHandler = async ({ request, setHeaders }) => {
  setHeaders({
    "cache-control": "private, no-store",
    "x-robots-tag": "noindex",
  });
  return api.fetch(request);
};
export const POST = GET;
