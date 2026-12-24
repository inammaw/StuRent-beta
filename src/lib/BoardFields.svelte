<script lang="ts">
  import { boards } from "./desk";
  let {
    board = $bindable(),
    info = {},
  }: { board: string; info?: Record<string, string> } = $props();
</script>

<label>
  Campus board<select name="board" bind:value={board}>
    <option value="">General post</option>{#each boards as b}<option value={b}>
        {b}
      </option>{/each}
  </select>
</label>
{#if board}
  {#if board === "Lost & Found"}<label>
      Report<select name="reportType" value={info.reportType || "Lost"}>
        <option>Lost</option><option>Found</option>
      </select>
    </label><small>
      Keep a distinguishing detail private to verify ownership.
    </small>{/if}
  {#if ["Lost & Found", "Campus directory", "Sports", "Carpool", "Giveaways"].includes(board)}<label>
      Location<input
        name="location"
        required
        maxlength="80"
        value={info.location || ""}
      />
    </label>{/if}
  {#if ["Find a team", "Mentorship", "Opportunities", "Projects", "Sports"].includes(board)}<label>
      Skills or roles<input
        name="skills"
        maxlength="120"
        value={info.skills || ""}
      />
    </label>{/if}
  {#if ["Study library", "Study groups", "Questions"].includes(board)}<label>
      Subject and semester<input
        name="subject"
        required
        maxlength="90"
        value={info.subject || ""}
      />
    </label>{/if}
  {#if board === "Polls"}<label>
      One choice per line<textarea
        name="options"
        required
        maxlength="390"
        placeholder="Monday&#10;Tuesday">{info.options || ""}</textarea
      >
    </label><small>2–6 choices. Votes are visible to campus members.</small>
  {:else}<label>
      Resource or application link<input
        name="resource"
        type="url"
        pattern="https://.+"
        maxlength="320"
        placeholder="https://"
        value={info.resource || ""}
      />
    </label>{/if}
  {#if board !== "Polls"}<label>
      Deadline or expiry<input name="due" type="date" value={info.due || ""} />
    </label>{/if}
  <label class="rail">
    <input type="checkbox" name="closed" checked={!!info.closed} />Mark closed
    or resolved
  </label>
{/if}
