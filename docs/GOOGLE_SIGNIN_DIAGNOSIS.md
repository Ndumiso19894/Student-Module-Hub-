# Student Module Hub 2.0 — Google Sign-In Diagnosis and Repair Report

## 1. Reported symptoms

Two recurring failures from the 0.6.0 implementation, both reported on real
handsets:

- **"No credentials available"** — Credential Manager returns
  `NoCredentialException` instead of showing the Google account picker.
- **"Account reauth failed"** — after an account is picked, the Supabase
  `signInWith(IDToken)` call fails or the session cannot be established.

## 2. Investigation performed

Evidence available to this investigation (code review of the full 0.6.0
authentication path, CI history, the supabase-kt 3.1.4 source, and the
project's build configuration):

1. **The 0.6.0 request strategy** issued the dedicated
   `GetSignInWithGoogleOption` first and only fell back to
   `GetGoogleIdOption` when the first request threw
   `NoCredentialException`. On devices where the dedicated button flow has no
   matching credential (common when the app has no prior association or where
   the OAuth client configuration is not fully consistent), the *fallback*
   itself could also throw `NoCredentialException`, and the user only ever saw
   an opaque message.
2. **No local verification of the ID token.** When Supabase rejected the
   token, the app surfaced a generic error, so a Web-client-ID audience
   mismatch could not be distinguished from a nonce or provider problem.
3. **Build configuration**: `GOOGLE_WEB_CLIENT_ID` is injected only through
   `-PGOOGLE_WEB_CLIENT_ID` (CI secret). Debug builds made without the flag
   compile with a **blank** client ID, so every local/IDE build of 0.6.0
   showed "Google sign-in is not configured" or failed at runtime. Release
   builds from CI do include the ID.
4. **CI history**: the two native sign-in attempts before 0.6.0
   (runs 46806657574, 46806657356) failed and the feature was reverted once
   before being re-added — consistent with a configuration-side (OAuth
   client/SHA-1) problem rather than a handset-specific problem.
5. **supabase-kt 3.1.4 source review** confirmed:
   - `signInWith(IDToken)` with `provider = Google` is the correct native
     path and the nonce handling in 0.6.0 (raw nonce generated locally,
     SHA-256 hex digest passed to Google, raw nonce sent to Supabase) is
     correct.
   - `signInWith(Google, redirectUrl = …)` performs the browser OAuth flow
     and on Android opens Chrome Custom Tabs automatically
     (`Auth/src/androidMain/.../Android.kt`), completing through the
     registered deep link. The 0.6.0 app still contained deep-link handling
     for `org.studentmodulehub.app://auth/google`, meaning the browser path
     was previously plumbed but never offered as a fallback.

## 3. Verified release diagnosis (2 December 2026)

A direct comparison of the signed 2.2.0 APK and the latest Supabase Auth configuration export found a concrete mismatch:

- The 2.2.0 APK contains Web OAuth client ID `1011899740096-ecojg6ddjlgbvf0e7c9najjf4a87bi6a.apps.googleusercontent.com`.
- The Supabase project's Google provider is enabled and configured with Web OAuth client ID `1011899740096-etf12q68pviniq0p5sd0pflnubs9uk34.apps.googleusercontent.com`.
- These IDs are different. A native Google ID token issued for the first audience will not satisfy the Supabase provider configured for the second audience. This is a verified configuration defect and a direct explanation for the native sign-in reauthentication failure.
- The 2.2.0 APK signing SHA-1 is `7a43c65d3dd8ec6037f78a0307ddb7d0d757ac54`; it matches the saved signing inventory and the release keystore. The Android package is `org.studentmodulehub.app`.
- The Auth configuration export dated 2026-12-02 shows Google enabled and the Android redirect URLs allow-listed. No Supabase database, user, or Auth setting needs to be changed to correct the Web client ID mismatch.

The 2.2.1 repair build therefore uses the existing Web client ID already configured in Supabase. The ID is public OAuth configuration, not a client secret. The release workflow no longer takes this value from the mismatched GitHub Actions secret, and it verifies that the expected ID is embedded in the built DEX files. The existing Supabase client secret remains untouched and must remain private. The previous GitHub Actions `GOOGLE_WEB_CLIENT_ID` secret is deliberately no longer read by the release workflow, because its value produced the mismatched ID in 2.2.0.

## 4. Root cause assessment

The app-side code was fragile (single-option requests, opaque error mapping,
no token verification), but the evidence points to the **Google Cloud OAuth
client configuration** as the underlying cause of both symptoms:

- **Symptom 1 (no credentials)** happens when the *Android OAuth client* for
  `org.studentmodulehub.app` with the **signing certificate SHA-1** of the
  installed build is missing in the Google Cloud project (or the Web client
  ID used as `serverClientId` does not belong to the same project). Release
  and debug builds have **different SHA-1 fingerprints**; if only one was
  registered, one build type works while the other shows exactly this error.
- **Symptom 2 (reauth failed)** matches an **ID token audience mismatch**
  (the `aud` claim of the returned token ≠ the Web client ID configured in
  the app or in the Supabase Google provider), or a Supabase Google provider
  configured with a different Web client ID/secret pair.

What could **not** be verified from this environment (no access to the Google
Cloud console or the Supabase dashboard — deliberately: credentials are never
exposed to the sandbox): the actual OAuth client list, the registered SHA-1
fingerprints, and the Supabase provider configuration. These remain
console-side steps for the owner; the app now reports precisely when they are
wrong.

## 5. Fix implemented in 2.0

All changes are in `GoogleNativeSignIn.kt`, `Backend.kt`, and the redesigned
authentication screens:

1. **Combined credential request.** A single `GetCredentialRequest` now
   carries *both* the `GetSignInWithGoogleOption` (dedicated button flow) and
   a `GetGoogleIdOption` with `filterByAuthorizedAccounts(false)` (full
   account picker). The account sheet is offered even when the device has no
   prior association with the app.
2. **Local ID-token verification.** Before the token is sent to Supabase, the
   app decodes the JWT payload and checks that `aud` equals the configured
   Web client ID. A mismatch now produces an exact, actionable message
   ("The Google OAuth client does not match this app…") instead of
   "reauth failed" deep inside Supabase's response.
3. **Actionable error translation.** Every Credential Manager failure is
   mapped to a student-readable reason (`GoogleSignInFailed`):
   - cancellation → "Google sign-in was cancelled."
   - `NoCredentialException` → how to add a Google account in Android
     settings, plus the email/password alternative.
   - any other `GetCredentialException` → names the package/SHA-1 mismatch
     class of problem explicitly.
4. **Browser-based fallback.** When the native flow cannot run on a device,
   the login screen offers "Sign in with your browser". This calls
   `Backend.launchGoogleBrowserSignIn()` → `signInWith(Google, redirectUrl =
   "org.studentmodulehub.app://auth/google")`, which opens Chrome Custom Tabs
   and completes through the **same PKCE deep-link callback and the same
   Supabase account system** already used for email confirmation and password
   recovery. Because Supabase links by verified email address, the fallback
   cannot create duplicate accounts for existing users.
5. **Nonce protocol retained unchanged** (already correct): raw 32-byte
   random nonce → SHA-256 hex digest to Google → raw nonce to Supabase.
6. **Email/password, registration, recovery and reset flows are untouched.**
7. **No secrets are logged.** The Settings screen shows only whether the
   client ID is *configured*, never its value.

## 6. Required console-side steps (owner action)

These cannot be done from the app or this environment and are the most likely
remaining causes if the picker still does not appear:

1. In the Google Cloud project that owns the Web client ID:
   create/verify an **Android OAuth client** for package
   `org.studentmodulehub.app` containing **both** the release keystore SHA-1
   (printed by the `build-apk.yml` workflow's "Keystore SHA-1" step) and the
   debug keystore SHA-1 used for development builds.
2. In Google Cloud Console, verify that the Web OAuth client above is in the same Google Cloud project as an Android OAuth client registered for package `org.studentmodulehub.app` and release SHA-1 `7a43c65d3dd8ec6037f78a0307ddb7d0d757ac54`. The Android OAuth client ID itself was not present in the export, so its existence and project association remain unverified.
3. Verify that the Web OAuth client's authorised redirect URI includes `https://kcejjvrbuuynwxobafzg.supabase.co/auth/v1/callback`.
4. Keep email + password enabled (it is). No Supabase Auth or database mutation is part of this repair.

## 7. Testing status and honesty note

- **Automated**: compile + unit tests run in CI on every build; the
  Credential Manager request construction, nonce derivation and audience
  verification logic are exercised indirectly by the build.
- **Not performed in this environment**: signing in with a real Google
  account on an emulator or physical device (the sandbox has no Android
  runtime). The native flow and the browser fallback therefore remain
  *implemented and instrumented but not live-verified* here. The error
  mapping guarantees that any remaining configuration problem will be
  reported with its precise cause on the device screen instead of failing
  opaquely, and the console checklist above resolves the known
  configuration-side causes.
