<script lang="ts">
  import { onMount } from "svelte";
  import type { SupabaseClient } from "@supabase/supabase-js";
  import type { State } from "./project";
  import { ShieldCheck, Ticket, RefreshCw, Copy } from "@lucide/svelte";
  let {
    client,
    state: campus,
    openPost,
    refresh,
  }: {
    client: SupabaseClient;
    state: State;
    openPost: (p: State["posts"][number]) => void;
    refresh: () => Promise<void>;
  } = $props();
  type Application = {
    id: string;
    name: string;
    roll: string;
    username: string;
    year: number;
    semester: number;
    department: string;
    submitted: string;
    invited: boolean;
  };
  let queue = $state<Application[]>([]),
    selected = $state(""),
    photo = $state("");
  async function review(
    op: "photo" | "approve" | "reject",
    entry: Application,
  ) {
    if (working) return;
    if (
      op !== "photo" &&
      !confirm(
        (op === "approve" ? "Approve " : "Reject ") +
          entry.name +
          "? The ID photo will be removed.",
      )
    )
      return;
    working = true;
    error = "";
    try {
      const res = await client.rpc("student_review", {
        op,
        payload: { id: entry.id },
      });
      if (res.error) throw res.error;
      if (op === "photo") {
        selected = entry.id;
        photo = res.data;
        return;
      }
      selected = "";
      photo = "";
      queue = queue.filter((x) => x.id !== entry.id);
      await refresh();
    } catch {
      error = "Could not review this application. Refresh to check its status.";
    } finally {
      working = false;
    }
  }
  type Report = {
    id: string;
    actor: string;
    target?: string;
    post?: string;
    body: string;
    resolved_at?: string;
    created_at: string;
  };
  type Overview = {
    reports: Report[];
    hidden: { title: string; id: string }[];
    invites: number;
    audit: {
      actor: string;
      action: string;
      subject?: string;
      logged_at: string;
    }[];
  };
  let overview = $state<Overview>(),
    view = $state("Reports"),
    query = $state(""),
    invitation = $state(""),
    error = $state(""),
    working = $state(false),
    copied = $state(false);
  const display = (id?: string) =>
    campus.people.find((p) => p.id === id)?.name || "Former student";
  const stamp = (at: string) =>
    new Date(at).toLocaleString("en-IN", {
      dateStyle: "medium",
      timeStyle: "short",
    });
  const match = (s: string) =>
    s.toLowerCase().includes(query.trim().toLowerCase());
  let content = $derived(campus.posts.filter((p) => !p.privateGroup));
  async function graduation(id: string, restore: boolean) {
    if (
      working ||
      !confirm(
        (restore
          ? "Restore student status for "
          : "Confirm graduation this year for ") +
          display(id) +
          "? This changes their badge and keeps campus access.",
      )
    )
      return;
    working = true;
    error = "";
    try {
      const result = await client.rpc("community_action", {
        op: restore ? "restore" : "graduate",
        subject: id,
      });
      if (result.error) throw result.error;
      await refresh();
    } catch {
      error = "Unable to change graduation status.";
    } finally {
      working = false;
    }
  }
  let notes = $state<Record<string, string>>({});
  async function execute(op = "overview", subject?: string) {
    if (working || !campus.admin) return;
    if (subject && !confirm(op + " this entry? This action will be logged."))
      return;
    working = true;
    error = "";
    try {
      if (op !== "overview") {
        const result =
          subject && (op === "Resolve" || op === "Reopen")
            ? await client.rpc("report_decision", {
                operation: op,
                report_id: subject,
                reason: notes[subject]?.trim(),
              })
            : await client.rpc("admin_op", {
                op,
                subject: subject || null,
              });
        if (result.error) throw result.error;
        if (subject) delete notes[subject];
        if (op === "Invite") {
          invitation = result.data.code;
          copied = false;
        }
        await refresh();
      }
      const result = await client.rpc("admin_op", { op: "overview" });
      if (result.error) throw result.error;
      overview = result.data;
      const requests = await client.rpc("student_review", { op: "queue" });
      if (requests.error) throw requests.error;
      queue = requests.data;
      selected = "";
      photo = "";
    } catch {
      error =
        "Could not complete the action. Refresh to verify access and status.";
    } finally {
      working = false;
    }
  }
  onMount(() => {
    void execute();
  });
</script>

<section class="adminspace">
  <div class="row">
    <div>
      <small><ShieldCheck size={18} /> {campus.hive}</small>
      <h1>Campus admin</h1>
    </div>
    <button class="soft" disabled={working} onclick={() => execute()}>
      <RefreshCw size={16} />Refresh
    </button>
  </div>
  <div class="metrics">
    {#each [["Students", campus.people.length], ["Campus posts", content.length], ["Open reports", overview?.reports.filter((r) => !r.resolved_at).length ?? "…"], ["Active invites", overview?.invites ?? "…"]] as item}
      <div>
        <small>{item[0]}</small>
        <h2>{item[1]}</h2>
      </div>{/each}
  </div>
  <div class="rail">
    {#each ["Insights", "Applications", "Reports", "Students", "Content", "Invites", "Activity log"] as v}
      <button
        class={view === v ? "primary" : "soft"}
        aria-pressed={view === v}
        onclick={() => {
          selected = "";
          photo = "";
          view = v;
          query = "";
        }}
      >
        {v}{v === "Applications" ? " (" + queue.length + ")" : ""}
      </button>{/each}
  </div>
  {#if error}<p role="alert">{error}</p>{/if}
  {#if overview}
    {#if view === "Students" || view === "Content"}<input
        type="search"
        aria-label="Search records"
        placeholder="Search {view.toLowerCase()}"
        bind:value={query}
      />{/if}
    {#if view === "Insights"}
      <h2>Campus activity</h2>
      <p>Based on the visible campus content. Counts exclude private groups.</p>
      {#each ["Hive", "Events", "Clubs", "Market"] as kind}
        {const items = $derived(content.filter((p) => p.kind === kind))}
        <div class="desk-row">
          <strong>{kind}</strong>{items.length} total · {items.filter(
            (p) => Date.now() - p.created < 7 * 86400000,
          ).length} in the last week
        </div>
      {/each}
      <h2>Event registrations</h2>
      {#each content.filter((p) => p.kind === "Events") as event}
        <button class="desk-row" onclick={() => openPost(event)}>
          {event.title}<span>
            {campus.marks.filter(
              (m) => m.post === event.id && m.kind === "going",
            ).length} going
          </span>
        </button>{:else}<p>No events yet.</p>{/each}
      <h2>Club membership</h2>
      {#each content.filter((p) => p.kind === "Clubs") as club}
        <button class="desk-row" onclick={() => openPost(club)}>
          {club.title}<span>
            {1 +
              campus.marks.filter(
                (m) => m.post === club.id && m.kind === "join",
              ).length} members
          </span>
        </button>{:else}<p>No clubs yet.</p>{/each}
    {:else if view === "Applications"}
      <h2>Student applications</h2>
      {#each queue as entry (entry.id)}
        <article class="application">
          <div>
            <small>
              {stamp(entry.submitted)} · {entry.invited
                ? "Invite used"
                : "Open registration"}
            </small>
            <h3>{entry.name} · @{entry.username}</h3>
            <p>Roll number {entry.roll} · {entry.department}</p>
            <p>Year {entry.year} · Semester {entry.semester}</p>
          </div>
          {#if selected === entry.id && photo}
            <img
              src={"data:image/webp;base64," + photo}
              alt="Student ID for {entry.name}"
            />
            <div class="rail">
              <button
                class="primary"
                disabled={working}
                onclick={() => review("approve", entry)}
              >
                Approve
              </button>
              <button
                class="soft"
                disabled={working}
                onclick={() => review("reject", entry)}
              >
                Reject
              </button>
              <button
                disabled={working}
                onclick={() => {
                  selected = "";
                  photo = "";
                }}
              >
                Hide ID
              </button>
            </div>
          {:else}
            <button
              class="soft"
              disabled={working}
              onclick={() => review("photo", entry)}
            >
              Review ID
            </button>
          {/if}
        </article>
      {:else}<p>No applications awaiting review.</p>{/each}
    {:else if view === "Reports"}
      {#each overview.reports as r}
        <article>
          <div>
            <small>
              {display(r.actor)} · {stamp(r.created_at)} · {r.resolved_at
                ? "Resolved"
                : "Open"}
            </small>
            <h3>
              {r.target
                ? display(r.target)
                : content.find((p) => p.id === r.post)?.title ||
                  "Reported content"}
            </h3>
            <p>{r.body}</p>
            {const linked = $derived(content.find((p) => p.id === r.post))}
            {#if linked}<button class="soft" onclick={() => openPost(linked)}>
                View reported post
              </button>{/if}
            {#each overview.audit.filter((log) => log.subject === r.id) as log}
              <small>
                {stamp(log.logged_at)} · {display(log.actor)} · {log.action}
              </small>
            {/each}
            <label>
              Decision note · admins only<input
                maxlength="240"
                bind:value={notes[r.id]}
                placeholder="Explain this decision"
              />
            </label>
          </div>
          <button
            class="soft"
            disabled={working || !notes[r.id]?.trim()}
            onclick={() => execute(r.resolved_at ? "Reopen" : "Resolve", r.id)}
          >
            {r.resolved_at ? "Reopen" : "Resolve"}
          </button>
        </article>
      {:else}<p>No reports to review.</p>{/each}
    {:else if view === "Students"}
      {#each campus.people.filter((p) => match(p.name)) as p}
        <article>
          <div>
            <strong>{p.name}</strong><small>
              {p.id === campus.me
                ? "Administrator"
                : p.official
                  ? "Official publisher"
                  : "Student"} · {p.id.slice(0, 8)}
            </small>
          </div>
          {#if p.id !== campus.me && (p.alumni_year || (p.details?.year === "4" && p.details?.semester === "8"))}
            <button
              class="soft"
              disabled={working}
              onclick={() => graduation(p.id, !!p.alumni_year)}
            >
              {p.alumni_year ? "Restore student status" : "Confirm graduation"}
            </button>{/if}
          {#if p.id !== campus.me}<button
              class="soft"
              disabled={working}
              onclick={() => execute(p.official ? "Unverify" : "Verify", p.id)}
            >
              {p.official ? "Revoke official status" : "Verify publisher"}
            </button>{/if}
        </article>
      {:else}<p>No students found.</p>{/each}
    {:else if view === "Content"}
      {#each overview.hidden.filter((p) => match(p.title)) as p}
        <article>
          <div><small>Hidden</small>{p.title}</div>
          <button
            class="soft"
            disabled={working}
            onclick={() => execute("Restore", p.id)}
          >
            Restore
          </button>
        </article>{/each}
      {#each content.filter( (p) => match(p.title + " " + display(p.owner)) ) as p}
        <article>
          <div>
            <small>{p.kind} · {display(p.owner)}</small><strong>
              {p.title}
            </strong>
            <p>{p.body}</p>
          </div>
          <button
            class="soft"
            disabled={working}
            onclick={() => execute("Hide", p.id)}
          >
            Hide
          </button>
        </article>{/each}
    {:else if view === "Invites"}
      <h2>Invite a student</h2>
      <p>
        Each code works once for a verified email and expires in seven days.
        Share it privately. All applicants still need approval.
      </p>
      <button
        class="primary"
        disabled={working}
        onclick={() => execute("Invite")}
      >
        <Ticket />Generate invite
      </button>
      {#if invitation}<article>
          <code>{invitation}</code><button
            class="soft"
            onclick={async () => {
              try {
                await navigator.clipboard.writeText(invitation);
                copied = true;
              } catch {
                error = "Select and copy the code manually.";
              }
            }}
          >
            <Copy />{copied ? "Copied" : "Copy"}
          </button>
        </article>{/if}
    {:else}
      {#each overview.audit as log}<article>
          <div>
            <small>{stamp(log.logged_at)} · {display(log.actor)}</small><strong>
              {log.action}
            </strong>
            {log.subject || ""}
          </div>
        </article>{:else}<p>No recent actions.</p>{/each}
    {/if}
  {:else if working}<p>Loading campus records…</p>{/if}
</section>

<style>
  .adminspace article.application {
    flex-wrap: wrap;
    overflow-wrap: anywhere;
  }
  .application img {
    display: block;
    flex: 1 0 100%;
    width: 100%;
    max-height: 70vh;
    object-fit: contain;
    background: var(--tint, #f7f5ef);
    border-radius: 16px;
  }
</style>
