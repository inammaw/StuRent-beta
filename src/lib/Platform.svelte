<script lang="ts">
  import { onMount } from "svelte";
  import {
    ArrowLeft,
    Plus,
    Building2,
    CalendarDays,
    ShieldCheck,
    Search,
    RefreshCw,
    ChevronRight,
    Check,
    Clock,
    Users,
  } from "@lucide/svelte";
  import type { SupabaseClient } from "@supabase/supabase-js";
  import { safeLink } from "./desk";
  let { client, back }: { client: SupabaseClient; back: () => void } = $props();
  type Base = { id: string; name: string; city: string; website: string };
  type College = Base & {
    students: number;
    pending: number;
    status: string;
    admin?: string;
    email?: string;
    adminId?: string;
    until?: string;
    reserved?: string;
    expires?: string;
  };
  type RequestRow = Base & { submitted: string; contact: string };
  type Candidate = { id: string; display_name: string; username?: string };
  type Overview = {
    colleges: College[];
    requests: RequestRow[];
    audit: {
      name: string;
      detail?: string;
      logged_at: string;
      action: string;
    }[];
  };
  let data = $state<Overview>(),
    tab = $state("Colleges"),
    selected = $state(""),
    review = $state<RequestRow>(),
    query = $state(""),
    busy = $state(false),
    issue = $state(""),
    notice = $state("");
  let candidates = $state<Candidate[]>([]),
    search = $state(""),
    nominee = $state(""),
    mail = $state("");
  let current = $derived(data?.colleges.find((c) => c.id === selected));
  let expiring = $derived(
    data?.colleges.filter(
      (c) => !c.until || Date.parse(c.until) - Date.now() < 30 * 86400000,
    ) || [],
  );
  const date = (s: string) =>
    new Date(s).toLocaleDateString("en-IN", {
      day: "numeric",
      month: "short",
      year: "numeric",
    });
  function reset(next: string, id = "", request?: RequestRow) {
    selected = id;
    tab = next;
    review = request;
    notice = issue = search = mail = nominee = query = "";
    candidates = [];
    window.scrollTo(0, 0);
  }
  async function call(op: string, args: Record<string, string> = {}) {
    const { data: result, error } = await client.rpc("college_control", {
      op,
      args,
    });
    if (error)
      throw Error(
        error.code === "23505"
          ? "This campus or nominee is already registered. Check the existing list."
          : error.code === "P0001"
            ? error.message
            : "Could not complete the request. Check your connection and access.",
      );
    return result;
  }
  async function load() {
    if (busy) return;
    busy = true;
    issue = notice = "";
    try {
      data = await call("overview");
    } catch (e) {
      issue = (e as Error).message;
    } finally {
      busy = false;
    }
  }
  onMount(() => {
    void load();
  });
  async function find() {
    if (busy || !current) return;
    busy = true;
    issue = notice = "";
    candidates = [];
    nominee = "";
    try {
      candidates = await call("candidates", {
        college: current.id,
        search: search.trim(),
      });
      if (!candidates.length) issue = "No members found in this college.";
    } catch (e) {
      issue = (e as Error).message;
    } finally {
      busy = false;
    }
  }
  async function apply(
    op: string,
    args: Record<string, string>,
    confirmText: string,
    success: string,
  ) {
    if (busy || !confirm(confirmText)) return;
    busy = true;
    issue = notice = "";
    try {
      const saved = await call(op, args);
      reset(op === "decline" ? "Requests" : "Colleges", saved.id || "");
      notice = success;
      try {
        data = await call("overview");
      } catch {
        data = undefined;
        issue = "Saved. Refresh to reload the current details.";
      }
    } catch (e) {
      issue = (e as Error).message;
    } finally {
      busy = false;
      window.scrollTo(0, 0);
    }
  }
  function details(form: HTMLFormElement) {
    const fields = Object.fromEntries(new FormData(form)) as Record<
      string,
      string
    >;
    const op = review ? "approve" : current ? "edit" : "create";
    if (review) fields.request = review.id;
    if (current) fields.college = current.id;
    void apply(
      op,
      fields,
      (current ? "Update " : "Create ") +
        fields.name +
        " in " +
        fields.city +
        "?",
      current
        ? "College details saved."
        : "College created. Assign its first administrator below.",
    );
  }
</script>

<main class="platform">
  <div class="row">
    <button disabled={busy} onclick={back}>
      <ArrowLeft />Back to CamBuzz
    </button><button
      aria-label="Refresh colleges"
      disabled={busy}
      onclick={load}
    >
      <RefreshCw /> Refresh
    </button>
  </div>
  <section class="control">
    <div>
      <small><ShieldCheck /> Main administrator</small>
      <h1>College management</h1>
      <p>Manage campus access, requests and annual appointments.</p>
    </div>
    <button
      class="primary"
      disabled={busy}
      onclick={() => reset("Add college")}
    >
      <Plus />Add college
    </button>
  </section>
  {#if data}
    <div class="tabs">
      {#each [["Colleges", data.colleges.length], ["Requests", data.requests.length], ["Term review", expiring.length], ["Activity", data.audit.length]] as t}
        <button
          disabled={busy}
          class={tab === t[0] ? "primary" : "soft"}
          onclick={() => reset(String(t[0]))}
        >
          {t[0]} <b>{t[1]}</b>
        </button>
      {/each}
    </div>
  {/if}
  {#if notice}<p class="msg" role="status"><Check />{notice}</p>{/if}
  {#if issue}<p class="msg" role="alert">{issue}</p>{/if}
  {#if busy}<small role="status">Updating colleges…</small>{/if}
  {#if data}
    {#if tab === "Add college" || tab === "Edit" || tab === "Review"}
      {const base = $derived(review || current)}
      <section class="panel">
        <h2>
          {review
            ? "Review college request"
            : current
              ? "Edit college"
              : "New college"}
        </h2>
        {#if review}<p>
            Submitted by {review.contact} · {date(review.submitted)}
          </p>
          <p>
            Confirm the institution independently. Approval creates the college
            and gives the requester no administrative rights.
          </p>{/if}
        {#key base?.id}
          <form
            onsubmit={(e) => {
              e.preventDefault();
              details(e.currentTarget);
            }}
          >
            <label>
              Official college name<input
                required
                name="name"
                value={base?.name || ""}
                minlength="3"
                maxlength="140"
              />
            </label>
            <label>
              City or campus<input
                name="city"
                required={!current}
                value={base?.city || ""}
                minlength="2"
                maxlength="80"
              />
            </label>
            <label>
              Official website<input
                name="website"
                type="url"
                pattern="https://.+"
                placeholder="https://"
                value={base?.website || ""}
                maxlength="240"
              />
            </label>
            <div class="tabs">
              <button class="primary" disabled={busy}>
                {review
                  ? "Approve and create"
                  : current
                    ? "Save changes"
                    : "Create college"}
              </button>
              <button
                type="button"
                disabled={busy}
                onclick={() =>
                  reset(review ? "Requests" : "Colleges", selected)}
              >
                Cancel
              </button>
            </div>
          </form>
        {/key}
      </section>
    {:else if tab === "Requests"}
      {#each data.requests as r}
        <section class="panel">
          <small>{date(r.submitted)} · {r.city}</small>
          <h2>{r.name}</h2>
          <p>{r.website} · {r.contact}</p>
          <div class="tabs">
            <button
              class="primary"
              disabled={busy}
              onclick={() => reset("Review", "", r)}
            >
              Review request
            </button><button
              disabled={busy}
              onclick={() =>
                apply(
                  "decline",
                  { request: r.id },
                  "Decline " + r.name + "?",
                  "Request declined.",
                )}
            >
              Decline
            </button>
          </div>
        </section>
      {:else}<p class="panel">No college requests awaiting review.</p>{/each}
    {:else if tab === "Activity"}
      {#each data.audit as item}<div class="panel">
          <small>
            {new Date(item.logged_at).toLocaleString("en-IN")} · {item.name ||
              "College request"}
          </small><strong>{item.action}</strong>{item.detail || ""}
        </div>{:else}<p>No changes yet.</p>{/each}
    {:else if current}
      {const c = $derived(current)}
      <button disabled={busy} onclick={() => reset("Colleges")}>
        <ArrowLeft />All colleges
      </button>
      <div class="split">
        <div>
          <section class="panel">
            <small><Building2 />{c.city || "Campus"} · {c.status}</small>
            <h2>{c.name}</h2>
            {#if safeLink(c.website)}<a
                href={safeLink(c.website)}
                rel="noopener noreferrer"
                target="_blank"
              >
                {c.website}
              </a>{/if}
            <p>{c.students} members · {c.pending} pending applications</p>
            <button
              class="soft"
              disabled={busy}
              onclick={() => reset("Edit", c.id)}
            >
              Edit details
            </button>
          </section>
          <section class="panel">
            <h3>Campus access</h3>
            <p>
              {c.status === "suspended"
                ? "Suspended. Members cannot access the campus."
                : c.status === "paused"
                  ? "New registrations paused. Existing members retain access."
                  : c.adminId
                    ? "Open for student registration."
                    : "Waiting for an active administrator. Registration is hidden."}
            </p>
            <div class="tabs">
              {#each [["open", "Open campus"], ["paused", "Pause admissions"], ["suspended", "Suspend campus"]] as action}
                {#if c.status !== action[0]}<button
                    class="soft"
                    disabled={busy}
                    onclick={() =>
                      apply(
                        action[0],
                        { college: c.id },
                        action[1] +
                          " for " +
                          c.name +
                          "? " +
                          (action[0] === "suspended"
                            ? "All members will lose online campus access until restored."
                            : ""),
                        "Campus access updated.",
                      )}
                  >
                    {action[1]}
                  </button>{/if}
              {/each}
            </div>
          </section>
        </div>
        <div>
          <section class="panel">
            <small><CalendarDays /> Annual leadership</small>
            {#if c.adminId && c.until}
              <h2>{c.admin}</h2>
              <p>{c.email}</p>
              <strong>Term ends {date(c.until)}</strong>
              <div class="tabs">
                <button
                  class="soft"
                  disabled={busy}
                  onclick={() =>
                    apply(
                      "appoint",
                      { college: c.id, student: c.adminId! },
                      "Start a new one-year term today for " +
                        c.email +
                        "? This cancels any reservation.",
                      "Term renewed for one year.",
                    )}
                >
                  Renew for one year
                </button>
                <button
                  disabled={busy}
                  onclick={() =>
                    apply(
                      "revoke",
                      { college: c.id, student: c.adminId! },
                      "Revoke campus admin privileges and cancel pending handovers at " +
                        c.name +
                        "? Admissions will stop.",
                      "Administrator removed.",
                    )}
                >
                  Revoke access
                </button>
              </div>
            {:else}<h2>Administrator needed</h2>{/if}
            {#if c.reserved && c.expires}<p class="msg">
                Reserved for {c.reserved} until {date(c.expires)}
              </p>
              <button
                disabled={busy}
                onclick={() =>
                  apply(
                    "cancel",
                    { college: c.id },
                    "Cancel this reservation?",
                    "Reservation cancelled.",
                  )}
              >
                Cancel reservation
              </button>{/if}
          </section>
          <section class="panel">
            <h3>Choose a campus administrator</h3>
            <p>
              An appointment runs for one year. A new administrator replaces the
              current one immediately upon activation.
            </p>
            <form
              onsubmit={(e) => {
                e.preventDefault();
                find();
              }}
            >
              <label>
                Find an existing member<input
                  bind:value={search}
                  placeholder="Name or username"
                  maxlength="60"
                />
              </label>
              <button class="soft" disabled={busy}>
                <Search />Find members
              </button>
            </form>
            {#if candidates.length}<label>
                Member<select bind:value={nominee}>
                  <option value="">
                    Select a member
                  </option>{#each candidates as person}<option
                      value={person.id}
                    >
                      {person.display_name}
                      {person.username
                        ? "@" + person.username
                        : person.id.slice(0, 8)}
                    </option>{/each}
                </select>
              </label>
              <button
                class="primary"
                disabled={busy || !nominee}
                onclick={() =>
                  apply(
                    "appoint",
                    { college: c.id, student: nominee },
                    "Appoint " +
                      candidates.find((p) => p.id === nominee)?.display_name +
                      " at " +
                      c.name +
                      " for one year?",
                    "Administrator appointed.",
                  )}
              >
                Appoint now
              </button>{/if}
            <hr />
            <form
              onsubmit={(e) => {
                e.preventDefault();
                apply(
                  "reserve",
                  { college: c.id, email: mail.trim() },
                  "Reserve the administrator role at " +
                    c.name +
                    " for " +
                    mail +
                    "? This replaces any existing reservation.",
                  "Reserved for 14 days. Ask the nominee to sign in with the verified address.",
                );
              }}
            >
              <label>
                Or reserve by verified email<input
                  type="email"
                  required
                  maxlength="254"
                  bind:value={mail}
                  placeholder="admin@college.edu"
                />
              </label>
              <small>
                Ask the nominee to sign in or create an account with this
                address within 14 days. No invitation email is sent.
              </small>
              <button class="primary" disabled={busy}>Reserve role</button>
            </form>
          </section>
        </div>
      </div>
    {:else}
      {#if tab === "Term review"}<p>
          Vacancies and terms ending in the next 30 days. Renew or appoint a
          successor to keep admissions open.
        </p>{/if}
      <label>
        Search colleges<input
          type="search"
          bind:value={query}
          placeholder="College name or city"
        />
      </label>
      {#each (tab === "Term review" ? expiring : data.colleges).filter( (c) => (c.name + " " + c.city)
            .toLowerCase()
            .includes(query.trim().toLowerCase()) ) as c}
        <button
          class="panel campus-row"
          disabled={busy}
          onclick={() => reset("Colleges", c.id)}
        >
          <span>
            <small>
              <Building2 />{c.city || "Campus"} · {c.status}
            </small><strong>{c.name}</strong><small>
              <Users />{c.students} members · {c.pending} pending
            </small>
          </span>
          <span>
            <small>
              <Clock />{c.until
                ? "Term ends " + date(c.until)
                : "No active admin"}
            </small>{c.admin || c.reserved || "Choose administrator"}
          </span><ChevronRight />
        </button>
      {:else}<p class="panel">
          {tab === "Term review"
            ? "No matching terms need review."
            : "No matching colleges."}
        </p>{/each}
    {/if}{/if}
</main>

<style>
  .platform {
    max-width: 1040px;
    padding: 20px 0 90px;
    overflow-wrap: anywhere;
  }
  .control,
  .panel {
    border-radius: 22px;
    padding: clamp(17px, 3vw, 30px);
    margin: 14px 0;
  }
  .control {
    display: flex;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 16px;
    background: #ffe37e;
    color: #252116;
  }
  .control h1 {
    font-size: clamp(29px, 4vw, 44px);
    letter-spacing: -0.05em;
    line-height: 1.12;
    margin: 10px 0;
  }
  .control p {
    margin: 0;
  }
  .control small {
    color: #51421a;
  }
  .tabs,
  small,
  .msg {
    display: flex;
    align-items: center;
    gap: 8px;
    flex-wrap: wrap;
  }
  .tabs {
    margin: 12px 0;
  }
  .tabs b {
    font-variant-numeric: tabular-nums;
    opacity: 0.82;
  }
  .panel {
    background: var(--surface, white);
    border: 1px solid var(--border);
    text-align: left;
  }
  .campus-row {
    display: grid;
    width: 100%;
    grid-template-columns: 2fr 1fr auto;
    gap: 20px;
    align-items: center;
    justify-content: start;
  }
  .campus-row:hover {
    border-color: #c9a32f;
  }
  .panel strong,
  .panel h2 {
    display: block;
    margin: 7px 0;
    font-size: 20px;
    letter-spacing: -0.02em;
  }
  .platform label,
  .platform form {
    display: grid;
    gap: 8px;
    font-weight: 650;
  }
  .platform form {
    gap: 14px;
  }
  .platform input,
  .platform select {
    min-width: 0;
    width: 100%;
    margin: 0;
  }
  .panel button {
    justify-self: start;
  }
  .split {
    display: grid;
    grid-template-columns: 1fr 1.15fr;
    gap: 20px;
  }
  .split > div,
  .panel,
  .campus-row span {
    min-width: 0;
  }
  .msg {
    padding: 12px;
    border-radius: 14px;
    background: var(--tint, #fff2bc);
  }
  hr {
    border: none;
    border-top: 1px solid var(--border);
    margin: 20px 0;
  }
  @media (max-width: 730px) {
    .split,
    .campus-row {
      grid-template-columns: 1fr;
      gap: 4px;
    }
    .campus-row :global(svg:last-child:only-child) {
      display: none;
    }
    .tabs button {
      font-size: 14px;
      padding: 9px;
    }
  }
</style>
