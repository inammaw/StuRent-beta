const $ = (q) => document.querySelector(q),
  main = $("main"),
  dialog = $("dialog");
const esc = (value) =>
  String(value ?? "").replace(
    /[&<>"']/g,
    (c) =>
      ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[
        c
      ],
  );
const icon = (name) =>
  '<svg aria-hidden="true" viewBox="0 0 24 24">' +
  icons[name]
    .map(
      ([tag, attrs]) =>
        "<" +
        tag +
        " " +
        Object.entries(attrs)
          .map(([k, v]) => k + '="' + v + '"')
          .join(" ") +
        "/>",
    )
    .join("") +
  "</svg>";
const btn = (cmd, label, cls = "", title = "") =>
  '<button type="button" class="' +
  cls +
  '" data-do="' +
  cmd +
  '" ' +
  (title ? 'aria-label="' + title + '" title="' + title + '"' : "") +
  ">" +
  label +
  "</button>";
const nav = {
  Hive: "House",
  Events: "CalendarDays",
  Clubs: "Users",
  Market: "Store",
};
const names = {
  Hive: "My Hive",
  Market: "Marketplace",
  Clubs: "Clubs",
  Events: "Events",
  Inbox: "Messages",
  Saved: "Saved",
};
const createNames = {
  Hive: "Create post",
  Events: "Add event",
  Clubs: "Start club",
  Market: "List item",
};
let s = {},
  page = "Hive",
  query = "",
  filter = "All",
  chat = null,
  timer,
  busy = false;
const user = (id) => s.people.find((u) => u.id === id);
const post = (id) => s.posts?.find((p) => p.id === id);
const avatar = (u) =>
  u.photo
    ? '<img class="avatar" src="/' + u.photo + '.webp" alt="">'
    : '<span class="avatar">' + esc(u.name[0].toUpperCase()) + "</span>";
const date = (v, options) => new Date(v).toLocaleString("en-IN", options);
const time = (v) =>
  date(v, { hour: "numeric", minute: "2-digit", hour12: true }).toUpperCase();
const day = (v) => date(v, { day: "numeric", month: "short" });
const marked = (p, k) =>
  s.marks.some((m) => m.post === p.id && m.kind === k && m.uid === s.me);
const count = (p, k) =>
  s.marks.filter((m) => m.post === p.id && m.kind === k).length;
const joined = (p) => p.owner === s.me || marked(p, "join");
const unread = (id) =>
  s.messages.filter(
    (m) => m.recipient === s.me && !m.seen && (!id || id === m.sender),
  ).length;
function notice(msg) {
  $("#toast").textContent = msg;
  clearTimeout(timer);
  timer = setTimeout(() => ($("#toast").textContent = ""), 3300);
}
async function request(path = "state", data, signal) {
  if (path === "demo") data = { offset: new Date().getTimezoneOffset() };
  const r = await fetch(
    "/api/" + path,
    data
      ? {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(data),
          signal,
        }
      : { signal },
  );
  const result = await r.json();
  if (!r.ok) throw Error(result.error);
  return result;
}
function modal(title, body, art = "") {
  dialog.classList.toggle("auth-dialog", Boolean(art));
  dialog.setAttribute("aria-labelledby", "dialog-title");
  dialog.innerHTML =
    art +
    (art ? '<div class="auth-content">' : "") +
    '<div class="row"><h2 id="dialog-title">' +
    esc(title) +
    "</h2>" +
    btn("close", icon("X"), "circle", "Close") +
    "</div>" +
    body +
    '<div role="alert"></div>' +
    (art ? "</div>" : "");
  if (!dialog.open) dialog.showModal();
  dialog.scrollTop = 0;
}
function header() {
  const u = user(s.me);
  $("header").innerHTML =
    '<div class="bar">' +
    btn("page Hive", '<span class="logo">✿<i>•‿•</i></span>StuRent', "brand") +
    '<nav aria-label="Campus navigation">' +
    Object.keys(nav)
      .map(
        (k) =>
          '<button type="button" data-do="page ' + k + '"' +
          (page === k ? ' class="active" aria-current="page"' : "") +
          '><span class="tab-pill" aria-hidden="true"></span>' +
          icon(nav[k]) + names[k] + "</button>",
      )
      .join("") +
    '</nav><div class="tools">' +
    btn(
      "page Inbox",
      icon("MessageCircle") + (unread() ? "<b></b>" : ""),
      "circle",
      "Messages",
    ) +
    btn(
      "alerts",
      icon("Bell") +
        (s.posts.some((p) => p.created > s.seen && p.owner !== s.me)
          ? "<b></b>"
          : ""),
      "circle",
      "Notifications",
    ) +
    btn("profile", avatar(u) + icon("ChevronDown"), "profile", "Account") +
    "</div></div>";
}
function save(p) {
  return btn(
    "save " + p.id,
    icon("Bookmark"),
    "save circle " + (marked(p, "save") ? "filled" : ""),
    marked(p, "save") ? "Unsave" : "Save",
  );
}
function card(p) {
  const u = user(p.owner);
  if (p.kind === "Hive")
    return (
      '<article class="feed reveal"><div class="author">' +
      avatar(u) +
      "<div><strong>" +
      esc(u.name) +
      "</strong><small>" +
      day(p.created) +
      " · " +
      esc(p.tag) +
      "</small></div>" +
      save(p) +
      "</div><h3>" +
      esc(p.title) +
      "</h3><p>" +
      esc(p.body) +
      "</p>" +
      btn(
        "like " + p.id,
        icon("Heart") + count(p, "like"),
        marked(p, "like") ? "filled" : "",
        "Like",
      ) +
      btn("detail " + p.id, icon("MessageCircle") + " View post") +
      "</article>"
    );
  return (
    '<article class="card reveal">' +
    btn(
      "detail " + p.id,
      '<div class="cover"><img src="/' +
        p.pic +
        '.webp" alt="">' +
        (p.start
          ? '<span class="date"><small>' +
            date(p.start, { month: "short" }) +
            "</small>" +
            new Date(p.start).getDate() +
            "</span>"
          : "") +
        '</div><div class="copy"><span class="tag t' +
        p.pic +
        '">' +
        esc(p.tag) +
        "</span><h3>" +
        esc(p.title) +
        '</h3><div class="meta">' +
        (p.start
          ? icon("Clock") + time(p.start) + "<i></i>"
          : p.kind === "Clubs"
            ? icon("Users") + (1 + count(p, "join")) + " members<i></i>"
            : "") +
        (p.kind === "Market" ? "" : icon("MapPin")) +
        esc(p.place) +
        "</div></div>",
      "open",
    ) +
    save(p) +
    "</article>"
  );
}
const grid = (posts) =>
  '<div class="grid">' + posts.map(card).join("") + "</div>";
const heading = (label, k) =>
  '<div class="row heading"><h2>' +
  label +
  "</h2>" +
  btn("page " + k, "View all " + icon("ArrowRight"), "link") +
  "</div>";
const upcoming = () =>
  s.posts.filter((p) => p.start > Date.now()).sort((a, b) => a.start - b.start);
function home() {
  main.innerHTML =
    '<section class="hero"><div><button class="college" data-do="profile">' +
    icon("GraduationCap") +
    esc(s.hive) +
    (s.demo ? " · Demo" : "") +
    icon("ChevronDown") +
    "</button><h1>What’s <em>buzzing?</em></h1><p>Events, friends and everything on campus.</p>" +
    btn("create Hive", icon("Plus") + "Create post", "primary") +
    '</div><img src="/bee.svg" alt=""></section>' +
    heading('Upcoming events<span class="spark">✳</span>', "Events") +
    (upcoming().length
      ? grid(upcoming().slice(0, 3))
      : "<p>No upcoming events yet.</p>") +
    '<section class="columns"><div>' +
    heading("Campus feed", "Feed") +
    (s.posts
      .filter((p) => p.kind === "Hive")
      .slice(0, 5)
      .map(card)
      .join("") || "Share the first campus update.") +
    "</div><aside>" +
    heading("Campus clubs", "Clubs") +
    s.posts
      .filter((p) => p.kind === "Clubs")
      .slice(0, 5)
      .map((p) =>
        btn(
          "detail " + p.id,
          '<img src="/' +
            p.pic +
            '.webp" alt=""><span>' +
            esc(p.title) +
            "<small>" +
            esc(p.tag) +
            "</small></span>" +
            icon("ChevronRight"),
          "thread",
        ),
      )
      .join("") +
    btn("create Clubs", "+ Start a club", "soft") +
    "</aside></section>";
}
function list() {
  let posts =
    page === "Events"
      ? upcoming()
      : s.posts.filter((p) =>
          page === "Saved"
            ? marked(p, "save")
            : p.kind === (page === "Feed" ? "Hive" : page),
        );
  posts = posts.filter(
    (p) =>
      (filter === "All" ||
        (filter === "Mine"
          ? p.owner === s.me || marked(p, "join") || marked(p, "going")
          : p.tag === filter)) &&
      [p.title, p.tag, p.body, p.place]
        .join(" ")
        .toLowerCase()
        .includes(query.toLowerCase()),
  );
  $("#results").innerHTML = posts.length
    ? grid(posts)
    : "<p>Nothing here yet.</p>";
  animate();
}
function render() {
  if (!s.me) {
    $("header").innerHTML = "";
    main.innerHTML =
      '<section class="welcome" aria-labelledby="welcome-title">' +
      '<div class="welcome-copy">' +
      '<p class="brand"><span class="logo" aria-hidden="true">✿<i>•‿•</i></span>StuRent</p>' +
      '<h1 id="welcome-title">Find your<br><em>campus hive.</em></h1>' +
      '<p class="welcome-intro">Make plans, meet people, and find what you need for college.</p>' +
      '<div class="welcome-actions">' +
      btn("login", "Sign in", "primary") +
      btn("register", "Join with invite", "soft") +
      '</div><div class="welcome-demo">' +
      btn("demo", "Try demo" + icon("ArrowRight")) +
      '</div></div><div class="welcome-art"><img src="/bee.svg" alt="" width="520" height="250"></div>' +
      '</section><ul class="welcome-features" aria-label="On StuRent">' +
      '<li>' + icon("CalendarDays") + 'Campus events</li>' +
      '<li>' + icon("Users") + 'Student clubs</li>' +
      '<li>' + icon("Store") + 'Marketplace</li></ul>';
    return;
  }
  header();
  if (page === "Hive") home();
  else if (page === "Inbox") inbox();
  else {
    const k = page === "Feed" ? "Hive" : page;
    main.innerHTML =
      '<div class="row heading"><h1>' +
      esc(names[page] || "Campus feed") +
      "</h1>" +
      (createNames[k]
        ? btn("create " + k, icon("Plus") + createNames[k], "primary")
        : "") +
      '</div><div class="filters"><input id="search" placeholder="Search ' +
      esc(names[page] || "updates") +
      '" value="' +
      esc(query) +
      '" aria-label="Search"><select id="filter" aria-label="Filter">' +
      [
        ...new Set([
          "All",
          "Mine",
          ...s.posts.filter((p) => p.kind === k).map((p) => p.tag),
        ]),
      ]
        .map(
          (t) =>
            "<option " +
            (t === filter ? "selected" : "") +
            ">" +
            esc(t) +
            "</option>",
        )
        .join("") +
      '</select></div><div id="results"></div>';
    $("#search").oninput = (e) => {
      query = e.target.value;
      list();
    };
    $("#filter").onchange = (e) => {
      filter = e.target.value;
      list();
    };
    list();
  }
  animate();
}
const observer = new IntersectionObserver((entries) =>
  entries.forEach((e) => {
    if (e.isIntersecting) {
      e.target.classList.add("show");
      observer.unobserve(e.target);
    }
  }),
);
function animate() {
  document.querySelectorAll(".reveal").forEach((el) => observer.observe(el));
}
function detail(p) {
  const u = user(p.owner);
  let controls = "";
  if (p.kind === "Events")
    controls =
      btn(
        "going " + p.id,
        marked(p, "going") ? "Cancel RSVP" : "RSVP",
        "primary",
      ) +
      " " +
      count(p, "going") +
      " going";
  if (p.kind === "Clubs") {
    controls =
      (p.owner === s.me
        ? ""
        : btn(
            "join " + p.id,
            joined(p) ? "Leave club" : "Join club",
            "primary",
          )) +
      (joined(p)
        ? btn("room " + p.id, "Club chat", "soft") +
          "<p>Members · " +
          [
            p.owner,
            ...s.marks
              .filter((m) => m.post === p.id && m.kind === "join")
              .map((m) => m.uid),
          ]
            .map((id) => esc(user(id).name))
            .join(", ") +
          "</p>"
        : "");
  }
  modal(
    p.title,
    "<p>" +
      esc(p.tag) +
      " · " +
      esc(u.name) +
      '</p><p class="body">' +
      esc(p.body) +
      "</p><strong>" +
      (p.start ? day(p.start) + " · " + time(p.start) + " · " : "") +
      esc(p.place) +
      '</strong><div class="actions">' +
      controls +
      "</div>" +
      (u.id === s.me
        ? btn(
            "delete " + p.id,
            "Delete " + (p.kind === "Clubs" ? "club and chat" : "post"),
            "soft",
          )
        : btn(
            "dm " + u.id,
            icon("MessageCircle") +
              "Message " +
              (p.kind === "Clubs" ? "leader" : esc(u.name)),
            "soft",
          )),
  );
}
function conversation() {
  return s.messages.filter((m) =>
    chat.post
      ? m.club === chat.post
      : !m.club && (m.sender === chat.peer || m.recipient === chat.peer),
  );
}
function bubbles() {
  const box = $("#history");
  const near = box.scrollHeight - box.scrollTop - box.clientHeight < 70;
  box.innerHTML =
    conversation()
      .map(
        (m) =>
          '<div class="bubble ' +
          (m.sender === s.me ? "mine" : "") +
          '"><small>' +
          esc(user(m.sender).name) +
          " · " +
          day(m.time) +
          " " +
          time(m.time) +
          "</small>" +
          esc(m.body) +
          "</div>",
      )
      .join("") || "Start the conversation.";
  if (near) box.scrollTop = box.scrollHeight;
}
function inbox() {
  if (chat) {
    const title = chat.post ? post(chat.post)?.title : user(chat.peer)?.name;
    if (!title) {
      chat = null;
      return inbox();
    }
    main.innerHTML =
      '<section class="chat">' +
      btn("page Inbox", icon("ArrowLeft") + " Messages") +
      "<h2>" +
      esc(title) +
      '</h2><div id="history"></div><form id="message"><input name="body" required maxlength="1400" placeholder="Write a message…" aria-label="Message"><button class="primary" aria-label="Send">' +
      icon("Send") +
      "</button></form></section>";
    bubbles();
    return;
  }
  const recent = [...s.messages].reverse();
  const ids = new Set([
    ...recent
      .filter((m) => !m.club)
      .map((m) => (m.sender === s.me ? m.recipient : m.sender)),
    ...s.people.map((u) => u.id),
  ]);
  main.innerHTML =
    '<section class="chat"><h1>Messages</h1><h3>Club rooms</h3>' +
    (s.posts
      .filter((p) => p.kind === "Clubs" && joined(p))
      .map((p) => btn("room " + p.id, icon("Users") + esc(p.title), "thread"))
      .join("") || btn("page Clubs", "Join a club to enter its chat →")) +
    "<h3>Classmates</h3>" +
    [...ids]
      .filter((id) => id !== s.me)
      .map((id) => {
        const u = user(id),
          last = recent.find(
            (m) => !m.club && (m.sender === id || m.recipient === id),
          );
        return btn(
          "dm " + id,
          avatar(u) +
            "<span>" +
            esc(u.name) +
            "<small>" +
            esc(last?.body.slice(0, 65) || "Start a conversation") +
            "</small></span>" +
            (unread(id) || icon("ChevronRight")),
          "thread",
        );
      })
      .join("") +
    "</section>";
}
const input = (label, name, type = "text", limit = 95, autocomplete = "") =>
  "<label>" +
  label +
  '<input name="' +
  name +
  '" type="' +
  type +
  '" maxlength="' +
  limit +
  (autocomplete ? '" autocomplete="' + autocomplete : "") +
  '" required></label>';
const submit = (label) =>
  '<button class="primary">' + label + "</button></form>";
function authForm(mode) {
  const joining = mode === "register";
  modal(
    joining ? "Join your college" : "Sign in",
    '<form id="' + mode + '">' +
      (joining
        ? input("College invitation code", "invite") +
          input("Name", "name", "text", 48, "name")
        : "") +
      input("Email", "email", "email", 180, "username") +
      input(
        joining ? "Password (12+ characters)" : "Password",
        "password", "password", 200, joining ? "new-password" : "current-password",
      ) +
      submit(joining ? "Join hive" : "Sign in") +
      '<div class="auth-switch">' +
      btn(joining ? "login" : "register", joining ? "Already have an account? Sign in" : "Have an invite? Join your college") +
      "</div>",
    '<div class="auth-art"><span>StuRent</span><img src="/bee.svg" alt="" width="520" height="250"></div>',
  );
  dialog.querySelector("input").focus();
}
function compose(k) {
  modal(
    createNames[k],
    '<form id="post"><input type="hidden" name="kind" value="' +
      k +
      '">' +
      input("Title", "title") +
      input("Category (e.g. Sports, Books, Scribes)", "tag", "text", 32) +
      (k === "Events"
        ? input("Starts in your local time", "start", "datetime-local")
        : "") +
      (k === "Hive"
        ? ""
        : input(
            k === "Market" ? "Price or exchange terms" : "Location",
            "place",
          )) +
      '<label>Description<textarea name="body" maxlength="1800" required></textarea></label>' +
      (k === "Hive"
        ? ""
        : '<label>Cover<select name="pic"><option value="9">Workshop</option><option value="0">Concert</option><option value="4">Football</option><option value="1">Basketball</option><option value="5">Writing</option><option value="8">Photography</option></select></label>') +
      submit("Publish"),
  );
}
let pageAnimation;
function go(k, target = null) {
  const previous = page;
  const activeTab = $("nav .active");
  const previousTab = activeTab?.getBoundingClientRect();
  const restoreTabFocus = document.activeElement === activeTab && !!activeTab;
  dialog.close();
  page = k;
  chat = target;
  query = "";
  filter = "All";
  render();
  scrollTo(0, 0);
  const nextTab = $("nav .active");
  if (restoreTabFocus) nextTab?.focus({ preventScroll: true });
  if (previous === k || matchMedia("(prefers-reduced-motion: reduce)").matches)
    return;

  const tabs = Object.keys(nav);
  const direction = tabs.includes(previous) && tabs.includes(k)
    ? Math.sign(tabs.indexOf(k) - tabs.indexOf(previous))
    : 0;
  pageAnimation?.cancel();
  pageAnimation = main.animate(
    [
      { opacity: 0, transform: `translate(${direction * 12}px, 4px)` },
      { opacity: 1, transform: "translate(0, 0)" },
    ],
    { duration: 230, easing: "cubic-bezier(.2,.75,.25,1)" },
  );
  if (previousTab && nextTab) {
    const pill = nextTab.querySelector(".tab-pill");
    const next = nextTab.getBoundingClientRect();
    pill.animate(
      [
        { transform: `translateX(${previousTab.left - next.left}px) scaleX(${previousTab.width / next.width})` },
        { transform: "none" },
      ],
      { duration: 260, easing: "cubic-bezier(.2,.75,.25,1)" },
    );
  }
}
async function act(cmd, id) {
  const n = Number(id),
    p = post(n);
  if (cmd === "close") return dialog.close();
  if (cmd === "page") return go(id);
  if (cmd === "detail") return detail(p);
  if (cmd === "create") return compose(id);
  if (cmd === "profile")
    return modal(
      user(s.me).name,
      "<p>" +
        esc(s.hive) +
        (s.demo ? " · Private demo" : "") +
        "</p>" +
        btn("page Saved", "Saved posts", "thread") +
        (s.demo
          ? btn("register", "Join your college with an invite", "thread") +
            btn("login", "Sign in", "thread")
          : "") +
        btn("logout", "Sign out", "thread"),
    );
  if (cmd === "register" || cmd === "login")
    return authForm(cmd);
  if (cmd === "demo" || cmd === "logout") {
    s = await request(cmd, {});
    localStorage.setItem("visited", "1");
    return go("Hive");
  }
  if (cmd === "alerts") {
    modal(
      "Notifications",
      s.posts
        .filter((p) => p.owner !== s.me)
        .slice(0, 15)
        .map((p) =>
          btn(
            "detail " + p.id,
            (p.created > s.seen ? "● " : "") + esc(p.title),
            "thread",
          ),
        )
        .join("") || "You’re caught up.",
    );
    s = await request("seen", {});
    header();
    return;
  }
  if (cmd === "dm") {
    s = await request("read", { peer: n });
    return go("Inbox", { peer: n });
  }
  if (cmd === "room") return go("Inbox", { post: n });
  if (cmd === "delete") {
    if (!confirm("Permanently delete this post and any associated club chat?"))
      return;
    s = await request("delete", { post: n });
    dialog.close();
    return render();
  }
  const active = !marked(p, cmd);
  s = await request("mark", { kind: cmd, post: n, active });
  render();
  if (dialog.open) detail(post(n));
  if (cmd === "save")
    notice(active ? "Saved to your account" : "Removed from saved");
}
async function perform(fn) {
  if (busy) return;
  busy = true;
  try {
    await fn();
  } catch (e) {
    if (dialog.open) $("dialog [role=alert]").textContent = e.message;
    else notice(e.message);
  } finally {
    busy = false;
  }
}
document.onclick = (e) => {
  const el = e.target.closest("[data-do]");
  if (el) perform(() => act(...el.dataset.do.split(" ")));
};
document.onsubmit = (e) => {
  e.preventDefault();
  const f = e.target,
    b = Object.fromEntries(new FormData(f));
  perform(async () => {
    if (f.id === "login" || f.id === "register") {
      const button = f.querySelector("button");
      const label = button.textContent;
      dialog.querySelector('[role="alert"]').textContent = "";
      button.disabled = true;
      button.textContent = f.id === "login" ? "Signing in…" : "Joining your hive…";
      try {
        s = await request(f.id, b);
        go("Hive");
      } finally {
        button.disabled = false;
        button.textContent = label;
      }
      return;
    }
    if (f.id === "message") {
      s = await request("message", { ...chat, ...b });
      f.reset();
      bubbles();
      $("#history").scrollTop = $("#history").scrollHeight;
      return;
    }
    if (b.start) b.start = new Date(b.start).toISOString();
    if (b.pic) b.pic = Number(b.pic);
    s = await request(f.id, b);
    go(f.id === "post" ? b.kind : "Hive");
  });
};
async function start() {
  const signal = AbortSignal.timeout(12000);
  s = await request("state", undefined, signal);
  if (!s.me && !localStorage.getItem("visited")) {
    try {
      s = await request("demo", {}, signal);
    } catch {
      notice("Sign in with your college account");
    }
  }
  render();
}
start().catch(() => {
  $(".startup-progress").hidden = true;
  $(".startup-status").textContent = "We couldn’t open your hive. Check your connection and try again.";
  $(".startup-retry").hidden = false;
});
setInterval(async () => {
  if (document.hidden || busy || !s.me) return;
  const prev = s;
  try {
    const next = await request();
    if (busy || prev !== s) return;
    if (next.me !== s.me) {
      s = next;
      go("Hive");
      return;
    }
    s = next;
    if (
      !dialog.open &&
      page !== "Inbox" &&
      next.posts.map((p) => p.id).join() !== prev.posts.map((p) => p.id).join()
    )
      render();
    else if (
      unread() !==
        prev.messages.filter((m) => m.recipient === prev.me && !m.seen)
          .length ||
      next.posts.length !== prev.posts.length
    )
      header();
    if (page === "Inbox" && !dialog.open) {
      if (!chat || (chat.post && !post(chat.post))) inbox();
      else if (next.messages.length !== prev.messages.length) {
        bubbles();
        if (chat.peer && unread(chat.peer)) await request("read", chat);
      }
    }
  } catch {
    notice("Reconnecting…");
  }
}, 5000);
