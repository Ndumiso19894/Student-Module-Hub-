# Automatic Telegram study-document collector

The collector runs every 15 minutes through GitHub Actions and uses the existing Telethon user-account session and Google Drive folders.

Each scheduled execution has a **12-minute collection budget**, a **120-document-message limit**, and a **20-minute GitHub Actions hard timeout**. The collector saves its message cursor and file fingerprints after each three-document batch, then resumes on the next scheduled run. It rotates the starting group between runs so a large module history cannot permanently delay the other selected groups. A group left in `scanning` for more than 30 minutes is marked `paused` at the next startup; its saved cursor is retained. These limits apply to one execution, not the overall collection, so the full selected history is still collected over multiple runs without restarting from the beginning.


## Group discovery and administrator selection

On every run, the collector refreshes the list of Telegram groups visible in the main chat list (folder=0) and synchronises their IDs and titles with the private administrator controls in Supabase.

The administrator selects the groups in Student Module Hub → Administrator → Telegram group manager. Newly joined groups appear after a collector run, but are never selected automatically. Only selected, active groups have their document history scanned. Unselected groups are not history-scanned.

Archived chats are excluded by requesting only folder 0. Private one-to-one chats and broadcast channels are excluded. If a group is archived, it is not scanned while it remains in Archive.

The Admin panel can save the selected groups, pause/resume collection and request a run. A request is picked up by the next scheduled collector run; the schedule is approximately every 15 minutes. For an immediate run, use GitHub Actions → Telegram collector → Run workflow.

## Document discovery and historical collection

The collector searches the full available document history only for selected, active groups, regardless of when a document was posted. It uses Telegram's document filter, so ordinary text messages are not iterated as part of the collection scan.

The first scan of each selected group starts from its oldest available document. A saved per-group document-message cursor allows later runs to resume interrupted scans and continue checking for newer documents. A scan that cannot finish within the GitHub Actions run continues from its saved position on the next run. The manual `backfill` mode resets only the selected groups' message cursors so previously skipped attachments can be revisited; it preserves saved file hashes and existing Drive files, so duplicates are skipped rather than overwritten.

Supported document attachments include PDF, DOC/DOCX/DOCM, PPT/PPTX/PPTM, XLS/XLSX/XLSM, ODT/ODS/ODP, RTF, TXT, CSV and EPUB. Images, ZIP/RAR/7Z archives, video, audio and voice-note media are not collected. Files larger than 500 MB are skipped by default. Documents that do not match a known category are retained in the group's Others folder instead of being discarded. The collector processes groups sequentially to protect group lifecycle and cursor state. Within each group it downloads up to three documents concurrently and uploads up to two files concurrently. It checks pause/cancel controls once per three-document batch, publishes progress at batch checkpoints, and atomically saves the cursor and fingerprints once per batch. This keeps resource use bounded while removing per-document state uploads and repeated control polling.

## Temporary module-group lifecycle

For `download_candidates` and `auto_pipeline`, exact-match module groups are joined in batches of up to 10. The app exposes `Start Automatic Module Pipeline`, which reads the Drive module CSV, searches pending module codes in batches, queues only exact 100% matches, downloads their documents and exits app-joined groups. The separate `download` mode is reserved for groups already selected in the joined-groups screen. Each group is scanned sequentially. After a group's document history has completed—including individual files skipped after three failed download attempts—the collector exits the group if and only if this automation joined it, then removes that chat from this Telegram account's dialog list. It records the exit and chat-removal outcome in `telegram_groups.lifecycle_status` and `chat_deleted_at`.

Groups that were already joined before this run are never exited or deleted. If a scan is paused, cancelled, or interrupted by a group-history error, the group remains joined so the next run can safely resume from its saved cursor. A failed join is attempted three times and then recorded before the next candidate batch is attempted. A failed exit or chat removal is recorded and retried by the final cleanup pass; a chat is never removed before the account's exit has succeeded or Telegram reports that it has already left.

A document-level download or upload error is retried three times total. If all attempts fail, its Telegram message ID and error are persisted in the collector state, the cursor advances past that file, and collection continues with the next document in the same group.

## Duplicate detection

Before collection, the collector reads file hash metadata for files already stored in the destination folder. Each downloaded document is fingerprinted using MD5 and SHA-256.

- If identical content already exists anywhere in the destination tree, it is skipped, even if it was shared in another group or has a different filename.
- The SHA-256 and MD5 fingerprints are saved in the collector state for subsequent runs.
- If a different document has the same filename in a group folder, the collector adds its Telegram message ID to the filename instead of overwriting the existing file.
- Existing group folders are reused; they are not recreated or overwritten.

Google Drive's MD5 metadata is used to compare against files already in Drive; SHA-256 is also calculated and retained in the state file for files collected by this version.

## Google Drive destination

The collector uses two separate Google Drive remotes:

- `gdrive:` is the primary/private storage. Credentials, the Telethon session and collector state remain in `MyDrive/student-module-hub/.telegram_collector_private/`. The state file is `download_state_github_actions.json`.
- `gdrive_imports:` is the document destination. Its rclone `root_folder_id` must be set directly to the intended Student Module Hub destination folder (currently recorded as `1gV343nbi5ByqKonOWlgVhtZQv72hevgn`). Do not add another parent folder. The collector creates/reuses one folder per exact Telegram group title, then category folders inside it.

The GitHub Actions workflow defaults `IMPORTS_REMOTE` to `gdrive_imports:`. A repository variable with the same name can override it if the document root changes. The private files always remain on `gdrive:student-module-hub`.

Only duplicate titles among selected groups prevent collection, because those groups would otherwise share the same destination folder.

## Multi-Drive overflow storage

The private `gdrive:` remote continues to hold the Telegram session, credentials and state. Telegram documents are stored under the separate primary document root `gdrive_imports:` (folder ID `1gV343nbi5ByqKonOWlgVhtZQv72hevgn`). Two additional account folders are preconfigured in the app:

- Google Drive 2: folder ID `1SY1TA_jtdEvzxjn5qUX1tc6XALO_yNDV`, remote `gdrive2:`
- Google Drive 3: folder ID `11F1HedcCPB6yxxfGPPfR38KEq9bIbuco`, remote `gdrive3:`

The primary document Drive is always tried first. If it cannot fit a file while retaining its configured free-space reserve, the router tries connected secondary accounts in priority order. Existing files are never moved. New upload destinations and SHA-256 records are stored in Supabase so retries reuse the same remote path.

Secondary rclone remotes are generated at run time by the `drive-account-oauth` Supabase Edge Function from refresh tokens stored in Supabase Vault. They are not stored in the repository or in the Android app. The router stays in `auto` mode and uses only the primary document Drive until at least one secondary account is connected.

See `docs/multi-google-drive-storage-setup.md` for Google Cloud OAuth, Supabase secrets, the GitHub `RCLONE_CONFIG_B64` update, and the `IMPORTS_REMOTE=gdrive_imports:` repository variable.

## One-time Google Drive OAuth setup

GitHub Actions uses the rclone configuration stored in the repository Actions secret `RCLONE_CONFIG_B64`. The collector also requires the Supabase service-role key in the repository Actions secret `SUPABASE_SERVICE_ROLE_KEY` so it can synchronise group metadata, read the administrator's selected group IDs and request temporary secondary Drive configuration. Google refresh tokens remain in Supabase Vault. The Supabase URL is configured in the workflow. Never commit the rclone config, OAuth refresh token, Supabase service-role key, Telegram API hash, credentials JSON, or Telethon session.

## Schedule and manual test

The workflow is scheduled every 15 minutes. GitHub scheduled workflows are best-effort and can be delayed during high-load periods. A manual run can be started from the Actions tab using **Run workflow**.

The first document scan may take multiple runs if groups contain large document histories. Progress is atomically checkpointed after each three-document batch. A crash during a batch may cause that small batch to be checked again; per-folder MD5 listings and the stored SHA-256 index prevent re-uploading identical files.
