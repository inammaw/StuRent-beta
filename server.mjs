// Start the compiled SvelteKit Node adapter and the Hono routes together.
process.env.BODY_SIZE_LIMIT ??= "8388608";
if (process.env.CODEX_PREVIEW_HOST) {
  process.env.ORIGIN ??= "https://" + process.env.CODEX_PREVIEW_HOST;
}
await import("./build/index.js");
