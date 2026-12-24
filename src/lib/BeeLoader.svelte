<script lang="ts">
  import { onMount } from "svelte";
  let { status = "Opening your hive…" }: { status?: string } = $props();
  const lines = [
    "Saving you a seat in the back row…",
    "Checking if the canteen still has samosas…",
    "Looking for a free plug in the library…",
    "Finding a lab partner before the bell…",
    "Asking the group chat which room we’re in…",
    "Making one last edit to the group project…",
    "Warming up for the inter-department finals…",
    "Checking who borrowed your calculator…",
    "Hoping the 8 AM lecture starts at 8:10…",
    "Saving a spot for you at the college fest…",
  ];
  let index = $state(-1);
  onMount(() => {
    function next() {
      index =
        (index +
          1 +
          Math.floor(Math.random() * (lines.length - Number(index >= 0)))) %
        lines.length;
    }
    const first = setTimeout(next, 450);
    const timer = setInterval(next, 3200);
    return () => {
      clearTimeout(first);
      clearInterval(timer);
    };
  });
</script>

<section class="startup">
  <div class="startup-art">
    <img
      src="/bee-animated.svg"
      width="520"
      height="250"
      alt=""
      fetchpriority="high"
    />
  </div>
  <h1>CamBuzz</h1>
  <div class="startup-progress" aria-hidden="true"><span></span></div>
  <p role="status" class="startup-status">{status}</p>
  <div class="campus-line" aria-hidden="true">
    {#if index >= 0}{#key index}<span>{lines[index]}</span>{/key}{/if}
  </div>
</section>
