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
  import { key, url, type State, type Post, type Section } from "../lib/project";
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
  let version = 0;
  let unsubscribe = () => {};
  function scrollChat(box: HTMLElement) {
    const near = box.scrollHeight - box.clientHeight - box.scrollTop < 100;
    if (near) tick().then(() => (box.scrollTop = box.scrollHeight));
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
    page = next;
    query = "";
    filter = "All";
    room = "";
    peer = "";
    draft = "";
    error = "";
    window.scrollTo(0, 0);
  }
  function show(next: string) {
    mode = next;
    error = "";
    feedback = "";
    if (!dialog.open) dialog.showModal();
    dialog.scrollTop = 0;
  }
  function detail(p: Post) {
    selected = p.id;
    show("detail");
  }
  function compose(section: Section) {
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
  async function socialLogin(provider: 'google' | 'apple' | 'azure') {
    const settings = await fetch(url + '/auth/v1/settings', { headers: { apikey: key } });
    if (!settings.ok) throw Error('Unable to check sign-in availability. Please retry.');
    const config = await settings.json();
    if (!config.external?.[provider]) throw Error('This sign-in method is not available yet. Please use email.');
    const { error } = await client.auth.signInWithOAuth({
      provider,
      options: { redirectTo: location.origin + '/', scopes: provider === 'azure' ? 'email' : undefined },
    });
    if (error) throw error;
  }
  async function authenticate(form: HTMLFormElement, magic = false) {
    const values = Object.fromEntries(new FormData(form)) as Record<
      string,
      string
    >;
    if (magic) {
      const email = form.elements.namedItem('email') as HTMLInputElement;
      if (!email.reportValidity()) return;
      const { error } = await client.auth.signInWithOtp({
        email: values.email.trim(), options: { emailRedirectTo: location.origin + '/' },
      });
      if (error) throw error;
      feedback = 'Check your email for a sign-in link. You can close this window.';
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
      if (new URLSearchParams(location.hash.slice(1)).has('error')) {
        history.replaceState(null, '', location.pathname);
        throw Error('Sign-in was cancelled or could not be completed. Please try again.');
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
    }).finally(() => (loading = false));
    const timer = setInterval(() => {
      if (hive && !hive.demo && !busy && !document.hidden && !offline)
        refresh().catch(() => (error = "Unable to refresh your hive."));
    }, 45000);
    return () => {
      unsubscribe();
      clearInterval(timer);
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
    const active = !has(hive, p, k);
    return run(() =>
      change("mark", { kind: k, post: p.id, active }, (v) => {
        if (active) v.marks.push({ uid: v.me, kind: k, post: p.id });
        else
          v.marks = v.marks.filter(
            (m) => m.uid !== v.me || m.post !== p.id || m.kind !== k,
          );
      }),
    );
  }
  async function publish(form: HTMLFormElement) {
    const body = new FormData(form);
    const start = body.get("start")
      ? new Date(String(body.get("start"))).getTime()
      : 0;
    if (kind === "Events" && !(start > Date.now()))
      throw Error("Choose a future date.");
    if (start) body.set("start", new Date(start).toISOString());
    body.set("kind", kind);
    const val = (k: string) => String(body.get(k) || "").trim();
    await change("post", body, (v) =>
      v.posts.unshift({
        id: crypto.randomUUID(),
        owner: v.me,
        title: val("title"),
        body: val("body"),
        kind,
        place: val("place"),
        tag: val("tag"),
        created: Date.now(),
        start,
        pic: Number(val("pic")),
      }),
    );
    go(kind);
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
      if (unread.some((m) => m.sender === id))
        run(() =>
          change("read", { peer: id }, (v) =>
            v.messages.forEach((m) => {
              if (m.sender === id) m.seen = true;
            }),
          ),
        );
    }
  }
  async function send() {
    const body = draft.trim();
    if (!body) return;
    const to = peer || undefined,
      group = room || undefined;
    await change("message", { body, peer: to, post: group }, (v) =>
      v.messages.push({
        id: crypto.randomUUID(),
        body,
        sender: v.me,
        recipient: to,
        club: group,
        time: Date.now(),
        seen: false,
      }),
    );
    if (draft.trim() === body) draft = "";
    await tick();
    if (historyBox) historyBox.scrollTop = historyBox.scrollHeight;
  }
  let me = $derived(hive?.people.find((u) => u.id === hive?.me));
  let posts = $derived(hive?.posts || []);
  let current = $derived(posts.find((p) => p.id === selected));
  let events = $derived(
    posts.filter((p) => p.start > Date.now()).sort((a, b) => a.start - b.start),
  );
  let clubs = $derived(posts.filter((p) => p.kind === "Clubs"));
  let feed = $derived(posts.filter((p) => p.kind === "Hive"));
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
    ),
  );
  let messages = $derived(hive?.messages || []);
  let unread = $derived(
    messages.filter((m) => m.recipient === hive?.me && !m.seen),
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
      <div class="startup-art"><img src="/bee.svg" alt="" /></div>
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
      <div class="welcome-art"><img src="/bee.svg" alt="" /></div>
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
          <Bell
          />{#if posts.some((p) => p.owner !== hive?.me && p.created > (hive?.seen || 0))}<b
            ></b>{/if}
        </button>
        <button
          class="profile"
          aria-label="Account"
          onclick={() => show("profile")}
        >
          {#if me?.photo}<img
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
          <section class="hero">
            <div>
              <button class="college" onclick={() => show("profile")}>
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
            <img src="/bee.svg" alt="" />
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
        {:else if page === "Inbox"}
          <section class="chat">
            {#if peer || room}<button onclick={() => go("Inbox")}>
                <ArrowLeft />Messages
              </button>
              <h2>
                {room ? clubs.find((c) => c.id === room)?.title : name(peer)}
              </h2>
              <div id="history" bind:this={historyBox} role="log">
                {#each conversation as m (m.id)}<div
                    class={["bubble", { mine: m.sender === hive.me }]}
                  >
                    <small>
                      {name(m.sender)} · {new Date(m.time).toLocaleString()}
                    </small>{m.body}
                  </div>{:else}Start the conversation.{/each}
              </div>
              <form id="message" onsubmit={preventDefault(() => run(send))}>
                <input
                  aria-label="Message"
                  placeholder="Write a message…"
                  bind:value={draft}
                  maxlength="1400"
                  required
                /><button class="primary" aria-label="Send" disabled={busy}>
                  <Send />
                </button>
              </form>
            {:else}<h1>Messages</h1>
              <h3>Club rooms</h3>
              {#each clubs.filter((p) => p.owner === hive?.me || has(hive, p, "join")) as p}<button
                  class="thread"
                  onclick={() => chat(p.id, true)}
                >
                  <Users />{p.title}
                </button>{:else}<button onclick={() => go("Clubs")}>
                  Join a club to enter its chat →
                </button>{/each}
              <h3>Classmates</h3>
              {#each hive.people.filter((u) => u.id !== hive?.me) as u}
                <button class="thread" onclick={() => chat(u.id)}>
                  <span class="avatar">{u.name[0]}</span><span>
                    {u.name}<small>
                      {messages
                        .findLast(
                          (m) =>
                            !m.club &&
                            (m.sender === u.id || m.recipient === u.id),
                        )
                        ?.body.slice(0, 65) || "Start a conversation"}
                    </small>
                  </span>{unread.filter((m) => m.sender === u.id).length || ""}
                </button>{/each}{/if}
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
          <div class="grid">
            {#each filtered as post (post.id)}<Card
                state={hive}
                {post}
                {toggle}
                open={detail}
              />{:else}<p>Nothing here yet.</p>{/each}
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
      mode = "";
      error = "";
    }
  }}
  class={["login", "register", "enroll"].includes(mode) ? "auth-dialog" : ""}
>
  {#if ["login", "register", "enroll"].includes(mode)}
    <div class="auth-art">
      <span>StuRent</span><img src="/bee.svg" alt="" />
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
            run(() => authenticate(e.currentTarget as HTMLFormElement, ((e as SubmitEvent).submitter as HTMLButtonElement)?.value === 'magic')),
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
          <button class="primary mt-4" disabled={busy}>
            {busy
              ? "Please wait…"
              : mode === "login"
                ? "Sign in"
                : mode === "register"
                  ? "Create account"
                  : "Join hive"}
          </button>
          {#if mode !== 'enroll'}<button class="soft mt-3" value="magic" formnovalidate disabled={busy}>Email me a sign-in link</button>{/if}
        </form>{/key}
      {#if mode !== 'enroll'}
        <div class="grid gap-2 my-4" aria-label="Other sign-in methods">
          <button class="soft" disabled={busy} onclick={() => run(() => socialLogin('google'))}>Continue with Google</button>
          <button class="soft" disabled={busy} onclick={() => run(() => socialLogin('apple'))}>Continue with Apple</button>
          <button class="soft" disabled={busy} onclick={() => run(() => socialLogin('azure'))}>Continue with Microsoft</button>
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
        {mode === "profile"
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
    {#if mode === "profile" && hive}<p>
        {hive.hive}{hive.demo ? " · Private demo" : ""}
      </p>
      <button class="thread" onclick={() => go("Saved")}>
        Saved posts
      </button>{#if hive.demo}<button
          class="thread"
          onclick={() => show("register")}
        >
          Join with invite
        </button><button class="thread" onclick={() => show("login")}>
          Sign in
        </button>{/if}<button class="thread" onclick={() => run(logout)}>
        Sign out
      </button>
    {:else if mode === "alerts"}{#each posts
        .filter((p) => p.owner !== hive?.me)
        .slice(0, 15) as p}<button class="thread" onclick={() => detail(p)}>
          {p.title}
        </button>{:else}You’re caught up.{/each}
    {:else if mode === "compose"}
      <form
        onsubmit={preventDefault((e) =>
          run(() => publish(e.currentTarget as HTMLFormElement)),
        )}
      >
        <label>
          Title<input required name="title" maxlength="95" />
        </label><label>
          Category<input
            required
            name="tag"
            placeholder="Sports, books, scribes…"
            maxlength="32"
          />
        </label>
        {#if kind === "Events"}<label>
            Starts in your local time<input
              required
              name="start"
              type="datetime-local"
            />
          </label>{/if}
        {#if kind !== "Hive"}<label>
            {kind === "Market" ? "Price or exchange terms" : "Location"}<input
              required
              name="place"
              maxlength="100"
            />
          </label>
          <label>
            Cover<select name="pic">
              <option value="9">Workshop</option><option value="0">
                Music
              </option><option value="4">Football</option><option value="1">
                Basketball
              </option><option value="5">Writing</option><option value="8">
                Photography
              </option>
            </select>
          </label>{/if}
        {#if hive?.media}<label>
            Photo or poster (under 8 MB)<input
              type="file"
              name="image"
              accept="image/png,image/webp,image/jpeg"
            />
          </label>{/if}
        <label>
          Description<textarea required maxlength="1800" name="body"></textarea>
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
        <p>{p.tag} · {name(p.owner)}</p>
        <p class="body">{p.body}</p>
        <strong>
          {p.start ? new Date(p.start).toLocaleString() + " · " : ""}{p.place}
        </strong>
        <div class="flex flex-wrap items-center gap-2 my-4">
          {#if p.kind === "Events"}<button
              class="primary"
              onclick={() => toggle(p, "going")}
            >
              {has(hive, p, "going") ? "Cancel RSVP" : "RSVP"}
            </button>{hive.marks.filter(
              (m) => m.post === p.id && m.kind === "going",
            ).length} going{/if}
          {#if p.kind === "Clubs"}{#if p.owner !== hive.me}<button
                class="primary"
                onclick={() => toggle(p, "join")}
              >
                {has(hive, p, "join") ? "Leave club" : "Join club"}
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
