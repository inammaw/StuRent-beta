<script lang="ts">
  import { onMount } from "svelte";
  let {
    required = false,
    initialYear = "",
    initialSemester = "",
  }: {
    required?: boolean;
    initialYear?: string;
    initialSemester?: string;
  } = $props();
  let year = $state(""),
    semester = $state("");

  onMount(() => {
    year = initialYear;
    semester = initialSemester;
  });
</script>

<label>
  Year<select
    name="year"
    {required}
    bind:value={year}
    onchange={() => (semester = "")}
  >
    <option value="">Choose year</option>
    {#each Array(4) as _, i}<option value={String(i + 1)}>
        Year {i + 1}
      </option>{/each}
  </select>
</label>
<label>
  Semester<select
    name="semester"
    required={required || !!year}
    bind:value={semester}
    onchange={(e) => {
      if (e.currentTarget.value)
        year = String(Math.ceil(Number(e.currentTarget.value) / 2));
    }}
  >
    <option value="">Choose semester</option>
    {#each Array(8) as _, i}<option
        disabled={!!year &&
          Math.ceil((i + 1) / 2) !== Number(year) &&
          !(year === initialYear && String(i + 1) === initialSemester)}
        value={String(i + 1)}
      >
        Semester {i + 1}
      </option>{/each}
  </select>
</label>

<style>
  label,
  select {
    min-width: 0;
    margin: 0;
    width: 100%;
  }
  select {
    margin-top: 5px;
  }
</style>
