const env=process.env;
export function load({ url }: {url: {origin: string}}) {
  return { demo: env.DEMO !== "0", origin: url.origin };
}
