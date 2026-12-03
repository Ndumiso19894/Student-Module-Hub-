# Multi-Google-Drive storage setup

This feature is staged on `feature/multi-google-drive-storage`. It is not merged, deployed, or active. The existing primary Drive and collector workflow remain unchanged.

## Google Cloud preparation

1. Open the Google Cloud project used for Student Module Hub.
2. Enable **Google Drive API** and **Google Picker API**.
3. Configure the OAuth consent screen. Request only:
   - `openid`
   - `email`
   - `profile`
   - `https://www.googleapis.com/auth/drive.file`
4. Create or use a **Web application** OAuth client.
5. Add this exact authorised redirect URI:

   `https://kcejjvrbuuynwxobafzg.supabase.co/functions/v1/drive-account-oauth/callback`

6. Create an API key for Google Picker. Restrict it to the Google Picker API and the Supabase function origin.
7. Record the Google Cloud project number.

The implementation uses `drive.file` plus Google Picker. The user must select the exact supplied folder in the Picker; this grants per-file/folder access instead of unrestricted access to the whole Drive. The function verifies the selected folder ID and confirms that the connected account can add files.

## Supabase Edge Function secrets

Set these secrets in the Supabase project:

- `GOOGLE_DRIVE_OAUTH_CLIENT_ID`
- `GOOGLE_DRIVE_OAUTH_CLIENT_SECRET`
- `GOOGLE_DRIVE_OAUTH_REDIRECT_URI`
- `GOOGLE_PICKER_API_KEY`
- `GOOGLE_CLOUD_PROJECT_NUMBER`

The existing `SUPABASE_SERVICE_ROLE_KEY` is already used by the collector workflow. Do not place Google refresh tokens or the Google client secret in Android code, the repository, or ordinary database rows.

## OAuth publishing status

Google OAuth projects left in **Testing** issue refresh tokens that expire after seven days when Drive scopes are requested. That would interrupt unattended collection. Before relying on automatic uploads, publish the OAuth consent screen to **In production**. The `drive.file` scope is the recommended per-file scope; do not replace it with the broad `drive` scope.

## Activation sequence

1. Review and apply `backend/migrations/20261203_multi_google_drive_storage_foundation.sql` to Supabase.
2. Deploy `supabase/functions/drive-account-oauth/index.ts` with JWT verification disabled at the gateway. The function performs its own administrator JWT checks for account connection and requires the service-role key for worker configuration.
3. Add the two supplied folder IDs from the app's **Administrator → Google Drive storage** screen. Connect each Google account and select the exact folder in Google Picker.
4. Refresh Storage Management and confirm both accounts show as connected.
5. The collector workflow runs in `auto` mode. It only activates multi-Drive routing after at least one secondary account is connected. If the migration or OAuth function is unavailable, it continues using the existing primary Drive.
6. The existing primary Drive remains priority 1. Additional accounts are selected by priority when available storage would fall below the configured reserve plus the incoming file size.

## Data handling

- Existing files are not moved.
- Each new document is routed to one Drive destination only.
- SHA-256 fingerprints and stable remote paths protect against duplicate uploads on retries.
- The database records each new file's account and remote path.
- Google refresh tokens are stored in Supabase Vault. A temporary rclone configuration is assembled for the collector run and written with owner-only file permissions.
- No MEGA storage is included.
