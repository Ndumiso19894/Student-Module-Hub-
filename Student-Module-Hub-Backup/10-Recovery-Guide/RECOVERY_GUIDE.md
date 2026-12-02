# Student Module Hub — Disaster-Recovery Guide

Backup date: **2026-12-02 UTC**
Backup destination: <https://drive.google.com/drive/folders/1h0YzbZb7iGvi6pJXudTQ4hod9MTO_gHn>
Local folder name: `Student-Module-Hub-Backup/`

## 1. Authoritative identifiers

| Item | Value |
|---|---|
| GitHub repository | `Ndumiso19894/Student-Module-Hub-` |
| Production branch / commit | `main` / `20bd5000640cb24ed2b7b0fdd769f00b93cfe3b8` |
| Supabase project ref | `kcejjvrbuuynwxobafzg` |
| Supabase URL | `https://kcejjvrbuuynwxobafzg.supabase.co` |
| Supabase region / PostgreSQL | `eu-west-1` / PostgreSQL 17.11 |
| Android application ID | `org.studentmodulehub.app` |
| Release | `0.6.0`, versionCode `5` |
| Original release workflow | <https://github.com/Ndumiso19894/Student-Module-Hub-/actions/runs/46812950602> |
| Original APK artifact | `Student-Module-Hub-release-apk` (artifact ID `15570844683`) |
| Backup Drive folder ID | `1h0YzbZb7iGvi6pJXudTQ4hod9MTO_gHn` |
| OAuth Web client ID | `1011899740096-etf12q68pviniq0p5sd0pflnubs9uk34.apps.googleusercontent.com` |
| Signing certificate SHA-1 | `7a43c65d3dd8ec6037f78a0307ddb7d0d757ac54` |
| Signing certificate SHA-256 | `16b9425f9c8072f295a6631b409b830f2ef9e46a15f75145a455edecce17a900` |

## 2. Backup contents and recovery method

| Folder | Contents | Restore type |
|---|---|---|
| `01-Source-Code` | All-refs Git bundle (24 refs), `main` source archive, refs and history | Automatic from files |
| `02-Release-APK` | Original signed `0.6.0`/versionCode `5` APK, SHA-256 and certificate metadata | Automatic install; signing key is manual |
| `03-Generated-Images` | Nine WebP images, five vector drawables and five launcher icons | Automatic from files |
| `04-Supabase-Database` | Catalog-derived `schema.sql`, non-sensitive `data.sql`, JSON rows, Auth/settings metadata, encrypted sensitive archive | Automatic SQL/JSON restore; Auth passwords and native `pg_dump` are manual limitations |
| `05-Supabase-Storage` | Private `study-materials` bucket definition, 22 PDF objects (45,768,285 bytes), manifests | Automatic upload to a recreated bucket |
| `06-Supabase-Functions-and-Migrations` | Three Edge Function sources, repository migrations, live migration history, deployed metadata, secret names | Source automatic; secret values manual |
| `07-Google-Cloud-and-OAuth` | Known OAuth/Drive inventory and recreation steps | Mostly manual in Google Cloud Console |
| `08-Android-Signing` | Public release certificate and fingerprints | **Private keystore is manual and not included** |
| `09-Project-Configuration` | Gradle, manifest, workflows, Supabase config, scripts and documentation | Automatic from files; secrets manual |
| `10-Recovery-Guide` | This guide | — |
| `11-Backup-Manifests-and-Checksums` | Manifest, verification results and SHA-256 checksums | Verification |

## 3. Before starting

1. Work in a new directory and keep the backup read-only. Do not restore over a live production
   project or overwrite the only copy of the backup.
2. Verify the files:

   ```sh
   cd Student-Module-Hub-Backup
   sha256sum -c 11-Backup-Manifests-and-Checksums/SHA256SUMS.txt
   ```

3. Obtain the separate encryption passphrase from the owner's password manager/offline safe.
   It is deliberately absent from this backup. Without it, the Auth/cron/full-database archive
   cannot be read.
4. Obtain the owner's secure records for the original Android keystore, Supabase database password,
   service-role key, Google OAuth client secret and Google service-account key. These are not
   recoverable from GitHub or from this backup.

## 4. Restore source code and build the app

```sh
git clone 01-Source-Code/student-module-hub-all-refs.bundle Student-Module-Hub
cd Student-Module-Hub
git checkout main
git rev-parse HEAD   # expect 20bd5000640cb24ed2b7b0fdd769f00b93cfe3b8
```

Alternatively extract `01-Source-Code/student-module-hub-main-20bd500.tar.gz`.

Build requirements: JDK 17, Android SDK platform 35 and Gradle 8.9. The repository intentionally
lacks `gradle/wrapper/gradle-wrapper.jar`; restore the standard wrapper JAR or invoke Gradle 8.9
directly as the workflows do.

```sh
gradle testDebugUnitTest assembleRelease --no-daemon \
  -PGOOGLE_WEB_CLIENT_ID=1011899740096-etf12q68pviniq0p5sd0pflnubs9uk34.apps.googleusercontent.com
```

`gradle.properties` already contains the public Supabase URL and publishable key. Release signing
requires the original keystore and the environment variables documented in
`08-Android-Signing/README.md`.

To reinstall the preserved original APK instead of rebuilding:

```sh
adb install -r 02-Release-APK/Student-Module-Hub-0.6.0-versionCode5-release.apk
```

Verify the APK before installation with `apksigner verify --print-certs`. Its SHA-256 must be
`64613ff3811e4089c552282daf25c2c9cbc755f442aa6e8d33e7680a6fc4db59`.

## 5. Restore the Supabase database

### 5.1 What is available

- `schema.sql` — tables, foreign keys, indexes, constraints, functions, triggers, RLS policies,
  table/column grants and function grants, derived from the live PostgreSQL 17 catalog.
- `data.sql` — all non-sensitive public rows (1,052 rows) as SQL `INSERT` statements.
- `json/` — the same rows in JSON, plus export summary and bucket metadata.
- `encrypted/supabase-sensitive-exports.tar.gz.enc` — `full-database.sql` (schema + all 1,053 rows),
  Auth user records and the private cron shared secret.
- `auth-config.json`, `database-settings.json`, `row-counts.json` — Auth, extension, Realtime,
  storage and row-count metadata.

A native `pg_dump` archive is **not** present because the database password/`SUPABASE_DB_URL` was
not available to the export workflow. The logical SQL export covers every public table, but it is
not a byte-for-byte clone of Supabase-managed schemas.

### 5.2 Restore order

1. Create a new Supabase project (preferably `eu-west-1`, PostgreSQL 17). Record its new project
   ref, database password, anon/publishable key and service-role key.
2. Decrypt the sensitive archive if a complete restore is required:

   ```sh
   cd 04-Supabase-Database/encrypted
   openssl enc -d -aes-256-cbc -pbkdf2 -iter 600000 \
     -in supabase-sensitive-exports.tar.gz.enc \
     -out supabase-sensitive-exports.tar.gz
   tar -xzf supabase-sensitive-exports.tar.gz
   ```

3. Run `schema.sql` once in the new project's SQL editor (or with `psql`). It is intended for a
   fresh project and creates the `on_auth_user_created` trigger.
4. Recreate Auth users from `auth-users.json` using the Supabase Auth Admin API/dashboard. Preserve
   the exported UUIDs where possible. Passwords are not in the export; send each user through the
   password-recovery flow. Review identities/providers before enabling Google sign-in.
5. Run `data.sql`, then the encrypted `drive_importer_cron_auth.sql`. Alternatively, after creating
   Auth users, run the encrypted `full-database.sql`, which contains the schema and every row.
   Review the SQL first; it truncates the listed tables and must never be run blindly against a
   database containing data you need.
6. Compare table counts with `row-counts.json`:
   `colleges 8`, `qualifications 342`, `modules 494`, `documents 25`,
   `document_sources 25`, `drive_import_candidates 106`, `module_requests 0`, `profiles 2`,
   `student_reviews 0`, `telegram_groups 40`, `telegram_group_cancel_requests 8`,
   `telegram_collection_control 1`, `youtube_featured_video 1`,
   `drive_importer_cron_auth 1` (the last only from the encrypted export).
7. Confirm RLS is enabled on every public table and test with separate student and admin accounts.
   The export does not prove that role/RLS behaviour works in a new project.

### 5.3 Auth configuration

Restore the settings in `auth-config.json`: email signup enabled, autoconfirm off, JWT expiry 3600
seconds, refresh-token rotation on, password minimum length 6, TOTP MFA enabled, the three custom
redirect URLs, and the Google provider. Custom SMTP was not configured. The Google client secret
and any future SMTP credentials must be entered manually.

## 6. Restore Supabase Storage

1. Create a private bucket named `study-materials` with a 52,428,800-byte (50 MiB) file limit and
   `application/pdf` as the only allowed MIME type (see `storage-buckets.json`).
2. Upload every file under `05-Supabase-Storage/study-materials/`, preserving the key
   `b745d160-ced0-4fa4-b48a-d483605d84b5/<filename>.pdf`.
3. Verify 22 objects and 45,768,285 bytes. `storage-manifest.json` records each key, size and MD5;
   `storage-manifest-api-export.json` is the independent manifest produced by the export workflow.
4. No custom `storage.objects` RLS policies existed at export time. Keep the bucket private and use
   the service-role Edge Function for authorised access. Do not make the bucket public.

## 7. Restore Edge Functions, migrations and settings

Sources are in `06-Supabase-Functions-and-Migrations/functions/`:

```sh
supabase link --project-ref kcejjvrbuuynwxobafzg
supabase functions deploy drive-materials --no-verify-jwt
supabase functions deploy drive-importer --no-verify-jwt
supabase functions deploy telegram-workflow-trigger
```

Use the deployed metadata in `deployed-edge-functions.json` to confirm versions and `verify_jwt`
settings. `drive-materials` and `drive-importer` have JWT verification disabled; the Telegram
trigger requires it.

Recreate the Edge Function secrets listed in `edge-function-secret-names.json` from secure records:
`SUPABASE_URL`, `SUPABASE_ANON_KEY`, `SUPABASE_SERVICE_ROLE_KEY`, `GOOGLE_DRIVE_FOLDER_ID`,
`GOOGLE_SERVICE_ACCOUNT_EMAIL`, `GOOGLE_SERVICE_ACCOUNT_PRIVATE_KEY`, `GITHUB_ACTIONS_TOKEN` and
the platform-provided Supabase keys. The exported file contains names only, not usable values.

Repository migrations are preserved in `backend-migrations/` and `supabase-migrations/`; the live
`supabase_migrations.schema_migrations` history (15 entries) is in `applied-migrations.json`. Do not
re-run historical migrations against an existing database. For a new project, prefer the exported
schema/data, then reconcile migration history deliberately.

No `cron.job` rows and no Realtime publication tables existed at export time. Recreate them only if
the recovered design requires them.

## 8. Restore Google Cloud, OAuth and Drive access

Follow `07-Google-Cloud-and-OAuth/README.md` in full. In summary:

- Verify/record the Google Cloud project ID and number, consent screen, enabled APIs and restrictions.
- Restore the Web OAuth client and its Supabase callback redirect URI.
- Restore an Android OAuth client for `org.studentmodulehub.app` using the original SHA-1.
- Re-enter the Web client secret in Supabase Auth → Google.
- Recreate the service account, store its key only in Supabase secrets, and share the private
  study-library Drive folder with it as Viewer.
- Restore `GOOGLE_DRIVE_FOLDER_ID` and the GitHub `GOOGLE_WEB_CLIENT_ID` secret.

The backup destination folder is not necessarily the study-library source folder. Record both IDs.

## 9. Restore Android signing

The original private keystore is **not** in this backup and cannot be exported from GitHub Actions
secrets. Restore `student-module-hub-release.jks`, its passwords and actual alias from the owner's
separate encrypted offline/password-manager backup, then recreate:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Do not generate a replacement key and call it the original. If the original key is lost, existing
installations cannot be updated under the same signing identity.

## 10. Restore project configuration and automation

`09-Project-Configuration/` contains the Gradle files, Android manifest, `gradle.properties`,
Supabase `config.toml`, all GitHub workflows, the Storage export script and the original
`docs/BACKUP_RECOVERY.md`.

Recreate the repository secrets used by the workflows. The existing encrypted-backup workflow
expects `SUPABASE_DB_URL`, `SUPABASE_SERVICE_ROLE_KEY`, `BACKUP_ENCRYPTION_PASSPHRASE` and
`RCLONE_CONFIG`; the release workflow expects the Android signing secrets and
`GOOGLE_WEB_CLIENT_ID`. The temporary `dr-export-temp.yml` workflow used for this one-off export is
preserved for audit purposes but is not required for normal operation and should not be treated as
a production backup schedule.

## 11. Verification checklist

- [ ] `sha256sum -c 11-Backup-Manifests-and-Checksums/SHA256SUMS.txt` reports all OK.
- [ ] `git bundle verify 01-Source-Code/student-module-hub-all-refs.bundle` succeeds and `main` is
      `20bd5000640cb24ed2b7b0fdd769f00b93cfe3b8`.
- [ ] The source archive extracts and contains `app/`, `backend/`, `supabase/`, `.github/` and
      `telegram_collector/`.
- [ ] APK package/version/signature match `02-Release-APK/APK_METADATA.txt`.
- [ ] Encrypted archive decrypts, lists all five expected members, and its SHA-256 matches
      `04-Supabase-Database/encrypted/README.md`.
- [ ] Restored table counts match `row-counts.json`; spot-check qualifications, modules, documents
      and Telegram groups.
- [ ] All 22 Storage PDFs open and their sizes/MD5 values match the manifest.
- [ ] Edge Functions deploy and their `verify_jwt` settings match `deployed-edge-functions.json`.
- [ ] Google sign-in, Drive browsing/downloads and admin/student RLS are tested on a physical device.
- [ ] A new release is signed with the restored original keystore and its certificate fingerprints
      match this guide.

## 12. Honest recovery conclusion

This backup contains the complete Git history, the original signed release APK, generated imagery,
all public database schema and rows, Auth user metadata, all 22 Storage objects, Edge Function and
migration source, project configuration, and a detailed Google/OAuth inventory. Those components can
be reconstructed from the exported files.

**The backup is not, by itself, sufficient for a complete production disaster recovery.** A full
cutover still requires manual, non-exportable inputs: the original Android private keystore, the
Supabase database password and service keys, Auth user passwords, the Google OAuth client secret,
Google Cloud project metadata/restrictions, the Drive service-account key and study-library folder
ID. A native `pg_dump` archive is also absent; the logical SQL export is the substitute. Treat the
recovery as complete only after the manual checklist above has been satisfied and the restored app,
backend, authentication, Drive access and signing lineage have been tested end to end.
