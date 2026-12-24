// Run locally using a Supabase management token, never a browser or service-role key.
const token = process.env.SUPABASE_ACCESS_TOKEN;
if (!token) throw Error("Set SUPABASE_ACCESS_TOKEN in your local shell.");
const endpoint =
  "https://api.supabase.com/v1/projects/fflzxjtlrknrpyxndvfk/config/auth";
const headers = {
  Authorization: "Bearer " + token,
  "Content-Type": "application/json",
};
const template = (
  heading,
) => `<div style="max-width:460px;margin:auto;padding:28px;font-family:Arial,sans-serif;color:#211e19">
<strong style="font-size:22px">CamBuzz</strong>
<h2>${heading}</h2>
<p>Enter this one-time code in CamBuzz.</p>
<p style="background:#ffe47c;border-radius:16px;text-align:center;padding:20px;font-size:30px;font-weight:bold;letter-spacing:4px">{{ .Token }}</p>
<p>Never share this code. If you didn't request it, you can ignore this email.</p></div>`;
const changes = {
  mailer_subjects_confirmation: "Verify your CamBuzz email",
  mailer_templates_confirmation_content: template("Verify your email"),
  mailer_subjects_magic_link: "Your CamBuzz sign-in code",
  mailer_templates_magic_link_content: template("Sign in to your college hive"),
};
async function config(method) {
  const response = await fetch(endpoint, {
    method,
    headers,
    redirect: "error",
    body: method === "PATCH" ? JSON.stringify(changes) : undefined,
  });
  if (!response.ok)
    throw Error(
      "Supabase configuration request failed (" + response.status + ")",
    );
  if (method === "GET") return response.json();
}
if (process.argv.includes("--apply")) await config("PATCH");
const current = await config("GET");
for (const key of Object.keys(changes).filter((k) => k.endsWith("_content"))) {
  if (
    !current[key]?.includes("{{ .Token }}") ||
    current[key].includes("ConfirmationURL")
  )
    throw Error(key + " still needs a code-only email template.");
}
console.log("Both email templates contain the OTP placeholder.");
