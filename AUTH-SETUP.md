# Sign-in setup

Email/password and email magic links use Supabase Auth. Google, Apple and Microsoft buttons check provider availability before redirecting. Unconfigured providers display a message allowing students to use email. After email verification students submit their college details and ID for campus administrator approval. Invitations are optional.

In Supabase Authentication, set the Site URL to your production website and add its exact root URL with a trailing slash to the redirect allowlist. Configure SMTP for delivery outside the project team. Test confirmation and magic-link delivery with a real student address.

Provider credentials belong in Supabase Authentication provider settings, never in frontend environment variables or GitHub.

All three providers use this authorized callback URL for this project.

    https://fflzxjtlrknrpyxndvfk.supabase.co/auth/v1/callback

- Google requires a Google Cloud OAuth web application client ID and client secret. Configure its consent screen and authorized callback URL. While in testing mode, add permitted test users.
- Apple requires an Apple Developer account, a Services ID, website domain configuration, and an OAuth client secret generated using the Apple signing key. Configure the callback URL and renew the client secret before expiration. Hide My Email addresses require an invitation to join a college.
- Microsoft requires an Entra app registration, client ID, secret, supported account types and callback URL. Enable Azure in Supabase and select the appropriate tenant. The application requests the email scope.

Provider login must be verified on the deployed website after credentials are configured. Check login, cancellation, return to the app, college enrollment and sign-out for each provider. Local builds cannot validate external provider credentials or email delivery.
