# Student Module Hub document thumbnails

The thumbnail workflow runs automatically on an hourly schedule and can also be started manually. It processes one MEGA account at a time, beginning with MEGA3 and continuing through MEGA7. MEGA1 and MEGA2 are intentionally excluded because their thumbnails have already been completed.

## Design

- Original study files remain on their MEGA accounts and are never renamed, moved, or deleted by this workflow. The current processing queue is MEGA3–MEGA7; MEGA1 and MEGA2 are already complete.
- Generated JPEG previews and the manifest are stored directly in the configured Google Drive folder. No extra subfolder is created.
- Thumbnail filenames use the MEGA node reference, for example mega4_<node-id>.jpg.
- A manifest records original file size and timestamp. Unchanged originals are skipped on later runs; changed originals are rendered again.
- The Android app retrieves previews through the authenticated drive-materials function and caches them locally. Supabase Storage is not used for image files.
- The local app cache is bounded by the existing 200 MB Studymate cache policy.

## Supported inputs

PDF, Word, PowerPoint, Excel, CSV, TXT, RTF, OpenDocument, EPUB, and common image formats. PDF and Office files use a first-page/first-slide/first-sheet preview where conversion succeeds. Unsupported or unconvertible files receive a compact file-type cover.

VPN, credential, secret, token, session, authentication, and configuration paths are excluded. The renderer works on temporary copies and never writes back to MEGA.

## GitHub Actions

The hourly schedule checks MEGA3–MEGA7 for new or changed files. The manifest skips unchanged files; newly added or changed supported files receive thumbnails on the next scheduled check. Accounts are processed sequentially, and the next account starts only after the current account has finished.

Required repository secrets:
- RCLONE_CONFIG_B64 containing the gdrive_imports: remote with write access to the Student Module Hub root.
- MEGA_EMAIL / MEGA_PASSWORD.
- MEGA2_EMAIL / MEGA2_PASSWORD.
- MEGA3_EMAIL / MEGA3_PASSWORD.
- MEGA4_EMAIL / MEGA4_PASSWORD.
- MEGA5_EMAIL / MEGA5_PASSWORD.\n- MEGA6_EMAIL / MEGA6_PASSWORD.\n- MEGA7_EMAIL / MEGA7_PASSWORD.

Accounts without credentials are reported as unavailable; they are not silently treated as scanned. The run summary and manifest are uploaded as a GitHub Actions artifact. Re-running the workflow is incremental.

The Google service account used by the drive-materials Edge Function must retain read access to the configured Drive root so the app can retrieve the generated images.
