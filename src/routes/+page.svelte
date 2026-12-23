<script lang="ts">
  import { preventDefault } from "svelte/legacy";

  import { onMount, tick } from "svelte";
  import { fly, crossfade } from "svelte/transition";
  const [slideOut, slideIn] = crossfade({ duration: 240 });
  import {
    House,
    CalendarDays,
    Users,
    Store,
    MessageCircle,
    Bell,
    ChevronDown,
    GraduationCap,
    Plus,
    ArrowRight,
    ArrowLeft,
    X,
    Send,
  } from "@lucide/svelte";
  import type { SupabaseClient, RealtimeChannel } from "@supabase/supabase-js";
  import {
    key,
    url,
    type State,
    type Post,
    type Section,
  } from "../lib/project";
  import Card from "../lib/Card.svelte";
  import { sample } from "../lib/demo";
  import "../style.css";
  interface Props {
    data: { demo: boolean; origin: string };
  }

  let { data }: Props = $props();
  const tabs = {
    Hive: House,
    Events: CalendarDays,
    Clubs: Users,
    Market: Store,
  };
  const labels = {
    Hive: "My Hive",
    Events: "Events",
    Clubs: "Clubs",
    Market: "Marketplace",
    Feed: "Campus feed",
    Saved: "Saved posts",
    Inbox: "Messages",
    Profile: "Profile",
  };
  const actions = {
    Hive: "Create post",
    Events: "Add event",
    Clubs: "Start club",
    Market: "List item",
  };
  type Page = keyof typeof labels;
  let page = $state<Page>("Hive"),
    kind = $state<Section>("Hive"),
    hive = $state<State | null>(null),
    loading = $state(true),
    busy = $state(false),
    error = $state(""),
    mode = $state(""),
    query = $state(""),
    filter = $state("All"),
    dialog = $state<HTMLDialogElement>(null!),
    selected = $state(""),
    peer = $state(""),
    room = $state(""),
    draft = $state(""),
    historyBox = $state<HTMLDivElement | null>(null);
  let client: SupabaseClient,
    channel: RealtimeChannel | undefined,
    reduced = $state(false),
    offline = $state(false),
    enrolling = $state(false),
    feedback = $state("");
  let profileId = $state(""),
    editing = $state<Post>(),
    providers = $state<Record<string, boolean>>({}),
    directory = $state(false),
    search = $state(""),
    within = $state(""),
    reply = $state(""),
    file = $state<File>(),
    failed = $state(false),
    maxPrice = $state<number>(),
    marketMode = $state("Buy"),
    marketSort = $state("Newest"),
    day = $state(""),
    month = $state(localDate(Date.now()).slice(0, 7)),
    calendar = $state(false),
    returning = $state(false),
    notice = $state(""),
    activeTab = $state("Posts"),
    clock = $state(Date.now());
  let person = $derived(hive?.people.find((u) => u.id === profileId)),
    activity = $derived(hive?.activity || []);
  function profile(id: string) {
    go("Profile");
    profileId = id;
    activeTab = "Posts";
    link();
  }
  function link() {
    if (!hive) return;
    const dest =
      mode === "detail" && dialog.open
        ? "post/" + selected
        : page === "Profile"
          ? "Profile/" + profileId
          : room
            ? "club/" + room
            : peer
              ? "dm/" + peer
              : page;
    history.replaceState(history.state, "", "#/" + dest);
  }
  function restore() {
    if (!hive || !location.hash.startsWith("#/")) return;
    const [path, id] = location.hash.slice(2).split("/");
    const post = hive.posts.find((p) => p.id === id);
    if (path === "post" && post) detail(post);
    else if (
      path === "club" &&
      post &&
      (has(hive, post, "join") || post.owner === hive.me)
    )
      chat(id, true);
    else if (
      (path === "dm" || path === "Profile") &&
      hive.people.some((p) => p.id === id)
    )
      path === "dm" ? chat(id) : profile(id);
    else if (Object.hasOwn(labels, path) && path !== "Profile")
      go(path as Page);
    else notice = "This link is unavailable in your hive.";
  }
  function own(kind: string, target?: string, post?: string) {
    return activity.find(
      (a) =>
        a.kind === kind &&
        a.actor === hive?.me &&
        a.target == target &&
        a.post == post,
    );
  }
  async function write(q: PromiseLike<{ error: { message: string } | null }>) {
    const result = await q;
    if (result.error) throw Error(result.error.message);
    await refresh();
  }
  function persist() {
    if (hive?.demo) sessionStorage.setItem("demo", JSON.stringify(hive));
  }
  let thread = $state("");
  async function act(kind: string, target?: string, post?: string, body = "") {
    if (!hive) return;
    if (kind === "report") {
      body =
        prompt(
          "What happened? Include enough detail for a moderator.",
        )?.trim() || "";
      if (!body) return;
    }
    const old = ["report", "comment"].includes(kind)
      ? undefined
      : own(kind, target, post);
    const row = {
      kind,
      target,
      post,
      body,
      parent: kind === "comment" && thread ? thread : undefined,
    };
    if (hive.demo) {
      hive.activity = old
        ? activity.filter((a) => a.id !== old.id)
        : [
            {
              ...row,
              actor: hive.me,
              id: crypto.randomUUID(),
              created_at: new Date().toISOString(),
            },
            ...activity,
          ];
      persist();
    } else
      await write(
        old
          ? client.from("activity").delete().eq("id", old.id)
          : client.from("activity").insert(row),
      );
    if (kind === "report")
      alert(
        hive?.demo
          ? "Demo only. No report sent."
          : "Report submitted for review.",
      );
  }
  async function manage(post: string, uid: string, role: string) {
    if (!hive) return;
    if (hive.demo) {
      hive.marks = hive.marks.filter(
        (m) =>
          m.post !== post ||
          m.uid !== uid ||
          !["join", "pending"].includes(m.kind),
      );
      if (role)
        hive.marks.push({ post, uid, role, kind: "join", time: Date.now() });
      persist();
    } else {
      const table = client.from("club_members");
      await write(
        (role ? table.update({ role }) : table.delete()).match({
          club_id: post,
          profile_id: uid,
        }),
      );
    }
  }
  async function saveProfile(form: HTMLFormElement) {
    if (!me) return;
    const data = new FormData(form),
      val = (k: string) => String(data.get(k) || "").trim();
    if (!val("name")) throw Error("Enter a name.");
    if (hive?.demo) {
      me.name = val("name");
      me.details = {
        bio: val("bio"),
        course: val("course"),
        interests: val("interests"),
      };
      hive.privateFields = {};
      for (const k of ["bio", "course", "interests"])
        if (data.get(k + "Private")) {
          hive.privateFields[k] = val(k);
          delete me.details[k];
        }
      const img = data.get("image");
      if (img instanceof File && img.size) me.avatar = await preview(img);
      persist();
    } else {
      await api("profile", data);
      await refresh();
    }
    dialog.close();
  }
  function preview(img: File) {
    return new Promise<string>((resolve, reject) => {
      if (img.size > 750000)
        return reject(Error("Use a smaller image in demo (750 KB)."));
      const r = new FileReader();
      r.onload = () => resolve(String(r.result));
      r.onerror = () => reject(Error("Invalid image"));
      r.readAsDataURL(img);
    });
  }
  function localDate(t: number) {
    const d = new Date(t);
    return new Date(t - d.getTimezoneOffset() * 60000)
      .toISOString()
      .slice(0, 16);
  }
  function ics(p: Post) {
    const stamp = (t: number) =>
      new Date(t).toISOString().replace(/[-:]/g, "").slice(0, 15) + "Z";
    const clean = (s: string) =>
      s.replace(/[\r\n]/g, " ").replace(/[,;\\]/g, "\\  let version");
    const data = [
      "BEGIN:VCALENDAR",
      "VERSION:2.0",
      "PRODID:-//StuRent//Campus//EN",
      "BEGIN:VEVENT",
      "UID:" + p.id + "@sturent",
      "DTSTAMP:" + stamp(Date.now()),
      "SUMMARY:" + clean(p.title),
      "LOCATION:" + clean(p.place),
      "DTSTART:" + stamp(p.start),
      "DTEND:" + stamp(Date.parse(p.info?.end || "") || p.start + 3600000),
      "BEGIN:VALARM",
      "TRIGGER:-PT30M",
      "ACTION:DISPLAY",
      "DESCRIPTION:Campus event",
      "END:VALARM",
      "END:VEVENT",
      "END:VCALENDAR",
      "",
    ].join("\r\n");
    return "data:text/calendar;charset=utf-8," + encodeURIComponent(data);
  }
  function last(id: string) {
    return messages.findLast(
      (m) => !m.club && (m.sender === id || m.recipient === id),
    );
  }
  let contacts = $derived(
    (hive?.people || [])
      .filter(
        (u) =>
          u.id !== hive?.me &&
          (directory || last(u.id)) &&
          u.name.toLowerCase().includes(search.toLowerCase()),
      )
      .sort((a, b) => (last(b.id)?.time || 0) - (last(a.id)?.time || 0)),
  );
  const short = (time: number) =>
    new Date(time).toLocaleTimeString([], {
      hour: "2-digit",
      minute: "2-digit",
    });
  async function recover() {
    const email = dialog.querySelector<HTMLInputElement>("[name=email]")!;
    if (!email.reportValidity()) return;
    const result = await client.auth.resetPasswordForEmail(email.value.trim(), {
      redirectTo: location.origin + "/?recover=1",
    });
    if (result.error) throw result.error;
    feedback = "Check your email for the password reset link.";
  }
  let version = 0;
  let unsubscribe = () => {};
  function scrollChat(box: HTMLElement) {
    const near = box.scrollHeight - box.clientHeight - box.scrollTop < 100;
    if (near || !box.dataset.started) {
      box.dataset.started = "1";
      tick().then(() => (box.scrollTop = box.scrollHeight));
    }
  }
  function has(s: State | null, p: Post, k: string) {
    return s?.marks.some(
      (m) => m.uid === s.me && m.post === p.id && m.kind === k,
    );
  }
  function name(id: string) {
    return hive?.people.find((u) => u.id === id)?.name || "Student";
  }
  function go(next: Page) {
    dialog?.close();
    day = "";
    maxPrice = undefined;
    search = "";
    within = "";
    directory = false;
    file = undefined;
    reply = "";
    failed = false;
    page = next;
    query = "";
    filter = "All";
    room = "";
    peer = "";
    draft = "";
    error = "";
    window.scrollTo(0, 0);
    link();
  }
  function show(next: string) {
    mode = next;
    error = "";
    feedback = "";
    if (!dialog.open) dialog.showModal();
    dialog.scrollTop = 0;
  }
  function detail(p: Post) {
    thread = "";
    selected = p.id;
    show("detail");
    link();
  }
  function compose(section: Section) {
    editing = undefined;
    kind = section;
    show("compose");
  }
  async function run(fn: () => Promise<void>) {
    if (busy) return;
    busy = true;
    error = "";
    try {
      await fn();
    } catch (e) {
      error = e instanceof Error ? e.message : "Please retry.";
    } finally {
      busy = false;
    }
  }
  async function api(action: string, body?: object) {
    const {
      data: { session },
    } = await client.auth.getSession();
    if (!session) throw Error("Sign in again to continue.");
    const form = body instanceof FormData;
    const response = await fetch("/api/" + action, {
      method: body ? "POST" : "GET",
      headers: {
        Authorization: "Bearer " + session.access_token,
        ...(form ? {} : { "Content-Type": "application/json" }),
      },
      body: form ? body : JSON.stringify(body),
      signal: AbortSignal.timeout(18000),
    });
    if (response.status === 413)
      throw Error("Choose an image smaller than 8 MB.");
    const result = await response.json();
    if (!response.ok) throw Error(result.error);
    return result;
  }
  async function refresh() {
    const id = ++version;
    const next = await api("state");
    for (let offset = 200; next.more; offset += 200) {
      if (id !== version) return;
      const part = await api("state?offset=" + offset);
      for (const key of ["people", "posts", "activity", "marks"])
        next[key].push(...part[key]);
      next.messages.unshift(...part.messages);
      next.more = part.more;
    }
    if (id !== version) return;
    enrolling = !!next.enroll;
    hive = enrolling ? null : next;
    if (enrolling) {
      show("enroll");
      return;
    }
    if (
      room &&
      !next.posts.some(
        (p: Post) =>
          p.id === room && (p.owner === next.me || has(next, p, "join")),
      )
    )
      go("Inbox");
    if (
      peer &&
      next.messages.some(
        (m: State["messages"][number]) =>
          m.sender === peer && m.recipient === next.me && !m.seen,
      )
    )
      await api("read", { peer });
  }
  async function connect() {
    dialog.close();
    go("Hive");
    await refresh();
    if (!channel) {
      channel = client
        .channel("hive")
        .on("postgres_changes", { event: "*", schema: "public" }, () => {
          if (!busy)
            refresh().catch(
              () => (error = "Could not sync. Check your connection."),
            );
        })
        .subscribe();
    }
  }
  function demo() {
    hive = JSON.parse(sessionStorage.getItem("demo") || "null") || sample();
    sessionStorage.setItem("demo", JSON.stringify(hive));
    go("Hive");
  }
  async function logout() {
    version++;
    if (channel) {
      await client.removeChannel(channel);
      channel = undefined;
    }
    if (!hive?.demo) {
      const result = await client.auth.signOut({ scope: "local" });
      if (result.error) throw result.error;
    }
    sessionStorage.removeItem("demo");
    localStorage.setItem("visited", "1");
    hive = null;
    enrolling = false;
    go("Hive");
  }
  async function socialLogin(provider: "google" | "apple" | "azure") {
    const settings = await fetch(url + "/auth/v1/settings", {
      headers: { apikey: key },
    });
    if (!settings.ok)
      throw Error("Unable to check sign-in availability. Please retry.");
    const config = await settings.json();
    if (!config.external?.[provider])
      throw Error(
        "This sign-in method is not available yet. Please use email.",
      );
    const { error } = await client.auth.signInWithOAuth({
      provider,
      options: {
        redirectTo: location.origin + "/",
        scopes: provider === "azure" ? "email" : undefined,
      },
    });
    if (error) throw error;
  }
  async function authenticate(form: HTMLFormElement, magic = false) {
    const values = Object.fromEntries(new FormData(form)) as Record<
      string,
      string
    >;
    if (magic) {
      const email = form.elements.namedItem("email") as HTMLInputElement;
      if (!email.reportValidity()) return;
      const { error } = await client.auth.signInWithOtp({
        email: values.email.trim(),
        options: { emailRedirectTo: location.origin + "/" },
      });
      if (error) throw error;
      feedback =
        "Check your email for a sign-in link. You can close this window.";
      return;
    }
    if (mode === "enroll") {
      await api("enroll", { name: values.name, invite: values.invite });
      await connect();
      return;
    }
    const creds = { email: values.email.trim(), password: values.password };
    const result =
      mode === "login"
        ? await client.auth.signInWithPassword(creds)
        : await client.auth.signUp({
            ...creds,
            options: { emailRedirectTo: location.origin + "/" },
          });
    if (result.error) throw result.error;
    if (!result.data.session) {
      feedback =
        "Check your email to confirm your account, then sign in to join your college.";
      return;
    }
    sessionStorage.removeItem("demo");
    await connect();
  }
  onMount(() => {
    const motion = matchMedia("(prefers-reduced-motion: reduce)");
    const update = () => {
      reduced = motion.matches;
      offline = !navigator.onLine;
    };
    update();
    returning = !!localStorage.getItem("returning");
    localStorage.setItem("returning", "1");
    const initial = location.hash;
    const timerClock = setInterval(() => (clock = Date.now()), 30000);
    window.addEventListener("hashchange", restore);
    fetch(url + "/auth/v1/settings", { headers: { apikey: key } })
      .then((r) => r.json())
      .then((s) => (providers = s.external || {}))
      .catch(() => {});

    motion.addEventListener("change", update);
    window.addEventListener("online", update);
    window.addEventListener("offline", update);
    run(async () => {
      const { createClient } = await import("@supabase/supabase-js");
      client = createClient(url, key);
      const {
        data: { session },
        error: sessionError,
      } = await client.auth.getSession();
      if (sessionError) throw sessionError;
      if (new URLSearchParams(location.hash.slice(1)).has("error")) {
        history.replaceState(null, "", location.pathname);
        throw Error(
          "Sign-in was cancelled or could not be completed. Please try again.",
        );
      }
      const listener = client.auth.onAuthStateChange((event, session) => {
        if (
          event === "SIGNED_OUT" ||
          (event === "SIGNED_IN" &&
            session &&
            hive &&
            !hive.demo &&
            hive.me !== session.user.id)
        ) {
          version++;
          if (!hive?.demo) {
            hive = null;
            enrolling = false;
            go("Hive");
          }
        }
      });
      unsubscribe = () => listener.data.subscription.unsubscribe();
      if (session) await connect();
      else if (
        data.demo &&
        (sessionStorage.getItem("demo") || !localStorage.getItem("visited"))
      )
        demo();
      if (initial.startsWith("#/") && hive) {
        history.replaceState(history.state, "", initial);
        restore();
      }
      if (session && location.search.includes("recover=1")) {
        history.replaceState(history.state, "", "/");
        show("password");
      }
    }).finally(() => (loading = false));
    const timer = setInterval(() => {
      if (hive && !hive.demo && !busy && !document.hidden && !offline)
        refresh().catch(() => (error = "Unable to refresh your hive."));
    }, 45000);
    return () => {
      unsubscribe();
      clearInterval(timer);
      clearInterval(timerClock);
      window.removeEventListener("hashchange", restore);
      motion.removeEventListener("change", update);
      window.removeEventListener("online", update);
      window.removeEventListener("offline", update);
      if (channel) client.removeChannel(channel);
    };
  });
  async function change(
    action: string,
    body: object,
    local: (v: State) => void,
  ) {
    if (!hive) return;
    if (hive.demo) {
      local(hive);
      hive = { ...hive };
      sessionStorage.setItem("demo", JSON.stringify(hive));
    } else {
      await api(action, body);
      await refresh();
    }
  }
  function toggle(p: Post, k: string) {
    const pending =
      k === "join" && p.info?.access === "Approval" && !has(hive, p, "join");
    const active =
      !has(hive, p, k) && !(k === "join" && has(hive, p, "pending"));
    return run(() =>
      change("mark", { kind: k, post: p.id, active, pending }, (v) => {
        if (active)
          v.marks.push({
            uid: v.me,
            kind: pending ? "pending" : k,
            time: Date.now(),
            post: p.id,
          });
        else
          v.marks = v.marks.filter(
            (m) =>
              m.uid !== v.me ||
              m.post !== p.id ||
              (m.kind !== k && !(k === "join" && m.kind === "pending")),
          );
      }),
    );
  }
  async function publish(form: HTMLFormElement) {
    const body = new FormData(form);
    const photo = body.get("image");
    const demoImage = hive?.demo && photo instanceof File && photo.size ? await preview(photo) : undefined;
    const start = body.get("start")
      ? new Date(String(body.get("start"))).getTime()
      : 0;
    if (kind === "Events" && !(start > Date.now()))
      throw Error("Choose a future date.");
    if (start) body.set("start", new Date(start).toISOString());
    body.set("kind", kind);
    const val = (k: string) => String(body.get(k) || "").trim();
    if (!val("title") || !val("body") || !val("tag"))
      throw Error("Complete the required fields.");
    if (editing) {
      body.set("edit", editing.id);
      if (Number(val("pic")) !== editing.pic) body.set("coverChanged", "1");
    }
    if (val("end")) {
      if (Date.parse(val("end")) <= start)
        throw Error("End must follow start.");
      body.set("end", new Date(val("end")).toISOString());
    }
    await change("post", body, (v) => {
      const updated = {
        id: editing?.id || crypto.randomUUID(),
        info: Object.fromEntries(
          ["price", "condition", "access", "end", "status", "pinned", "listingType"].map(
            (k) => [k, val(k)],
          ),
        ),
        owner: v.me,
        title: val("title"),
        body: val("body"),
        kind,
        place: val("place"),
        tag: val("tag"),
        created: Date.now(),
        start,
        pic: Number(val("pic")),
        image: demoImage || editing?.image,
      };
      if (editing)
        v.posts = v.posts.map((p) => (p.id === editing?.id ? updated : p));
      else v.posts.unshift(updated);
    });
    if (kind === "Market") marketMode = "Sell";
    go(kind);
  }
  async function requestMarket(p: Post) {
    if (!hive || p.owner === hive.me) return;
    if ((hive.requests||[]).some(r=>r.post_id===p.id&&r.requester_id===hive?.me)) return;
    const note = prompt("Add a short note to the owner (optional)")?.trim();
    if (note === undefined) return;
    if (hive.demo) {
      hive.requests = [...(hive.requests || []), {id:crypto.randomUUID(),post_id:p.id,requester_id:hive.me,note,status:"pending",created_at:new Date().toISOString()}];
      persist();
    } else await write(client.from("market_requests").insert({post_id:p.id,requester_id:hive.me,note}));
  }
  async function updateMarketRequest(id:string,status:string) {
    if (!hive) return;
    if (hive.demo) {hive.requests=(hive.requests||[]).map(r=>r.id===id?{...r,status}:r);persist()}
    else await write(client.from("market_requests").update({status}).eq("id",id));
  }
  async function remove(p: Post) {
    if (!confirm("Delete this post and any associated club chat?")) return;
    await change("delete", { post: p.id }, (v) => {
      v.posts = v.posts.filter((x) => x.id !== p.id);
      v.messages = v.messages.filter((m) => m.club !== p.id);
      v.marks = v.marks.filter((m) => m.post !== p.id);
    });
    dialog.close();
  }
  function chat(id: string, club = false) {
    go("Inbox");
    if (club) room = id;
    else {
      peer = id;
      if (
        messages.some(
          (m) => m.sender === id && m.recipient === hive?.me && !m.seen,
        )
      )
        run(() =>
          change("read", { peer: id }, (v) =>
            v.messages.forEach((m) => {
              if (m.sender === id) m.seen = true;
            }),
          ),
        );
    }
    link();
  }
  async function send() {
    const body = draft.trim() || (file ? "Photo" : "");
    if (!body) return;
    const to = peer || undefined,
      group = room || undefined;
    failed = false;
    const data = new FormData();
    data.set("body", body);
    if (to) data.set("peer", to);
    if (group) data.set("post", group);
    if (reply) data.set("reply", reply);
    if (file) data.set("image", file);
    try {
      const image = hive?.demo && file ? await preview(file) : undefined;
      await change("message", data, (v) =>
        v.messages.push({
          id: crypto.randomUUID(),
          body,
          sender: v.me,
          reply,
          image,
          recipient: to,
          club: group,
          time: Date.now(),
          seen: false,
        }),
      );
    } catch (e) {
      failed = true;
      throw e;
    }
    file = undefined;
    reply = "";
    if (draft.trim() === body) draft = "";
    await tick();
    if (historyBox) historyBox.scrollTop = historyBox.scrollHeight;
  }
  let me = $derived(hive?.people.find((u) => u.id === hive?.me));
  let posts = $derived(hive?.posts || []);
  let current = $derived(posts.find((p) => p.id === selected));
  let events = $derived(
    posts.filter((p) => p.start > clock).sort((a, b) => a.start - b.start),
  );
  let alerts = $derived(
    [
      ...(hive?.messages || [])
        .filter((m) => m.club && m.sender !== hive?.me)
        .map((m) => ({
          p: posts.find((p) => p.id === m.club),
          time: m.time,
          text: name(m.sender) + " · " + m.body.slice(0, 80),
        })),
      ...posts
        .filter((p) => p.owner !== hive?.me)
        .map((p) => ({ p, time: p.created, text: p.title })),
      ...activity
        .filter((a) => a.kind === "comment" && a.actor !== hive?.me)
        .map((a) => ({
          p: posts.find((p) => p.id === a.post && p.owner === hive?.me),
          time: Date.parse(a.created_at),
          text: name(a.actor) + " commented · " + a.body,
        })),
      ...(hive?.marks || [])
        .filter(
          (m) =>
            m.uid !== hive?.me && ["going", "join", "pending"].includes(m.kind),
        )
        .map((m) => ({
          p: posts.find((p) => p.id === m.post && p.owner === hive?.me),
          time: m.time || 0,
          text:
            name(m.uid) +
            ({
              going: " RSVP’d",
              join: " joined",
              pending: " requested access",
            }[m.kind] || ""),
        })),
      ...events
        .filter(
          (p) =>
            own("reminder", undefined, p.id) &&
            p.start - clock <= 1800000 &&
            p.info?.status !== "Cancelled",
        )
        .map((p) => ({
          p,
          time: p.start - 1800000,
          text: "Starting soon · " + p.title,
        })),
    ]
      .filter((a) => a.p)
      .sort((a, b) => b.time - a.time),
  );
  let clubs = $derived(posts.filter((p) => p.kind === "Clubs"));
  let feed = $derived(
    posts
      .filter((p) => p.kind === "Hive")
      .sort(
        (a, b) =>
          Number(
            !!b.info?.pinned &&
              !!hive?.people.find((u) => u.id === b.owner)?.official,
          ) -
          Number(
            !!a.info?.pinned &&
              !!hive?.people.find((u) => u.id === a.owner)?.official,
          ),
      ),
  );
  let section = $derived(page === "Feed" ? "Hive" : page);
  let list = $derived(
    page === "Events"
      ? events
      : page === "Saved"
        ? posts.filter((p) => has(hive, p, "save"))
        : page === "Feed"
          ? feed
          : posts.filter((p) => p.kind === page),
  );
  let filtered = $derived(
    list.filter(
      (p) =>
        (page !== "Events" || !day || localDate(p.start).startsWith(day)) &&
        (page !== "Market" || (marketMode === "Sell" ? p.owner === hive?.me : p.owner !== hive?.me && p.info?.listingType !== "Wanted")) &&
        (filter === "All" ||
          (filter === "Mine"
            ? p.owner === hive?.me ||
              has(hive, p, "join") ||
              has(hive, p, "going")
            : p.tag === filter)) &&
        [p.title, p.body, p.tag, p.place]
          .join(" ")
          .toLowerCase()
          .includes(query.toLowerCase()),
    ).sort((a,b)=>page!=="Market"?0:marketSort==="Price low to high"?Number(a.info?.price||0)-Number(b.info?.price||0):marketSort==="Price high to low"?Number(b.info?.price||0)-Number(a.info?.price||0):marketSort==="Oldest"?a.created-b.created:b.created-a.created),
  );
  let messages = $derived(hive?.messages || []);
  let unread = $derived(
    messages.filter(
      (m) => m.recipient === hive?.me && !m.seen && !own("mute", m.sender),
    ),
  );
  let conversation = $derived(
    messages.filter((m) =>
      room
        ? m.club === room
        : peer && !m.club && (m.sender === peer || m.recipient === peer),
    ),
  );
  $effect(() => {
    if (conversation.length && historyBox) scrollChat(historyBox);
  });
</script>

{#snippet avatar(id: string)}
  {const u = $derived(hive?.people.find((u) => u.id === id))}
  {#if u?.avatar || u?.photo}<img
      class="avatar"
      src={u.avatar || "/" + u.photo + ".webp"}
      alt=""
    />{:else}<span class="avatar">{u?.name[0] || "?"}</span>{/if}
{/snippet}
{#if notice}<button onclick={() => (notice = "")}>{notice} ×</button>{/if}
<svelte:head>
  <title>StuRent – College events, student clubs and campus marketplace</title>
  <meta
    name="description"
    content="Join your college hive to trade textbooks, discover campus events and sports, join student clubs and chat with classmates."
  />
  <meta property="og:title" content="StuRent • Your college hive" /><meta
    property="og:type"
    content="website"
  /><link rel="canonical" href={data.origin + "/"} />
</svelte:head>
{#if offline}<div class="bg-amber-100 text-center py-2" role="status">
    Offline · Reconnect for college updates
  </div>{/if}
{#if loading}
  <main>
    <section class="startup">
      <div class="startup-art"><img src="/bee-animated.svg" alt="" /></div>
      <h1>StuRent</h1>
      <p>Events, clubs and student exchanges in your college hive.</p>
      <div class="startup-progress"><span></span></div>
      <p role="status">Opening your hive…</p>
    </section>
  </main>
{:else if !hive}
  <main>
    <section class="welcome">
      <div class="welcome-copy">
        <p class="brand"><span class="logo">✿</span>StuRent</p>
        <h1>Find your<br /><em>campus hive.</em></h1>
        <p class="welcome-intro">
          Make plans, meet people, and find what you need for college.
        </p>
        <div class="welcome-actions">
          {#if enrolling}<button class="primary" onclick={() => show("enroll")}>
              Join college
            </button><button onclick={() => run(logout)}>
              Sign out
            </button>{:else}<button
              class="primary"
              onclick={() => show("login")}
            >
              Sign in
            </button><button class="soft" onclick={() => show("register")}>
              Join with invite
            </button>{/if}
        </div>
        {#if data.demo && !enrolling}<div class="welcome-demo">
            <button onclick={demo}>Try demo <ArrowRight /></button>
          </div>{/if}
      </div>
      <div class="welcome-art"><img src="/bee-animated.svg" alt="" /></div>
    </section>
    <ul class="welcome-features">
      <li><CalendarDays />Campus events</li>
      <li><Users />Student clubs</li>
      <li><Store />Marketplace</li>
    </ul>
  </main>
{:else}
  <header>
    <div class="bar">
      <button class="brand" onclick={() => go("Hive")}>
        <span class="logo">✿<i>•‿•</i></span>StuRent
      </button>
      <nav aria-label="Campus navigation">
        {#each Object.entries(tabs) as [tab, Icon]}
          <button
            class={{ active: page === tab }}
            aria-current={page === tab ? "page" : undefined}
            onclick={() => go(tab as Section)}
          >
            {#if page === tab}
              {#if reduced}<span class="tab-pill"></span>{:else}<span
                  class="tab-pill"
                  in:slideIn={{ key: "active" }}
                  out:slideOut={{ key: "active" }}
                ></span>{/if}
            {/if}<Icon />{labels[tab as Section]}
          </button>
        {/each}
      </nav>
      <div class="tools">
        <button
          class="circle"
          aria-label="Messages"
          onclick={() => go("Inbox")}
        >
          <MessageCircle />{#if unread.length}<b></b>{/if}
        </button>
        <button
          class="circle"
          aria-label="Notifications"
          onclick={() => {
            show("alerts");
            run(() => change("seen", {}, (v) => (v.seen = Date.now())));
          }}
        >
          <Bell />{#if alerts.some((a) => a.time > (hive?.seen || 0))}<b
            ></b>{/if}
        </button>
        <button
          class="profile"
          aria-label="Account"
          onclick={() => profile(hive!.me)}
        >
          {#if me?.avatar}<img
              class="avatar"
              src={me.avatar}
              alt=""
            />{:else if me?.photo}<img
              class="avatar"
              src="/{me.photo}.webp"
              alt=""
            />{:else}<span class="avatar">{me?.name[0]}</span>{/if}<ChevronDown
          />
        </button>
      </div>
    </div>
  </header>
  <main>
    {#key page}<div in:fly={{ y: 9, duration: reduced ? 0 : 220 }}>
        {#if page === "Hive"}
          <section class={["hero", { compact: returning }]}>
            <div>
              <button class="college" onclick={() => profile(hive!.me)}>
                <GraduationCap />{hive.hive}{hive.demo
                  ? " · Demo"
                  : ""}<ChevronDown />
              </button>
              <h1>What’s <em>buzzing?</em></h1>
              <p>Events, friends and everything on campus.</p>
              <button class="primary" onclick={() => compose("Hive")}>
                <Plus />Create post
              </button>
            </div>
            <img src="/bee-animated.svg" alt="" />
          </section>
          <div class="row heading">
            <h2>Upcoming events<span class="spark">✳</span></h2>
            <button class="link" onclick={() => go("Events")}>
              View all <ArrowRight />
            </button>
          </div>
          <div class="grid">
            {#each events.slice(0, 3) as post (post.id)}<Card
                state={hive}
                {post}
                {toggle}
                open={detail}
              />{:else}<button onclick={() => compose("Events")}>
                Add the first event
              </button>{/each}
          </div>
          <section class="columns">
            <div>
              <div class="row heading">
                <h2>Campus feed</h2>
                <button class="link" onclick={() => go("Feed")}>
                  View all <ArrowRight />
                </button>
              </div>
              {#each feed.slice(0, 5) as post (post.id)}<Card
                  state={hive}
                  {post}
                  {toggle}
                  open={detail}
                />{:else}Share the first college update.{/each}
            </div>
            <aside>
              <div class="row heading">
                <h2>Campus clubs</h2>
                <button class="link" onclick={() => go("Clubs")}>
                  View all <ArrowRight />
                </button>
              </div>
              {#each clubs.slice(0, 5) as p}<button
                  class="thread"
                  onclick={() => detail(p)}
                >
                  <img src={p.image || "/" + p.pic + ".webp"} alt="" /><span>
                    {p.title}<small>{p.tag}</small>
                  </span><ArrowRight />
                </button>{/each}
              <button class="soft" onclick={() => compose("Clubs")}>
                + Start a club
              </button>
            </aside>
          </section>
        {:else if page === "Profile" && person}
          <section class="student">
            <div class="identity">
              {@render avatar(person.id)}
              <div>
                <h1>{person.name}</h1>
                {hive.hive}
                {hive.demo ? "· Private demo" : ""}
                <p>{person.details?.course || ""}</p>
              </div>
            </div>
            <p>{person.details?.bio || ""}</p>
            <small>{person.details?.interests || ""}</small>
            <div class="rail">
              {#if person.id === hive.me}
                <button class="primary" onclick={() => show("editProfile")}>
                  Edit profile
                </button>
                <button class="soft" onclick={() => go("Saved")}>
                  Saved posts
                </button>
                <button onclick={() => show("settings")}>Settings</button>
                {#if hive.demo}<button onclick={() => show("login")}>
                    Sign in
                  </button><button onclick={() => show("register")}>
                    Join with invite
                  </button>{/if}
                <button onclick={() => run(logout)}>Sign out</button>
              {:else}
                <button class="primary" onclick={() => chat(profileId)}>
                  Message
                </button>
                <button onclick={() => run(() => act("block", profileId))}>
                  {own("block", profileId) ? "Unblock" : "Block"}
                </button>
                <button onclick={() => run(() => act("report", profileId))}>
                  Report
                </button>
              {/if}
            </div>
            <div class="rail">
              {#each ["Posts", "Listings", "Clubs", ...(person.id === hive.me ? ["My events"] : [])] as tab}<button
                  class={activeTab === tab ? "primary" : "soft"}
                  onclick={() => (activeTab = tab)}
                >
                  {tab}
                </button>{/each}
            </div>
            {#each posts.filter( (p) => (activeTab === "Clubs" ? p.kind === "Clubs" && (p.owner === profileId || hive?.marks.some((m) => m.post === p.id && m.kind === "join" && m.uid === profileId)) : activeTab === "My events" ? p.start > clock && (has(hive, p, "going") || p.owner === profileId) : p.owner === profileId && (activeTab === "Listings" ? p.kind === "Market" : ["Hive", "Events"].includes(p.kind))) ) as p}
              <button class="thread" onclick={() => detail(p)}>
                {p.title}<ArrowRight />
              </button>{:else}<p>
                No {activeTab.toLowerCase()} to show.
              </p>{/each}
          </section>
        {:else if page === "Inbox"}
          <section class={["chat", { opened: !!(peer || room) }]}>
            <div class="threads">
              <div class="row">
                <h2>Messages</h2>
                <button class="soft" onclick={() => (directory = !directory)}>
                  {directory ? "Recent" : "New message"}
                </button>
              </div>
              <input
                placeholder="Search people and clubs"
                aria-label="Search people and clubs"
                bind:value={search}
              />
              {#if !directory}<h3>Club rooms</h3>
                {#each clubs.filter((p) => (p.owner === hive?.me || has(hive, p, "join")) && p.title
                      .toLowerCase()
                      .includes(search.toLowerCase())) as p}
                  <button
                    class={["thread", { chosen: room === p.id }]}
                    onclick={() => chat(p.id, true)}
                  >
                    <Users /><span>
                      {p.title}<small>
                        {messages.findLast((m) => m.club === p.id)?.body ||
                          "Open group"}
                      </small>
                    </span>
                  </button>
                {:else}<button onclick={() => go("Clubs")}>
                    Explore clubs →
                  </button>{/each}{/if}
              <h3>{directory ? "Classmates" : "Recent chats"}</h3>
              {#each contacts as u}
                {const m = $derived(last(u.id))}
                <button
                  class={["thread", { chosen: peer === u.id }]}
                  onclick={() => chat(u.id)}
                >
                  {@render avatar(u.id)}<span>
                    {u.name}<small>{m?.body || "Start a conversation"}</small>
                  </span>{#if m}<small>
                      {short(m.time)}
                    </small>{/if}{#if unread.some((m) => m.sender === u.id)}<b>
                      {unread.filter((m) => m.sender === u.id).length}
                    </b>{/if}
                </button>
              {:else}<p>
                  {search
                    ? "No matches."
                    : "Choose New message to find a classmate."}
                </p>{/each}
            </div>
            <div class="talk">
              {#if peer || room}
                {const club = $derived(clubs.find((p) => p.id === room))}
                <button class="back" onclick={() => go("Inbox")}>
                  <ArrowLeft />Messages
                </button>
                <div class="row">
                  <button onclick={() => (club ? detail(club) : profile(peer))}>
                    {#if peer}{@render avatar(peer)}{/if}<strong>
                      {club?.title || name(peer)}
                    </strong>
                  </button>
                  {#if peer}<button
                      onclick={() => run(() => act("mute", peer))}
                    >
                      {own("mute", peer) ? "Unmute" : "Mute"}
                    </button>{/if}
                  <button
                    onclick={() =>
                      run(() =>
                        act("report", peer || undefined, room || undefined),
                      )}
                  >
                    Report
                  </button>
                </div>
                <input
                  aria-label="Search messages"
                  placeholder="Search messages"
                  bind:value={within}
                />
                {#key peer || room}<div
                    id="history"
                    bind:this={historyBox}
                    role="log"
                  >
                    {#each conversation.filter((m) => m.body
                        .toLowerCase()
                        .includes(within.toLowerCase())) as m, i (m.id)}
                      {#if !i || within || new Date(m.time).toDateString() !== new Date(conversation[i - 1].time).toDateString()}<small
                          class="stamp"
                        >
                          {new Date(m.time).toLocaleDateString()}
                        </small>{/if}
                      <div class={["bubble", { mine: m.sender === hive.me }]}>
                        {#if room}<button onclick={() => profile(m.sender)}>
                            {name(m.sender)}
                          </button>{/if}
                        {#if m.reply}<blockquote>
                            {conversation.find((q) => q.id === m.reply)?.body ||
                              "Earlier message"}
                          </blockquote>{/if}
                        {#if m.image}<img
                            src={m.image}
                            alt="Attachment"
                          />{/if}{m.body}
                        <small>
                          {short(m.time)}
                          {m.sender === hive.me
                            ? m.seen
                              ? "Read"
                              : "Sent"
                            : ""}
                          <button onclick={() => (reply = m.id)}>Reply</button>
                          {#if club && (club.owner === hive.me || hive.marks.some((x) => x.uid === hive?.me && x.post === room && x.role === "leader"))}<button
                              onclick={() =>
                                run(async () => {
                                  if (!hive) return;
                                  if (hive.demo) {
                                    hive.messages = messages.filter(
                                      (x) => x.id !== m.id,
                                    );
                                    persist();
                                  } else
                                    await write(
                                      client
                                        .from("messages")
                                        .delete()
                                        .eq("id", m.id),
                                    );
                                })}
                            >
                              Remove
                            </button>{/if}
                        </small>
                      </div>{:else}<p>
                        {within
                          ? "No messages match."
                          : "Start the conversation."}
                      </p>{/each}
                  </div>{/key}
                {#if reply}<button onclick={() => (reply = "")}>
                    Replying to {conversation
                      .find((m) => m.id === reply)
                      ?.body.slice(0, 32)} ×
                  </button>{/if}
                {#if file}<button onclick={() => (file = undefined)}>
                    {file.name} ×
                  </button>{/if}
                {#if peer && own("block", peer)}<button
                    onclick={() => run(() => act("block", peer))}
                  >
                    Unblock to message
                  </button>{:else}
                  <form id="message" onsubmit={preventDefault(() => run(send))}>
                    {#if hive.media || hive.demo}<label class="attach">
                        ＋<input
                          aria-label="Attach image"
                          type="file"
                          accept="image/jpeg,image/png,image/webp"
                          onchange={(e) => {
                            file = e.currentTarget.files?.[0];
                            e.currentTarget.value = "";
                          }}
                        />
                      </label>{/if}
                    <textarea
                      rows="2"
                      aria-label="Message"
                      placeholder="Write a message…"
                      bind:value={draft}
                      maxlength="1400"
                      onkeydown={(e) => {
                        if (
                          e.key === "Enter" &&
                          !e.shiftKey &&
                          !e.isComposing
                        ) {
                          e.preventDefault();
                          run(send);
                        }
                      }}></textarea>
                    <button class="primary" aria-label="Send" disabled={busy}>
                      {busy ? "Sending…" : failed ? "Retry" : "Send"}
                    </button>
                  </form>{/if}
              {:else}<div class="quiet">
                  <MessageCircle size={42} />
                  <h2>Pick a conversation</h2>
                  <p>Chat with a classmate or open a club room.</p>
                </div>{/if}
            </div>
          </section>
        {:else}
          <div class="row heading">
            <h1>{labels[page]}</h1>
            {#if section in actions}<button
                class="primary"
                onclick={() => compose(section as Section)}
              >
                <Plus />{actions[section as Section]}
              </button>{/if}
          </div>
          <div class="filters">
            <input
              bind:value={query}
              placeholder="Search {labels[page]}"
              aria-label="Search"
            /><select bind:value={filter} aria-label="Filter">
              {#each [...new Set( ["All", "Mine", ...list.map((p) => p.tag)] )] as tag}<option>
                  {tag}
                </option>{/each}
            </select>
          </div>
          {#if page === "Market"}<div class="rail market-controls" aria-label="Marketplace tabs">
              <button class={marketMode==="Buy"?"primary":"soft"} onclick={()=>marketMode="Buy"}>Buy</button>
              <button class={marketMode==="Sell"?"primary":"soft"} onclick={()=>marketMode="Sell"}>Sell</button>
              <label>Sort <select aria-label="Sort marketplace" bind:value={marketSort}><option>Newest</option><option>Oldest</option><option>Price low to high</option><option>Price high to low</option></select></label>
            </div>{/if}
          {#if page === "Market"}<p class="market-caption">{marketMode === "Buy" ? "Find textbooks, rentals, services and help from students around your campus." : "Manage the items, rentals and services you are offering to your campus."}</p>{/if}
          {#if page === "Events"}<div class="rail">
              <button
                class="soft"
                onclick={() => {
                  calendar = !calendar;
                  day = "";
                }}
              >
                Calendar
              </button>{#if calendar}<input
                  aria-label="Calendar month"
                  type="month"
                  bind:value={month}
                  onchange={() => (day = "")}
                /><input
                  aria-label="Choose date"
                  type="date"
                  bind:value={day}
                /><button onclick={() => (day = "")}>All dates</button>{/if}
            </div>
            {#if calendar}<div class="month">
                {#each ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"] as label}<small>
                    {label}
                  </small>{/each}
                {#if month}{#each Array(new Date(month + "-01T12:00").getDay()) as _}<span
                    ></span>{/each}
                  {#each Array(new Date(Number(month.slice(0, 4)), Number(month.slice(5)), 0).getDate()) as _, i}
                    {const date = $derived(
                      month + "-" + String(i + 1).padStart(2, "0"),
                    )}
                    <button
                      class={{
                        hasEvent: events.some((p) =>
                          localDate(p.start).startsWith(date),
                        ),
                        picked: day === date,
                      }}
                      onclick={() => (day = day === date ? "" : date)}
                    >
                      {i + 1}
                    </button>{/each}{/if}
              </div>{/if}{/if}
          <div class="grid">
            {#each filtered as post (post.id)}<Card
                state={hive}
                {post}
                {toggle}
                open={detail}
              />{:else}<p>
                {query || filter !== "All" || day
                  ? "No matches. Try clearing your filters."
                  : page === "Saved"
                    ? "Bookmark a post to see it here."
                    : "Be the first to share something here."}
              </p>{/each}
          </div>
        {/if}
      </div>{/key}
  </main>
{/if}
{#if error && !mode}<div id="toast" role="alert">
    {error}<button onclick={() => location.reload()}>Reload</button>
  </div>{/if}
<dialog
  bind:this={dialog}
  onclose={() => {
    if (!dialog.open) {
      if (mode === "detail") link();
      mode = "";
      error = "";
    }
  }}
  class={["login", "register", "enroll"].includes(mode) ? "auth-dialog" : ""}
>
  {#if ["login", "register", "enroll"].includes(mode)}
    <div class="auth-art">
      <span>StuRent</span><img src="/bee-animated.svg" alt="" />
    </div>
    <div class="auth-content">
      <div class="row">
        <h2>
          {mode === "login"
            ? "Sign in"
            : mode === "register"
              ? "Create account"
              : "Join your college"}
        </h2>
        <button aria-label="Close" onclick={() => dialog.close()}><X /></button>
      </div>
      {#key mode}<form
          onsubmit={preventDefault((e) =>
            run(() =>
              authenticate(
                e.currentTarget as HTMLFormElement,
                ((e as SubmitEvent).submitter as HTMLButtonElement)?.value ===
                  "magic",
              ),
            ),
          )}
        >
          {#if mode === "enroll"}<label>
              Name<input name="name" required maxlength="48" />
            </label><label>
              Invitation code<input name="invite" maxlength="100" />
            </label><small>
              Optional with a verified email from a registered college domain.
            </small>
          {:else}<label>
              Email<input
                type="email"
                name="email"
                autocomplete="username"
                required
              />
            </label><label>
              Password<input
                name="password"
                type="password"
                minlength={mode === "register" ? 12 : 1}
                autocomplete={mode === "login"
                  ? "current-password"
                  : "new-password"}
                required
              />
            </label>
            {#if mode === "register"}<small>
                Use at least 12 characters. Enter your invite after confirming
                your email.
              </small>{/if}{/if}
          {#if mode === "login"}<button
              type="button"
              onclick={() => run(recover)}
            >
              Forgot password?
            </button>{/if}
          <button class="primary mt-4" disabled={busy}>
            {busy
              ? "Please wait…"
              : mode === "login"
                ? "Sign in"
                : mode === "register"
                  ? "Create account"
                  : "Join hive"}
          </button>
          {#if mode !== "enroll"}<button
              class="soft mt-3"
              value="magic"
              formnovalidate
              disabled={busy}
            >
              Email me a sign-in link
            </button>{/if}
        </form>{/key}
      {#if mode !== "enroll"}
        <div class="stack" aria-label="Other sign-in methods">
          {#if providers.google}
            <button
              class="soft"
              disabled={busy}
              onclick={() => run(() => socialLogin("google"))}
            >
              Continue with Google
            </button>{/if}
          {#if providers.apple}
            <button
              class="soft"
              disabled={busy}
              onclick={() => run(() => socialLogin("apple"))}
            >
              Continue with Apple
            </button>{/if}
          {#if providers.azure}
            <button
              class="soft"
              disabled={busy}
              onclick={() => run(() => socialLogin("azure"))}
            >
              Continue with Microsoft
            </button>{/if}
        </div>
      {/if}
      {#if mode !== "enroll"}<button
          class="auth-switch"
          onclick={() => show(mode === "login" ? "register" : "login")}
        >
          {mode === "login"
            ? "Create an account"
            : "Already registered? Sign in"}
        </button>{/if}
      <p role="status">{feedback}</p>
      <div role="alert">{error}</div>
    </div>
  {:else}
    <div class="row">
      <h2>
        {mode === "editProfile"
          ? "Edit profile"
          : mode === "settings"
            ? "Settings"
            : mode === "password"
              ? "Set password"
              : editing && mode === "compose"
                ? "Edit " + editing.title
                : mode === "profile"
                  ? me?.name
                  : mode === "alerts"
                    ? "Notifications"
                    : mode === "compose"
                      ? actions[kind]
                      : current?.title}
      </h2>
      <button class="circle" aria-label="Close" onclick={() => dialog.close()}>
        <X />
      </button>
    </div>
    {#if mode === "editProfile" && me}
      <form
        onsubmit={preventDefault((e) =>
          run(() => saveProfile(e.currentTarget as HTMLFormElement)),
        )}
      >
        <label>
          Display name<input
            name="name"
            required
            maxlength="48"
            value={me.name}
          />
        </label>
        {#if hive?.media || hive?.demo}<label>
            Profile photo<input
              name="image"
              type="file"
              accept="image/png,image/jpeg,image/webp"
            />
          </label>{/if}
        <small> Choose “Only me” for details you want to keep private. </small>
        {#each ["course", "bio", "interests"] as k}<label>
            {k === "course"
              ? "Course and year"
              : k === "bio"
                ? "About me"
                : "Interests"}<input
              name={k}
              maxlength="200"
              value={hive?.privateFields?.[k] ?? me.details?.[k] ?? ""}
            />
          </label><label>
            <select
              aria-label={k + " visibility"}
              name={k + "Private"}
              value={Object.hasOwn(hive?.privateFields || {}, k) ? "yes" : ""}
            >
              <option value="">My college</option><option value="yes">
                Only me
              </option>
            </select>
          </label>{/each}
        <button class="primary">Save profile</button>
      </form>
    {:else if mode === "settings" && hive}
      <p>Blocked students cannot send you direct messages.</p>
      {#each activity.filter((a) => a.kind === "block") as a}<button
          onclick={() => run(() => act("block", a.target))}
        >
          Unblock {name(a.target!)}
        </button>{/each}
      {#if !hive.demo}
        <button class="thread" onclick={() => show("password")}>
          Change password
        </button>
        <button
          class="thread"
          onclick={() =>
            run(async () => {
              if (
                prompt(
                  "Permanently delete your account, posts, clubs and messages? Type DELETE to confirm.",
                ) !== "DELETE"
              )
                return;
              const r = await client.rpc("close_account", {
                confirmation: "DELETE",
              });
              if (r.error) throw r.error;
              await client.auth.signOut({ scope: "local" });
              location.replace("/");
            })}
        >
          Delete account
        </button>
      {:else}<p>Sign in to manage your password and account.</p>{/if}
    {:else if mode === "password"}
      <form
        onsubmit={preventDefault((e) => {
          const password = String(
            new FormData(e.currentTarget as HTMLFormElement).get("password"),
          );
          run(async () => {
            const r = await client.auth.updateUser({ password });
            if (r.error) throw r.error;
            dialog.close();
            alert("Password updated.");
          });
        })}
      >
        <label>
          New password<input
            type="password"
            name="password"
            required
            minlength="12"
            autocomplete="new-password"
          />
        </label><button class="primary">Save password</button>
      </form>
    {:else if mode === "alerts"}
      {#each alerts as a}<button class="thread" onclick={() => detail(a.p!)}>
          <span>
            {a.text}<small>
              {a.text !== a.p?.title ? a.p?.title : ""} · {new Date(
                a.time,
              ).toLocaleString()}
            </small>
          </span>
        </button>{:else}You’re caught up.{/each}
    {:else if mode === "compose"}
      <form
        onsubmit={preventDefault((e) =>
          run(() => publish(e.currentTarget as HTMLFormElement)),
        )}
      >
        <label>
          Title<input
            required
            name="title"
            value={editing?.title || ""}
            maxlength="95"
          />
        </label><label>
          Category{#if kind === "Market"}<select name="tag" value={editing?.tag||"Textbooks"}><option>Textbooks</option><option>Stationery</option><option>Electronics</option><option>Rental</option><option>Services</option><option>Help</option><option>Homework</option><option>Assignments</option><option>Research papers</option><option>Other</option></select>{:else}<input
            required
            name="tag"
            value={editing?.tag || ""}
            placeholder="Sports, books, scribes…"
            maxlength="32"
          />{/if}
        </label>
        {#if kind === "Market"}<label>Listing type<select name="listingType" value={editing?.info?.listingType||"Selling"}><option>Selling</option><option>Renting</option><option>Service</option><option>Wanted</option></select></label><label>
            Price in ₹ (optional for exchanges)<input
              name="price"
              type="number"
              min="0"
              value={editing?.info?.price || ""}
            />
          </label><label>
            Condition<select
              name="condition"
              value={editing?.info?.condition || "Good"}
            >
              <option>New</option><option>Good</option><option>
                Worn
              </option><option>Service</option>
            </select>
          </label><label>
            Availability<select
              name="status"
              value={editing?.info?.status || "Available"}
            >
              <option>Available</option><option>Reserved</option><option>
                Sold
              </option>
            </select>
          </label>
        {:else if kind === "Clubs"}<label>
            Recruitment<select
              name="access"
              value={editing?.info?.access || "Open"}
            >
              <option>Open</option><option>Approval</option><option>
                Closed
              </option>
            </select>
          </label>
        {:else if kind === "Hive" && me?.official}<label>
            <input
              type="checkbox"
              name="pinned"
              checked={!!editing?.info?.pinned}
            />Pin official announcement
          </label>{/if}
        {#if kind === "Events"}<label>
            Starts in your local time<input
              required
              name="start"
              value={editing ? localDate(editing.start) : ""}
              type="datetime-local"
            />
          </label>{/if}
        {#if kind === "Events"}<label>
            Ends<input
              name="end"
              type="datetime-local"
              value={editing?.info?.end
                ? localDate(Date.parse(editing.info.end))
                : ""}
            />
          </label><label>
            Status<select
              name="status"
              value={editing?.info?.status || "Scheduled"}
            >
              <option>Scheduled</option><option>Cancelled</option>
            </select>
          </label>{/if}
        {#if kind !== "Hive"}<label>
            {kind === "Market" ? "Pickup or exchange terms" : "Location"}<input
              required
              name="place"
              value={editing?.place || ""}
              maxlength="100"
            />
          </label>
          <label>
            Cover<select name="pic" value={String(editing?.pic ?? 9)}>
              <option value="9">Workshop</option><option value="0">
                Music
              </option><option value="4">Football</option><option value="1">
                Basketball
              </option><option value="5">Writing</option><option value="8">
                Photography
              </option>
            </select>
          </label>{/if}
        {#if hive?.media || hive?.demo}<label>
            {kind === "Market" ? "Product photo" : "Photo or poster"} (under 8 MB)<input
              type="file"
              name="image"
              accept="image/png,image/webp,image/jpeg"
            />
          </label>{/if}
        <label>
          Description<textarea required maxlength="1800" name="body"
            >{editing?.body || ""}</textarea
          >
        </label><button class="primary" disabled={busy}>
          {busy ? "Publishing…" : "Publish"}
        </button>
      </form>
    {:else if current && hive}
      {#each [current] as p}
        {#if p.image}<img
            src={p.image}
            alt={p.title}
            class="w-full rounded-xl"
          />{/if}
        <div class="rail">
          <button onclick={() => profile(p.owner)}>
            {@render avatar(p.owner)}{name(p.owner)}
          </button>
          <button
            onclick={() =>
              run(async () => {
                await navigator.clipboard.writeText(location.href);
                feedback = "Link copied";
              })}
          >
            Copy link
          </button>
          {#if p.owner === hive.me}<button
              onclick={() => {
                editing = p;
                kind = p.kind;
                show("compose");
              }}
            >
              Edit
            </button>{:else}<button
              onclick={() => run(() => act("report", undefined, p.id))}
            >
              Report
            </button>{/if}
        </div>
        <small>{feedback}</small>
        {#if p.kind === "Market"}<div class="market-detail"><span class="tag">{p.info?.listingType||"Selling"} · {p.tag}</span><h3>{p.info?.price ? "₹"+p.info.price : "Contact for terms"}</h3><p>
            {p.info?.condition || ""} · {p.info?.status || "Available"}
          </p>{#if p.owner!==hive?.me}<button class="primary" disabled={p.info?.status === "Sold" || (hive?.requests||[]).some(r=>r.post_id===p.id&&r.requester_id===hive?.me)} onclick={()=>run(()=>requestMarket(p))}>{(hive?.requests||[]).find(r=>r.post_id===p.id&&r.requester_id===hive?.me)?.status|| (p.info?.listingType==="Wanted"?"Offer help":"Request to acquire")}</button>{/if}
          {#each (hive?.requests||[]).filter(r=>r.post_id===p.id) as r}<div class="market-request">{p.owner===hive?.me?name(r.requester_id):"Your request"} · {r.status}<p>{r.note}</p>{#if r.status==="pending"}<button onclick={()=>run(()=>updateMarketRequest(r.id,p.owner===hive?.me?"accepted":"cancelled"))}>{p.owner===hive?.me?"Accept":"Cancel request"}</button>{#if p.owner===hive?.me}<button onclick={()=>run(()=>updateMarketRequest(r.id,"declined"))}>Decline</button>{/if}{/if}</div>{/each}</div>{/if}
        {#if p.kind === "Events"}<p>
            {p.info?.status || "Scheduled"}
            {p.info?.end
              ? "until " + new Date(p.info.end).toLocaleString()
              : ""}
          </p>
          {#if p.info?.status !== "Cancelled"}<div class="rail">
              <a href={ics(p)} download="campus-event.ics">
                Add to calendar
              </a><button
                onclick={() => run(() => act("reminder", undefined, p.id))}
              >
                {own("reminder", undefined, p.id)
                  ? "Remove reminder"
                  : "Remind me in app · 30 min"}
              </button>
            </div>{/if}{/if}
        {#if p.kind === "Clubs" && p.owner === hive.me}
          <h3>Manage members</h3>
          {#each hive.marks.filter((m) => m.post === p.id && ["join", "pending"].includes(m.kind)) as m}
            <div class="rail">
              {name(m.uid)} · {m.role || "member"}
              <button
                onclick={() =>
                  run(() =>
                    manage(
                      p.id,
                      m.uid,
                      m.kind === "pending" || m.role === "leader"
                        ? "member"
                        : "leader",
                    ),
                  )}
              >
                {m.kind === "pending"
                  ? "Approve"
                  : m.role === "leader"
                    ? "Demote"
                    : "Make leader"}
              </button>
              <button onclick={() => run(() => manage(p.id, m.uid, ""))}>
                {m.kind === "pending" ? "Decline" : "Remove"}
              </button>
            </div>{:else}<small>No members yet</small>{/each}{/if}
        {#if p.kind === "Hive"}<h3>Comments</h3>
          {#each activity
            .filter((a) => a.post === p.id && a.kind === "comment" && !a.parent)
            .reverse() as a}<p>
              <strong>{name(a.actor)}</strong>
              {a.body}
            </p>
            {#each activity
              .filter((r) => r.parent === a.id)
              .reverse() as r}<blockquote>
                {name(r.actor)} · {r.body}
              </blockquote>{/each}
            <button onclick={() => (thread = a.id)}>Reply</button>{/each}
          {#if thread}<button onclick={() => (thread = "")}>
              Replying to {activity
                .find((a) => a.id === thread)
                ?.body.slice(0, 35)} ×
            </button>{/if}
          <form
            onsubmit={preventDefault((e) => {
              const form = e.currentTarget as HTMLFormElement;
              const body = String(new FormData(form).get("comment")).trim();
              if (body)
                run(async () => {
                  await act("comment", undefined, p.id, body);
                  thread = "";
                  form.reset();
                });
            })}
          >
            <input
              aria-label="Comment"
              name="comment"
              required
              maxlength="1000"
              placeholder="Add a comment"
            /><button class="soft">Comment</button>
          </form>{/if}
        <p>{p.tag} · {name(p.owner)}</p>
        <p class="body">{p.body}</p>
        <strong>
          {p.start ? new Date(p.start).toLocaleString() + " · " : ""}{p.place}
        </strong>
        <div class="flex flex-wrap items-center gap-2 my-4">
          {#if p.kind === "Events"}<button
              class="primary"
              disabled={p.info?.status === "Cancelled" &&
                !has(hive, p, "going")}
              onclick={() => toggle(p, "going")}
            >
              {has(hive, p, "going") ? "Cancel RSVP" : "RSVP"}
            </button>{hive.marks.filter(
              (m) => m.post === p.id && m.kind === "going",
            ).length} going{/if}
          {#if p.kind === "Clubs"}{#if p.owner !== hive.me}<button
                class="primary"
                disabled={p.info?.access === "Closed" &&
                  !has(hive, p, "join") &&
                  !has(hive, p, "pending")}
                onclick={() => toggle(p, "join")}
              >
                {has(hive, p, "join")
                  ? "Leave club"
                  : has(hive, p, "pending")
                    ? "Withdraw request"
                    : p.info?.access === "Approval"
                      ? "Request to join"
                      : p.info?.access === "Closed"
                        ? "Recruitment closed"
                        : "Join club"}
              </button>{/if}
            {#if p.owner === hive.me || has(hive, p, "join")}<button
                class="soft"
                onclick={() => chat(p.id, true)}
              >
                Club chat
              </button>
              <p>
                Members · {[
                  p.owner,
                  ...hive.marks
                    .filter((m) => m.kind === "join" && m.post === p.id)
                    .map((m) => m.uid),
                ]
                  .map(name)
                  .join(", ")}
              </p>{/if}{/if}
          {#if p.owner === hive.me}<button
              class="soft"
              onclick={() => run(() => remove(p))}
            >
              Delete post
            </button>{:else}<button class="soft" onclick={() => chat(p.owner)}>
              <MessageCircle />Message {p.kind === "Clubs"
                ? "leader"
                : name(p.owner)}
            </button>{/if}
        </div>
      {/each}{/if}
    <div role="alert">{error}</div>{/if}
</dialog>
