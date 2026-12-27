<script lang="ts">
  import {
    BookOpen,
    CalendarDays,
    GraduationCap,
    Lock,
    ArrowUpRight,
  } from "@lucide/svelte";
  import { networks, profileUrl, savedTerm } from "./profile";
  import BrandIcon from "./BrandIcon.svelte";
  let {
    details = {},
    roll,
  }: { details?: Record<string, string>; roll?: string } = $props();
  const term = $derived(savedTerm(details.year, details.semester));
  const links = $derived(
    networks
      .map((n) => ({ ...n, href: profileUrl(n, details[n.key]) }))
      .filter((n) => n.href),
  );
</script>

{#if details.department || term || roll}
  <dl>
    {#if details.department}<div>
        <dt><BookOpen />Department</dt>
        <dd>{details.department}</dd>
      </div>{/if}
    {#if term}<div>
        <dt><GraduationCap />Year</dt>
        <dd>Year {details.year}</dd>
      </div>
      <div>
        <dt><CalendarDays />Semester</dt>
        <dd>Semester {details.semester}</dd>
      </div>{/if}
    {#if roll}<div>
        <dt><Lock />Roll number</dt>
        <dd>{roll}</dd>
        <small>Only you</small>
      </div>{/if}
  </dl>
{/if}
{#if links.length}
  <nav aria-label="Profile links">
    {#each links as link}
      <a
        href={link.href}
        target="_blank"
        rel="noopener noreferrer nofollow ugc"
        title={link.href}
      >
        <BrandIcon name={link.key} />{link.label}<ArrowUpRight
          size={14}
          aria-hidden="true"
        />
      </a>
    {/each}
  </nav>
{/if}

<style>
  dl {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(125px, 1fr));
    gap: 10px;
    margin: 18px 0;
  }
  dl div {
    padding: 14px;
    background: var(--tile, #f7f5ee);
    border-radius: 16px;
    overflow-wrap: anywhere;
  }
  dl div:first-child {
    background: var(--tile-hi, #fff5cc);
  }
  dl div:first-child dt {
    color: var(--tile-hi-label, #645c48);
  }
  dt {
    display: flex;
    align-items: center;
    gap: 6px;
    font-size: 13px;
    color: var(--tile-label, #645c48);
    font-weight: 600;
  }
  dt :global(svg) {
    width: 16px;
    height: 16px;
  }
  dd {
    font-weight: 750;
    font-size: 17px;
    margin: 6px 0 0;
    line-height: 1.3;
  }
  small {
    font-size: 12px;
    color: var(--tile-label, #676155);
  }
  nav {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    margin: 16px 0;
    justify-content: flex-start;
  }
  a {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    border-radius: 14px;
    border: 1px solid var(--border, #e6e2d8);
    background: var(--surface, white);
    padding: 10px 12px;
    text-decoration: none;
    color: inherit;
    font-size: 14px;
    font-weight: 700;
    transition:
      background 0.15s,
      border-color 0.15s;
  }
  a:hover,
  a:focus-visible {
    background: var(--tile-hi, #fff9df);
    border-color: #edc34f;
  }
  a :global(svg:last-child) {
    color: var(--tile-label, #706d64);
    width: 14px;
    height: 14px;
    margin-left: auto;
  }
  @media (max-width: 560px) {
    nav {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(125px, 1fr));
    }
    a {
      font-size: 13px;
      gap: 6px;
      padding: 10px 8px;
    }
    dl {
      grid-template-columns: repeat(2, minmax(0, 1fr));
    }
    dl div:only-child,
    dl div:first-child:nth-last-child(3) {
      grid-column: 1/-1;
    }
    dl div {
      padding: 11px;
    }
    dd {
      font-size: 15px;
    }
    dt {
      font-size: 12px;
    }
  }
</style>
