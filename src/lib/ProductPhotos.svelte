<script lang="ts">
  import { Camera } from "@lucide/svelte";
  let { images = [] }: { images?: string[] } = $props();
  let previews = $state(["", ""]);
  function select(input: HTMLInputElement, i: number) {
    const file = input.files?.[0];
    if (previews[i]) URL.revokeObjectURL(previews[i]);
    previews[i] = "";
    input.setCustomValidity("");
    if (!file) return;
    if (
      !["image/jpeg", "image/png", "image/webp"].includes(file.type) ||
      file.size > 8388608
    ) {
      input.setCustomValidity("Choose a JPEG, PNG or WebP image under 8 MB.");
      input.reportValidity();
      return;
    }
    previews[i] = URL.createObjectURL(file);
  }
  import { onDestroy } from "svelte";
  onDestroy(() =>
    previews.forEach((url) => {
      if (url) URL.revokeObjectURL(url);
    }),
  );
</script>

<fieldset>
  <legend>More photos (optional)</legend>
  {#each [0, 1] as i}
    <div>
      <label>
        {#if previews[i] || images[i]}<img
            src={previews[i] || images[i]}
            alt="Product preview"
          />{:else}<Camera size={18} />{/if}
        Photo {i + 2}
        <input
          class="file"
          type="file"
          name={"photo" + (i + 2)}
          accept="image/jpeg,image/png,image/webp"
          onchange={(e) => select(e.currentTarget, i)}
        />
      </label>
      {#if images[i] && !previews[i]}<label>
          <input type="checkbox" name={"removephoto" + (i + 2)} />Remove
        </label>{/if}
    </div>
  {/each}
</fieldset>

<style>
  fieldset {
    border: 0;
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 8px;
    margin: 10px 0;
    padding: 0;
  }
  legend {
    font-size: 14px;
    font-weight: 700;
  }
  label {
    display: flex;
    position: relative;
    gap: 6px;
    align-items: center;
    justify-content: center;
    border-radius: 12px;
    padding: 8px;
    font-size: 13px;
    background: var(--tint, #f6f4ed);
    min-height: 44px;
    margin: 4px 0;
  }
  label:focus-within {
    outline: 2px solid #7763c9;
  }
  .file {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    margin: 0;
    opacity: 0;
    cursor: pointer;
  }
  img {
    width: 38px;
    height: 38px;
    object-fit: cover;
    border-radius: 8px;
  }
</style>
