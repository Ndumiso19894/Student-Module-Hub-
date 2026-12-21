# Student Module Hub document thumbnails

The thumbnail workflow is intentionally manual. Do not run it until the Google Drive → MEGA4 migration has completed and its verification report has passed.

## Design

- Original study files remain on MEGA1–MEGA5 and are never renamed, moved, or deleted by this workflow.
- Generated JPEG previews and the manifest are stored directly in the exact Google Drive folder URL supplied when the workflow is started. No extra subfolder is created.
- Thumbnail filenames use the MEGA node reference, for example mega4_<node-id>.jpg.
- A manifest records original file size and timestamp. Unchanged originals are skipped on later runs; changed originals are rendered again.
- The Android app retrieves previews through the authenticated drive-materials function and caches them locally. Supabase Storage is not used for image files.
- The local app cache is bounded by the existing 200 MB Studymate cache policy.

## Supported inputs

PDF, Word, PowerPoint, Excel, CSV, TXT, RTF, OpenDocument, EPUB, and common image formats. PDF and Office files use a first-page/first-slide/first-sheet preview where conversion succeeds. Unsupported or unconvertible files receive a compact file-type cover.

VPN, credential, secret, token, session, authentication, and configuration paths are excluded. The renderer works on temporary copies and never writes back to MEGA.

## GitHub Actions

Run the Generate MEGA document thumbnails workflow from Actions only after the migration is verified.

Required repository secrets:
- RCLONE_CONFIG_B64 containing the gdrive_imports: remote with write access to the Student Module Hub root.
- MEGA_EMAIL / MEGA_PASSWORD.
- MEGA2_EMAIL / MEGA2_PASSWORD.
- MEGA3_EMAIL / MEGA3_PASSWORD.
- MEGA4_EMAIL / MEGA4_PASSWORD.
- MEGA5_EMAIL / MEGA5_PASSWORD.\n- MEGA6_EMAIL / MEGA6_PASSWORD.\n- MEGA7_EMAIL / MEGA7_PASSWORD.

Accounts without credentials are reported as unavailable; they are not silently treated as scanned. The run summary and manifest are uploaded as a GitHub Actions artifact. Re-running the workflow is incremental.

The Google service account used by the drive-materials Edge Function must retain read access to the configured Drive root so the app can retrieve the generated images.
