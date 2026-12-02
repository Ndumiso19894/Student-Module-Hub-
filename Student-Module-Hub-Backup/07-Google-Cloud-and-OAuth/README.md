# Google Cloud, OAuth and Drive recovery

## What was exported

- The live Supabase Auth Google provider client ID and enabled state (the secret itself is redacted).
- The Android package name and the original APK signing certificate SHA-1/SHA-256.
- The Supabase Auth redirect allow-list and the Android custom-scheme callback.
- The Drive API scope and service-account authentication design used by the Edge Functions.
- The required GitHub Actions secret names.

See `google-integration-inventory.json` for the machine-readable inventory.

## What could not be exported

No Google Cloud Console/API connection is authorised. The following must be read from the console
and stored in the owner's secure records:

- Google Cloud **project ID** (the project number `1011899740096` is inferred from the OAuth client ID
  prefix and must be verified).
- OAuth consent-screen app name, support email, publishing status, authorised domains and scopes.
- The complete enabled-API list and any API/application restrictions.
- The Android OAuth client ID and the Web OAuth client secret.
- Service-account email, private key and the study-library Drive folder ID (these exist as Supabase
  Edge Function secret names but their values are not exportable).

No Firebase configuration exists in this repository, so Firebase is not part of this build.

## Recreate the Google integration

1. In Google Cloud Console, select or create the project. Record its project ID and project number.
2. Enable **Google Drive API**. Configure the OAuth consent screen and add the scopes needed for
   Google sign-in. Keep the app in the same publishing state as before; do not publish publicly
   without review.
3. Create/retain a **Web application** OAuth client:
   - Client ID: `1011899740096-etf12q68pviniq0p5sd0pflnubs9uk34.apps.googleusercontent.com`
     (or create a replacement and update Supabase/GitHub if the original is unavailable).
   - Authorised redirect URI: `https://kcejjvrbuuynwxobafzg.supabase.co/auth/v1/callback`.
   - Copy the client secret directly into Supabase Auth → Google. Never put it in the APK or Git.
4. Create an **Android** OAuth client for package `org.studentmodulehub.app` with signing certificate
   SHA-1 `7a43c65d3dd8ec6037f78a0307ddb7d0d757ac54`. Add the SHA-256
   `16b9425f9c8072f295a6631b409b830f2ef9e46a15f75145a455edecce17a900` to the owner's records.
5. In Supabase Auth → URL Configuration, restore:
   - `org.studentmodulehub.app://auth/confirm`
   - `org.studentmodulehub.app://auth/recovery`
   - `org.studentmodulehub.app://auth/google`
6. Create a Google service account for the Drive gateway, create a JSON key, and store the email and
   private key directly as Supabase Edge Function secrets `GOOGLE_SERVICE_ACCOUNT_EMAIL` and
   `GOOGLE_SERVICE_ACCOUNT_PRIVATE_KEY`. Share the private study-library folder with that service
   account as **Viewer**. Set `GOOGLE_DRIVE_FOLDER_ID` to the study-library root folder ID.
7. Set the GitHub Actions secret `GOOGLE_WEB_CLIENT_ID` to the Web client ID before building a
   release. The other build secrets are listed in `08-Android-Signing/README.md`.

## Important distinction

The Google Drive folder used as the **backup destination**
(`1h0YzbZb7iGvi6pJXudTQ4hod9MTO_gHn`) is not necessarily the private study-library source folder
used by the app. Both must be recorded separately; only the backup destination ID was available for
this export.
