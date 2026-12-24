export const networks = [
  {
    key: "instagram",
    label: "Instagram",
    domains: ["instagram.com"],
    hint: "@username or profile URL",
  },
  {
    key: "twitter",
    label: "X (Twitter)",
    domains: ["x.com", "twitter.com"],
    hint: "@username or profile URL",
  },
  {
    key: "github",
    label: "GitHub",
    domains: ["github.com"],
    hint: "Username or profile URL",
  },
  {
    key: "discord",
    label: "Discord",
    domains: ["discord.com", "discord.gg"],
    hint: "discord.com/users/… or discord.gg/…",
  },
  {
    key: "linkedin",
    label: "LinkedIn",
    domains: ["linkedin.com"],
    hint: "linkedin.com/in/yourname",
  },
  {
    key: "portfolio",
    label: "Portfolio",
    domains: [],
    hint: "yourwebsite.com",
  },
] as const;
type Network = (typeof networks)[number];
export function profileUrl(network: Network, value: unknown) {
  if (typeof value !== "string") return "";
  let raw = value.trim();
  if (!raw || raw.length > 256 || /[\s\\]/.test(raw)) return "";
  if (
    ["instagram", "twitter", "github"].includes(network.key) &&
    /^@?[a-z\d_.-]+$/i.test(raw) &&
    (!raw.includes(".") || raw.startsWith("@"))
  )
    raw = network.domains[0] + "/" + raw.replace(/^@/, "");
  try {
    const url = new URL(/^https?:\/\//i.test(raw) ? raw : "https://" + raw);
    const host = url.hostname.replace(/^www\./, "");
    if (
      url.protocol !== "https:" ||
      url.username ||
      url.password ||
      url.port ||
      !host.includes(".") ||
      url.href.length > 256
    )
      return "";
    if (
      network.domains.length &&
      (!network.domains.some((d) => d === host) || url.pathname === "/")
    )
      return "";
    return url.href;
  } catch {
    return "";
  }
}
export function savedTerm(year: unknown, semester: unknown) {
  return (
    typeof year === "string" &&
    typeof semester === "string" &&
    /^[1-4]$/.test(year) &&
    /^[1-8]$/.test(semester)
  );
}
export function academicTerm(year: unknown, semester: unknown) {
  return (
    savedTerm(year, semester) &&
    Math.ceil(Number(semester) / 2) === Number(year)
  );
}
export function extraDetails(
  data: Record<string, unknown>,
  previous?: Record<string, string>,
) {
  const details: Record<string, string> = {};
  const department = String(data.department || "").trim();
  if (department.length > 100)
    throw Error("Use up to 100 characters for your department.");
  if (department) details.department = department;
  if (data.year || data.semester) {
    // An automatic calendar rollover may have advanced only one field.
    const unchanged =
      savedTerm(data.year, data.semester) &&
      data.year === previous?.year &&
      data.semester === previous?.semester;
    if (!unchanged && !academicTerm(data.year, data.semester))
      throw Error("Choose a year and a matching semester.");
    details.year = String(data.year);
    details.semester = String(data.semester);
  }
  for (const key of [
    "skills",
    "languages",
    "projects",
    "achievements",
    "certifications",
    "volunteering",
    "availability",
  ]) {
    const text = String(data[key] || "").trim();
    if (text.length > 130) throw Error("Shorten your portfolio entry.");
    if (text) details[key] = text;
  }
  for (const network of networks) {
    const value = data[network.key];
    if (typeof value !== "string" || !value.trim()) continue;
    const url = profileUrl(network, value);
    if (!url)
      throw Error("Enter a valid HTTPS link for " + network.label + ".");
    details[network.key] = url;
  }
  return details;
}
