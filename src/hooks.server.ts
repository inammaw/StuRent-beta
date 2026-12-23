import type { Handle } from "@sveltejs/kit/hooks";
export const handle: Handle = async ({ event, resolve }) => {
  const response = await resolve(event);
  response.headers.set("X-Content-Type-Options", "nosniff");
  response.headers.set("Referrer-Policy", "same-origin");
  if (!process.env.CODEX_PREVIEW_HOST)
    response.headers.set("X-Frame-Options", "DENY");
  return response;
};
