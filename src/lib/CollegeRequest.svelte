<script lang="ts">
  import { tick } from "svelte";
  import type { SupabaseClient } from "@supabase/supabase-js";
  import { Building2, X, Send, CircleCheck } from "@lucide/svelte";
  let { client }: { client: SupabaseClient } = $props();
  let dialog = $state.raw<HTMLDialogElement>();
  let visible = $state(false);
  let sending = $state(false),
    submitted = $state(false),
    problem = $state("");
  export async function open() {
    if (sending) return;
    problem = "";
    submitted = false;
    visible = true;
    await tick();
    dialog?.showModal();
  }
  async function send(form: HTMLFormElement) {
    if (sending) return;
    problem = "";
    sending = true;
    try {
      const data = Object.fromEntries(new FormData(form));
      const { error } = await client.rpc("request_college", data);
      if (error) {
        problem =
          error.message === "Try again later"
            ? "Too many requests. Please try again later."
            : "Check your college details and official website, then try again.";
        return;
      }
      submitted = true;
      form.reset();
    } catch {
      problem = "Could not send the request. Check your connection.";
    } finally {
      sending = false;
    }
  }
</script>

{#if visible}<dialog
    onclose={() => (visible = false)}
    bind:this={dialog}
    aria-labelledby="request-title"
  >
    <div class="row">
      <span class="stamp"><Building2 /></span><button
        aria-label="Close college request"
        onclick={() => dialog?.close()}
      >
        <X />
      </button>
    </div>
    <h2 id="request-title">Request a college</h2>
    {#if submitted}
      <p role="status">
        <CircleCheck /> Request received. The main administrator reviews new colleges.
        Duplicate requests are grouped.
      </p>
      <p>
        Check the college list during registration once your campus has an
        active administrator.
      </p>
      <button class="primary" onclick={() => dialog?.close()}>Done</button>
    {:else}
      <p>
        Can’t find your college? Send its official details for review. No
        student ID is needed here.
      </p>
      <form
        onsubmit={(e) => {
          e.preventDefault();
          void send(e.currentTarget);
        }}
      >
        <label>
          College name<input
            required
            name="college_name"
            minlength="3"
            maxlength="140"
            placeholder="Full official name"
          />
        </label>
        <label>
          City or campus<input
            required
            name="city_name"
            minlength="2"
            maxlength="80"
            placeholder="City, state"
          />
        </label>
        <label>
          Official college website<input
            required
            name="site"
            type="url"
            pattern="https://.+"
            maxlength="240"
            placeholder="https://college.edu"
          />
        </label>
        <label>
          Your contact email<input
            required
            name="email"
            type="email"
            maxlength="254"
            autocomplete="email"
          />
        </label>
        <small>
          Only the main administrator can review these details. One request per
          email per hour.
        </small>
        {#if problem}<p role="alert">{problem}</p>{/if}
        <button class="primary" disabled={sending}>
          <Send />{sending ? "Submitting…" : "Submit request"}
        </button>
      </form>{/if}
  </dialog>{/if}

<style>
  dialog {
    width: min(470px, 94vw);
    max-height: 90dvh;
    overflow: auto;
    padding: 24px;
    border: 1px solid var(--border);
    border-radius: 24px;
    color: var(--ink);
    background: var(--surface, white);
  }
  .stamp {
    background: #ffe272;
    color: #252217;
    padding: 12px;
    border-radius: 16px;
    display: flex;
  }
  form {
    display: grid;
    gap: 12px;
  }
  label {
    display: grid;
    gap: 5px;
    font-weight: 650;
  }
  input {
    width: 100%;
    margin: 0;
  }
  h2 {
    margin: 15px 0 0;
  }
</style>
