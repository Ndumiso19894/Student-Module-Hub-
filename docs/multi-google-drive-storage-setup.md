# Multi-provider document storage setup

This feature is staged on `feature/telegram-auto-cycle-batches` and remains inactive until its PR is merged, the Supabase migration/function are deployed, and the user completes Google OAuth. The existing primary Drive remains the first document destination.

## Document destinations and the private Drive

The collector keeps private credentials/session/state on the existing `gdrive:student-module-hub` remote. Telegram documents use a separate primary document root, with optional overflow destinations:

- Primary document root: folder ID `1gV343nbi5ByqKonOWlgVhtZQv72hevgn`, exposed to rclone as `gdrive_imports:`
- Additional Drive 2: folder ID `1SY1TA_jtdEvzxjn5qUX1tc6XALO_yNDV`, exposed dynamically as `gdrive2:`
- Additional Drive 3: folder ID `11F1HedcCPB6yxxfGPPfR38KEq9bIbuco`, exposed dynamically as `gdrive3:`
- MEGA: exposed as `mega:` after its account credentials are added as protected GitHub Actions secrets and its account row is registered in `storage_accounts`

The primary `gdrive_imports:` remote must point directly at the primary document folder. Do not create an extra parent folder. The collector creates one folder per Telegram group beneath that root, then its category folders. The additional destinations are overflow destinations; existing files are never moved.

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

6. Create an API key for Google Picker. Under website restrictions, allow both `https://kcejjvrbuuynwxobafzg.supabase.co/*` and `https://docs.google.com/*` (Picker renders inside a Google-hosted iframe). Under API restrictions, allow both Google Picker API and Google Drive API.
7. Record the Google Cloud project number.

The implementation uses `drive.file` plus Google Picker. The user must select the exact supplied folder in the Picker; this grants per-file/folder access instead of unrestricted access to the whole Drive. The function verifies the selected folder ID and confirms that the connected account can add files.

## Supabase Edge Function secrets

Set these secrets in the Supabase project:

- `GOOGLE_DRIVE_OAUTH_CLIENT_ID`
- `GOOGLE_DRIVE_OAUTH_CLIENT_SECRET`
- `GOOGLE_DRIVE_OAUTH_REDIRECT_URI`
- `GOOGLE_PICKER_API_KEY`
- `GOOGLE_CLOUD_PROJECT_NUMBER`

The existing `SUPABASE_SERVICE_ROLE_KEY` is already referenced by the collector workflow. Do not place Google refresh tokens or the Google client secret in Android code, the repository, or ordinary database rows.

## GitHub Actions Drive configuration

The `RCLONE_CONFIG_B64` repository secret was already updated on 1 December to include both remotes:

- `gdrive:` points to the existing `student-module-hub` folder, used only for private credentials, session and state.
- `gdrive_imports:` points directly to primary document folder ID `1gV343nbi5ByqKonOWlgVhtZQv72hevgn`.

Do not regenerate or replace this secret unless a verification shows that `gdrive_imports:` is missing. The working rclone configuration backup is stored in Google Drive at `student-module-hub/.telegram_collector_private/rclone.conf`.

The workflow now defaults to `gdrive_imports:`. A repository variable named `IMPORTS_REMOTE` is optional and should only be used if you intentionally want a different document root. The workflow obtains `gdrive2:` and `gdrive3:` configuration at runtime from the Supabase OAuth worker endpoint; do not put their refresh tokens in GitHub secrets.

## MEGA setup

MEGA is an optional backend-only overflow destination. It adds no app screens or storage selectors. Configure these two GitHub Actions repository secrets under **Settings → Secrets and variables → Actions**:

- `MEGA_EMAIL`: the MEGA sign-in email (`msanindumiso27@gmail.com`).
- `MEGA_PASSWORD`: the MEGA account password.

Do not put the password in source code, a database row, a chat message, or the rclone config backup in Google Drive. The workflow uses `rclone obscure` in the runner and writes the generated config with owner-only permissions. The workflow does not enable MEGA unless both secrets exist.

After applying `20261204120000_mega_storage_provider.sql`, register the MEGA account as a non-primary `storage_accounts` row with `provider='mega'`, `mega_email` set to the sign-in email, `rclone_remote_name='mega:'`, `folder_id=NULL`, `enabled=true`, and `connection_status='connected'`. The row must be created by the authenticated administrator; do not reuse or change the existing primary Drive row. Run a manual collector workflow after adding the secrets to verify `rclone lsd mega:` and the account quota before relying on automatic routing.

MEGA does not expose the file hashes used by rclone's Drive backend. The collector therefore skips MEGA hash indexing and relies on its SHA-256 upload ledger in `telegram_document_storage` for documents uploaded by Student Module Hub. Files already present in MEGA outside this collector cannot be content-deduplicated by hash; filename collision handling remains in place.

## OAuth publishing status

Google OAuth projects left in **Testing** issue refresh tokens that expire after seven days when Drive scopes are requested. That would interrupt unattended collection. Before relying on automatic uploads, publish the OAuth consent screen to **In production**. The `drive.file` scope is the recommended per-file scope; do not replace it with the broad `drive` scope.

## Activation sequence

1. Ensure the existing multi-account foundation migration `20261203090000_multi_google_drive_storage_foundation.sql` is applied (the matching copy is kept under `backend/migrations/`).
2. Apply the MEGA provider extension `supabase/migrations/20261204120000_mega_storage_provider.sql` (matching copy under `backend/migrations/`).
3. Deploy `supabase/functions/drive-account-oauth/index.ts` with JWT verification disabled at the gateway. The function performs its own administrator JWT checks for account connection and requires the service-role key for worker configuration.
4. Add the two supplied folder IDs from the app's **Administrator → Google Drive storage** screen. Connect each Google account and select the exact folder in Google Picker.
5. Refresh Storage Management and confirm both accounts show as connected.
6. The collector workflow runs in `auto` mode. It only activates multi-Drive routing after at least one secondary account is connected and its runtime rclone config is available. If the migration or OAuth function is unavailable, it continues using the primary Drive.
7. The existing primary Drive remains priority 1. Additional accounts are selected by priority when available storage would fall below the configured reserve plus the incoming file size.

## Data handling

- Existing files are not moved.
- Each new document is routed to one Drive destination only.
- SHA-256 fingerprints and stable remote paths protect against duplicate uploads on retries.
- The database records each new file's account and remote path.
- Google refresh tokens are stored in Supabase Vault. A temporary rclone configuration is assembled for the collector run and written with owner-only file permissions.
- MEGA credentials are supplied as GitHub Actions secrets and are never stored in ordinary database rows or committed files.
