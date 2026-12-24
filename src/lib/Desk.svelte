<script lang="ts">
  import { boards, tools, attendance, gpa, ended, type Entry } from "./desk";
  import type { Post, State } from "./project";
  import {
    Search,
    Plus,
    ChevronRight,
    ArrowLeft,
    Trash2,
    BookOpen,
    Compass,
  } from "@lucide/svelte";
  let {
    campus,
    tab = $bindable(),
    posts,
    open,
    profile,
    create,
    entries,
    save,
    remove,
    problem,
    working,
    retry,
  }: {
    campus: State;
    tab: string;
    posts: Post[];
    open: (p: Post) => void;
    profile: (s: string) => void;
    create: (s: string) => void;
    entries: Entry[];
    save: (r: Entry) => Promise<boolean>;
    remove: (r: Entry) => void;
    problem: string;
    working: boolean;
    retry: () => void;
  } = $props();
  let q = $state(""),
    past = $state(false),
    term = $state("1"),
    error = $state("");
  const days = [
    "Sunday",
    "Monday",
    "Tuesday",
    "Wednesday",
    "Thursday",
    "Friday",
    "Saturday",
  ];
  let mine = $derived(
    entries
      .filter((r) => r.section === tab)
      .sort((a, b) =>
        (a.data.date || a.data.day + a.data.time || a.label).localeCompare(
          b.data.date || b.data.day + b.data.time || b.label,
        ),
      ),
  );
  let needle = $derived(q.trim().toLowerCase().replace(/^[@#]/, ""));
  function match(...values: unknown[]) {
    return values.join(" ").toLowerCase().includes(needle);
  }
  let results = $derived(
    posts.filter(
      (p) =>
        (!tab || (p.info?.board === tab && (past || !ended(p.info)))) &&
        match(
          p.title,
          p.body,
          p.place,
          p.tag,
          p.info?.subject,
          p.info?.board,
          p.info?.location,
          p.info?.skills,
        ),
    ),
  );
  let people = $derived(
    !tab && needle
      ? campus.people.filter((p) =>
          match(
            p.name,
            p.username,
            p.details?.department,
            p.details?.interests,
            p.details?.skills,
          ),
        )
      : [],
  );
  function change(t: string) {
    tab = t;
    q = "";
    past = false;
    error = "";
    window.scrollTo(0, 0);
  }
  async function add(form: HTMLFormElement) {
    error = "";
    const data = Object.fromEntries(new FormData(form)) as Record<
      string,
      string
    >;
    const label = data.label.trim();
    delete data.label;
    if (!label) {
      error = "Enter a name.";
      return;
    }
    if (tab === "Attendance" && Number(data.attended) > Number(data.total)) {
      error = "Attended classes cannot exceed the total.";
      return;
    }
    if (tab === "Timetable" && data.time >= data.end) {
      error = "The end time must be after the start.";
      return;
    }
    if (await save({ id: crypto.randomUUID(), section: tab, label, data })) {
      form.reset();
    }
  }
  function mark(r: Entry, present: boolean) {
    save({
      ...r,
      data: {
        ...r.data,
        attended: String(+r.data.attended + Number(present)),
        total: String(+r.data.total + 1),
      },
    });
  }
</script>

<section class="desk">
  {#if tab}<button onclick={() => change("")}>
      <ArrowLeft /> Campus desk
    </button>{/if}
  <h1>{tab || "Campus desk"}</h1>
  {#if problem}<p role="alert">
      {problem} <button onclick={retry}>Retry</button>
    </p>{/if}
  {#if !tools.includes(tab)}
    <div class="desk-search">
      <Search /><input
        type="search"
        aria-label="Search campus"
        placeholder={tab
          ? "Search " + tab
          : "Search people, clubs, events, posts and listings"}
        bind:value={q}
      />
    </div>
    {#if !tab && !needle}
      <h2><BookOpen /> Academic hub</h2>
      <div class="desk-grid">
        {#each tools as t, i}<button onclick={() => change(t)}>
            <span>
              {t}<small>
                {[
                  "Weekly class schedule",
                  "Assignments and exams",
                  "Track your attendance",
                  "SGPA and CGPA",
                  "Saved campus searches",
                  "Starred messages",
                ][i]}
              </small>
            </span><ChevronRight />
          </button>{/each}
      </div>
      <h2><Compass /> Campus boards</h2>
      <div class="desk-grid boards">
        {#each boards as b}<button onclick={() => change(b)}>
            <span>
              {b}<small>
                {posts.filter((p) => p.info?.board === b && !ended(p.info))
                  .length} open
              </small>
            </span><ChevronRight />
          </button>{/each}
      </div>
    {:else}
      {#if tab}<div class="row">
          <button class="primary" onclick={() => create(tab)}>
            <Plus />Post here
          </button><button aria-pressed={past} onclick={() => (past = !past)}>
            {past ? "Open only" : "Include closed"}
          </button>
        </div>
      {:else if q.length <= 120}<button
          disabled={working ||
            entries.some((e) => e.section === "Searches" && e.label === q)}
          onclick={() =>
            save({
              id: crypto.randomUUID(),
              label: q,
              section: "Searches",
              data: {},
            })}
        >
          Save search
        </button>{/if}
      {#each people as u}<button class="desk-row" onclick={() => profile(u.id)}>
          {u.name}<small>{u.username ? "@" + u.username : "Student"}</small>
        </button>{/each}
      {#each results as p}<button class="desk-row" onclick={() => open(p)}>
          <span>
            <small>
              {p.info?.board || p.kind} · {p.tag}
              {p.info?.board && ended(p.info) ? "· Closed" : ""}
            </small>{p.title}<small>
              {[p.info?.location, p.info?.skills, p.info?.subject, p.info?.due]
                .filter(Boolean)
                .join(" · ")}
            </small>
          </span><ChevronRight />
        </button>
      {:else}{#if !people.length}<p>
            {q
              ? "No matches. Try a different search."
              : "Nothing here yet. Start the board with a post."}
          </p>{/if}{/each}
    {/if}
  {:else}
    <p>
      Private to you · {campus.demo ? "Test session" : "Synced to your account"}
    </p>
    {#if tab === "Grades"}<div class="row">
        <strong>
          CGPA {gpa(mine)} · SGPA {gpa(
            mine.filter((r) => r.data.term === term),
          )}
        </strong><select aria-label="Semester" bind:value={term}>
          {#each [1, 2, 3, 4, 5, 6, 7, 8] as n}<option value={String(n)}>
              Semester {n}
            </option>{/each}
        </select>
      </div>
      <small>Credit-weighted estimate on a 10-point scale.</small>{/if}
    {#if tab === "Stars"}<p>
        Star a message from a conversation to keep its text here.
      </p>
    {:else if tab === "Searches"}<p>
        Save a search from Campus desk to run it again.
      </p>
    {:else}
      {#key tab}
        <form
          class="desk-form"
          onsubmit={(e) => {
            e.preventDefault();
            add(e.currentTarget);
          }}
        >
          <label>
            {tab === "Tasks" ? "Task" : "Subject"}<input
              name="label"
              required
              maxlength="100"
            />
          </label>
          {#if tab === "Timetable"}
            <label>
              Day<select name="day">
                {#each days as day, i}<option value={i}>{day}</option>{/each}
              </select>
            </label>
            <label>
              Starts<input type="time" required name="time" />
            </label><label>
              Ends<input type="time" required name="end" />
            </label><label>Room<input name="room" maxlength="50" /></label>
          {:else if tab === "Tasks"}<label>
              Due date<input type="date" name="date" required />
            </label><label>
              Type<select name="type">
                <option>Assignment</option><option>Exam</option><option>
                  Project
                </option><option>Personal</option>
              </select>
            </label>
          {:else if tab === "Attendance"}<label>
              Attended<input
                type="number"
                name="attended"
                min="0"
                max="10000"
                required
                value="0"
              />
            </label><label>
              Total classes<input
                type="number"
                name="total"
                min="0"
                max="10000"
                required
                value="0"
              />
            </label><label>
              Target %<input
                type="number"
                min="1"
                max="100"
                name="target"
                required
                value="75"
              />
            </label>
          {:else}<input type="hidden" name="term" value={term} /><label>
              Credits<input
                name="credits"
                type="number"
                required
                min=".5"
                max="40"
                step=".5"
              />
            </label><label>
              Grade points<input
                type="number"
                name="points"
                min="0"
                max="10"
                required
                step=".01"
              />
            </label>{/if}
          <button class="primary" disabled={working}><Plus />Add entry</button>
        </form>
      {/key}
    {/if}
    {#if error}<p role="alert">{error}</p>{/if}
    {#each mine as r (r.id)}
      {const d = $derived(r.data)}
      <div class="desk-row">
        <span>
          {r.label}
          {#if tab === "Timetable"}<small>
              {days[+d.day]} · {d.time} – {d.end} · {d.room}
            </small>
          {:else if tab === "Attendance"}<small>
              {d.attended}/{d.total} · Target {d.target}% · {attendance(
                +d.attended,
                +d.total,
                +d.target,
              )}
            </small>
          {:else if tab === "Grades"}<small>
              S{d.term} · {d.credits} credits · {d.points} points
            </small>
          {:else if tab === "Tasks"}<small>{d.type} · {d.date}</small>
          {:else if tab === "Stars"}<small>{d.text}</small>{/if}
        </span>
        <div class="rail">
          {#if tab === "Attendance"}<button
              class="soft"
              disabled={working}
              onclick={() => mark(r, true)}
            >
              Present
            </button><button disabled={working} onclick={() => mark(r, false)}>
              Absent
            </button>
          {:else if tab === "Tasks"}<button
              class="soft"
              disabled={working}
              onclick={() =>
                save({ ...r, data: { ...d, done: d.done ? "" : "yes" } })}
            >
              {d.done ? "Completed ✓" : "Mark done"}
            </button>
          {:else if tab === "Searches"}<button
              onclick={() => {
                change("");
                q = r.label;
              }}
            >
              Search
            </button>{/if}
          <button
            aria-label={"Delete " + r.label}
            disabled={working}
            onclick={() => {
              if (confirm("Remove this entry?")) remove(r);
            }}
          >
            <Trash2 />
          </button>
        </div>
      </div>
    {/each}
  {/if}
</section>
