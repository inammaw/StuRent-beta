<script lang="ts">
  let { id }: { id: string } = $props();
  let image = $state(""),
    failed = $state(false);
  async function share() {
    if (image) {
      image = "";
      return;
    }
    try {
      image = await (
        await import("qrcode")
      ).toDataURL(location.origin + "/#/Profile/" + id, { width: 200 });
    } catch {
      failed = true;
    }
  }
</script>

<button class="soft" onclick={share}>
  {image ? "Hide QR code" : "Share profile QR"}
</button>
{#if image}<div>
    <img src={image} alt="QR code for campus profile" /><small>
      Only members of this college can open your profile.
    </small>
  </div>{/if}
{#if failed}<p role="alert">QR code could not load. Try again.</p>{/if}
