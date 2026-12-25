# Sign-in setup

Email/password and one-time email codes use Supabase Auth. Google, Apple and Microsoft buttons check provider availability before redirecting. Unconfigured providers display a message allowing students to use email. After email verification students submit their college details and ID for campus administrator approval. Invitations are optional.

In Supabase Authentication, set the Site URL to your production website and add its exact root URL with a trailing slash to the redirect allowlist. Configure SMTP for delivery outside the project team. Test signup and sign-in code delivery with a real student address.

Provider credentials belong in Supabase Authentication provider settings, never in frontend environment variables or GitHub.

All three providers use this authorized callback URL for this project.

    https://fflzxjtlrknrpyxndvfk.supabase.co/auth/v1/callback

- Google requires a Google Cloud OAuth web application client ID and client secret. Configure its consent screen and authorized callback URL. While in testing mode, add permitted test users.
- Apple requires an Apple Developer account, a Services ID, website domain configuration, and an OAuth client secret generated using the Apple signing key. Configure the callback URL and renew the client secret before expiration.
- Microsoft requires an Entra app registration, client ID, secret, supported account types and callback URL. Enable Azure in Supabase and select the appropriate tenant. The application requests the email scope.

Provider login must be verified on the deployed website after credentials are configured. Check login, cancellation, return to the app, college enrollment and sign-out for each provider. Local builds cannot validate external provider credentials or email delivery.


## Email codes
New email registrations require a password of at least 12 characters and a matching confirmation before Supabase sends the signup code. The separate email code sign-in option only works for existing accounts.

Use Supabase Auth → Email Templates. Set **Magic link or OTP** and **Confirm sign up** to code-only bodies. Use the subject “Your CamBuzz verification code” and this HTML in both templates.

```html
<p>Your CamBuzz verification code is <strong>{{ .Token }}</strong></p>
<p>Enter it in CamBuzz. Never share it with anyone.</p>
```

Alternatively, on a trusted machine with SUPABASE_ACCESS_TOKEN in the environment, run `node scripts/configure-email-otp.mjs --apply` to replace both templates on project fflzxjtlrknrpyxndvfk with branded emails. Omit --apply for a read-only check. Do not commit this token. The script does not change SMTP, other templates or password recovery. Leave email confirmations enabled. Configuring OTP does not increase the email quota.

Run `python tests/email_otp.py http://127.0.0.1:3000/` against a local build to test simulated OTP delivery and verification. Test actual delivery separately after configuring Supabase.

## CamBuzz iPhone client

For the native app, add the exact redirect `app.cambuzz.campus://auth/finish` under Supabase Authentication → URL Configuration → Redirect URLs. Keep the existing HTTPS root and recovery redirects. The identity provider still redirects to Supabase. Only the final PKCE handoff to the iPhone app uses the custom scheme. The client sends this request through an Apple system authentication session and returns the short-lived code to the original web view. Verify the full round trip on a signed build before enabling a campus pilot. Android and Safari keep the normal HTTPS redirect.
