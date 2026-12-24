<script lang="ts">
  import {
    faInstagram,
    faGithub,
    faXTwitter,
    faDiscord,
    faLinkedin,
  } from "@fortawesome/free-brands-svg-icons";
  import { Globe } from "@lucide/svelte";
  import type { networks } from "./profile";
  let { name }: { name: (typeof networks)[number]["key"] | "google" } =
    $props();
  const icons = {
    instagram: faInstagram,
    github: faGithub,
    twitter: faXTwitter,
    discord: faDiscord,
    linkedin: faLinkedin,
  };
  const colors = {
    instagram: "#CE2864",
    github: "#202020",
    twitter: "#141414",
    discord: "#5865F2",
    linkedin: "#0A66C2",
  };
</script>

{#if name === "google"}
  <svg aria-hidden="true" width="20" height="20" viewBox="0 0 48 48">
    <path
      fill="#FFC107"
      d="M43.61 20H42V20H24v8h11.3A12 12 0 1 1 32 15.04l5.66-5.66A20 20 0 1 0 43.61 20"
    />
    <path
      fill="#FF3D00"
      d="M6.31 14.69l6.57 4.82A12 12 0 0 1 32 15.04l5.66-5.66A20 20 0 0 0 6.31 14.69"
    />
    <path
      fill="#4CAF50"
      d="M24 44c5.15 0 9.83-1.97 13.37-5.17l-6.19-5.24A12 12 0 0 1 12.7 28.1L6.18 33.12A20 20 0 0 0 24 44"
    />
    <path
      fill="#1976D2"
      d="M43.61 20H24v8h11.3a12 12 0 0 1-4.12 5.59l6.19 5.24A20 20 0 0 0 43.61 20"
    />
  </svg>
{:else if name === "portfolio"}<Globe size={19} aria-hidden="true" />
{:else}
  {const icon = $derived(icons[name].icon)}
  <svg
    aria-hidden="true"
    width="19"
    height="19"
    viewBox={"0 0 " + icon[0] + " " + icon[1]}
  >
    <path fill={colors[name]} d={String(icon[4])} />
  </svg>
{/if}

<style>
  svg {
    stroke: none;
    width: 20px;
    height: 20px;
  }
</style>
