# Automatic Telegram study-document collector

The collector runs hourly through GitHub Actions and uses the existing Telethon user-account session and Google Drive folders.

## Group discovery

There is no hard-coded group list. On every run, it enumerates every Telegram group visible in the main chat list (folder=0). It automatically includes groups joined since the previous run, regardless of how many there are.

Archived chats are excluded by requesting only folder 0. Private one-to-one chats and broadcast channels are excluded. If a group is archived, it is no longer scanned while it remains in Archive.

When a group is seen for the first time, the collector scans the message history available to the account. On later runs, it scans only messages newer than that group's saved message ID.

## Files collected

Only document attachments with these extensions are accepted: PDF, DOC/DOCX, PPT/PPTX, XLS/XLSX, ODT/ODS/ODP, RTF, TXT and CSV.

Photos, images, videos, audio, voice notes, ZIP files and other unsupported media are ignored. Documents without a filename can be named using their Telegram message ID and MIME type.

## Google Drive destination

MyDrive/student-module-hub/Telegram Imports/<exact Telegram group title>/

Each folder uses the Telegram group title. Path separators in a title are replaced because they cannot be used safely inside a single folder name. Duplicate active group titles cause the run to stop rather than silently merge two groups.

Credentials and the Telethon session remain in MyDrive/student-module-hub/.telegram_collector_private/. The collector state is stored there as download_state_github_actions.json.

## One-time Google Drive OAuth setup

GitHub Actions cannot mount a Colab Drive. Configure rclone OAuth for the same Google account that owns the student-module-hub folder:

1. On a trusted computer, install rclone and run rclone config.
2. Create a Google Drive remote named gdrive; complete Google OAuth using the correct Google account.
3. Confirm: rclone lsf gdrive:student-module-hub/.telegram_collector_private. It must list telegram_credentials.json and telegram_account.session.
4. Base64-encode the complete rclone config:
   - Linux/macOS: base64 -w 0 ~/.config/rclone/rclone.conf
   - Windows PowerShell: [Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:APPDATA\rclone\rclone.conf"))
5. In this repository, open Settings → Secrets and variables → Actions → New repository secret.
6. Name it RCLONE_CONFIG_B64 and paste the base64 output as its value.

Never commit the rclone config, OAuth refresh token, Telegram API hash, credentials JSON, or Telethon session.

## Enable and test

1. Ensure the workflow is committed to the repository's default branch.
2. Open Actions → Student Module Hub - Telegram document collector.
3. Select Run workflow for the first test.
4. Inspect the logs. They should show the number of active groups discovered and each group scanned.
5. Subsequent runs are scheduled hourly.

GitHub scheduled workflows are best-effort and can be delayed during high-load periods. This schedule runs at minute 37 of each hour in Africa/Johannesburg time.
