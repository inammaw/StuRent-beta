<script lang="ts">
  import { onMount } from "svelte";
  import type { SupabaseClient } from "@supabase/supabase-js";
  import { browserStore } from "./browserStore";
  let { client, uid }: { client: SupabaseClient; uid: string } = $props();
  let active = $state(false),
    quiet = $state(false),
    pending = $state(true),
    note = $state("");
  const store = browserStore("localStorage");
  onMount(async () => {
    if (!(
      "serviceWorker" in navigator &&
      "PushManager" in window &&
      "Notification" in window
    )) {
      note =
        "Push is unavailable in this browser. On iPhone, install CamBuzz on your Home Screen first.";
      return;
    }
    try {
      const registration = await navigator.serviceWorker.getRegistration();
      if (!registration?.active) {
        note = "Reload to finish installing notifications.";
        return;
      }
      const subscription = await registration.pushManager.getSubscription();
      active = !!subscription && store.getItem("buzz.push") === uid;
      quiet = store.getItem("buzz.quiet." + uid) === "1";
      pending = false;
    } catch {
      note = "Browser settings prevent notifications.";
    }
  });
  async function update(enable: boolean) {
    pending = true;
    note = "";
    try {
      if (
        enable &&
        Notification.permission !== "granted" &&
        (await Notification.requestPermission()) !== "granted"
      )
        throw Error();
      const reg = await navigator.serviceWorker.ready;
      let sub = await reg.pushManager.getSubscription();
      if (enable && !sub) {
        const key = await client.functions.invoke("campus-push", {
          body: { action: "key" },
        });
        if (!key.data?.publicKey) throw Error();
        sub = await reg.pushManager.subscribe({
          userVisibleOnly: true,
          applicationServerKey: key.data.publicKey,
        });
      }
      if (sub) {
        const result = await client.functions.invoke("campus-push", {
          body: {
            action: enable ? "subscribe" : "remove",
            endpoint: sub.endpoint,
            quiet,
          },
        });
        if (result.error) throw result.error;
        if (!enable) await sub.unsubscribe();
      }
      active = enable;
      store.setItem("buzz.push", active ? uid : "");
      store.setItem("buzz.quiet." + uid, quiet ? "1" : "0");
      note = active
        ? "Direct message notifications enabled on this device."
        : "Notifications disabled on this device.";
    } catch {
      note = "Could not update push. Check browser permission and try again.";
    } finally {
      pending = false;
    }
  }
</script>

<h3>Direct message notifications</h3>
<small>
  Receive a private alert on this device, even when CamBuzz is closed.
</small>
<label class="rail">
  <input type="checkbox" bind:checked={quiet} disabled={pending} />Quiet hours ·
  10 pm to 7 am IST
</label>
<div class="rail">
  <button disabled={pending} class="soft" onclick={() => update(!active)}>
    {active ? "Disable push" : "Enable push"}
  </button>{#if active}<button disabled={pending} onclick={() => update(true)}>
      Save quiet hours
    </button>{/if}
</div>
{#if note}<small role="status">{note}</small>{/if}
