<script lang="ts">
  import {
    Bookmark,
    Clock,
    MapPin,
    Heart,
    MessageCircle,
    Users,
  } from "@lucide/svelte";
  import { campusDate } from "./calendar";
  import { hint } from "./hint";
  import type { Post, State } from "./project";
  interface Props {
    topLevel?: boolean;
    post: Post;
    state: State;
    open: (p: Post) => void;
    toggle: (p: Post, k: string) => void;
  }

  let { topLevel = false, post, state, open, toggle }: Props = $props();
  let author = $derived(state.people.find((u) => u.id === post.owner));
  let marks = $derived(state.marks.filter((m) => m.post === post.id));
  let saved = $derived(
    marks.some((m) => m.uid === state.me && m.kind === "save"),
  );
  let liked = $derived(
    marks.some((m) => m.uid === state.me && m.kind === "like"),
  );
  let member = $derived(
    post.owner === state.me ||
      marks.some((m) => m.kind === "join" && m.uid === state.me),
  );
  let update = $derived(
    state.messages.findLast((m) => m.club === post.id && m.announcement),
  );
  let date = $derived(new Date(post.start));
  function reveal(element: HTMLElement) {
    const observer = new IntersectionObserver(([entry]) => {
      if (entry.isIntersecting) {
        element.classList.add("show");
        observer.disconnect();
      }
    });
    observer.observe(element);
    return () => observer.disconnect();
  }
</script>

<article
  class={post.kind === "Hive"
    ? "feed"
    : post.kind === "Market"
      ? "card market-card"
      : "card"}
  {@attach reveal}
>
  {#if post.kind === "Hive"}
    <div class="author">
      {#if author?.avatar}<img
          class="avatar"
          src={author.avatar}
          alt=""
        />{:else if author?.photo}<img
          class="avatar"
          src="/{author.photo}.webp"
          alt=""
        />{:else}<span class="avatar">{author?.name[0]}</span>{/if}
      <div>
        <strong>{author?.name}</strong><small>
          {campusDate(post.created)} · {post.tag}
        </small>
      </div>
    </div>
    {#if author?.official && post.info?.pinned}<strong>
        📌 Official announcement
      </strong>{/if}
    <svelte:element this={topLevel ? "h2" : "h3"} class="card-title">
      {post.title}
    </svelte:element>
    <p>{post.body}</p>
    {#if post.image}<img
        class="w-full rounded-xl"
        src={post.image}
        alt={post.title}
      />{/if}
    <button
      {@attach hint}
      data-hint={liked ? "Unlike" : "Like this post"}
      aria-label={"Like · " + marks.filter((m) => m.kind === "like").length}
      aria-pressed={liked}
      class={{ filled: liked }}
      onclick={() => toggle(post, "like")}
    >
      <Heart />{marks.filter((m) => m.kind === "like").length}
    </button>
    <button onclick={() => open(post)}><MessageCircle />View post</button>
  {:else}
    <button class="open" onclick={() => open(post)}>
      <div class="cover">
        <img src={post.image || "/" + post.pic + ".webp"} alt="" />
        {#if post.start}<span class="date">
            <small>
              {date.toLocaleString("en", { month: "short" })}
            </small>{date.getDate()}
          </span>{/if}
      </div>
      <div class="copy">
        <span class="tag t{post.pic}">{post.tag}</span>
        <svelte:element this={topLevel ? "h2" : "h3"} class="card-title">
          {post.title}
        </svelte:element>
        {#if post.kind === "Market"}<strong>
            {post.info?.price ? "₹" + post.info.price : "Contact for terms"}
          </strong><small>
            {post.info?.condition ? post.info.condition + " · " : ""}{post.info
              ?.status || "Available"}
          </small><small>
            {post.info?.listingType || "Selling"} · {author?.name || "Student"}
          </small>{#if post.place}<small class="pickup">
              <MapPin size={14} />{post.place}
            </small>{/if}<span class="market-action">
            {post.owner === state.me
              ? "Manage listing"
              : post.info?.listingType === "Wanted"
                ? "Offer help"
                : (post.info?.status || "Available") === "Available"
                  ? "View item & request"
                  : "View listing"} →
          </span>{:else if post.kind === "Clubs"}<strong>
            {member ? "Joined" : (post.info?.access || "Open") + " recruitment"}
          </strong>{#if post.info?.meeting && Date.parse(post.info.meeting) > Date.now()}<small
              class="meeting"
            >
              Next · {new Date(post.info.meeting).toLocaleString("en-IN", {
                dateStyle: "medium",
                timeStyle: "short",
              })}
            </small>{/if}{:else if post.info?.status === "Cancelled"}<strong>
            Cancelled
          </strong>{/if}
        {#if post.kind !== "Market"}<div class="meta">
            {#if post.start}<Clock />{date.toLocaleTimeString("en-US", {
                hour: "numeric",
                minute: "2-digit",
              })}<i></i>
            {:else if post.kind === "Clubs"}<Users />{1 +
                marks.filter((m) => m.kind === "join").length}
              {marks.some((m) => m.kind === "join") ? "members" : "member"}<i
              ></i>{/if}
            <MapPin />{post.place}
          </div>{/if}
        {#if post.kind === "Clubs" && member && update}<small class="latest">
            Latest · {update.announcement}
          </small>{/if}
      </div>
    </button>
  {/if}
  <button
    class={["save circle", { filled: saved }]}
    {@attach hint}
    data-hint={saved ? "Remove from saved" : "Save for later"}
    aria-label={saved ? "Unsave" : "Save"}
    onclick={() => toggle(post, "save")}
  >
    <Bookmark />
  </button>
</article>
