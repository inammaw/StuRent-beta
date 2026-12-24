<script lang="ts">
  import { onMount } from "svelte";
  import type { SupabaseClient } from "@supabase/supabase-js";
  import type { Post, State } from "./project";
  let {
    client,
    p,
    campus,
  }: { client: SupabaseClient; p: Post; campus: State } = $props();
  type Vote = { student: string; choice: string };
  let votes = $state<Vote[]>([]),
    working = $state(false),
    error = $state("");
  const own = $derived(votes.find((v) => v.student === campus.me));
  async function load(choice?: string) {
    working = true;
    error = "";
    try {
      if (campus.demo) {
        const key = "poll." + campus.me + "." + p.id;
        if (choice) {
          if (own) sessionStorage.removeItem(key);
          else sessionStorage.setItem(key, choice);
        }
        const picked = sessionStorage.getItem(key);
        votes = picked ? [{ student: campus.me, choice: picked }] : [];
        return;
      }
      const db = client.from("poll_choices");
      if (choice) {
        const result = own
          ? await db.delete().eq("post", p.id).eq("student", campus.me)
          : await db.insert({ post: p.id, choice });
        if (result.error) throw result.error;
      }
      const result = await db.select("student,choice").eq("post", p.id);
      if (result.error) throw result.error;
      votes = result.data;
    } catch {
      error = "Could not sync votes. Refresh to check your vote.";
    } finally {
      working = false;
    }
  }
  onMount(() => {
    void load();
  });
</script>

<strong>Campus poll · {votes.length} votes</strong>
{#each String(p.info?.options || "").split("\n") as option}
  <button
    class="desk-row"
    disabled={working || !!p.info?.closed || (!!own && own.choice !== option)}
    onclick={() => load(option)}
  >
    {option}
    {own?.choice === option ? "✓ Undo" : ""}<b>
      {votes.filter((v) => v.choice === option).length}
    </b>
  </button>
{/each}
<small>Votes are visible to campus members.</small><button
  onclick={() => load()}
  disabled={working}
>
  Refresh votes
</button>
{#if error}<p role="alert">{error}</p>{/if}
