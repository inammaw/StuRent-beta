<script lang="ts">
  import Platform from "../lib/Platform.svelte";
  import CollegeRequest from "../lib/CollegeRequest.svelte";
  let collegeRequest = $state.raw<CollegeRequest>();
  let canManage = $state(false),
    managing = $state(false);
  function openPlatform() {
    managing = true;
    window.scrollTo(0, 0);
  }
  function leavePlatform() {
    managing = false;
    void run(connect);
  }
  import Push from "../lib/Push.svelte";
  import ShareProfile from "../lib/ShareProfile.svelte";
  import Desk from "../lib/Desk.svelte";
  import Poll from "../lib/Poll.svelte";
  import Pass from "../lib/Pass.svelte";
  import BoardFields from "../lib/BoardFields.svelte";
  import { boardInfo, ended, dateKey, safeLink, type Entry } from "../lib/desk";
  import { LayoutGrid, Smile, Star } from "@lucide/svelte";
  import { browserStore } from "../lib/browserStore";
  import { indexMarks, latestAnnouncements, mergePages } from "../lib/campus";
  import { eventStatus, finishTime, campusDate } from "../lib/calendar";
  import { preventDefault } from "svelte/legacy";

  import { onMount, tick } from "svelte";
  import BeeLoader from "../lib/BeeLoader.svelte";
  import { hint } from "../lib/hint";
  import ProfileInfo from "../lib/ProfileInfo.svelte";
  import BrandIcon from "../lib/BrandIcon.svelte";
  import ProductPhotos from "../lib/ProductPhotos.svelte";
  import StudyTerm from "../lib/StudyTerm.svelte";
  import { networks, extraDetails } from "../lib/profile";
  import Registration from "../lib/Registration.svelte";
  import Admin from "../lib/Admin.svelte";
  import { fly } from "svelte/transition";

  import {
    Mail,
    Link2,
    Reply,
    Trash2,
    UserMinus,
    Shield,
    Check,
    Eye,
    CalendarPlus,
    Ellipsis,
    MapPin,
    Megaphone,
    Lock,
    Search,
    Ban,
    Flag,
    Pin,
    Image as ImageIcon,
    Settings,
    Pencil,
    Bookmark,
    Camera,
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
    type Message,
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
    Inbox: MessageCircle,
  };
  const labels = {
    Desk: "Campus desk",
    Admin: "Campus admin",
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
    connecting = $state(false),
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
  let client = $state.raw<SupabaseClient>(null!),
    channel: RealtimeChannel | undefined,
    chatChannel: RealtimeChannel | undefined,
    chatSeq = 0,
    reduced = $state(false),
    offline = $state(false),
    application = $state<{
      status: string;
      college?: string;
      collegeName?: string;
      colleges: { id: string; name: string; city?: string }[];
    }>(),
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
    marketMode = $state("Buy"),
    marketSort = $state("Newest"),
    listingFilter = $state("All"),
    availableOnly = $state(false),
    day = $state(""),
    month = $state(localDate(Date.now()).slice(0, 7)),
    calendar = $state(false),
    returning = $state(false),
    notice = $state(""),
    activeTab = $state("Posts"),
    clock = $state(Date.now());
  const peopleById = $derived(
    new Map(hive?.people.map((person) => [person.id, person])),
  );
  const marksByPost = $derived(indexMarks(hive?.marks || []));
  const updates = $derived(latestAnnouncements(hive?.messages || []));
  let person = $derived(peopleById.get(profileId)),
    activity = $derived(hive?.activity || []);
  let clubId = $state(""),
    searching = $state(false),
    mediaOnly = $state(false),
    menu = $state<HTMLDetailsElement>(),
    photoPreview = $state("");
  const deviceStore = browserStore("localStorage");
  const tabStore = browserStore("sessionStorage");
  const defaultPrefs = () => ({
    enter: true,
    previews: true,
    badges: true,
    compact: false,
    campusUpdates: true,
    clubUpdates: true,
    marketUpdates: true,
    readAlerts: [] as string[],
    pins: [] as string[],
    archived: [] as string[],
    lead: 30,
  });
  let prefs = $state(defaultPrefs());
  const drafts = new Map<string, string>();
  function preferenceKey() {
    return "sturent.settings." + hive?.me;
  }
  $effect(() => {
    if (!hive?.me) return;
    const defaults = defaultPrefs();
    try {
      const saved = JSON.parse(deviceStore.getItem(preferenceKey()) || "{}");
      for (const key of Object.keys(defaults) as (keyof typeof defaults)[]) {
        const value = saved?.[key];
        if (key === "lead") {
          if ([10, 30, 60, 1440].includes(value)) defaults.lead = value;
        } else if (
          key === "pins" ||
          key === "readAlerts" ||
          key === "archived"
        ) {
          if (Array.isArray(value))
            defaults[key] = value.filter((v) => typeof v === "string");
        } else if (typeof value === "boolean") defaults[key] = value;
      }
    } catch {
      // Ignore invalid preferences left by older clients.
    }
    prefs = defaults;
  });
  function alertKey(a: { time: number; p?: Post }) {
    return (a.p?.id || "") + "-" + a.time;
  }
  function isUnread(a: { time: number; p?: Post }) {
    return (
      a.time > (hive?.seen || 0) && !prefs.readAlerts.includes(alertKey(a))
    );
  }
  function openAlert(a: { time: number; p?: Post }) {
    if (!a.p) return;
    prefs.readAlerts = [alertKey(a), ...prefs.readAlerts].slice(0, 300);
    savePrefs();
    detail(a.p);
  }
  function savePrefs() {
    if (!deviceStore.setItem(preferenceKey(), JSON.stringify(prefs)))
      notice = "Browser storage unavailable. Settings will reset on reload.";
  }
  function pin(id: string) {
    prefs.pins = prefs.pins.includes(id)
      ? prefs.pins.filter((k) => k !== id)
      : [id, ...prefs.pins];
    savePrefs();
  }
  function joined(p: Post) {
    return p.owner === hive?.me || has(hive, p, "join");
  }
  function leads(p: Post) {
    return (
      p.owner === hive?.me ||
      hive?.marks.some(
        (m) => m.uid === hive?.me && m.post === p.id && m.role === "leader",
      )
    );
  }
  function clubPage(p: Post) {
    go("Clubs", false);
    clubId = p.id;
    selected = p.id;
    link();
  }
  async function announce(p: Post, form: HTMLFormElement) {
    const data = new FormData(form);
    const announcement = String(data.get("announcement")).trim(),
      body = String(data.get("body")).trim();
    if (!announcement || !body) throw Error("Enter a headline and a message.");
    data.set("post", p.id);
    await change("message", data, (v) =>
      v.messages.push({
        id: crypto.randomUUID(),
        sender: v.me,
        club: p.id,
        announcement,
        body,
        time: Date.now(),
        seen: false,
      }),
    );
    form.reset();
  }
  function choosePhoto(input: HTMLInputElement, profile = false) {
    const file = input.files?.[0];
    const old = profile ? photoPreview : uploadPreview;
    if (old) URL.revokeObjectURL(old);
    const invalid =
      file &&
      (!["image/jpeg", "image/png", "image/webp"].includes(file.type) ||
        file.size > 8 * 1024 * 1024);
    input.setCustomValidity(
      invalid ? "Choose a JPEG, PNG or WebP image up to 8 MB." : "",
    );
    if (invalid) input.reportValidity();
    const src = file && !invalid ? URL.createObjectURL(file) : "";
    if (profile) photoPreview = src;
    else uploadPreview = src;
  }
  // Leave room for form fields below the serverless request limit.
  async function fitUpload(
    data: FormData,
    key = "image",
    budget = 4 * 1024 * 1024,
  ) {
    const file = data.get(key);
    if (!(file instanceof File) || file.size <= budget) return;
    const bitmap = await createImageBitmap(file).catch(() => null);
    if (!bitmap)
      throw Error("This image cannot be opened. Please choose another.");
    const canvas = document.createElement("canvas");
    const scale = Math.min(1, 1600 / Math.max(bitmap.width, bitmap.height));
    canvas.width = Math.max(1, Math.round(bitmap.width * scale));
    canvas.height = Math.max(1, Math.round(bitmap.height * scale));
    const context = canvas.getContext("2d");
    context?.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
    bitmap.close();
    const blob =
      context &&
      (await new Promise<Blob | null>((resolve) =>
        canvas.toBlob(resolve, "image/webp", 0.88),
      ));
    if (!blob || blob.size > budget)
      throw Error("Choose a smaller photo and try again.");
    data.set(key, blob, "photo.webp");
  }
  async function searchHistory() {
    if (
      !hive ||
      hive.demo ||
      conversation.length <= historyDepth ||
      historyDepth === 1000000
    )
      return;
    const old = historyDepth;
    historyDepth = 1000000;
    try {
      await refresh();
    } catch (e) {
      historyDepth = old;
      throw e;
    }
  }
  function closeTools() {
    if (menu) menu.open = false;
  }
  function menuOutside(event: Event) {
    if (menu && !menu.contains(event.target as Node)) closeTools();
  }
  let eventView = $state("Upcoming"),
    requestNote = $state(""),
    offer = $state<number>(),
    rentFrom = $state(""),
    rentUntil = $state(""),
    nav = $state<HTMLElement>(),
    indicator = $state(""),
    groupName = $state(""),
    addStudent = $state(""),
    alertView = $state("All"),
    reportReason = $state(""),
    reportTarget = $state(""),
    reportPost = $state(""),
    reportMessage = $state(""),
    listType = $state("Selling"),
    uploadPreview = $state("");
  function measure() {
    const active = nav?.querySelector<HTMLElement>(".active");
    indicator = active
      ? "transform:translateX(" +
        active.offsetLeft +
        "px);width:" +
        active.offsetWidth +
        "px;height:" +
        active.offsetHeight +
        "px;top:" +
        active.offsetTop +
        "px;opacity:1"
      : "opacity:0";
  }
  $effect(() => {
    if (!nav) return;
    const el = nav;
    const observer = new ResizeObserver(measure);
    observer.observe(el);
    el.querySelectorAll("button").forEach((button) => observer.observe(button));
    return () => observer.disconnect();
  });
  $effect(() => {
    if (page && nav) tick().then(measure);
  });
  function openRoom(p: Post) {
    selected = p.id;
    addStudent = "";
    show("detail");
  }
  async function roomAction(op: string, id?: string, student?: string) {
    if (!hive) return;
    if (hive.demo) {
      if (op === "Create") {
        const key = crypto.randomUUID();
        hive.posts.push({
          kind: "Clubs",
          id: key,
          owner: hive.me,
          title: groupName,
          privateGroup: true,
          start: 0,
          created: Date.now(),
          tag: "Private group",
          place: "",
          body: "Members only",
          pic: 9,
        });
        persist();
        chat(key, true);
      } else if (op === "Add" && id && student)
        await manage(id, student, "member");
      else {
        const target = hive.posts.find((p) => p.id === id);
        if (target) target.locked = op === "Lock";
        persist();
      }
    } else {
      const res = await client.rpc("room_op", {
        op,
        room: id || null,
        student: student || null,
        title: groupName.trim(),
      });
      if (res.error)
        throw Error(
          "Could not update the room. Check your permissions and membership.",
        );
      await afterSave();
      if (op === "Create" && hive?.posts.some((p) => p.id === res.data))
        chat(res.data, true);
    }
    groupName = "";
    addStudent = "";
  }
  function changeMarket(tab: string) {
    marketMode = tab;
    listingFilter = "All";
    availableOnly = false;
    query = "";
    filter = "All";
    if (hive) tabStore.setItem("market." + hive.me, tab);
  }
  function profilePosts(id: string, tab: string) {
    if (tab === "My events")
      return posts
        .filter(
          (p) =>
            p.kind === "Events" &&
            finishTime(p) > clock &&
            (has(hive, p, "going") || p.owner === id),
        )
        .sort(
          (a, b) =>
            Number(eventStatus(a, clock) === "Cancelled") -
              Number(eventStatus(b, clock) === "Cancelled") ||
            a.start - b.start,
        );
    if (tab === "Clubs")
      return posts.filter(
        (p) =>
          p.kind === "Clubs" &&
          (p.owner === id ||
            hive?.marks.some(
              (m) => m.post === p.id && m.kind === "join" && m.uid === id,
            )),
      );
    return posts.filter(
      (p) =>
        p.owner === id &&
        (tab === "Listings"
          ? p.kind === "Market"
          : ["Hive", "Events"].includes(p.kind)),
    );
  }
  function profileProgress() {
    const d = me?.details;
    return (
      [
        me?.name,
        me?.avatar || me?.photo,
        d?.department,
        d?.semester,
        d?.bio || hive?.privateFields?.bio,
      ].filter(Boolean).length * 20
    );
  }
  function profile(id: string) {
    go("Profile", false);
    profileId = id;
    activeTab = "Posts";
    link();
  }
  function link() {
    if (!hive) return;
    const dest = clubId
      ? "Clubs/" + clubId
      : mode === "detail" && dialog.open
        ? "post/" + selected
        : page === "Profile"
          ? "Profile/" + profileId
          : room
            ? "club/" + room
            : peer
              ? "dm/" + peer
              : page;
    const hash = "#/" + dest;
    if (restoring || hash === location.hash) return;
    if (location.hash.startsWith("#/") && !loading) {
      history.pushState(
        { ...history.state, campusView: null, sturent: true },
        "",
        hash,
      );
    } else history.replaceState(history.state, "", hash);
  }
  let restoring = false;
  function rememberList() {
    if (restoring || !hive || !location.hash.startsWith("#/")) return;
    history.replaceState(
      {
        ...history.state,
        campusView: {
          uid: hive.me,
          query,
          filter,
          day,
          calendar,
          eventView,
          month,
          marketMode,
          marketSort,
          listingFilter,
          availableOnly,
          scroll: window.scrollY,
        },
      },
      "",
      location.href,
    );
  }
  function restore() {
    restoring = true;
    try {
      if (dialog?.open) dialog.close();
      restoreRoute();
      const previous = history.state?.campusView;
      if (previous && hive && previous.uid === hive.me) {
        query = previous.query;
        filter = previous.filter;
        day = previous.day;
        calendar = previous.calendar;
        eventView = previous.eventView;
        month = previous.month;
        marketMode = previous.marketMode;
        marketSort = previous.marketSort;
        listingFilter = previous.listingFilter || "All";
        availableOnly = !!previous.availableOnly;
        tick().then(() => window.scrollTo(0, previous.scroll));
      }
    } finally {
      restoring = false;
    }
  }
  function restoreRoute() {
    if (!hive || !location.hash.startsWith("#/")) return;
    const [path, id] = location.hash.slice(2).split("/");
    const post = hive.posts.find((p) => p.id === id);
    if (path === "Admin" && !hive.admin) {
      go("Hive");
      return;
    }
    if (path === "Clubs" && post?.privateGroup) chat(post.id, true);
    else if (path === "Clubs" && post?.kind === "Clubs") clubPage(post);
    else if (path === "post" && post) detail(post);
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
    await afterSave();
  }
  function persist() {
    if (hive?.demo) tabStore.setItem("demo", JSON.stringify(hive));
  }
  let thread = $state("");
  async function act(kind: string, target?: string, post?: string, body = "") {
    if (!hive) return;
    if (kind === "report" && !body) {
      reportTarget = target || "";
      reportPost = post || "";
      reportReason = "";
      reportMessage = "";
      show("report");
      return;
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
    if (kind === "report") {
      dialog.close();
      notice = hive?.demo
        ? "Demo only. No report sent."
        : "Report submitted for review.";
    }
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
    const extra = extraDetails(Object.fromEntries(data), me.details);
    if (hive?.demo) {
      me.name = val("name");
      me.details = {
        ...extra,
        bio: val("bio"),
        course: val("course"),
        interests: val("interests"),
      };
      hive.privateFields = { roll: val("roll") };
      for (const k of ["bio", "course", "interests"])
        if (data.get(k + "Private")) {
          hive.privateFields[k] = val(k);
          delete me.details[k];
        }
      const img = data.get("image");
      if (img instanceof File && img.size) me.avatar = await preview(img);
      persist();
    } else {
      await fitUpload(data);
      if (!me.username && val("username")) {
        const result = await client.rpc("student_review", {
          op: "claim",
          payload: { username: val("username") },
        });
        if (result.error) throw Error("Username unavailable. Try another.");
        me.username = val("username").toLowerCase();
      }
      await api("profile", data);
      await afterSave();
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
      s.replace(/[\r\n]/g, " ").replace(/[,;\\]/g, "\\$&");
    const data = [
      "BEGIN:VCALENDAR",
      "VERSION:2.0",
      "PRODID:-//CamBuzz//Campus//EN",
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
  let lastMessages = $derived.by(() => {
    const index = new Map<string, State["messages"][number]>();
    for (const m of hive?.messages || [])
      index.set(
        m.club || (m.sender === hive?.me ? m.recipient : m.sender) || "",
        m,
      );
    return index;
  });
  function last(id: string) {
    return lastMessages.get(id);
  }
  function recent(a: { id: string }, b: { id: string }) {
    return (
      Number(prefs.pins.includes(b.id)) - Number(prefs.pins.includes(a.id)) ||
      (last(b.id)?.time || 0) - (last(a.id)?.time || 0)
    );
  }
  let archived = $state(false);
  function showChat(id: string) {
    return !!search || directory || prefs.archived.includes(id) === archived;
  }
  function archive(id: string) {
    prefs.archived = prefs.archived.includes(id)
      ? prefs.archived.filter((x) => x !== id)
      : [...prefs.archived, id];
    savePrefs();
    go("Inbox");
  }
  let contacts = $derived(
    (hive?.people || [])
      .filter(
        (u) =>
          u.id !== hive?.me &&
          showChat(u.id) &&
          (directory || search.trim() || last(u.id)) &&
          (u.name.toLowerCase().includes(search.trim().toLowerCase()) ||
            u.username?.includes(
              search.trim().toLowerCase().replace(/^@/, ""),
            )),
      )
      .sort(recent),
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
  let version = 0,
    lastSync = 0;
  let unsubscribe = () => {};
  function scrollChat(box: HTMLElement) {
    const near = box.scrollHeight - box.clientHeight - box.scrollTop < 100;
    if (near || !box.dataset.started) {
      box.dataset.started = "1";
      tick().then(() => (box.scrollTop = box.scrollHeight));
    }
  }
  function has(s: State | null, p: Post, k: string) {
    return (
      s &&
      (s === hive ? marksByPost.get(p.id) : s.marks)?.some(
        (m) => m.uid === s.me && m.post === p.id && m.kind === k,
      )
    );
  }
  function name(id: string) {
    return peopleById.get(id)?.name || "Student";
  }
  let messageLimit = $state(60),
    historyDepth = $state(60),
    photoUrl = $state(""),
    previewProfile = $state(false),
    dirty = $state(false);
  $effect(() => {
    if (!file || file.type === "application/pdf") {
      photoUrl = "";
      return;
    }
    const local = URL.createObjectURL(file);
    photoUrl = local;
    return () => URL.revokeObjectURL(local);
  });
  function go(next: Page, record = true) {
    rememberList();
    if (next === "Market" && hive)
      marketMode = tabStore.getItem("market." + hive.me) || "Buy";
    if ((peer || room) && hive)
      drafts.set(hive.me + "/" + (peer || room), draft);
    messageLimit = 60;
    historyDepth = 60;
    previewProfile = false;
    clubId = "";
    searching = false;
    mediaOnly = false;
    closeTools();
    dialog?.close();
    day = "";

    search = "";
    within = "";
    directory = false;
    file = undefined;
    reply = "";
    actionsFor = "";
    swipe = null;
    failed = false;
    page = next;
    query = "";
    filter = "All";
    room = "";
    peer = "";
    draft = "";
    error = "";
    if (record) link();
    window.scrollTo(0, 0);
  }
  function show(next: string) {
    dirty = false;
    mode = next;
    error = "";
    feedback = "";
    if (!dialog.open) dialog.showModal();
    dialog.scrollTop = 0;
  }
  let galleryIndex = $state(0);
  let sellerStats = $state<{ average: number; total: number } | null>(null);

  $effect(() => {
    const listing = current;
    galleryIndex = 0;
    sellerStats = null;
    if (mode !== "detail" || listing?.kind !== "Market" || !hive) return;
    if (hive.demo) {
      const ratings = (hive.requests || []).filter(
        (r) => r.rating && postsById.get(r.post_id)?.owner === listing.owner,
      );
      if (ratings.length)
        sellerStats = {
          total: ratings.length,
          average:
            ratings.reduce((sum, r) => sum + (r.rating || 0), 0) /
            ratings.length,
        };
      return;
    }
    let alive = true;
    void client
      .rpc("seller_summary", { seller: listing.owner })
      .then(({ data }) => {
        if (alive && data?.total) sellerStats = data;
      });
    return () => {
      alive = false;
    };
  });
  async function community(
    p: Post,
    op: string,
    target: string | null,
    score?: number,
  ) {
    if (!hive) return;
    if (
      op === "handover" &&
      !confirm(
        "Transfer ownership to " +
          name(target!) +
          "? You will remain an admin. Only the new owner can transfer it back.",
      )
    )
      return;
    if (
      op === "complete" &&
      !confirm(
        "Confirm the exchange is complete? This closes the listing and allows feedback.",
      )
    )
      return;
    if (
      op === "rate" &&
      !confirm("Submit " + score + " out of 5 stars? This rating is final.")
    )
      return;
    if (!hive.demo)
      await write(
        client.rpc("community_action", {
          op,
          subject: p.id,
          target,
          score: score ?? null,
        }),
      );
    else {
      if (op === "spotlight") p.spotlight = target || undefined;
      if (op === "handover" && target) {
        const member = hive.marks.find(
          (m) => m.post === p.id && m.uid === target && m.kind === "join",
        );
        if (!member) return;
        member.uid = p.owner;
        member.role = "leader";
        p.owner = target;
      }
      const r = hive.requests?.find((r) => r.id === target);
      if (r && op === "complete") {
        r.completed_at = new Date().toISOString();
        p.info = { ...p.info, status: "Sold" };
      }
      if (r && op === "rate") r.rating = score;
      persist();
    }
  }
  function detail(p: Post) {
    if (p.privateGroup) {
      chat(p.id, true);
      return;
    }
    if (p.kind === "Clubs") {
      clubPage(p);
      return;
    }
    rememberList();
    thread = "";
    requestNote = "";
    offer = undefined;
    rentFrom = "";
    rentUntil = "";
    selected = p.id;
    show("detail");
    link();
  }
  function compose(section: Section, b = "") {
    board = b;
    editing = undefined;
    listType = "Selling";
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
  async function api(action: string, body?: object, timeout = 18000) {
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
      signal: AbortSignal.timeout(timeout),
    });
    if (response.status === 413)
      throw Error("Choose an image smaller than 8 MB.");
    const result = await response.json().catch(() => null);
    if (!response.ok || !result)
      throw Error(
        result?.error ||
          "The campus service did not respond. Please check your connection.",
      );
    return result;
  }
  let syncWarning = $state("");
  let syncing = 0;
  async function refresh(login = false) {
    syncing++;
    try {
      await loadCampus(login);
    } finally {
      syncing--;
    }
  }
  // A committed write must never be reported as failed because a later read failed.
  async function afterSave() {
    const owner = hive?.me;
    try {
      await refresh();
    } catch {
      if (owner && hive?.me === owner) {
        syncWarning = "Saved. Reconnecting to refresh your campus…";
        scheduleRefresh();
      }
    }
  }
  async function loadCampus(login: boolean) {
    const id = ++version;
    const expanded = (peer || room) && historyDepth > 60;
    const args = expanded
      ? "thread=" + encodeURIComponent(peer || room) + "&depth=" + historyDepth
      : "";
    const [state, claim, access] = await Promise.all([
      api(args ? "state?" + args : "state"),
      login ? client.rpc("claim_admin") : null,
      login ? client.rpc("platform_access") : null,
    ]);
    if (id !== version) return;
    if (login) canManage = access?.data === true;
    if (claim?.error)
      throw Error("Unable to verify campus access. Please sign in again.");
    // A newly claimed invitation can change enrollment while the first read is in flight.
    const first = claim?.data && !state.admin ? await api("state") : state;
    const pages = [first];
    let batch = first;
    for (let offset = 200; batch.more; offset += 200) {
      if (id !== version) return;
      const parts = batch.pending?.length
        ? "&parts=" + batch.pending.join(",")
        : "";
      batch = await api(
        "state?offset=" + offset + parts + (args ? "&" + args : ""),
      );
      if (batch.enroll || batch.me !== first.me)
        throw Error("Your campus access changed. Please reload.");
      pages.push(batch);
    }
    if (id !== version) return;
    const next = first.enroll ? first : mergePages(pages);
    syncWarning = "";
    lastSync = Date.now();
    enrolling = !!next.enroll;
    if (!next.enroll) {
      const kept =
        hive && !hive.demo && hive.me === next.me
          ? hive.messages.filter((m) => m.local)
          : [];
      if (kept.length)
        next.messages = orderMessages([...next.messages, ...kept]);
    }
    hive = enrolling ? null : next;
    if (enrolling) {
      if (dialog?.open) dialog.close();
      application = next.application;
      return;
    }
    if (page === "Admin" && !next.admin) go("Hive");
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
  let refreshTimeout: ReturnType<typeof setTimeout>;
  function scheduleRefresh() {
    clearTimeout(refreshTimeout);
    refreshTimeout = setTimeout(() => {
      if (!hive || hive.demo || offline || document.hidden) return;
      if (busy || syncing) {
        scheduleRefresh();
        return;
      }
      refresh().catch(
        () => (syncWarning = "Could not sync. Check your connection."),
      );
    }, 350);
  }
  async function connect() {
    dialog.close();
    go("Hive");
    connecting = true;
    try {
      await refresh(true);
    } finally {
      connecting = false;
    }
    if (!hive) return;
    if (!channel) {
      // Messages have their own targeted subscription in subscribeChat().
      // Other campus tables still trigger the normal debounced refresh.
      const tables = [
        "posts",
        "profiles",
        "club_members",
        "likes",
        "event_rsvps",
        "post_saves",
        "activity",
        "market_requests",
      ];
      let next = client.channel("hive");
      for (const table of tables)
        next = next.on(
          "postgres_changes",
          { event: "*", schema: "public", table },
          () => scheduleRefresh(),
        );
      channel = next.subscribe();
    }
  }
  function demo() {
    try {
      hive = JSON.parse(tabStore.getItem("demo") || "null") || sample();
    } catch {
      hive = sample();
    }
    tabStore.setItem("demo", JSON.stringify(hive));
    go("Hive");
  }
  async function logout() {
    version++;
    if (channel) {
      await client.removeChannel(channel);
      channel = undefined;
    }
    if (chatChannel) {
      const old = chatChannel;
      chatChannel = undefined;
      void client.removeChannel(old);
    }
    pendingSends.clear();
    threadTargets.clear();
    if (!hive?.demo) {
      if (
        "serviceWorker" in navigator &&
        deviceStore.getItem("buzz.push") === hive?.me
      ) {
        try {
          const reg = await navigator.serviceWorker.getRegistration();
          const sub = await reg?.pushManager.getSubscription();
          if (sub) {
            await sub.unsubscribe();
            await client.functions.invoke("campus-push", {
              body: { action: "remove", endpoint: sub.endpoint },
            });
          }
        } catch {
          /* Always allow sign out, even when the push provider is unreachable. */
        }
        deviceStore.removeItem("buzz.push");
      }
      const result = await client.auth.signOut({ scope: "local" });
      if (result.error) throw result.error;
    }
    tabStore.removeItem("demo");
    deviceStore.setItem("visited", "1");
    syncWarning = "";
    drafts.clear();
    canManage = false;
    managing = false;
    hive = null;
    enrolling = false;
    go("Hive");
    history.replaceState(history.state, "", location.pathname);
  }
  let providerError = $state(false);
  let showInstall = $state(false);
  async function loadProviders() {
    try {
      const res = await fetch(url + "/auth/v1/settings", {
        headers: { apikey: key },
        signal: AbortSignal.timeout(8000),
      });
      if (!res.ok) throw Error();
      providers = (await res.json()).external || {};
      providerError = false;
    } catch {
      providerError = true;
    }
  }
  async function socialLogin(provider: "google" | "apple" | "azure") {
    if (!providers[provider])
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
  let otpEmail = $state(""),
    otpOrigin = $state("login"),
    otpSignup = $state(false);
  let resendAt = $state(0),
    seconds = $state(0);
  $effect(() => {
    if (mode !== "otp") return;
    const until = resendAt;
    const update = () =>
      (seconds = Math.max(0, Math.ceil((until - Date.now()) / 1000)));
    update();
    const timer = setInterval(update, 1000);
    return () => clearInterval(timer);
  });
  function codeError(err: { status?: number; code?: string }, verify = false) {
    if (err.status === 429 || err.code === "over_email_send_rate_limit")
      return Error("Too many requests. Please wait before trying again.");
    if (
      verify &&
      (err.status === 403 || err.code === "otp_expired" || err.status === 400)
    )
      return Error(
        "Invalid or expired code. Enter the latest code or request another.",
      );
    return Error(
      verify
        ? "Could not verify the code. Please try again."
        : "Could not send a code. Check your email address or create an account.",
    );
  }
  async function beginCode(email: string, origin: string, signup = false) {
    otpEmail = email;
    otpOrigin = origin;
    otpSignup = signup;
    resendAt = Date.now() + 60000;
    show("otp");
    await tick();
    dialog.querySelector<HTMLInputElement>("[name=token]")?.focus();
  }
  async function requestCode(email: string, origin: string, resend = false) {
    if (resend && Date.now() < resendAt) return;
    feedback = "";
    const signup = resend && otpSignup;
    const result = signup
      ? await client.auth.resend({
          type: "signup",
          email,
          options: { emailRedirectTo: location.origin + "/" },
        })
      : await client.auth.signInWithOtp({
          email,
          options: {
            shouldCreateUser: false,
            emailRedirectTo: location.origin + "/",
          },
        });
    if (result.error) throw codeError(result.error);
    if (!dialog.open || (resend ? mode !== "otp" : mode !== origin)) return;
    await beginCode(email, origin, signup);
    if (resend) {
      const input = dialog.querySelector<HTMLInputElement>("[name=token]");
      if (input) input.value = "";
      feedback = "New code requested. Use the latest email.";
    }
  }
  async function verifyCode(form: HTMLFormElement) {
    feedback = "";
    const input = form.elements.namedItem("token") as HTMLInputElement;
    const token = input.value.trim();
    const result = await client.auth.verifyOtp({
      email: otpEmail,
      token,
      type: "email",
    });
    if (result.error || !result.data.session) {
      input.select();
      throw codeError(result.error || {}, true);
    }
    otpEmail = "";
    tabStore.removeItem("demo");
    await connect();
  }
  async function authenticate(form: HTMLFormElement, code = false) {
    const values = Object.fromEntries(new FormData(form)) as Record<
      string,
      string
    >;
    if (code && mode === "login") {
      const email = form.elements.namedItem("email") as HTMLInputElement;
      if (email.reportValidity()) await requestCode(email.value.trim(), mode);
      return;
    }
    if (mode === "register") {
      if (values.password?.length < 12)
        throw Error("Choose a password with at least 12 characters.");
      if (values.password !== values.confirmPassword)
        throw Error("Passwords do not match. Please try again.");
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
      if (dialog.open && mode === "register")
        await beginCode(creds.email, "register", true);
      return;
    }
    tabStore.removeItem("demo");
    await connect();
  }
  onMount(() => {
    showInstall =
      /iPhone|iPad|iPod/.test(navigator.userAgent) &&
      !matchMedia("(display-mode: standalone)").matches;
    const motion = matchMedia("(prefers-reduced-motion: reduce)");
    const update = () => {
      reduced = motion.matches;
      if (offline && navigator.onLine) {
        scheduleRefresh();
        if (peer || room) queueThread(peer || room, !!room);
      }
      offline = !navigator.onLine;
    };
    update();
    theme = deviceStore.getItem("appearance") || "System";
    returning = !!deviceStore.getItem("returning");
    deviceStore.setItem("returning", "1");
    const initial = location.hash;
    const viewport = window.visualViewport;
    const resizeChat = () => {
      document.documentElement.style.setProperty(
        "--chat-height",
        (viewport?.height || innerHeight) + "px",
      );
      document.documentElement.style.setProperty(
        "--chat-top",
        (viewport?.offsetTop || 0) + "px",
      );
    };
    resizeChat();
    viewport?.addEventListener("resize", resizeChat);
    viewport?.addEventListener("scroll", resizeChat);
    const timerClock = setInterval(() => (clock = Date.now()), 30000);
    const fromNotification = (e: MessageEvent) => {
      if (hive && e.data?.type === "open-inbox") {
        go("Inbox");
        scheduleRefresh();
      }
    };
    navigator.serviceWorker?.addEventListener("message", fromNotification);
    window.addEventListener("hashchange", restore);
    void loadProviders();
    motion.addEventListener("change", update);
    const resume = () => {
      if (document.hidden || !hive || hive.demo) return;
      if (peer || room) queueThread(peer || room, !!room);
      if (peer) markRead(peer);
      scheduleRefresh();
    };
    document.addEventListener("visibilitychange", resume);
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
            canManage = false;
            managing = false;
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
        (tabStore.getItem("demo") || !deviceStore.getItem("visited"))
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
      if (
        hive &&
        !hive.demo &&
        !busy &&
        !syncing &&
        !document.hidden &&
        !offline &&
        Date.now() - lastSync >= 40000
      )
        refresh().catch(() => (syncWarning = "Unable to refresh your hive."));
    }, 45000);
    return () => {
      unsubscribe();
      clearInterval(timer);
      clearInterval(timerClock);
      viewport?.removeEventListener("resize", resizeChat);
      viewport?.removeEventListener("scroll", resizeChat);
      clearTimeout(refreshTimeout);
      navigator.serviceWorker?.removeEventListener("message", fromNotification);
      window.removeEventListener("hashchange", restore);
      motion.removeEventListener("change", update);
      document.removeEventListener("visibilitychange", resume);
      window.removeEventListener("online", update);
      window.removeEventListener("offline", update);
      if (channel) client.removeChannel(channel);
      if (chatChannel) client.removeChannel(chatChannel);
      clearTimeout(threadTimer);
      threadTargets.clear();
      for (const timer of readTimers.values()) clearTimeout(timer);
      readTimers.clear();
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
      persist();
    } else {
      const saved = await api(action, body);
      if (action === "message") {
        if (saved.record) {
          mergeMessages([saved.record]);
          await tick();
          if (historyBox) historyBox.scrollTop = historyBox.scrollHeight;
        } else await afterSave();
        if (saved.message)
          void client.functions
            .invoke("campus-push", {
              body: { action: "notify", message: saved.message },
            })
            .catch(() => {});
      } else await afterSave();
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
    const photos = ["image", "photo2", "photo3"].filter((k) => {
      const f = body.get(k);
      return f instanceof File && f.size;
    });
    for (const key of photos)
      await fitUpload(body, key, Math.floor((4 * 1024 * 1024) / photos.length));
    const gallery = await Promise.all(
      ["photo2", "photo3"].map(async (k, i) => {
        const f = body.get(k);
        return hive?.demo && f instanceof File && f.size
          ? await preview(f)
          : body.has("remove" + k)
            ? ""
            : editing?.gallery?.[i] || "";
      }),
    );
    const photo = body.get("image");
    const demoImage =
      hive?.demo && photo instanceof File && photo.size
        ? await preview(photo)
        : undefined;
    const start = body.get("start")
      ? new Date(String(body.get("start"))).getTime()
      : 0;
    if (
      kind === "Events" &&
      !(start > Date.now()) &&
      !(
        editing &&
        Number.isFinite(start) &&
        Math.floor(start / 60000) === Math.floor(editing.start / 60000)
      )
    ) {
      const field = form.querySelector<HTMLInputElement>("[name=start]")!;
      field.setCustomValidity("Choose a future date.");
      field.reportValidity();
      field.oninput = () => field.setCustomValidity("");
      return;
    }
    if (start) body.set("start", new Date(start).toISOString());
    body.set("kind", kind);
    const val = (k: string) => String(body.get(k) || "").trim();
    const extra = boardInfo(Object.fromEntries(body));
    if (!val("title") || !val("body") || !val("tag"))
      throw Error("Complete the required fields.");
    if (editing) {
      body.set("edit", editing.id);
      if (body.has("pic") && Number(val("pic")) !== editing.pic)
        body.set("coverChanged", "1");
    }
    if (val("end")) {
      if (Date.parse(val("end")) <= start) {
        const field = form.querySelector<HTMLInputElement>("[name=end]")!;
        field.setCustomValidity("End must follow start.");
        field.reportValidity();
        field.oninput = () => field.setCustomValidity("");
        return;
      }
      body.set("end", new Date(val("end")).toISOString());
    }
    if (kind === "Clubs" && val("meeting"))
      body.set("meeting", new Date(val("meeting")).toISOString());
    if (kind === "Events" && val("status") === "Cancelled")
      body.set("cancelledAt", new Date().toISOString());
    await change("post", body, (v) => {
      const updated = {
        id: editing?.id || crypto.randomUUID(),
        info: {
          ...extra,
          ...Object.fromEntries(
            [
              "meeting",
              "applicationUrl",
              "resourcesUrl",
              "organiser",
              "mapUrl",
              "cancelledAt",
              "price",
              "condition",
              "access",
              "end",
              "status",
              "pinned",
              "listingType",
            ].map((k) => [k, val(k)]),
          ),
        },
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
        gallery: gallery.filter(Boolean),
        spotlight: editing?.spotlight,
      };
      if (editing)
        v.posts = v.posts.map((p) => (p.id === editing?.id ? updated : p));
      else v.posts.unshift(updated);
    });
    if (kind === "Events") {
      eventView = val("status") === "Cancelled" ? "Cancelled" : "Upcoming";
      calendar = false;
    }
    if (kind === "Clubs" && editing) {
      const club = hive?.posts.find((p) => p.id === editing?.id);
      if (club) {
        clubPage(club);
        return;
      }
    }
    if (kind === "Market") changeMarket("Sell");
    if (kind === "Hive" && board) desk(board);
    else go(kind);
  }
  async function requestMarket(p: Post) {
    if (!hive || p.owner === hive.me) return;
    if (
      (hive.requests || []).some(
        (r) =>
          r.post_id === p.id &&
          r.requester_id === hive?.me &&
          r.status !== "cancelled",
      )
    )
      return;
    if (offer != null && (!Number.isFinite(offer) || offer < 0))
      throw Error("Check the offer amount.");
    if (
      (rentFrom || rentUntil) &&
      (!rentFrom ||
        !rentUntil ||
        rentFrom < dateKey(new Date()) ||
        rentUntil < rentFrom)
    )
      throw Error("Choose a valid rental period.");
    const note = [
      offer != null ? "Offer ₹" + offer : "",
      rentFrom ? "Rent from " + rentFrom + " to " + rentUntil : "",
      requestNote.trim(),
    ]
      .filter(Boolean)
      .join(" · ");
    if (note.length > 500) throw Error("Please shorten your note.");
    if ((p.info?.status || "Available") !== "Available")
      throw Error("Listing unavailable");
    if (hive.demo) {
      hive.requests = [
        ...(hive.requests || []).filter(
          (r) => r.post_id !== p.id || r.requester_id !== hive?.me,
        ),
        {
          id: crypto.randomUUID(),
          post_id: p.id,
          requester_id: hive.me,
          note,
          status: "pending",
          created_at: new Date().toISOString(),
        },
      ];
      persist();
    } else
      await write(
        client.rpc("trade", {
          listing: p.id,
          decision: "pending",
          note_text: note,
        }),
      );
    requestNote = "";
  }
  async function updateMarketRequest(id: string, status: string) {
    const r = hive?.requests?.find((r) => r.id === id);
    if (!hive || !r) return;
    if (
      status === "accepted" &&
      !confirm(
        "Reserve this listing for " +
          name(r.requester_id) +
          " and decline all other pending requests?",
      )
    )
      return;
    if (hive.demo) {
      r.status = status;
      r.updated_at = new Date().toISOString();
      if (status === "accepted") {
        const item = hive.posts.find((p) => p.id === r.post_id);
        if (item) item.info = { ...item.info, status: "Reserved" };
        for (const other of hive.requests || [])
          if (other.post_id === r.post_id && other.status === "pending")
            other.status = "declined";
      }
      persist();
    } else
      await write(
        client.rpc("trade", {
          listing: r.post_id,
          decision: status,
          request_id: id,
        }),
      );
  }
  async function remove(p: Post) {
    if (!confirm("Delete this post and any associated club chat?")) return;
    await change("delete", { post: p.id }, (v) => {
      v.posts = v.posts.filter((x) => x.id !== p.id);
      v.messages = v.messages.filter((m) => m.club !== p.id);
      v.marks = v.marks.filter((m) => m.post !== p.id);
    });
    dialog.close();
    if (p.kind === "Clubs") go(p.privateGroup ? "Inbox" : "Clubs");
  }
  function chat(id: string, club = false) {
    go("Inbox", false);
    draft = drafts.get(hive?.me + "/" + id) || "";
    if (club) room = id;
    else {
      peer = id;
      markRead(id);
    }
    link();
  }
  type PendingSend = {
    id: string;
    body: string;
    peer?: string;
    room?: string;
    reply?: string;
    file?: File;
    preview?: string;
  };
  const pendingSends = new Map<string, PendingSend>();
  const readTimers = new Map<string, ReturnType<typeof setTimeout>>();
  const threadTargets = new Map<string, { peer?: string; room?: string }>();
  let threadTimer: ReturnType<typeof setTimeout> | undefined;
  function orderMessages(list: Message[]) {
    return list.sort(
      (a, b) => a.time - b.time || (a.id < b.id ? -1 : a.id > b.id ? 1 : 0),
    );
  }
  function markRead(id: string) {
    if (!hive || hive.demo || offline || !id) return;
    const me = hive.me;
    for (const m of hive.messages)
      if (m.sender === id && m.recipient === me) m.seen = true;
    if (readTimers.has(id)) return;
    readTimers.set(
      id,
      setTimeout(() => {
        readTimers.delete(id);
        void api("read", { peer: id }).catch(() => {});
      }, 120),
    );
  }
  function queueThread(id: string, club = false) {
    if (!hive || hive.demo || !client || !id) return;
    threadTargets.set(
      (club ? "room:" : "peer:") + id,
      club ? { room: id } : { peer: id },
    );
    if (threadTimer) return;
    threadTimer = setTimeout(() => void flushThreads(), 60);
  }
  async function flushThreads() {
    threadTimer = undefined;
    if (!hive || hive.demo || !client) {
      threadTargets.clear();
      return;
    }
    const targets = [...threadTargets.values()];
    threadTargets.clear();
    const me = hive.me;
    await Promise.all(
      targets.map(async (t) => {
        try {
          const result = await api(
            t.room
              ? "thread?room=" + encodeURIComponent(t.room)
              : "thread?peer=" + encodeURIComponent(t.peer || ""),
          );
          if (!hive || hive.demo || hive.me !== me) return;
          mergeMessages(result.messages || []);
        } catch {
          // A later event or the periodic sync will retry this thread.
        }
      }),
    );
  }
  function mergeMessages(incoming: Message[]) {
    if (!hive || hive.demo) return;
    const me = hive.me;
    const list = hive.messages;
    const index = new Map(list.map((m) => [m.id, m]));
    let touched = false;
    let readFrom = "";
    for (const m of incoming) {
      const known = index.get(m.id);
      if (known) {
        if (
          known.seen !== m.seen ||
          known.body !== m.body ||
          known.time !== m.time ||
          known.image !== m.image ||
          known.document !== m.document ||
          (known.reply || "") !== (m.reply || "")
        ) {
          Object.assign(known, m, {
            local: undefined,
            pending: undefined,
            failed: undefined,
          });
          touched = true;
        }
        continue;
      }
      if (m.sender === me) {
        let job: PendingSend | undefined;
        for (const candidate of pendingSends.values()) {
          const local = index.get(candidate.id);
          if (
            local?.pending &&
            candidate.body === m.body &&
            candidate.peer === (m.recipient || undefined) &&
            candidate.room === (m.club || undefined) &&
            (candidate.reply || "") === (m.reply || "")
          ) {
            job = candidate;
            break;
          }
        }
        const local = job ? index.get(job.id) : undefined;
        if (job && local) {
          const old = local.image;
          Object.assign(local, m, {
            local: undefined,
            pending: undefined,
            failed: undefined,
          });
          if (job.preview && old?.startsWith("blob:"))
            URL.revokeObjectURL(old);
          pendingSends.delete(job.id);
          touched = true;
          continue;
        }
      }
      const row: Message = m;
      delete row.local;
      delete row.pending;
      delete row.failed;
      list.push(row);
      index.set(row.id, row);
      touched = true;
      if (
        !row.club &&
        row.sender !== me &&
        row.recipient === me &&
        row.sender === peer
      )
        readFrom = row.sender;
    }
    if (!touched) return;
    orderMessages(list);
    if (readFrom) markRead(readFrom);
  }
  function chatRooms() {
    if (!hive) return [];
    const me = hive.me;
    const ids = new Set<string>();
    for (const p of hive.posts)
      if (p.kind === "Clubs" && (p.owner === me || has(hive, p, "join")))
        ids.add(p.id);
    for (const m of hive.marks)
      if (m.uid === me && m.role === "leader") ids.add(m.post);
    return [...ids];
  }
  const chatKey = $derived(
    hive && !hive.demo && client ? hive.me + "|" + chatRooms().join(",") : "",
  );
  function subscribeChat() {
    if (!client || !hive || hive.demo) return;
    const old = chatChannel;
    chatChannel = undefined;
    if (old) void client.removeChannel(old);
    const uid = hive.me;
    const rooms = chatRooms();
    const routeThread = (row: Record<string, string>) => {
      if (row.club_id) queueThread(row.club_id, true);
      else {
        const other =
          row.sender_id === uid ? row.recipient_id : row.sender_id;
        if (other) queueThread(other);
      }
    };
    const rowMessage = (row: Record<string, string>): Message => ({
      id: row.id,
      sender: row.sender_id,
      recipient: row.recipient_id || undefined,
      club: row.club_id || undefined,
      body: row.body || "",
      announcement: row.announcement || undefined,
      reply: row.reply || undefined,
      time: Date.parse(row.created_at),
      seen: !!row.seen_at,
    });
    const onEvent = (payload: {
      eventType?: string;
      new?: Record<string, string>;
      old?: Record<string, string>;
    }) => {
      const row = payload.new || payload.old;
      if (!row || !hive) return;
      if (payload.eventType === "UPDATE") {
        // Read receipts and other updates: patch the known row, no request.
        const known = hive.messages.find((m) => m.id === row.id);
        if (known) {
          known.seen = !!row.seen_at;
          if (row.body && known.body !== row.body) known.body = row.body;
        }
        return;
      }
      // Text messages need no signed URL. Merge the row at once.
      if (!row.attachment) {
        mergeMessages([rowMessage(row)]);
        return;
      }
      routeThread(row);
    };
    let next = client.channel("chat:" + uid + ":" + ++chatSeq);
    for (const event of ["INSERT", "UPDATE"] as const) {
      for (const column of ["recipient_id", "sender_id"]) {
        next = next.on(
          "postgres_changes",
          {
            event,
            schema: "public",
            table: "messages",
            filter: column + "=eq." + uid,
          },
          onEvent,
        );
      }
      if (rooms.length)
        next = next.on(
          "postgres_changes",
          {
            event,
            schema: "public",
            table: "messages",
            filter: "club_id=in.(" + rooms.join(",") + ")",
          },
          onEvent,
        );
    }
    chatChannel = next.subscribe();
  }
  $effect(() => {
    if (!chatKey) {
      if (chatChannel && client) {
        const old = chatChannel;
        chatChannel = undefined;
        void client.removeChannel(old);
      }
      return;
    }
    subscribeChat();
  });
  async function deliver(job: PendingSend) {
    if (!hive || hive.demo) return;
    const me = hive.me;
    const local = hive.messages.find((m) => m.id === job.id);
    if (local) {
      local.pending = true;
      local.failed = false;
    }
    const data = new FormData();
    data.set("body", job.body);
    if (job.peer) data.set("peer", job.peer);
    if (job.room) data.set("post", job.room);
    if (job.reply) data.set("reply", job.reply);
    if (job.file) data.set("image", job.file);
    try {
      // Phone photos are often over the 4.5 MB host limit. Shrink them first.
      if (job.file && job.file.type !== "application/pdf")
        await fitUpload(data, "image", 3_000_000);
      const saved = await api("message", data, 60000);
      if (saved.message)
        void client.functions
          .invoke("campus-push", {
            body: { action: "notify", message: saved.message },
          })
          .catch(() => {});
      if (!hive || hive.me !== me) return;
      const stillLocal = hive.messages.find((m) => m.id === job.id);
      if (stillLocal) {
        if (saved.record) {
          const old = stillLocal.image;
          Object.assign(stillLocal, saved.record, {
            local: undefined,
            pending: undefined,
            failed: undefined,
          });
          if (job.preview && old?.startsWith("blob:"))
            URL.revokeObjectURL(old);
        } else {
          stillLocal.pending = false;
          queueThread(job.room || job.peer || "", !!job.room);
        }
      }
      pendingSends.delete(job.id);
      await tick();
      if (historyBox) historyBox.scrollTop = historyBox.scrollHeight;
    } catch {
      if (!hive || hive.me !== me) return;
      const stillLocal = hive.messages.find((m) => m.id === job.id);
      if (stillLocal) {
        stillLocal.pending = false;
        stillLocal.failed = true;
      }
    }
  }
  function retryMessage(m: Message) {
    const job = pendingSends.get(m.id);
    if (!job || !hive || hive.demo) return;
    if (offline) {
      notice = "Offline. Reconnect to retry your message.";
      return;
    }
    void deliver(job);
  }
  async function send() {
    const pdf = file?.type === "application/pdf";
    if (pdf && file && file.size > 3145728)
      throw Error("PDFs must be 3 MB or smaller.");
    const body = draft.trim() || (file ? (pdf ? file.name : "Photo") : "");
    if (!body) return;
    if (offline && !hive?.demo) {
      failed = true;
      throw Error("Offline. Reconnect to retry your draft.");
    }
    const sentDraft = draft,
      sentReply = reply,
      sentFile = file;
    const draftKey = hive?.me + "/" + (peer || room);
    const to = peer || undefined,
      group = room || undefined;
    failed = false;
    if (hive?.demo) {
      const data = new FormData();
      data.set("body", body);
      if (to) data.set("peer", to);
      if (group) data.set("post", group);
      if (sentReply) data.set("reply", sentReply);
      if (sentFile) data.set("image", sentFile);
      try {
        const image = sentFile && !pdf ? await preview(sentFile) : undefined;
        await change("message", data, (v) =>
          v.messages.push({
            id: crypto.randomUUID(),
            body,
            sender: v.me,
            reply: sentReply,
            image,
            recipient: to,
            club: group,
            time: Date.now(),
            seen: false,
          }),
        );
      } catch (e) {
        if (draftKey === hive?.me + "/" + (peer || room)) failed = true;
        throw e;
      }
      if (drafts.get(draftKey) === sentDraft) drafts.delete(draftKey);
      if (draftKey !== hive?.me + "/" + (peer || room)) return;
      if (file === sentFile) file = undefined;
      if (reply === sentReply) reply = "";
      if (draft === sentDraft) draft = "";
      await tick();
      if (historyBox) historyBox.scrollTop = historyBox.scrollHeight;
      return;
    }
    if (!hive) return;
    const current = hive;
    const id = "local-" + crypto.randomUUID();
    const previewUrl =
      sentFile && !pdf ? URL.createObjectURL(sentFile) : undefined;
    current.messages.push({
      id,
      local: true,
      pending: true,
      body,
      sender: current.me,
      reply: sentReply || undefined,
      image: previewUrl,
      recipient: to,
      club: group,
      time: Date.now(),
      seen: false,
    });
    const job: PendingSend = {
      id,
      body,
      peer: to,
      room: group,
      reply: sentReply || undefined,
      file: sentFile,
      preview: previewUrl,
    };
    pendingSends.set(id, job);
    if (drafts.get(draftKey) === sentDraft) drafts.delete(draftKey);
    if (draftKey === current.me + "/" + (peer || room)) {
      if (file === sentFile) file = undefined;
      if (reply === sentReply) reply = "";
      if (draft === sentDraft) draft = "";
    }
    await tick();
    if (historyBox) historyBox.scrollTop = historyBox.scrollHeight;
    void deliver(job);
  }
  let me = $derived(peopleById.get(hive?.me || ""));
  let posts = $derived((hive?.posts || []).filter((p) => !p.privateGroup));
  const postsById = $derived(new Map(posts.map((post) => [post.id, post])));
  const myPosts = $derived(
    new Map(
      posts
        .filter((post) => post.owner === hive?.me)
        .map((post) => [post.id, post]),
    ),
  );
  let rooms = $derived((hive?.posts || []).filter((p) => p.kind === "Clubs"));
  let current = $derived(hive?.posts.find((p) => p.id === selected));
  let galleryImages = $derived(
    current
      ? ([current.image, ...(current.gallery || [])].filter(
          Boolean,
        ) as string[])
      : [],
  );
  let events = $derived(
    posts
      .filter((p) => p.start > clock && p.info?.status !== "Cancelled")
      .sort((a, b) => a.start - b.start),
  );
  let today = $derived(
    posts
      .filter(
        (p) =>
          p.kind === "Events" &&
          finishTime(p) > clock &&
          (p.start <= clock || campusDate(p.start) === campusDate(clock)) &&
          eventStatus(p, clock) !== "Cancelled",
      )
      .sort(
        (a, b) =>
          Number(has(hive, b, "going")) - Number(has(hive, a, "going")) ||
          a.start - b.start,
      ),
  );
  let alerts = $derived(
    [
      ...posts
        .filter(
          (p) =>
            p.kind === "Events" &&
            p.info?.status === "Cancelled" &&
            has(hive, p, "going"),
        )
        .map((p) => ({
          p,
          time: Date.parse(p.info?.cancelledAt || "") || p.created,
          text: "Cancelled · " + p.title,
        })),
      ...(hive?.requests || []).map((r) => ({
        p: postsById.get(r.post_id),
        time: Date.parse(r.updated_at || r.created_at),
        text:
          (r.requester_id === hive?.me
            ? "Your request"
            : name(r.requester_id) + "’s request") +
          " · " +
          (r.rating
            ? "rated " + r.rating + "/5"
            : r.completed_at
              ? "completed"
              : r.status),
      })),
      ...Array.from(
        new Map(
          (hive?.messages || [])
            .filter((m) => m.club && m.sender !== hive?.me)
            .map((m) => [m.club, m]),
        ).values(),
      )
        .filter(
          (m) =>
            m.club && m.sender !== hive?.me && !own("mute", undefined, m.club),
        )
        .map((m) => ({
          p: rooms.find((p) => p.id === m.club),
          time: m.time,
          text:
            name(m.sender) +
            " · " +
            (prefs.previews
              ? m.announcement || m.body.slice(0, 80)
              : "Club update"),
        })),
      ...posts
        .filter((p) => p.owner !== hive?.me)
        .map((p) => ({ p, time: p.created, text: p.title })),
      ...activity
        .filter((a) => a.kind === "comment" && a.actor !== hive?.me)
        .map((a) => ({
          p: myPosts.get(a.post || ""),
          time: Date.parse(a.created_at),
          text: name(a.actor) + " commented · " + a.body,
        })),
      ...(hive?.marks || [])
        .filter(
          (m) =>
            m.uid !== hive?.me && ["going", "join", "pending"].includes(m.kind),
        )
        .map((m) => ({
          p: myPosts.get(m.post),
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
            p.start - clock <= prefs.lead * 60000 &&
            p.info?.status !== "Cancelled",
        )
        .map((p) => ({
          p,
          time: p.start - prefs.lead * 60000,
          text: "Starting soon · " + p.title,
        })),
    ]
      .filter(
        (a) =>
          a.p &&
          (a.p.kind === "Market"
            ? prefs.marketUpdates
            : a.p.kind === "Clubs"
              ? prefs.clubUpdates
              : a.p.kind === "Hive"
                ? prefs.campusUpdates
                : true),
      )
      .sort((a, b) => b.time - a.time),
  );
  let clubs = $derived(posts.filter((p) => p.kind === "Clubs"));
  let feed = $derived(
    posts
      .filter((p) => p.kind === "Hive")
      .sort(
        (a, b) =>
          Number(!!b.info?.pinned && !!peopleById.get(b.owner)?.official) -
          Number(!!a.info?.pinned && !!peopleById.get(a.owner)?.official),
      ),
  );
  let section = $derived(page === "Feed" ? "Hive" : page);
  let list = $derived(
    page === "Events"
      ? posts
          .filter(
            (p) => p.kind === "Events" && eventStatus(p, clock) === eventView,
          )
          .sort((a, b) =>
            eventView === "Past" ? b.start - a.start : a.start - b.start,
          )
      : page === "Saved"
        ? posts.filter((p) => has(hive, p, "save"))
        : page === "Feed"
          ? feed
          : posts.filter((p) => p.kind === page),
  );
  let filtered = $derived(
    list
      .filter(
        (p) =>
          (page !== "Events" ||
            ((!calendar || !month || localDate(p.start).startsWith(month)) &&
              (!day || localDate(p.start).startsWith(day)))) &&
          (page !== "Market" ||
            ((!availableOnly ||
              (p.info?.status || "Available") === "Available") &&
              (listingFilter === "All" ||
                (p.info?.listingType || "Selling") === listingFilter) &&
              (marketMode === "Sell"
                ? p.owner === hive?.me
                : marketMode === "Requests"
                  ? hive?.requests?.some((r) => r.post_id === p.id)
                  : p.owner !== hive?.me &&
                    (marketMode === "Wanted") ===
                      (p.info?.listingType === "Wanted")))) &&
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
      )
      .sort((a, b) =>
        page !== "Market"
          ? 0
          : marketSort.startsWith("Price") &&
              !!a.info?.price !== !!b.info?.price
            ? a.info?.price
              ? -1
              : 1
            : marketSort === "Price low to high"
              ? Number(a.info?.price || 0) - Number(b.info?.price || 0)
              : marketSort === "Price high to low"
                ? Number(b.info?.price || 0) - Number(a.info?.price || 0)
                : marketSort === "Oldest"
                  ? a.created - b.created
                  : b.created - a.created,
      ),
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
  let board = $state(""),
    deskTab = $state(""),
    feedTab = $state("Latest"),
    theme = $state("System");
  let entries = $state<Entry[]>([]),
    working = $state(false),
    problem = $state("");
  let account = $derived(hive?.me);
  let fixture = $derived(hive?.demo);
  let entryVersion = 0;
  $effect(() => {
    const id = account;
    const test = fixture;
    entries = [];
    problem = "";
    entryVersion++;
    if (id && !test) void loadEntries(id);
  });
  async function loadEntries(id: string) {
    const version = ++entryVersion;
    const result = await client
      .from("study_entries")
      .select("id,section,label,data")
      .eq("student", id);
    if (version !== entryVersion || id !== account) return;
    if (result.error) {
      problem = "Could not load your private entries.";
      return;
    }
    entries = result.data;
    problem = "";
  }
  async function storeEntry(row: Entry, del = false) {
    if (!account || working) return false;
    const student = account;
    working = true;
    problem = "";
    try {
      if (!fixture) {
        const table = client.from("study_entries");
        const result = del
          ? await table.delete().eq("id", row.id).eq("student", student)
          : await table
              .upsert({ ...row, student })
              .select("id")
              .single();
        if (result.error) throw result.error;
      }
      if (student !== account) return false;
      entries = entries.filter((e) => e.id !== row.id);
      if (!del) entries.push(row);
      return true;
    } catch {
      problem = "Could not save this change. Please try again.";
      notice = problem;
      return false;
    } finally {
      working = false;
    }
  }
  function desk(t = "") {
    deskTab = t;
    go("Desk");
  }
  function pickTheme(t: string) {
    theme = t;
    deviceStore.setItem("appearance", t);
  }
  $effect(() => {
    const scheme = matchMedia("(prefers-color-scheme: dark)");
    const update = () =>
      document.documentElement.classList.toggle(
        "night",
        theme === "Dark" || (theme === "System" && scheme.matches),
      );

    update();
    scheme.addEventListener("change", update);
    return () => scheme.removeEventListener("change", update);
  });
  let tasksToday = $derived(
    entries.filter(
      (r) =>
        r.section === "Tasks" &&
        !r.data.done &&
        r.data.date <= dateKey(new Date(clock)),
    ),
  );
  let classesToday = $derived(
    entries
      .filter(
        (r) =>
          r.section === "Timetable" &&
          Number(r.data.day) === new Date(clock).getDay(),
      )
      .sort((a, b) => a.data.time.localeCompare(b.data.time)),
  );
  let feedView = $derived(
    feed.filter(
      (p) =>
        feedTab === "Latest" ||
        (feedTab === "My department" &&
          me?.details?.department &&
          peopleById.get(p.owner)?.details?.department ===
            me.details.department) ||
        (feedTab === "For you" &&
          (p.info?.pinned ||
            p.owner === account ||
            me?.details?.interests
              ?.toLowerCase()
              .split(",")
              .some(
                (t) =>
                  t.trim() &&
                  [p.tag, p.title, p.body]
                    .join(" ")
                    .toLowerCase()
                    .includes(t.trim()),
              ))),
    ),
  );
  let reactionMenu = $state("");
  let actionsFor = $state("");
  let swipe = $state<{
    id: string;
    x: number;
    y: number;
    dx: number;
    lock: "h" | "v" | null;
  } | null>(null);
  function swipeStart(e: PointerEvent, id: string) {
    if (e.pointerType === "mouse") return;
    actionsFor = "";
    swipe = { id, x: e.clientX, y: e.clientY, dx: 0, lock: null };
  }
  function swipeMove(e: PointerEvent, id: string) {
    if (!swipe || swipe.id !== id) return;
    const dx = e.clientX - swipe.x,
      dy = e.clientY - swipe.y;
    if (!swipe.lock) {
      if (Math.abs(dx) < 8 && Math.abs(dy) < 8) return;
      swipe.lock = Math.abs(dx) > Math.abs(dy) && dx > 0 ? "h" : "v";
      if (swipe.lock === "h") {
        try {
          (e.currentTarget as Element).setPointerCapture(e.pointerId);
        } catch {}
      }
    }
    if (swipe.lock !== "h") return;
    swipe.dx = Math.max(0, Math.min(76, dx));
  }
  function swipeEnd(id: string) {
    if (!swipe || swipe.id !== id) return;
    const armed = swipe.lock === "h" && swipe.dx >= 46;
    swipe = null;
    if (!armed) return;
    reply = id;
    actionsFor = "";
    if (navigator.vibrate) navigator.vibrate(8);
    tick().then(() =>
      document.querySelector<HTMLTextAreaElement>("#message textarea")?.focus(),
    );
  }
  function toggleActions(e: MouseEvent, id: string) {
    if ((e.target as HTMLElement).closest("button, a, blockquote")) return;
    actionsFor = actionsFor === id ? "" : id;
  }
  type Reaction = { student: string; emoji: string; message: string };
  let reactions = $state<Reaction[]>([]);
  $effect(() => {
    const ids = conversation
      .slice(-messageLimit)
      .map((m) => m.id)
      .filter((id) => !id.startsWith("local-"));
    if (fixture) return;
    reactions = [];
    let alive = true;
    if (ids.length)
      void client
        .from("chat_reactions")
        .select("student,emoji,message")
        .in("message", ids.slice(-100))
        .then(({ data }) => {
          if (alive && data) reactions = data;
        });
    return () => {
      alive = false;
    };
  });
  async function react(message: string, emoji: string) {
    if (!account) return;
    const row = { message, emoji, student: account };
    const other = (r: Reaction) =>
      r.message !== message || r.student !== row.student;
    const del = reactions.some((r) => !other(r) && r.emoji === emoji);
    if (!fixture) {
      const db = client.from("chat_reactions");
      const result = del
        ? await db.delete().eq("message", message).eq("student", account)
        : reactions.some((r) => !other(r))
          ? await db
              .update({ emoji })
              .eq("message", message)
              .eq("student", account)
          : await db.insert(row);
      if (result.error) throw Error("Could not update reaction.");
    }
    reactions = reactions.filter(other);
    if (!del) reactions.push(row);
    reactionMenu = "";
  }
</script>

{#snippet avatar(id: string)}
  {const u = $derived(peopleById.get(id))}
  {#if u?.avatar || u?.photo}<img
      class="avatar"
      src={u.avatar || "/" + u.photo + ".webp"}
      alt=""
    />{:else}<span class="avatar">{u?.name[0] || "?"}</span>{/if}
{/snippet}
{#if syncWarning && hive && !offline}<button
    class="sync-warning"
    disabled={busy}
    onclick={() => run(() => refresh())}
  >
    {syncWarning} Retry sync
  </button>{/if}
{#if notice}<button onclick={() => (notice = "")}>{notice} ×</button>{/if}
<svelte:window
  onclick={menuOutside}
  onkeydown={(e) => {
    if (e.key === "Escape") closeTools();
  }}
/>
<svelte:head>
  <title>CamBuzz – College Events, Clubs &amp; Student Marketplace</title>
  <meta
    name="description"
    content="Join your college hive to trade textbooks, discover campus events and sports, join student clubs and chat with classmates."
  />
  <meta name="application-name" content="CamBuzz" />
  <meta name="apple-mobile-web-app-title" content="CamBuzz" />
  <meta property="og:site_name" content="CamBuzz" />
  <meta property="og:url" content={data.origin + "/"} />
  <meta property="og:image" content={data.origin + "/icon-512.png"} />
  <meta
    property="og:description"
    content="Discover events, join clubs, trade textbooks and message verified students at your college."
  />
  <meta property="og:title" content="CamBuzz • Your college hive" /><meta
    property="og:type"
    content="website"
  /><link rel="canonical" href={data.origin + "/"} />
</svelte:head>
{#if offline}<div class="bg-amber-100 text-center py-2" role="status">
    Offline · Reconnect for college updates
  </div>{/if}
{#if client}<CollegeRequest bind:this={collegeRequest} {client} />{/if}
{#if loading || connecting}
  <main><BeeLoader /></main>
{:else if canManage && managing}
  <Platform {client} back={leavePlatform} />
{:else if enrolling && application}
  {#if canManage}<main>
      <button class="primary" onclick={openPlatform}>
        <Shield />Main admin
      </button>
    </main>{/if}
  <Registration
    requestCollege={() => collegeRequest?.open()}
    {application}
    {busy}
    {error}
    check={() => run(connect)}
    logout={() => run(logout)}
    submit={(form) =>
      run(async () => {
        const data = new FormData(form);
        await fitUpload(data);
        await api("enroll", data);
        application = {
          status: "pending",
          college: String(data.get("college")),
          colleges: application!.colleges,
        };
        window.scrollTo(0, 0);
      })}
  />
{:else if !hive}
  <main>
    <section class="welcome">
      <div class="welcome-copy">
        <p class="brand"><span class="logo">✿</span>CamBuzz</p>
        <h1>Find your<br /><em>campus hive.</em></h1>
        <p class="welcome-intro">
          Make plans, meet people, and find what you need for college.
        </p>
        <div class="welcome-actions">
          <button class="primary" onclick={() => show("login")}>
            Sign in
          </button><button class="soft" onclick={() => show("register")}>
            Create account
          </button>
        </div>
        <button class="college-link" onclick={() => collegeRequest?.open()}>
          <GraduationCap />Request a college
        </button>
        {#if showInstall}
          <details class="install-help">
            <summary>Add CamBuzz to your Home Screen</summary>
            <p>In Safari, tap Share, then Add to Home Screen. Keep Open as Web App on if shown, then tap Add. Open the CamBuzz icon and sign in.</p>
          </details>
        {/if}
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
        <span class="logo">✿<i>•‿•</i></span>CamBuzz
      </button>
      <nav bind:this={nav} aria-label="Campus navigation">
        <span aria-hidden="true" class="nav-slider" style={indicator}></span>
        {#each Object.entries(tabs) as [tab, Icon]}
          <button
            class={{ active: page === tab }}
            aria-current={page === tab ? "page" : undefined}
            onclick={() => go(tab as Section)}
          >
            <Icon />{labels[tab as Section]}
            {#if tab === "Inbox" && prefs.badges && unread.length}<b
                class="nav-dot"
                aria-hidden="true"
              ></b>{/if}
          </button>
        {/each}
      </nav>
      <div class="tools">
        <button
          class="circle"
          aria-label="Search campus"
          onclick={() => desk()}
        >
          <Search />
        </button>
        <button
          class="circle"
          {@attach hint}
          aria-label="Notifications"
          onclick={() => {
            show("alerts");
            alertView = "All";
          }}
        >
          <Bell />{#if prefs.badges && alerts.some(isUnread)}<b></b>{/if}
        </button>
        <button
          class="profile"
          {@attach hint}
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
        {#if page === "Admin" && hive.admin}<Admin
            {client}
            state={hive}
            {refresh}
            openPost={detail}
          />
        {:else if page === "Desk"}<Desk
            campus={hive}
            bind:tab={deskTab}
            {posts}
            {profile}
            open={detail}
            create={(t) => compose("Hive", t)}
            {entries}
            {problem}
            {working}
            save={storeEntry}
            remove={(r) => storeEntry(r, true)}
            retry={() => loadEntries(hive!.me)}
          />
        {:else if page === "Hive"}
          <section class={["hero", { compact: returning }]}>
            <div>
              <button class="college" onclick={() => profile(hive!.me)}>
                <GraduationCap />{hive.hive}<ChevronDown />
              </button>
              <h1>What’s <em>buzzing?</em></h1>
              <p>
                {me?.name.split(" ")[0]}, you have {classesToday.length} classes today
                and {tasksToday.length} tasks due.
              </p>
              <button class="primary" onclick={() => compose("Hive")}>
                <Plus />Create post
              </button>
            </div>
            <img src="/bee-animated.svg" alt="" />
          </section>
          <div class="desk-shortcuts">
            {#each ["Campus desk", "Timetable", "Tasks", "Lost & Found", "Find a team", "Study library"] as item, i}<button
                onclick={() => desk(i ? item : "")}
              >
                {#if !i}<LayoutGrid />{/if}{item}
              </button>{/each}
          </div>
          {#if canManage || hive.admin}<div class="rail quick">
              {#if canManage}<button class="primary" onclick={openPlatform}>
                  <Shield />Main admin
                </button>{/if}
              {#if hive.admin}
                <button class="soft" onclick={() => go("Admin")}>
                  <Settings />Campus admin
                </button>{/if}
            </div>{/if}
          {#if today.length}
            <section class="agenda">
              <h2>Today on campus</h2>
              {#each today.slice(0, 3) as item}
                <button onclick={() => detail(item)}>
                  <b>{item.start <= clock ? "Live now" : short(item.start)}</b>
                  <span>
                    {item.title}<small>
                      {item.place}{has(hive, item, "going") ? " · Going" : ""}
                    </small>
                  </span><ArrowRight />
                </button>
              {/each}
            </section>
          {/if}
          <div class="row heading">
            <h2>Upcoming events<span class="spark">✳</span></h2>
            <button
              class="link"
              onclick={() => {
                eventView = "Upcoming";
                calendar = false;
                go("Events");
              }}
            >
              View all <ArrowRight />
            </button>
          </div>
          <div class="grid">
            {#each events
              .filter((p) => !today.slice(0, 3).includes(p))
              .slice(0, 3) as post (post.id)}<Card
                uid={hive.me}
                author={peopleById.get(post.owner)}
                marks={marksByPost.get(post.id)}
                update={updates.get(post.id)}
                {post}
                {toggle}
                open={detail}
              />{:else}<button onclick={() => compose("Events")}>
                Add an event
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
              <div class="rail">
                {#each ["Latest", "For you", "My department"] as t}<button
                    class={feedTab === t ? "soft" : ""}
                    aria-pressed={feedTab === t}
                    onclick={() => (feedTab = t)}
                  >
                    {t}
                  </button>{/each}
              </div>
              {#each feedView.slice(0, 5) as post (post.id)}<Card
                  uid={hive.me}
                  author={peopleById.get(post.owner)}
                  marks={marksByPost.get(post.id)}
                  update={updates.get(post.id)}
                  {post}
                  {toggle}
                  open={detail}
                />{:else}{feedTab === "Latest"
                  ? "Share the first college update."
                  : "No matching posts. Check your interests and department in Edit profile."}{/each}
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
        {:else if page === "Clubs" && clubId}
          <button class="soft" onclick={() => go("Clubs")}>
            <ArrowLeft />All clubs
          </button>
          {#each clubs.filter((c) => c.id === clubId) as c}
            <section class="clubpage">
              <div class="clubcover">
                <img src={c.image || "/" + c.pic + ".webp"} alt="" />
                <div>
                  <small>
                    {c.tag} · {c.info?.access || "Open"} recruitment
                  </small>
                  <h1>{c.title}</h1>
                  <p>{c.place} · Led by {name(c.owner)}</p>
                  <div class="rail">
                    {#if joined(c)}<button
                        class="primary"
                        onclick={() => chat(c.id, true)}
                      >
                        <MessageCircle />Club chat
                      </button>
                    {:else}<button
                        class="primary"
                        disabled={busy ||
                          (c.info?.access === "Closed" &&
                            !has(hive, c, "pending"))}
                        onclick={() => toggle(c, "join")}
                      >
                        {has(hive, c, "pending")
                          ? "Withdraw request"
                          : c.info?.access === "Closed"
                            ? "Recruitment closed"
                            : c.info?.access === "Approval"
                              ? "Request to join"
                              : "Join club"}
                      </button>{/if}
                    <button
                      class="soft"
                      onclick={() => {
                        selected = c.id;
                        show("detail");
                      }}
                    >
                      {leads(c) ? "Manage club" : "Club details"}
                      {#if leads(c) && hive.marks.some((m) => m.kind === "pending" && m.post === c.id)}
                        · {hive.marks.filter(
                          (m) => m.kind === "pending" && m.post === c.id,
                        ).length} pending{/if}
                    </button>
                  </div>
                </div>
              </div>
              <div class={["clubbody", { prospect: !joined(c) }]}>
                <aside>
                  <h2>About the club</h2>
                  {#if c.info?.meeting && Date.parse(c.info.meeting) > clock}<p
                      class="meeting"
                    >
                      <CalendarDays /> Next meeting · {new Date(
                        c.info.meeting,
                      ).toLocaleString("en-IN", {
                        dateStyle: "medium",
                        timeStyle: "short",
                      })}
                    </p>{/if}
                  <p>{c.body}</p>
                  {#if safeLink(c.info?.applicationUrl) && c.info?.access !== "Closed"}<p>
                      <a
                        href={safeLink(c.info?.applicationUrl)}
                        target="_blank"
                        rel="noopener noreferrer"
                      >
                        Recruitment form ↗
                      </a>
                    </p>{/if}
                  {#if safeLink(c.info?.resourcesUrl)}<p>
                      <a
                        href={safeLink(c.info?.resourcesUrl)}
                        target="_blank"
                        rel="noopener noreferrer"
                      >
                        Club resources ↗
                      </a>
                    </p>{/if}
                  {#each events.filter((e) => e.info?.organiser === c.id && e.owner === c.owner) as event}<button
                      class="desk-row"
                      onclick={() => detail(event)}
                    >
                      {event.title}<small>{campusDate(event.start)}</small>
                    </button>{/each}
                  <h3>Leadership</h3>
                  <button class="thread" onclick={() => profile(c.owner)}>
                    {@render avatar(c.owner)}{name(c.owner)}
                  </button>
                  {#each hive.marks.filter((m) => m.post === c.id && m.role === "leader") as m}<button
                      class="thread"
                      onclick={() => profile(m.uid)}
                    >
                      {@render avatar(m.uid)}{name(m.uid)}
                    </button>{/each}
                </aside>
                <section>
                  <h2><Megaphone /> Announcements</h2>
                  {#if joined(c)}
                    {#if leads(c)}<form
                        class="announce"
                        onsubmit={preventDefault((e) =>
                          run(() =>
                            announce(c, e.currentTarget as HTMLFormElement),
                          ),
                        )}
                      >
                        <input
                          required
                          aria-label="Headline"
                          name="announcement"
                          maxlength="100"
                          placeholder="Announcement headline"
                        />
                        <textarea
                          required
                          aria-label="Club update"
                          name="body"
                          maxlength="1400"
                          placeholder="Share an update with members…"
                        ></textarea>
                        <button class="primary" disabled={busy}>
                          <Send />Publish announcement
                        </button>
                      </form>{/if}
                    {#each messages
                      .filter((m) => m.club === c.id && m.announcement)
                      .reverse()
                      .sort((a, b) => Number(b.id === c.spotlight) - Number(a.id === c.spotlight)) as m}
                      <article class="announce">
                        <small>
                          {name(m.sender)} · {new Date(m.time).toLocaleString()}
                        </small>
                        {#if m.id === c.spotlight}<strong class="pin-label">
                            <Pin size={14} />Pinned
                          </strong>{/if}
                        <h3>{m.announcement}</h3>
                        {#if leads(c)}<button
                            class="soft"
                            disabled={busy}
                            onclick={() =>
                              run(() =>
                                community(
                                  c,
                                  "spotlight",
                                  c.spotlight === m.id ? null : m.id,
                                ),
                              )}
                          >
                            {c.spotlight === m.id
                              ? "Unpin announcement"
                              : "Pin announcement"}
                          </button>{/if}
                        <p>{m.body}</p>
                        <button
                          onclick={() => {
                            chat(c.id, true);
                            reply = m.id;
                          }}
                        >
                          Reply in chat <ArrowRight />
                        </button>
                      </article>
                    {:else}<p class="empty">
                        No announcements yet. Updates from club leaders will
                        appear here.
                      </p>{/each}
                  {:else}<p class="empty">
                      {has(hive, c, "pending")
                        ? "Your request is awaiting approval."
                        : "Join this club to see members’ updates and enter the chat."}
                    </p>{/if}
                </section>
              </div>
            </section>{:else}<p>This club is no longer available.</p>{/each}
        {:else if page === "Profile" && person}
          <section class="student">
            <div class="profile-cover">
              <span><GraduationCap />{hive.hive}</span><img
                src="/bee-animated.svg"
                alt=""
              />
            </div>
            <div class="identity">
              {@render avatar(person.id)}
              <div>
                <h1>{person.name}</h1>
                {#if person.username}<strong>@{person.username}</strong>{/if}
                <small>
                  {#if person.alumni_year}<span class="credential alumni">
                      <GraduationCap size={15} />Alumni · Class of {person.alumni_year}
                    </span>
                  {:else if person.official}Official account
                  {:else if person.student_verified}<span class="credential">
                      <Shield size={14} />Verified student
                    </span>
                  {:else}Student{/if}
                </small>
                <p>{person.details?.course || ""}</p>
              </div>
            </div>
            <p>{person.details?.bio || ""}</p>
            <div class="interests">
              {#each (person.details?.interests || "")
                .split(",")
                .filter((i) => i.trim()) as interest}<span>
                  {interest.trim()}
                </span>{/each}
            </div>
            {#each ["Skills", "Languages", "Projects", "Achievements", "Certifications", "Volunteering", "Availability"] as field}
              {#if person.details?.[field.toLowerCase()]}<p>
                  <strong>{field}</strong><br />{person.details[
                    field.toLowerCase()
                  ]}
                </p>{/if}
            {/each}
            {#key person.id}<ShareProfile id={person.id} />{/key}
            <ProfileInfo
              details={person.details}
              roll={person.id === hive.me && !previewProfile
                ? hive.privateFields?.roll
                : undefined}
            />
            {#if person.id === hive.me && !previewProfile && !person.details?.semester}
              <button class="term-prompt" onclick={() => show("editProfile")}>
                <GraduationCap size={18} />Add your year and semester in Edit
                profile to enable automatic term updates.
              </button>
            {/if}
            {#if person.id === hive.me && !previewProfile && profileProgress() < 100}
              <button class="progress-line" onclick={() => show("editProfile")}>
                <span>Profile completion · {profileProgress()}%</span>
                <progress max="100" value={profileProgress()}></progress>
              </button>
            {/if}
            <div class="profile-actions">
              {#if person.id === hive.me && previewProfile}
                <button class="soft" onclick={() => (previewProfile = false)}>
                  Exit classmate preview
                </button>
              {:else if person.id === hive.me}
                {#if canManage}<button class="primary" onclick={openPlatform}>
                    <Shield />Main admin
                  </button>{/if}
                {#if hive.admin}<button
                    class="soft"
                    onclick={() => go("Admin")}
                  >
                    <Settings />Campus admin
                  </button>{/if}
                <button class="primary" onclick={() => show("editProfile")}>
                  <Pencil />Edit profile
                </button>
                <button class="soft" onclick={() => go("Saved")}>
                  <Bookmark />Saved posts
                </button>
                <button
                  class="soft"
                  onclick={() => {
                    previewProfile = true;
                    activeTab = "Posts";
                  }}
                >
                  <Eye />View as classmate
                </button>
                <button class="soft" onclick={() => show("settings")}>
                  <Settings />Settings
                </button>
              {:else}
                <button class="primary" onclick={() => chat(profileId)}>
                  <MessageCircle />Message
                </button>
                <button onclick={() => run(() => act("block", profileId))}>
                  <Ban />{own("block", profileId) ? "Unblock" : "Block"}
                </button>
                <button onclick={() => run(() => act("report", profileId))}>
                  <Flag />Report
                </button>
              {/if}
            </div>
            <div class="profile-tabs">
              {#each ["Posts", "Listings", "Clubs", ...(person.id === hive.me && !previewProfile ? ["My events"] : [])] as tab}<button
                  aria-pressed={activeTab === tab}
                  onclick={() => (activeTab = tab)}
                >
                  {tab}
                </button>{/each}
            </div>
            {#each profilePosts(profileId, activeTab) as p}
              <button class="thread" onclick={() => detail(p)}>
                <img src={p.image || "/" + p.pic + ".webp"} alt="" /><span>
                  {p.title}
                  {#if p.kind === "Events"}<small
                      class={{
                        cancelled: eventStatus(p, clock) === "Cancelled",
                      }}
                    >
                      {eventStatus(p, clock)} · {campusDate(p.start)} · {short(
                        p.start,
                      )}
                    </small>{:else}<small>{p.tag}</small>{/if}
                </span><ArrowRight />
              </button>{:else}<p>
                No {activeTab.toLowerCase()} to show.
              </p>
              {#if person.id === hive.me && !previewProfile}
                <button
                  class="soft"
                  onclick={() =>
                    activeTab === "Listings"
                      ? compose("Market")
                      : activeTab === "Posts"
                        ? compose("Hive")
                        : go(activeTab === "Clubs" ? "Clubs" : "Events")}
                >
                  {activeTab === "Listings"
                    ? "List an item"
                    : activeTab === "Posts"
                      ? "Share an update"
                      : activeTab === "Clubs"
                        ? "Explore clubs"
                        : "Explore events"}
                </button>{/if}{/each}
            {#if person.id === hive.me && !previewProfile}<div
                class="session-actions"
              >
                <button onclick={() => run(logout)}> Sign out </button>
              </div>{/if}
          </section>
        {:else if page === "Inbox"}
          <h1 class="sr-only">Messages</h1>
          <section class={["chat", { opened: !!(peer || room) }]}>
            <div class={["threads", { dense: prefs.compact }]}>
              <div class="row">
                <strong class="inbox-title">Messages</strong>
                <button class="soft" onclick={() => (directory = !directory)}>
                  {directory ? "Recent" : "New message"}
                </button>
              </div>
              <input
                placeholder={directory
                  ? "Name or @username"
                  : "Name, @username or club"}
                aria-label="Search people and clubs"
                bind:value={search}
              />
              <div class="thread-actions">
                <button
                  class="soft newgroup"
                  onclick={() => {
                    groupName = "";
                    show("newgroup");
                  }}
                >
                  <Plus size={16} />New group
                </button>
                {#if !directory}<button
                    class="soft"
                    aria-pressed={archived}
                    onclick={() => {
                      archived = !archived;
                      search = "";
                    }}
                  >
                    {archived ? "Back to recent" : "Archived chats"}
                  </button>{/if}
              </div>
              {#if !directory}
                <h2>Groups & clubs</h2>
                {#each rooms
                  .filter((p) => showChat(p.id) && (p.owner === hive?.me || has(hive, p, "join")) && p.title
                        .toLowerCase()
                        .includes(search.toLowerCase()))
                  .sort(recent) as p}
                  <button
                    class={["thread", { chosen: room === p.id }]}
                    onclick={() => chat(p.id, true)}
                  >
                    <span class="room-icon" aria-hidden="true"><Users size={19} /></span>
                    <span class="thread-copy">
                      <span class="thread-top">
                        <strong>
                          {#if prefs.pins.includes(p.id)}<Pin
                              size={12}
                            />{/if}{p.title}
                        </strong>
                        {#if last(p.id)}<small class="thread-time">
                            {short(last(p.id)!.time)}
                          </small>{/if}
                      </span>
                      <small class="thread-preview">
                        {!prefs.previews
                          ? "Club room"
                          : last(p.id)?.body || "Open group"}
                      </small>
                    </span>
                  </button>
                {:else}<button class="soft explore-btn" onclick={() => go("Clubs")}>
                    Explore clubs →
                  </button>{/each}{/if}
              <h2>
                {directory
                  ? "Classmates"
                  : archived
                    ? "Archived chats"
                    : "Recent chats"}
              </h2>
              {#each contacts as u}
                {const m = $derived(last(u.id))}
                {const count = $derived(
                  unread.filter((x) => x.sender === u.id).length,
                )}
                <button
                  class={["thread", { chosen: peer === u.id, hasUnread: count > 0 }]}
                  onclick={() => chat(u.id)}
                >
                  {@render avatar(u.id)}
                  <span class="thread-copy">
                    <span class="thread-top">
                      <strong>
                        {#if prefs.pins.includes(u.id)}<Pin
                            size={12}
                          />{/if}{u.name}
                      </strong>
                      {#if m}<small class="thread-time">
                          {short(m.time)}
                        </small>{/if}
                    </span>
                    <span class="thread-bottom">
                      <small class="thread-preview">
                        {#if u.username && !m}@{u.username}{:else}{!prefs.previews
                            ? "Direct message"
                            : m?.body || "Start a conversation"}{/if}
                      </small>
                      {#if count > 0}<b>{count}</b>{/if}
                    </span>
                  </span>
                </button>
              {:else}<p class="thread-empty">
                  {search
                    ? "No matches."
                    : "Choose New message to find a classmate."}
                </p>{/each}
            </div>
            <div class="talk">
              {#if peer || room}
                {const club = $derived(rooms.find((p) => p.id === room))}
                <button class="back" onclick={() => go("Inbox")}>
                  <ArrowLeft />{club?.title || name(peer || "")}
                </button>
                <div class="row chatbar">
                  <button
                    class="chatbar-title"
                    onclick={() =>
                      club
                        ? club.privateGroup
                          ? openRoom(club)
                          : clubPage(club)
                        : profile(peer)}
                  >
                    {#if peer}{@render avatar(peer)}{:else}<span
                        class="room-icon"
                        aria-hidden="true"
                        ><Users size={19} /></span
                      >{/if}<span>
                      <strong>{club?.title || name(peer)}</strong><small>
                        {club
                          ? club.locked
                            ? "Admins only"
                            : club.privateGroup
                              ? "Private group"
                              : "Club room"
                          : hive.hive}
                      </small>
                    </span>
                  </button>
                  <details class="chatmenu" bind:this={menu}>
                    <summary {@attach hint} aria-label="Conversation options">
                      <Ellipsis />
                    </summary>
                    <div>
                      {#if club && leads(club)}<button
                          onclick={() => {
                            closeTools();
                            openRoom(club);
                          }}
                        >
                          <Settings />Manage room
                        </button>{/if}
                      <button
                        onclick={() => {
                          closeTools();
                          club
                            ? club.privateGroup
                              ? openRoom(club)
                              : clubPage(club)
                            : profile(peer);
                        }}
                      >
                        <Users />{club
                          ? club.privateGroup
                            ? "Group details"
                            : "View club"
                          : "View profile"}
                      </button>
                      <button
                        onclick={() => {
                          closeTools();
                          searching = true;
                          run(searchHistory);
                          tick().then(() =>
                            document.getElementById("findchat")?.focus(),
                          );
                        }}
                      >
                        <Search />Search messages
                      </button>
                      <button
                        onclick={() => {
                          closeTools();
                          mediaOnly = !mediaOnly;
                          if (mediaOnly) run(searchHistory);
                        }}
                      >
                        <ImageIcon />{mediaOnly
                          ? "All messages"
                          : "Shared photos"}
                      </button>
                      <button
                        onclick={() => {
                          closeTools();
                          archive(peer || room);
                        }}
                      >
                        {prefs.archived.includes(peer || room)
                          ? "Unarchive"
                          : "Archive conversation"}
                      </button>
                      <button
                        onclick={() => {
                          closeTools();
                          pin(peer || room);
                        }}
                      >
                        <Pin />{prefs.pins.includes(peer || room)
                          ? "Unpin"
                          : "Pin conversation"}
                      </button>
                      <button
                        onclick={() => {
                          closeTools();
                          run(() =>
                            act("mute", peer || undefined, room || undefined),
                          );
                        }}
                      >
                        <Bell />{own(
                          "mute",
                          peer || undefined,
                          room || undefined,
                        )
                          ? "Unmute"
                          : "Mute"}
                      </button>
                      {#if peer}<button
                          onclick={() => {
                            closeTools();
                            run(() => act("block", peer));
                          }}
                        >
                          <Ban />{own("block", peer) ? "Unblock" : "Block"}
                        </button>{/if}
                      <button
                        class="danger"
                        onclick={() => {
                          closeTools();
                          run(() =>
                            act("report", peer || undefined, room || undefined),
                          );
                        }}
                      >
                        <Flag />Report
                      </button>
                    </div>
                  </details>
                </div>
                {#if searching}<div class="row findrow">
                    <input
                      id="findchat"
                      aria-label="Search messages"
                      placeholder="Search messages"
                      bind:value={within}
                    /><button
                      {@attach hint}
                      aria-label="Close search"
                      onclick={() => {
                        searching = false;
                        within = "";
                      }}
                    >
                      <X />
                    </button>
                  </div>{/if}
                {#if mediaOnly}<button
                    class="soft"
                    onclick={() => (mediaOnly = false)}
                  >
                    Shared photos <X />
                  </button>{/if}
                {#key peer || room}<div
                    id="history"
                    bind:this={historyBox}
                    role="log"
                  >
                    {const visibleMessages = $derived(
                      conversation.filter(
                        (m) =>
                          (!mediaOnly || m.image) &&
                          ((m.announcement || "") + " " + m.body)
                            .toLowerCase()
                            .includes(within.toLowerCase()),
                      ),
                    )}
                    {#if visibleMessages.length > messageLimit}<button
                        class="soft"
                        disabled={busy}
                        onclick={() =>
                          run(async () => {
                            const prev = historyBox?.scrollHeight || 0;
                            const active = peer || room;
                            if (!hive?.demo && historyDepth === messageLimit) {
                              historyDepth += 60;
                              try {
                                await refresh();
                              } catch (e) {
                                historyDepth -= 60;
                                throw e;
                              }
                            }
                            if (active !== (peer || room)) return;
                            messageLimit += 60;
                            await tick();
                            if (historyBox)
                              historyBox.scrollTop =
                                historyBox.scrollHeight - prev;
                          })}
                      >
                        Earlier messages
                      </button>{/if}
                    {const visiblePage = $derived(
                      visibleMessages.slice(-messageLimit),
                    )}
                    {#each visiblePage as m, i (m.id)}
                      {#if !i || new Date(m.time).toDateString() !== new Date(visiblePage[i - 1].time).toDateString()}<small
                          class="stamp"
                        >
                          {campusDate(m.time)}
                        </small>{/if}
                      {const continued = $derived(
                        i > 0 &&
                          visiblePage[i - 1].sender === m.sender &&
                          m.time - visiblePage[i - 1].time < 180000 &&
                          campusDate(visiblePage[i - 1].time) ===
                            campusDate(m.time) &&
                          !m.announcement,
                      )}
                      {const isMine = $derived(m.sender === hive.me)}
                      {const savedMsg = $derived(
                        entries.find(
                          (r) =>
                            r.section === "Stars" && r.data.message === m.id,
                        ),
                      )}
                      {const hasReactions = $derived(
                        reactions.some((r) => r.message === m.id),
                      )}
                      {const groupEnd = $derived(
                        !(
                          i < visiblePage.length - 1 &&
                          visiblePage[i + 1].sender === m.sender &&
                          visiblePage[i + 1].time - m.time < 180000 &&
                          campusDate(visiblePage[i + 1].time) ===
                            campusDate(m.time) &&
                          !visiblePage[i + 1].announcement &&
                          !m.announcement
                        ),
                      )}
                      {const armed = $derived(
                        swipe?.id === m.id && swipe.dx >= 46,
                      )}
                      <div
                        role="article"
                        aria-label={name(m.sender)}
                        class={["msg-row",
                          {
                            mine: isMine,
                            continued,
                            swiping: swipe?.id === m.id,
                            armed,
                            actions: actionsFor === m.id,
                          },
                        ]}
                        style={swipe?.id === m.id
                          ? `--swipe:${swipe.dx}px`
                          : undefined}
                        onpointerdown={(e) => swipeStart(e, m.id)}
                        onpointermove={(e) => swipeMove(e, m.id)}
                        onpointerup={() => swipeEnd(m.id)}
                        onpointercancel={() => (swipe = null)}
                      >
                        <span
                          class={["swipe-reply-icon", { ready: armed }]}
                          aria-hidden="true"><Reply size={17} /></span
                        >
                        <div class="msg-col">
                          <!-- svelte-ignore a11y_no_noninteractive_element_interactions -->
                          <div
                            role="group"
                            aria-label="Message"
                            class={["bubble",
                              {
                                mine: isMine,
                                continued,
                                tail: groupEnd,
                                pending: m.pending,
                                failed: m.failed,
                                announcement: !!m.announcement,
                              },
                            ]}
                            onclick={(e) => toggleActions(e, m.id)}
                            onkeydown={(e) => {
                              if (e.key === "Enter" || e.key === " ")
                                actionsFor = actionsFor === m.id ? "" : m.id;
                            }}
                          >
                            {#if room && !continued}<button
                                class="sender-name"
                                onclick={() => profile(m.sender)}
                              >
                                {name(m.sender)}
                              </button>{/if}
                            {#if m.announcement}<h3>{m.announcement}</h3>{/if}
                            {#if m.reply}<blockquote>
                                {conversation.find((q) => q.id === m.reply)
                                  ?.body || "Earlier message"}
                              </blockquote>{/if}
                            {#if m.image}<img
                                class="bubble-photo"
                                src={m.image}
                                alt="Attachment"
                              />{/if}
                            {#if m.document}<button
                                class="soft bubble-doc"
                                onclick={() =>
                                  run(async () => {
                                    const result = await client.storage
                                      .from("campus-documents")
                                      .download(m.document!);
                                    if (
                                      !result.data ||
                                      (await result.data.slice(0, 5).text()) !==
                                        "%PDF-"
                                    )
                                      throw Error("PDF unavailable");
                                    const link = document.createElement("a");
                                    link.href = URL.createObjectURL(
                                      result.data,
                                    );
                                    link.download = "CamBuzz-document.pdf";
                                    link.click();
                                    setTimeout(
                                      () => URL.revokeObjectURL(link.href),
                                      30000,
                                    );
                                  })}
                              >
                                Download PDF
                              </button>{/if}
                            <div class="bubble-line">
                              {#if m.body}<span class="bubble-text">{m.body}</span>{/if}
                              <span class="msg-stamp">
                                <time datetime={new Date(m.time).toISOString()}>
                                  {short(m.time)}
                                </time>
                                {#if isMine && m.pending}<span
                                    class="delivery pending"
                                    title="Sending…"
                                    aria-label="Sending"
                                    >…</span
                                  >{:else if isMine && m.failed}<button
                                    type="button"
                                    class="delivery failed"
                                    title="Not sent. Tap to retry"
                                    aria-label="Not sent. Tap to retry"
                                    onclick={(e) => {
                                      e.stopPropagation();
                                      retryMessage(m);
                                    }}
                                    >Retry</button
                                  >{:else if isMine}<span
                                    class={["delivery", { seen: m.seen }]}
                                    title={m.seen ? "Read" : "Sent"}
                                    aria-label={m.seen ? "Read" : "Sent"}
                                  >
                                    {#if m.seen}✓✓{:else}✓{/if}
                                  </span>{/if}
                              </span>
                            </div>
                          </div>
                          {#if hive && !m.local && (hasReactions || reactionMenu === m.id)}
                            <div class="buzz-react">
                              {#each ["👍", "❤️", "😂", "🎉", "😮", "🙏"] as emoji}
                                {const count = $derived(
                                  reactions.filter(
                                    (r) =>
                                      r.message === m.id && r.emoji === emoji,
                                  ).length,
                                )}
                                {#if count || reactionMenu === m.id}<button
                                    onclick={() =>
                                      run(() => react(m.id, emoji))}
                                  >
                                    {emoji}{#if count}<span>{count}</span>{/if}
                                  </button>{/if}{/each}
                            </div>
                          {/if}
                        </div>
                        <div class="msg-tools" role="toolbar" aria-label="Message actions">
                          {#if hive && !m.local}
                            <button
                              {@attach hint}
                              aria-label="React to message"
                              data-hint="React"
                              onclick={() =>
                                (reactionMenu =
                                  reactionMenu === m.id ? "" : m.id)}
                            >
                              <Smile size={15} />
                            </button>
                            <button
                              {@attach hint}
                              aria-label={savedMsg
                                ? "Unstar message"
                                : "Star message"}
                              aria-pressed={!!savedMsg}
                              data-hint={savedMsg ? "Unstar" : "Star"}
                              onclick={() =>
                                storeEntry(
                                  savedMsg || {
                                    id: crypto.randomUUID(),
                                    section: "Stars",
                                    label: name(m.sender).slice(0, 90),
                                    data: {
                                      message: m.id,
                                      text: m.body.slice(0, 600),
                                    },
                                  },
                                  !!savedMsg,
                                )}
                            >
                              <Star size={15} />
                            </button>
                          {/if}
                          <button
                            {@attach hint}
                            aria-label="Reply to message"
                            data-hint="Reply"
                            onclick={() => (reply = m.id)}
                          >
                            <Reply size={15} />
                          </button>
                          {#if !isMine}<button
                              {@attach hint}
                              aria-label="Report message"
                              data-hint="Report"
                              onclick={() => {
                                reportTarget = m.sender;
                                reportPost = room;
                                reportMessage = m.id;
                                reportReason = "";
                                show("report");
                              }}
                            >
                              <Flag size={14} />
                            </button>{/if}
                          {#if club && (club.owner === hive.me || hive.marks.some((x) => x.uid === hive?.me && x.post === room && x.role === "leader"))}<button
                              {@attach hint}
                              class="danger"
                              aria-label="Remove message"
                              data-hint="Remove"
                              onclick={() =>
                                run(async () => {
                                  if (
                                    !hive ||
                                    !confirm(
                                      m.announcement
                                        ? "Remove this announcement from both chat and the club page?"
                                        : "Remove this message for everyone?",
                                    )
                                  )
                                    return;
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
                              <Trash2 size={14} />
                            </button>{/if}
                        </div>
                      </div>{:else}<p class="history-empty">
                        {within
                          ? "No messages match."
                          : mediaOnly
                            ? "No shared photos yet."
                            : "Start the conversation."}
                      </p>{/each}
                  </div>{/key}
                {#if reply || file}<div class="composer-chips">
                    {#if reply}<button
                        class="composer-chip"
                        onclick={() => (reply = "")}
                      >
                        <Reply size={14} /><span>
                          Replying to {conversation
                            .find((m) => m.id === reply)
                            ?.body.slice(0, 48)}
                        </span><X size={14} />
                      </button>{/if}
                    {#if file}<button
                        class="composer-chip"
                        onclick={() => (file = undefined)}
                      >
                        {#if photoUrl}<img
                            class="attach-preview"
                            src={photoUrl}
                            alt="Attachment preview"
                          />{/if}<span>{file.name}</span><X size={14} />
                      </button>{/if}
                  </div>{/if}
                {#if club?.locked && !leads(club)}<p class="composer-locked">
                    Only admins can send messages in this room.
                  </p>
                {:else if peer && own("block", peer)}<button
                    class="soft unblock-btn"
                    onclick={() => run(() => act("block", peer))}
                  >
                    Unblock to message
                  </button>{:else}
                  <form id="message" onsubmit={preventDefault(() => run(send))}>
                    <label
                      class="attach"
                      title="Attach a PDF up to 3 MB or a photo when available"
                    >
                      <Plus size={20} /><input
                        aria-label={hive.demo
                          ? "Attach image"
                          : "Attach PDF or photo"}
                        type="file"
                        accept={hive.demo
                          ? "image/jpeg,image/png,image/webp"
                          : hive.media
                            ? "image/jpeg,image/png,image/webp,application/pdf"
                            : "application/pdf"}
                        onchange={(e) => {
                          file = e.currentTarget.files?.[0];
                          e.currentTarget.value = "";
                        }}
                      />
                    </label>
                    <textarea
                      rows="1"
                      aria-label="Message"
                      placeholder="Write a message…"
                      bind:value={draft}
                      maxlength="1400"
                      onkeydown={(e) => {
                        if (prefs.enter && e.key === "Enter" && !e.shiftKey) {
                          e.preventDefault();
                          if (e.isComposing || e.keyCode === 229) return;
                          run(send);
                        }
                      }}></textarea>
                    <button
                      type="submit"
                      class="primary send-btn"
                      aria-label="Send"
                      disabled={busy}
                    >
                      <Send size={16} /><span>
                        {busy ? "Sending…" : failed ? "Retry" : "Send"}
                      </span>
                    </button>
                  </form>{/if}
              {:else}<div class="quiet">
                  <span class="quiet-icon" aria-hidden="true">
                    <MessageCircle size={36} />
                  </span>
                  <h2>Pick a conversation</h2>
                  <p>Chat with a classmate or open a club room.</p>
                </div>{/if}
            </div>
          </section>
        {:else}
          <div class={["row heading", { catalog: page === "Market" }]}>
            <h1>{labels[page]}</h1>
            {#if section in actions}<button
                class="primary"
                onclick={() => compose(section as Section)}
              >
                <Plus />{actions[section as Section]}
              </button>{/if}
          </div>
          <div class={["filters", { shop: page === "Market" }]}>
            <input
              bind:value={query}
              placeholder="Search {labels[page]}"
              aria-label="Search"
            /><select bind:value={filter} aria-label="Filter">
              {#each [...new Set( ["All", ...(page === "Market" ? [] : ["Mine"]), ...list.map((p) => p.tag)] )] as tag}<option>
                  {tag}
                </option>{/each}
            </select>
          </div>
          {#if page === "Market"}<div
              class="rail market-controls"
              aria-label="Marketplace tabs"
            >
              {#each ["Buy", "Sell", "Wanted", "Requests"] as tab}<button
                  aria-pressed={marketMode === tab}
                  class={marketMode === tab ? "primary" : "soft"}
                  onclick={() => changeMarket(tab)}
                >
                  {tab}
                </button>{/each}
              {#if marketMode === "Buy" || marketMode === "Sell"}
                <details class="market-options">
                  <summary>
                    Filters{listingFilter !== "All" || availableOnly
                      ? " •"
                      : ""}
                  </summary>
                  <div>
                    <label>
                      Listing type<select bind:value={listingFilter}>
                        {#each [...new Set( ["All", ...list.map((p) => p.info?.listingType || "Selling")] )] as option}
                          {#if option !== "Wanted" || marketMode === "Sell"}<option>
                              {option}
                            </option>{/if}
                        {/each}
                      </select>
                    </label>
                    <label>
                      <input
                        type="checkbox"
                        bind:checked={availableOnly}
                      />Available only
                    </label>
                    <button
                      onclick={() => {
                        listingFilter = "All";
                        availableOnly = false;
                        filter = "All";
                        query = "";
                        marketSort = "Newest";
                      }}
                    >
                      Reset filters
                    </button>
                  </div>
                </details>{/if}
              <label>
                Sort <select
                  aria-label="Sort marketplace"
                  bind:value={marketSort}
                >
                  <option>Newest</option><option>Oldest</option><option>
                    Price low to high
                  </option><option>Price high to low</option>
                </select>
              </label>
            </div>{/if}
          {#if page === "Market"}<p
              class={["market-caption", { buying: marketMode === "Buy" }]}
            >
              {marketMode === "Buy"
                ? "Browse your campus marketplace."
                : marketMode === "Wanted"
                  ? "Help students find what they need."
                  : marketMode === "Requests"
                    ? "Sent and received requests. Select an item to manage it."
                    : "Manage the items, rentals and services you are offering to your campus."}
            </p>{/if}
          {#if page === "Market" && marketMode === "Requests"}
            {#each hive.requests || [] as r}
              {const item = $derived(posts.find((p) => p.id === r.post_id))}
              {#if item && filtered.includes(item)}<button
                  class="requestrow"
                  onclick={() => detail(item)}
                >
                  <span>
                    <small>
                      {hive.me === r.requester_id
                        ? "Sent"
                        : "Received from " + name(r.requester_id)}
                    </small>{item.title}
                  </span><strong>
                    {r.completed_at ? "completed" : r.status}
                  </strong><ArrowRight />
                </button>{/if}
            {/each}{/if}
          {#if page === "Events"}<div class="rail">
              {#each ["Upcoming", "Live now", "Past", "Cancelled"] as v}<button
                  aria-pressed={eventView === v}
                  class={eventView === v ? "primary" : "soft"}
                  onclick={() => (eventView = v)}
                >
                  {v}
                </button>{/each}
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
                  onchange={(e) => {
                    if (e.currentTarget.value)
                      month = e.currentTarget.value.slice(0, 7);
                  }}
                /><button
                  onclick={() => {
                    day = "";
                    calendar = false;
                  }}
                >
                  All dates
                </button>{/if}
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
                        hasEvent: list.some((p) =>
                          localDate(p.start).startsWith(date),
                        ),
                        picked: day === date,
                      }}
                      onclick={() => (day = day === date ? "" : date)}
                    >
                      {i + 1}
                    </button>{/each}{/if}
              </div>{/if}{/if}
          {#if page === "Clubs" && filtered.some(joined)}
            <h2 class="group-label">
              Joined clubs <small>{filtered.filter(joined).length}</small>
            </h2>
            <div class="grid">
              {#each filtered.filter(joined) as post (post.id)}<Card
                  uid={hive.me}
                  author={peopleById.get(post.owner)}
                  marks={marksByPost.get(post.id)}
                  update={updates.get(post.id)}
                  {post}
                  {toggle}
                  open={detail}
                />{/each}
            </div>{/if}
          {#if page === "Clubs"}<h2 class="group-label">Discover clubs</h2>{/if}
          <div class="grid">
            {#each filtered.filter((p) => (page !== "Clubs" || !joined(p)) && (page !== "Market" || marketMode !== "Requests")) as post (post.id)}<Card
                topLevel={page !== "Clubs"}
                uid={hive.me}
                author={peopleById.get(post.owner)}
                marks={marksByPost.get(post.id)}
                update={updates.get(post.id)}
                {post}
                {toggle}
                open={detail}
              />{:else}<p>
                {page === "Market" && marketMode === "Requests"
                  ? filtered.length
                    ? ""
                    : "No requests yet."
                  : query ||
                      (page === "Market" &&
                        (availableOnly || listingFilter !== "All")) ||
                      filter !== "All" ||
                      day ||
                      (calendar && page === "Events")
                    ? "No matches. Try clearing your filters."
                    : page === "Saved"
                      ? "Bookmark a post to see it here."
                      : page === "Clubs"
                        ? "No other clubs to discover yet."
                        : "Be the first to share something here."}
              </p>
              {#if query || filter !== "All" || day || calendar || (page === "Market" && (listingFilter !== "All" || availableOnly))}<button
                  class="soft"
                  onclick={() => {
                    query = "";
                    availableOnly = false;
                    listingFilter = "All";
                    filter = "All";
                    calendar = false;
                    day = "";
                  }}
                >
                  Clear filters
                </button>{:else if page === "Market" && marketMode === "Sell"}<button
                  class="soft"
                  onclick={() => compose("Market")}
                >
                  Create your first listing
                </button>{/if}{/each}
          </div>
        {/if}
      </div>{/key}
  </main>
{/if}
{#if error && !mode && !enrolling}<div id="toast" role="alert">
    {error}<button onclick={() => location.reload()}>Reload</button>
  </div>{/if}
<dialog
  bind:this={dialog}
  oninput={() => {
    if (mode === "compose" || mode === "editProfile") dirty = true;
  }}
  oncancel={(e) => {
    if (dirty && !confirm("Discard your unsaved changes?")) e.preventDefault();
  }}
  onclose={() => {
    if (!dialog.open) {
      dirty = false;
      if (uploadPreview) {
        URL.revokeObjectURL(uploadPreview);
        uploadPreview = "";
      }
      if (photoPreview) {
        URL.revokeObjectURL(photoPreview);
        photoPreview = "";
      }
      if (mode === "detail" && location.hash === "#/post/" + selected) {
        if (history.state?.sturent) history.back();
        else link();
      }
      mode = "";
      otpEmail = "";
      error = "";
    }
  }}
  class={["login", "register", "otp"].includes(mode)
    ? "auth-dialog"
    : mode === "editProfile"
      ? "profile-editor"
      : mode === "detail"
        ? "detail-sheet"
        : mode === "settings"
          ? "preferences"
          : ""}
>
  {#if ["login", "register", "otp"].includes(mode)}
    {#if busy && !loading && !connecting}<div class="auth-progress">
        <BeeLoader status="Checking your account…" />
      </div>{/if}
    <div class="auth-art">
      <span>CamBuzz</span><img src="/bee-animated.svg" alt="" />
    </div>
    <div class="auth-content">
      <div class="row">
        <h2>
          {mode === "otp"
            ? "Check your email"
            : mode === "login"
              ? "Sign in"
              : "Create account"}
        </h2>
        <button
          {@attach hint}
          aria-label="Close"
          onclick={() => dialog.close()}
        >
          <X />
        </button>
      </div>
      {#if mode === "otp"}
        <form
          class="otp"
          onsubmit={preventDefault((e) =>
            run(() => verifyCode(e.currentTarget as HTMLFormElement)),
          )}
        >
          <p>Enter the one-time code sent to <strong>{otpEmail}</strong>.</p>
          <label>
            Email code
            <input
              name="token"
              type="text"
              inputmode="numeric"
              autocomplete="one-time-code"
              maxlength="10"
              minlength="6"
              pattern="[0-9]+"
              title="Enter the digits from your email"
              required
              placeholder="••••••"
              oninput={(e) => {
                e.currentTarget.value = e.currentTarget.value.replace(
                  /[^0-9]/g,
                  "",
                );
              }}
            />
          </label>
          <button class="primary" disabled={busy}>Verify code</button>
          <div class="row">
            <button
              type="button"
              class="soft"
              disabled={busy || seconds > 0}
              onclick={() => run(() => requestCode(otpEmail, otpOrigin, true))}
            >
              {seconds ? "Resend in " + seconds + "s" : "Resend code"}
            </button>
            <button
              type="button"
              disabled={busy}
              onclick={() => show(otpOrigin)}
            >
              Change email
            </button>
          </div>
        </form>
      {:else}
        {#key mode}<form
            onsubmit={preventDefault((e) =>
              run(() =>
                authenticate(
                  e.currentTarget as HTMLFormElement,
                  ((e as SubmitEvent).submitter as HTMLButtonElement)?.value ===
                    "otp",
                ),
              ),
            )}
          >
            <label>
              Email<input
                type="email"
                name="email"
                value={otpEmail}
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
            {#if mode === "register"}
              <small>
                Use at least 12 characters. We’ll send a code to verify your
                email.
              </small>
              <label>
                Confirm password<input
                  name="confirmPassword"
                  type="password"
                  autocomplete="new-password"
                  minlength="12"
                  required
                />
              </label>
            {/if}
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
                  : "Send verification code"}
            </button>
            {#if mode === "login"}<button
                class="soft auth-method mt-3"
                value="otp"
                formnovalidate
                disabled={busy}
              >
                <Mail size={20} aria-hidden="true" />Email me a code
              </button>{/if}
          </form>{/key}

        <button
          class="college-link"
          disabled={busy}
          onclick={() => collegeRequest?.open()}
        >
          <GraduationCap />Request a college
        </button>
        {#if providerError}<button class="soft" onclick={() => loadProviders()}>
            Retry loading other sign-in options
          </button>{/if}
        {#if providers.google || providers.apple || providers.azure}<div
            class="stack"
            role="group"
            aria-label="Other sign-in methods"
          >
            {#if providers.google}
              <button
                class="soft auth-method"
                disabled={busy}
                onclick={() => run(() => socialLogin("google"))}
              >
                <BrandIcon name="google" />Continue with Google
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
          </div>{/if}
        <button
          class="auth-switch"
          onclick={() => show(mode === "login" ? "register" : "login")}
        >
          {mode === "login"
            ? "Create an account"
            : "Already registered? Sign in"}
        </button>
      {/if}
      <p role="status">{feedback}</p>
      <div role="alert">{error}</div>
    </div>
  {:else}
    {#if mode === "detail" && current && (current.kind !== "Hive" || current.image)}
      <div class="sheet-cover">
        <img
          alt=""
          src={galleryImages[galleryIndex] ||
            current.image ||
            "/" + current.pic + ".webp"}
        />
        <span>{current.privateGroup ? "Private group" : current.tag}</span>
        {#if current.start}<strong>
            {new Date(current.start).toLocaleDateString("en-IN", {
              weekday: "short",
              month: "short",
              day: "numeric",
            })}
          </strong>{/if}
      </div>
    {/if}
    <div class="row">
      <h2>
        {mode === "editProfile"
          ? "Edit profile"
          : mode === "settings"
            ? "Settings"
            : mode === "password"
              ? "Set password"
              : mode === "newgroup"
                ? "New group"
                : mode === "report"
                  ? "Report a concern"
                  : editing && mode === "compose"
                    ? "Edit " + editing.title
                    : mode === "alerts"
                      ? "Notifications"
                      : mode === "compose"
                        ? actions[kind]
                        : current?.title}
      </h2>
      <button
        class="circle"
        {@attach hint}
        aria-label="Close"
        onclick={() => {
          if (!dirty || confirm("Discard your unsaved changes?"))
            dialog.close();
        }}
      >
        <X />
      </button>
    </div>
    {#if mode === "newgroup"}
      <form onsubmit={preventDefault(() => run(() => roomAction("Create")))}>
        <label>
          Group name<input maxlength="80" required bind:value={groupName} />
        </label>
        <p>
          Only members can see this chat. Add classmates from Manage room after
          creating it.
        </p>
        <button class="primary" disabled={busy || !groupName.trim()}>
          Create group
        </button>
      </form>
    {:else if mode === "report"}
      <form
        onsubmit={preventDefault(() =>
          run(() =>
            act(
              "report",
              reportTarget || undefined,
              reportPost || undefined,
              (reportMessage ? "Message " + reportMessage + " · " : "") +
                reportReason.trim(),
            ),
          ),
        )}
      >
        <p>
          Your campus administrator will see your name, this report and the
          reference to the reported content.
        </p>
        <label>
          What happened?<textarea
            required
            maxlength="900"
            bind:value={reportReason}></textarea>
        </label><button class="primary" disabled={!reportReason.trim() || busy}>
          Submit report
        </button>
      </form>
    {:else if mode === "editProfile" && me}
      <form
        onsubmit={preventDefault((e) =>
          run(() => saveProfile(e.currentTarget as HTMLFormElement)),
        )}
      >
        <label>
          <span class="edit-face">
            {#if photoPreview}<img
                class="avatar"
                src={photoPreview}
                alt="Preview"
              />{:else}{@render avatar(me.id)}{/if}
            <span class="photo-change">
              <Camera />{photoPreview || me.avatar || me.photo
                ? "Change photo"
                : "Add profile picture"}<input
                aria-label="Profile photo"
                name="image"
                type="file"
                accept="image/png,image/jpeg,image/webp"
                onchange={(e) => choosePhoto(e.currentTarget, true)}
              />
            </span>
          </span>
        </label><label>
          Display name<input
            name="name"
            required
            maxlength="80"
            value={me.name}
          />
        </label>

        {#if !hive?.demo && !me.username}<label>
            Choose a permanent username<input
              name="username"
              maxlength="24"
              placeholder="e.g. anu_24"
              pattern="[A-Za-z][A-Za-z0-9_]&#123;2,23&#125;"
            />
          </label>{/if}
        <fieldset class="academic-edit">
          <legend>College details</legend>
          <label>
            Department<input
              name="department"
              maxlength="100"
              value={me.details?.department || ""}
              placeholder="e.g. Computer Science"
            />
          </label>
          <small>
            Department, year and semester are visible to your college. Your roll
            number stays private. Your year and semester advance on May 31. Only
            your semester advances on December 1. Updates stop at Year 4,
            Semester 8.
          </small>
          <div class="term-fields">
            <StudyTerm
              initialYear={me.details?.year}
              initialSemester={me.details?.semester}
            />
          </div>
          <label>
            Roll number · Only me<input
              name="roll"
              maxlength="40"
              value={hive?.privateFields?.roll || ""}
            />
          </label>
        </fieldset>
        <h3 class="edit-heading">About you</h3>
        <small> Choose “Only me” for details you want to keep private. </small>
        {#each ["course", "bio", "interests"] as k}<div class="fieldpair">
            <label>
              {k === "course"
                ? "Course or specialisation"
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
            </label>
          </div>{/each}
        <fieldset class="social-edit">
          <legend>Student portfolio</legend><small>
            Visible to your college. Share only what you want classmates to see.
          </small>
          {#each ["Skills", "Languages", "Projects", "Achievements", "Certifications", "Volunteering", "Availability"] as field}
            <label>
              {field}<input
                name={field.toLowerCase()}
                maxlength="130"
                value={me.details?.[field.toLowerCase()] || ""}
              />
            </label>{/each}
        </fieldset>
        <fieldset class="social-edit">
          <legend>Profile links</legend>
          <small>
            Share links with your college. Leave a field blank to hide it.
          </small>
          {#each networks as n}
            <label>
              <span><BrandIcon name={n.key} />{n.label}</span>
              <input
                type="text"
                inputmode="url"
                autocapitalize="none"
                spellcheck="false"
                name={n.key}
                maxlength="256"
                value={me.details?.[n.key] || ""}
                placeholder={n.hint}
              />
            </label>
          {/each}
        </fieldset>
        <button class="primary" disabled={busy}>Save profile</button>
      </form>
    {:else if mode === "settings" && hive}
      <section class="settingsbox">
        <h3>On this device</h3>
        <label>
          Event reminder time<select
            bind:value={prefs.lead}
            onchange={() => tick().then(savePrefs)}
          >
            {#each [10, 30, 60, 1440] as minutes}<option value={minutes}>
                {minutes === 1440 ? "1 day" : minutes + " minutes"} before
              </option>{/each}
          </select>
        </label>
        <button
          class="soft"
          onclick={() => {
            const link = document.createElement("a");
            link.href = URL.createObjectURL(
              new Blob(
                [
                  JSON.stringify(
                    {
                      profile: me,
                      planner: entries,
                      posts: [...myPosts.values()],
                    },
                    null,
                    2,
                  ),
                ],
                { type: "application/json" },
              ),
            );
            link.download = "my-cambuzz-data.json";
            link.click();
            setTimeout(() => URL.revokeObjectURL(link.href), 30000);
          }}
        >
          Export profile, planner and posts
        </button>
        <label>
          Appearance<select
            value={theme}
            onchange={(e) => pickTheme(e.currentTarget.value)}
          >
            <option>System</option><option>Light</option><option>Dark</option>
          </select>
        </label>
        {#if !hive.demo}<button
            class="soft"
            onclick={() =>
              run(async () => {
                const r = await client.auth.signOut({ scope: "others" });
                if (r.error) throw r.error;
                feedback =
                  "Other sessions signed out. Existing tokens expire automatically.";
              })}
          >
            Sign out other devices
          </button><small>{feedback}</small>{/if}
        {#each ["enter", "previews", "badges", "compact", "campusUpdates", "clubUpdates", "marketUpdates"] as k}
          <button
            class="pref"
            role="switch"
            aria-checked={prefs[k as "enter"]}
            onclick={() => {
              const key = k as "enter" | "previews" | "badges" | "compact";
              prefs[key] = !prefs[key];
              savePrefs();
            }}
          >
            {{
              enter: "Send with Enter",
              previews: "Show message previews",
              badges: "Show notification dots",
              campusUpdates: "Campus feed alerts",
              clubUpdates: "Club and group alerts",
              marketUpdates: "Marketplace alerts",
              compact: "Compact conversation list",
            }[k]}<i></i>
          </button>{/each}
        <small>
          Pins and preferences stay on this device. Unsent drafts last until you
          reload or sign out.
        </small>
        {#if !hive.demo}<Push {client} uid={hive.me} />{/if}
        <h3>Muted conversations</h3>
        {#each activity.filter((a) => a.kind === "mute") as a}
          <button
            class="thread"
            onclick={() =>
              run(() =>
                act("mute", a.target || undefined, a.post || undefined),
              )}
          >
            Unmute {a.target
              ? name(a.target)
              : rooms.find((c) => c.id === a.post)?.title}
          </button>
        {:else}<small>No muted conversations</small>{/each}
        <h3>Privacy and account</h3>
        <button class="thread" onclick={() => show("editProfile")}>
          <Lock />Profile visibility <ArrowRight />
        </button>
      </section>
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
      <button
        class="soft"
        onclick={() =>
          run(() => change("seen", {}, (v) => (v.seen = Date.now())))}
      >
        Mark all as read
      </button>
      <div class="rail">
        {#each ["All", "Market", "Clubs", "Events", "Hive"] as tab}<button
            class={alertView === tab ? "primary" : "soft"}
            onclick={() => (alertView = tab)}
          >
            {tab}
          </button>{/each}
      </div>
      {#each alerts.filter((a) => alertView === "All" || a.p?.kind === alertView) as a}<button
          class={["thread", { unseen: isUnread(a) }]}
          onclick={() => openAlert(a)}
        >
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
        <label class="image-pick">
          {#if uploadPreview || editing?.image}
            <img src={uploadPreview || editing?.image} alt="Preview" />
          {:else}<span class="pic-icon"><ImageIcon /></span>{/if}
          <span>
            <strong>
              {kind === "Events"
                ? "Event poster"
                : kind === "Clubs"
                  ? "Club image"
                  : kind === "Market"
                    ? "Product photo"
                    : "Post image"}
            </strong>
            <small>JPEG, PNG or WebP · Up to 8 MB</small>
          </span>
          <span class="pick-action">
            <Camera size={17} />{uploadPreview || editing?.image
              ? "Change"
              : "Add"}
          </span>
          <input
            type="file"
            name="image"
            accept="image/png,image/webp,image/jpeg"
            onchange={(e) => choosePhoto(e.currentTarget)}
          />
        </label>
        {#if kind === "Hive"}<BoardFields
            bind:board
            info={editing?.info}
          />{/if}
        {#if kind === "Market"}<ProductPhotos images={editing?.gallery} />{/if}
        <label>
          Title<input
            required
            name="title"
            value={editing?.title || ""}
            maxlength="95"
          />
        </label><label>
          Category{#if kind === "Market"}<select
              name="tag"
              value={editing?.tag || "Textbooks"}
            >
              <option>Textbooks</option><option>Stationery</option><option>
                Electronics
              </option><option>Rental</option><option>Services</option><option>
                Help
              </option><option>Homework</option><option>
                Assignments
              </option><option>
                Research papers
              </option>{#each ["Calculators", "Lab equipment", "Drawing instruments", "Uniforms", "Hostel essentials", "Furniture", "Sports equipment", "Tutoring", "Printing", "Project components", "Photography", "Free items"] as c}<option>
                  {c}
                </option>{/each}<option>Other</option>
            </select>{:else}<input
              required
              name="tag"
              value={editing?.tag || ""}
              placeholder="Sports, books, scribes…"
              maxlength="32"
            />{/if}
        </label>
        {#if kind === "Market"}<label>
            Listing type<select name="listingType" bind:value={listType}>
              <option>Selling</option><option>Renting</option><option>
                Service
              </option><option>Wanted</option>
            </select>
          </label><label>
            {listType === "Renting"
              ? "Daily rental in ₹"
              : listType === "Wanted"
                ? "Budget in ₹"
                : listType === "Service"
                  ? "Rate in ₹"
                  : "Price in ₹ (optional for exchanges)"}<input
              name="price"
              type="number"
              min="0"
              value={editing?.info?.price || ""}
            />
          </label>{#if ["Selling", "Renting"].includes(listType)}<label>
              Condition<select
                name="condition"
                value={editing?.info?.condition || "Good"}
              >
                <option>New</option><option>Good</option><option>
                  Worn
                </option><option>Service</option>
              </select>
            </label>{/if}<label>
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
            Club recruitment form<input
              type="url"
              pattern="https://.+"
              maxlength="300"
              name="applicationUrl"
              value={editing?.info?.applicationUrl || ""}
            />
          </label>
          <label>
            Public resource library<input
              type="url"
              pattern="https://.+"
              maxlength="300"
              name="resourcesUrl"
              value={editing?.info?.resourcesUrl || ""}
            />
          </label>
          <label>
            Next meeting (optional)<input
              type="datetime-local"
              name="meeting"
              value={editing?.info?.meeting
                ? localDate(Date.parse(editing.info.meeting))
                : ""}
            />
          </label><label>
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
            Host club<select
              name="organiser"
              value={editing?.info?.organiser || ""}
            >
              <option value="">
                Independent event
              </option>{#each clubs.filter((c) => c.owner === hive?.me) as club}<option
                  value={club.id}
                >
                  {club.title}
                </option>{/each}
            </select>
          </label><label>
            Registration form<input
              type="url"
              pattern="https://.+"
              name="applicationUrl"
              maxlength="300"
              value={editing?.info?.applicationUrl || ""}
            />
          </label>
          <label>
            Venue map link<input
              type="url"
              pattern="https://.+"
              name="mapUrl"
              maxlength="300"
              value={editing?.info?.mapUrl || ""}
            />
          </label>
          <label>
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
            Default cover (used without a photo)<select
              name="pic"
              disabled={!!uploadPreview}
              value={String(editing?.pic ?? 9)}
            >
              <option value="9">Workshop</option><option value="0">
                Music
              </option><option value="4">Football</option><option value="1">
                Basketball
              </option><option value="5">Writing</option><option value="8">
                Photography
              </option>
            </select>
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
        <div class="rail sheet-byline">
          <button onclick={() => profile(p.owner)}>
            {@render avatar(p.owner)}{name(p.owner)}
          </button>
          <button
            class="mini-action"
            aria-label="Copy link"
            data-hint="Copy link"
            {@attach hint}
            onclick={() =>
              run(async () => {
                await navigator.clipboard.writeText(location.href);
                feedback = "Link copied";
              })}
          >
            {#if feedback === "Link copied"}<Check />{:else}<Link2 />{/if}
          </button>
          {#if p.owner === hive.me && !p.privateGroup}<button
              class="mini-action"
              aria-label="Edit"
              data-hint="Edit details"
              {@attach hint}
              onclick={() => {
                editing = p;
                board = p.info?.board || "";
                listType = p.info?.listingType || "Selling";
                kind = p.kind;
                show("compose");
              }}
            >
              <Pencil />
            </button>{:else if p.owner !== hive.me}<button
              class="mini-action"
              aria-label="Report"
              data-hint="Report to campus admin"
              {@attach hint}
              onclick={() => run(() => act("report", undefined, p.id))}
            >
              <Flag />
            </button>{/if}
        </div>
        {#if feedback}<small role="status">{feedback}</small>{/if}
        {#if p.start || p.place}<div class="sheet-facts">
            {#if p.start}<div>
                <CalendarDays />
                <div>
                  <strong>
                    {new Date(p.start).toLocaleString("en-IN", {
                      dateStyle: "medium",
                      timeStyle: "short",
                    })}
                  </strong><small>
                    {eventStatus(p, clock)}{p.info?.end
                      ? " · Ends " +
                        new Date(p.info.end).toLocaleString("en-IN", {
                          dateStyle: "medium",
                          timeStyle: "short",
                        })
                      : ""}
                  </small>
                </div>
              </div>{/if}
            {#if p.place}<div><MapPin /><strong>{p.place}</strong></div>{/if}
          </div>{/if}
        <p class="body">{p.body}</p>
        {#if p.kind === "Events" && p.info?.status !== "Cancelled"}
          {#if safeLink(p.info?.applicationUrl) && finishTime(p) > clock}<p>
              <a
                href={safeLink(p.info?.applicationUrl)}
                target="_blank"
                rel="noopener noreferrer"
              >
                External registration ↗
              </a> · RSVP separately in CamBuzz.
            </p>{/if}
          {#if safeLink(p.info?.mapUrl)}<p>
              <a
                href={safeLink(p.info?.mapUrl)}
                target="_blank"
                rel="noopener noreferrer"
              >
                Open venue map ↗
              </a>
            </p>{/if}
          {#each entries.filter((r) => r.section === "Timetable" && +r.data.day === new Date(p.start).getDay() && Date.parse(dateKey(new Date(p.start)) + "T" + r.data.time) < finishTime(p) && Date.parse(dateKey(new Date(p.start)) + "T" + r.data.end) > p.start) as clash}
            <p class="soft">
              Overlaps {clash.label} · {clash.data.time} – {clash.data.end}
            </p>{/each}
        {/if}
        {#if p.info?.board === "Lost & Found"}{#each posts
            .filter((other) => other.info?.board === "Lost & Found" && other.info?.reportType !== p.info?.reportType && other.tag.toLowerCase() === p.tag.toLowerCase() && !ended(other.info))
            .slice(0, 3) as similar}
            <button class="desk-row" onclick={() => detail(similar)}>
              Possible match · {similar.title}
            </button>{/each}{/if}
        {#if p.kind === "Market"}{#each posts
            .filter((other) => other.kind === "Market" && other.id !== p.id && other.tag === p.tag && (other.info?.status || "Available") === "Available")
            .slice(0, 2) as similar}
            <button class="desk-row" onclick={() => detail(similar)}>
              Similar · {similar.title}
            </button>{/each}{/if}
        {#if p.kind === "Hive" && p.info?.board}
          <strong>{p.info.board} {ended(p.info) ? "· Closed" : ""}</strong>
          <p>
            {[
              p.info.reportType,
              p.info.location,
              p.info.subject,
              p.info.skills,
              p.info.due,
            ]
              .filter(Boolean)
              .join(" · ")}
          </p>
          {#if safeLink(p.info.resource)}<a
              href={safeLink(p.info.resource)}
              target="_blank"
              rel="noopener noreferrer"
            >
              Open external resource ↗
            </a>{/if}
          {#if p.info.board === "Polls"}{#key p.id}<Poll
                {client}
                {p}
                campus={hive}
              />{/key}
          {:else if !ended(p.info) && p.owner !== hive.me}<button
              class="soft"
              onclick={() => {
                chat(p.owner);
                draft = draft || "Hi, about “" + p.title + "” — ";
              }}
            >
              {p.info.board === "Find a team"
                ? "Apply by message"
                : p.info.board === "Lost & Found"
                  ? "Contact privately"
                  : "Enquire privately"}
            </button>{/if}
        {/if}

        {#if p.kind === "Market"}
          {#if galleryImages.length > 1}
            <div class="gallery">
              {#each galleryImages as url, i}<button
                  aria-label={"Show photo " + (i + 1)}
                  aria-pressed={i === galleryIndex}
                  onclick={() => {
                    galleryIndex = i;
                    dialog.scrollTop = 0;
                  }}
                >
                  <img src={url} alt="" />
                </button>{/each}
            </div>
          {/if}
          <div class="market-detail">
            {#if sellerStats}<p class="seller-score">
                ★ {sellerStats.average.toFixed(1)} · {sellerStats.total} seller {sellerStats.total ===
                1
                  ? "rating"
                  : "ratings"}
              </p>{/if}
            <span class="tag">
              {p.info?.listingType || "Selling"} · {p.tag}
            </span>
            <h3>{p.info?.price ? "₹" + p.info.price : "Contact for terms"}</h3>
            <p>
              {p.info?.condition ? p.info.condition + " · " : ""}
              {p.info?.status || "Available"}
            </p>
            {#if p.owner !== hive.me}
              {const prior = $derived(
                hive.requests?.find(
                  (r) => r.post_id === p.id && r.requester_id === hive?.me,
                ),
              )}
              {#if (p.info?.status || "Available") === "Available" && (!prior || prior.status === "cancelled")}
                <label>
                  Your offer in ₹ (optional)<input
                    type="number"
                    min="0"
                    bind:value={offer}
                  />
                </label>
                {#if p.info?.listingType === "Renting"}<label>
                    Pick up<input
                      type="date"
                      min={dateKey(new Date())}
                      bind:value={rentFrom}
                    />
                  </label><label>
                    Return<input
                      type="date"
                      min={rentFrom || dateKey(new Date())}
                      bind:value={rentUntil}
                    />
                  </label>
                  {#if rentFrom && rentUntil && rentUntil >= rentFrom && p.info.price}<small>
                      Estimated rental ₹{(1 +
                        (Date.parse(rentUntil) - Date.parse(rentFrom)) /
                          86400000) *
                        Number(p.info.price)} including both days
                    </small>{/if}{/if}
                <label>
                  Note to owner (optional)<input
                    maxlength="500"
                    placeholder="Suggest a pickup or meeting time"
                    bind:value={requestNote}
                  />
                </label>
                <button
                  class="primary"
                  disabled={busy}
                  onclick={() => run(() => requestMarket(p))}
                >
                  {p.info?.listingType === "Wanted"
                    ? "Offer help"
                    : prior
                      ? "Request again"
                      : "Request to acquire"}
                </button>
              {/if}
            {/if}
            {#each (hive?.requests || []).filter((r) => r.post_id === p.id) as r}<div
                class="market-request"
              >
                {p.owner === hive?.me ? name(r.requester_id) : "Your request"} · {r.completed_at
                  ? "completed"
                  : r.status}
                <p>{r.note}</p>
                {#if p.owner === hive.me && r.status === "pending"}<button
                    class="soft"
                    onclick={() => {
                      chat(r.requester_id);
                      draft = draft || "Counteroffer for " + p.title + " · ₹";
                    }}
                  >
                    Counteroffer in chat
                  </button>{/if}
                {#if r.completed_at}
                  <strong>Exchange complete</strong>
                  {#if r.rating}<small>Feedback · {r.rating}/5 ★</small>
                  {:else if r.requester_id === hive.me}
                    <p>Rate your exchange with {name(p.owner)}</p>
                    <div class="ratings">
                      {#each [1, 2, 3, 4, 5] as n}<button
                          disabled={busy}
                          aria-label={"Rate " + n + " out of 5"}
                          onclick={() =>
                            run(() => community(p, "rate", r.id, n))}
                        >
                          {n} ★
                        </button>{/each}
                    </div>
                  {/if}
                {:else if r.status === "accepted" && p.owner === hive.me}
                  <button
                    class="primary"
                    disabled={busy}
                    onclick={() => run(() => community(p, "complete", r.id))}
                  >
                    Complete exchange
                  </button>
                {/if}
                {#if p.owner === hive.me}<button
                    class="soft"
                    onclick={() => chat(r.requester_id)}
                  >
                    Message {name(r.requester_id)}
                  </button>{/if}
                {#if r.status === "pending"}<button
                    disabled={busy ||
                      (p.owner === hive.me &&
                        (p.info?.status || "Available") !== "Available")}
                    onclick={() =>
                      run(() =>
                        updateMarketRequest(
                          r.id,
                          p.owner === hive?.me ? "accepted" : "cancelled",
                        ),
                      )}
                  >
                    {p.owner === hive?.me ? "Accept" : "Cancel request"}
                  </button>{#if p.owner === hive?.me}<button
                      onclick={() =>
                        run(() => updateMarketRequest(r.id, "declined"))}
                    >
                      Decline
                    </button>{/if}{/if}
              </div>{/each}
          </div>{/if}
        {#if p.kind === "Events" && finishTime(p) > clock}
          <div class="rail">
            <button
              class="primary"
              disabled={busy ||
                (p.info?.status === "Cancelled" && !has(hive, p, "going"))}
              onclick={() => toggle(p, "going")}
            >
              {has(hive, p, "going") ? "Cancel RSVP" : "RSVP"}
            </button>
            <small>
              {hive.marks.filter((m) => m.post === p.id && m.kind === "going")
                .length} going
            </small>
          </div>
        {/if}
        {#if p.kind === "Events"}
          {#if p.info?.status !== "Cancelled"}{#key p.id}<Pass
                {p}
                campus={hive}
                {client}
                going={!!has(hive, p, "going")}
              />{/key}{/if}
          {#if p.info?.status !== "Cancelled" && finishTime(p) > clock}<div
              class="rail calendar-tools"
            >
              <a href={ics(p)} download="campus-event.ics">
                <CalendarPlus />Add to calendar
              </a><button
                onclick={() => run(() => act("reminder", undefined, p.id))}
              >
                <Bell />{own("reminder", undefined, p.id)
                  ? "Remove reminder"
                  : "Remind me in app · " +
                    (prefs.lead === 1440 ? "1 day" : prefs.lead + " min")}
              </button>
            </div>{/if}{/if}
        {#if p.kind === "Clubs" && joined(p)}
          {const members = $derived(
            hive.marks.filter((m) => m.post === p.id && m.kind === "join"),
          )}
          {const pending = $derived(
            hive.marks.filter((m) => m.post === p.id && m.kind === "pending"),
          )}
          {#if leads(p)}
            <div class="roomtools">
              <div>
                <strong>Posting permissions</strong><small>
                  {p.locked ? "Admins only" : "Everyone in the room"}
                </small>
              </div>
              <button
                class="soft"
                disabled={busy}
                onclick={() =>
                  run(() => roomAction(p.locked ? "Unlock" : "Lock", p.id))}
              >
                {p.locked ? "Allow everyone" : "Admins only"}
              </button>
            </div>
            {#if p.privateGroup}
              <div class="roomtools">
                <select aria-label="Add classmate" bind:value={addStudent}>
                  <option value="">Choose a classmate</option>
                  {#each hive.people.filter((u) => u.id !== p.owner && !members.some((m) => m.uid === u.id)) as u}<option
                      value={u.id}
                    >
                      {u.name}
                    </option>{/each}
                </select>
                <button
                  class="primary"
                  disabled={!addStudent || busy}
                  onclick={() => run(() => roomAction("Add", p.id, addStudent))}
                >
                  Add
                </button>
              </div>
            {/if}
            {#if pending.length}<h3>Join requests · {pending.length}</h3>
              {#each pending as m}<div class="memberline">
                  {@render avatar(m.uid)}<span>
                    {name(m.uid)}<small>Pending</small>
                  </span>
                  {#each ["Approve", "Decline"] as op}<button
                      class="soft"
                      onclick={() =>
                        run(() =>
                          p.owner === hive?.me
                            ? manage(
                                p.id,
                                m.uid,
                                op === "Approve" ? "member" : "",
                              )
                            : roomAction(
                                op === "Approve" ? op : "Remove",
                                p.id,
                                m.uid,
                              ),
                        )}
                    >
                      {op}
                    </button>{/each}
                </div>{/each}{/if}
          {/if}
          <h3>Members · {members.length + 1}</h3>
          <div class="memberline">
            {@render avatar(p.owner)}<span>
              {name(p.owner)}<small>Owner</small>
            </span>
          </div>
          {#each members as m}
            <div class="memberline">
              {@render avatar(m.uid)}<span>
                {name(m.uid)}<small>
                  {m.role === "leader" ? "Admin" : "Member"}
                </small>
              </span>
              {#if p.owner === hive.me}<button
                  class="soft"
                  onclick={() =>
                    run(() =>
                      manage(
                        p.id,
                        m.uid,
                        m.role === "leader" ? "member" : "leader",
                      ),
                    )}
                >
                  <Shield />{m.role === "leader" ? "Demote" : "Make admin"}
                </button>{/if}
              {#if p.owner === hive.me && m.role === "leader"}
                <button
                  class="soft"
                  disabled={busy}
                  onclick={() => run(() => community(p, "handover", m.uid))}
                >
                  Transfer ownership
                </button>
              {/if}
              {#if leads(p) && m.uid !== hive.me && (p.owner === hive.me || m.role !== "leader")}<button
                  class="danger"
                  onclick={() => {
                    if (confirm("Remove " + name(m.uid) + " from this room?"))
                      run(() =>
                        p.owner === hive?.me
                          ? manage(p.id, m.uid, "")
                          : roomAction("Remove", p.id, m.uid),
                      );
                  }}
                >
                  <UserMinus />Remove
                </button>{/if}
            </div>
          {/each}
        {/if}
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
            <button
              {@attach hint}
              data-hint="Reply to this comment"
              onclick={() => (thread = a.id)}
            >
              <Reply />Reply
            </button>{/each}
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
        <div class="flex flex-wrap items-center gap-2 my-4">
          {#if p.kind === "Clubs"}{#if p.owner !== hive.me}<button
                class="primary"
                disabled={p.info?.access === "Closed" &&
                  !has(hive, p, "join") &&
                  !has(hive, p, "pending")}
                onclick={() => {
                  if (!joined(p) || confirm("Leave " + p.title + "?"))
                    toggle(p, "join");
                }}
              >
                {has(hive, p, "join")
                  ? p.privateGroup
                    ? "Leave group"
                    : "Leave club"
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
                {p.privateGroup ? "Group chat" : "Club chat"}
              </button>
            {/if}{/if}
          {#if p.owner === hive.me}<button
              class="soft danger"
              onclick={() => run(() => remove(p))}
            >
              <Trash2 />{p.privateGroup
                ? "Delete group"
                : p.kind === "Clubs"
                  ? "Delete club"
                  : "Delete post"}
            </button>{:else}<button class="soft" onclick={() => chat(p.owner)}>
              <MessageCircle />Message {p.kind === "Clubs"
                ? "leader"
                : name(p.owner)}
            </button>{/if}
        </div>
      {/each}{/if}
    <div role="alert">{error}</div>{/if}
</dialog>
