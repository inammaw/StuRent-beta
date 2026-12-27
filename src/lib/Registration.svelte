<script lang="ts">
  import StudyTerm from "./StudyTerm.svelte";
  import { Camera, Clock, ShieldCheck, ArrowRight } from "@lucide/svelte";
  import { onDestroy } from "svelte";
  let {
    application,
    busy,
    submit,
    requestCollege,
    check,
    logout,
    error,
  }: {
    application: {
      status: string;
      college?: string;
      collegeName?: string;
      colleges: { id: string; name: string; city?: string }[];
    };
    busy: boolean;
    submit: (form: HTMLFormElement) => void;
    requestCollege: () => void;
    check: () => void;
    logout: () => void;
    error: string;
  } = $props();
  let preview = $state("");
  onDestroy(() => URL.revokeObjectURL(preview));
  function select(input: HTMLInputElement) {
    URL.revokeObjectURL(preview);
    const file = input.files?.[0];
    preview = file ? URL.createObjectURL(file) : "";
    input.setCustomValidity(
      file &&
        (file.size > 8388608 ||
          !["image/png", "image/jpeg", "image/webp"].includes(file.type))
        ? "Choose a JPEG, PNG or WebP up to 8 MB."
        : "",
    );
    if (!input.validity.valid) input.reportValidity();
  }
</script>

<main class="registration">
  <div class="row">
    <span class="brand"><span class="logo">✿</span>CamBuzz</span><button
      class="soft"
      disabled={busy}
      onclick={logout}
    >
      Sign out
    </button>
  </div>
  <section>
    <header>
      <div>
        <small><ShieldCheck size={16} /> Student verification</small>
        <h1>
          {application.status === "suspended"
            ? "Campus suspended"
            : application.status === "pending"
              ? "Awaiting approval"
              : "Join your college"}
        </h1>
      </div>
      <img src="/bee-animated.svg" alt="" />
    </header>
    {#if application.status === "suspended"}<div class="pending">
        Access to your college is temporarily suspended. Contact your campus
        administrator.<button class="soft" onclick={check}>Check status</button>
      </div>
    {:else if application.status === "pending"}
      <div class="pending">
        <h2><Clock /> Application submitted</h2>
        <p>
          An administrator at {application.collegeName ||
            application.colleges.find((c) => c.id === application.college)
              ?.name ||
            "your college"} will review your ID. Your hive opens after approval.
        </p>
        <button class="primary" disabled={busy} onclick={check}>
          Check status
        </button>
      </div>
    {:else if !application.colleges.length}
      <div class="pending">
        No colleges are accepting registrations right now. <button
          class="soft"
          onclick={requestCollege}
        >
          Request a college
        </button> <button class="soft" onclick={check}> Refresh </button>
      </div>
    {:else}
      <form
        onsubmit={(e) => {
          e.preventDefault();
          submit(e.currentTarget);
        }}
      >
        {#if application.status === "rejected"}<p role="status">
            Your application was declined. Check your details and submit a clear
            student ID to apply again.
          </p>{/if}
        <div class="college-picker">
          <label>
            College<select name="college" required>
              <option value="">Choose your college</option>
              {#each application.colleges as c}<option value={c.id}>
                  {c.name}{c.city ? " · " + c.city : ""}
                </option>{/each}
            </select>
          </label>
          <small>
            Your application goes only to this college. Your campus opens after
            approval.
          </small>
          <button type="button" class="college-link" onclick={requestCollege}>
            Can’t find it? Request a college
          </button>
        </div>
        <div class="pair">
          <label>
            Full name<input
              name="name"
              autocomplete="name"
              maxlength="80"
              required
              placeholder="As shown on your ID"
            />
          </label>
          <label>
            Username<input
              name="username"
              required
              maxlength="24"
              pattern="[A-Za-z][A-Za-z0-9_]&#123;2,23&#125;"
              autocomplete="username"
              autocapitalize="none"
              placeholder="e.g. anu_24"
              title="Start with a letter. Use 3–24 letters, digits or underscores."
            />
          </label>
          <label>
            Roll number<input name="roll" maxlength="40" required />
          </label>
          <label>
            Department<input name="department" required maxlength="100" />
          </label>
          <StudyTerm required />
        </div>
        <label>
          Invite code (optional)<input
            name="invite"
            maxlength="100"
            placeholder="Leave blank if you don’t have one"
          />
        </label>
        <label class="image-pick">
          {#if preview}<img src={preview} alt="ID preview" />{:else}<Camera
            />{/if}
          <span>
            <strong>
              {preview ? "Change" : "Add"} student ID photo
            </strong><small>JPEG, PNG or WebP · Up to 8 MB</small>
          </span>
          <input
            required
            name="image"
            type="file"
            accept="image/jpeg,image/png,image/webp"
            onchange={(e) => select(e.currentTarget)}
          />
        </label>
        <small>
          Only your college administrators can review your ID. The photo is
          removed after their decision. Your department, year and semester
          appear on your campus profile. Your roll number stays private after
          approval. Classmates can find you by name or @username once approved.
        </small>
        <button class="primary" disabled={busy}>
          {busy ? "Submitting…" : "Submit for approval"}<ArrowRight size={18} />
        </button>
      </form>
    {/if}
    {#if error}<p class="problem" role="alert">{error}</p>{/if}
  </section>
</main>

<style>
  .registration {
    max-width: 740px;
    padding: 24px 14px 60px;
    margin: auto;
  }
  section {
    background: var(--surface, white);
    border-radius: 26px;
    overflow: hidden;
    border: 1px solid var(--border);
    margin-top: 22px;
  }
  header {
    position: static;
    background: #ffe47c;
    color: #232016;
    padding: 22px 5%;
    display: flex;
    align-items: center;
    justify-content: space-between;
  }
  header img {
    width: 30%;
  }
  header small,
  h2 {
    display: flex;
    gap: 6px;
    align-items: center;
  }
  h1 {
    font-size: clamp(25px, 4vw, 38px);
    margin: 6px 0;
    line-height: 1.1;
  }
  form,
  .pending {
    padding: 5%;
    display: grid;
    gap: 16px;
  }
  .pair {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 16px;
  }
  label,
  select,
  input {
    min-width: 0;
    margin: 0;
    width: 100%;
  }
  small {
    line-height: 1.5;
  }
  .college-picker {
    display: grid;
    gap: 4px;
    line-height: 1.3;
  }
  .problem {
    color: var(--danger, #972715);
    padding: 0 5% 20px;
  }
  @media (max-width: 540px) {
    .pair {
      grid-template-columns: 1fr;
    }
    header img {
      display: none;
    }
  }
</style>
