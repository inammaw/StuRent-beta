<script lang="ts">
  import type { SupabaseClient } from "@supabase/supabase-js";
  import type { Post, State } from "./project";
  let {
    p,
    campus,
    client,
    going,
  }: { p: Post; campus: State; client: SupabaseClient; going: boolean } =
    $props();
  let code = $state(""),
    qr = $state(""),
    input = $state(""),
    status = $state(""),
    working = $state(false),
    roster = $state(false);
  let passes = $state<{ profile_id: string; checked_in: boolean }[]>([]);
  let attendees = $derived(
    campus.marks
      .filter((m) => m.post === p.id && m.kind === "going")
      .map((m) => ({
        name: campus.people.find((u) => u.id === m.uid)?.name || "Student",
        present: passes.some((t) => t.profile_id === m.uid && t.checked_in),
      })),
  );
  function csv() {
    const lines = attendees.map(
      (r) =>
        '"' +
        r.name.replace(/^[\s=+@-]+/, "").replaceAll('"', '""') +
        '",' +
        (r.present ? "Present" : "Registered"),
    );
    return (
      "data:text/csv;charset=utf-8," +
      encodeURIComponent(["Student,Attendance", ...lines].join("\r\n"))
    );
  }
  async function scan(file?: File) {
    if (!file) return;
    input = "";
    status = "";
    working = true;
    try {
      if (file.size > 10000000) throw Error();
      const image = await createImageBitmap(file, { resizeWidth: 900 });
      try {
        if (image.height > 3200) throw Error();
        const canvas = document.createElement("canvas");
        canvas.width = image.width;
        canvas.height = image.height;
        const context = canvas.getContext("2d")!;
        context.drawImage(image, 0, 0);
        const { data, width, height } = context.getImageData(
          0,
          0,
          image.width,
          image.height,
        );
        const decoded = (await import("jsqr")).default(data, width, height);
        if (!decoded || !/^[a-f0-9-]{36}$/.test(decoded.data)) throw Error();
        input = decoded.data;
        status = "Pass scanned. Confirm check-in below.";
      } finally {
        image.close();
      }
    } catch {
      status = "Could not read this pass. Try a clear photo or paste its code.";
    } finally {
      working = false;
    }
  }
  async function action(mode: string) {
    working = true;
    status = "";
    try {
      const db = client.from("event_passes");
      if (mode === "pass") {
        let res = await db
          .select("code,checked_in")
          .eq("post_id", p.id)
          .eq("profile_id", campus.me)
          .maybeSingle();
        if (!res.data && !res.error)
          res = await db
            .insert({ post_id: p.id })
            .select("code,checked_in")
            .single();
        if (res.error || !res.data) throw Error();
        code = res.data.code;
        qr = await (await import("qrcode")).toDataURL(code, { width: 190 });
        if (res.data.checked_in) status = "Already checked in";
      } else {
        if (mode === "check") {
          const r = await db
            .update({ checked_in: true })
            .eq("post_id", p.id)
            .eq("code", input.trim())
            .eq("checked_in", false)
            .select("profile_id")
            .maybeSingle();
          status =
            r.error || !r.data
              ? "Invalid or previously used pass."
              : "Checked in · " +
                (campus.people.find((u) => u.id === r.data?.profile_id)?.name ||
                  "Student");
          input = "";
        }
        const r = await db.select("profile_id,checked_in").eq("post_id", p.id);
        if (r.error) throw r.error;
        passes = r.data;
        roster = true;
      }
    } catch {
      status = "Could not load event passes. Please retry.";
    } finally {
      working = false;
    }
  }
</script>

{#if !campus.demo}
  {#if going}<button
      class="soft"
      disabled={working}
      onclick={() => action("pass")}
    >
      My QR pass
    </button>
    {#if qr}<div>
        <img src={qr} alt="Private entry QR code" /><small>{code}</small>
      </div>{/if}{/if}
  {#if campus.me === p.owner}
    <button class="soft" disabled={working} onclick={() => action("list")}>
      Attendance sheet
    </button>
    {#if roster}
      <label>
        Scan QR from photo<input
          type="file"
          accept="image/*"
          capture="environment"
          disabled={working}
          onchange={(e) => {
            scan(e.currentTarget.files?.[0]);
            e.currentTarget.value = "";
          }}
        />
      </label><label>Pass code<input bind:value={input} /> </label><button
        class="primary"
        disabled={working || !input.trim()}
        onclick={() => action("check")}
      >
        Check in
      </button>
      <a href={csv()} download="attendance.csv">Export attendance</a>
      {#each attendees as a}<div class="row">
          {a.name}<small>{a.present ? "Present" : "Registered"}</small>
        </div>{/each}
    {/if}{/if}
  {#if status}<p role="status">{status}</p>{/if}
{/if}
