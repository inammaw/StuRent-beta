<script lang="ts">
  import { onMount } from "svelte";
  import type { SupabaseClient } from "@supabase/supabase-js";
  import type { State } from "./project";
  import { ShieldCheck, Ticket, RefreshCw, Copy } from "@lucide/svelte";
  let {
    client,
    state: campus,
    refresh,
  }: {
    client: SupabaseClient;
    state: State;
    refresh: () => Promise<void>;
  } = $props();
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
  async function execute(op = "overview", subject?: string) {
    if (working || !campus.admin) return;
    if (subject && !confirm(op + " this entry? This action will be logged."))
      return;
    working = true;
    error = "";
    try {
      if (op !== "overview") {
        const result = await client.rpc("admin_op", {
          op,
          subject: subject || null,
        });
        if (result.error) throw result.error;
        if (op === "Invite") {
          invitation = result.data.code;
          copied = false;
        }
        await refresh();
      }
      const result = await client.rpc("admin_op", { op: "overview" });
      if (result.error) throw result.error;
      overview = result.data;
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
    {#each ["Reports", "Students", "Content", "Invites", "Activity log"] as v}
      <button
        class={view === v ? "primary" : "soft"}
        aria-pressed={view === v}
        onclick={() => {
          view = v;
          query = "";
        }}
      >
        {v}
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
    {#if view === "Reports"}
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
          </div>
          <button
            class="soft"
            disabled={working}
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
        Share it privately.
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
