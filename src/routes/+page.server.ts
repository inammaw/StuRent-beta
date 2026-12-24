export function load({ url }: { url: URL }) {
  return {
    demo:
      process.env.STURENT_TEST_FIXTURES === "1" && url.hostname === "127.0.0.1",
    origin: url.origin,
  };
}
