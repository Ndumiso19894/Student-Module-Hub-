# Student Module Hub — Backup and Recovery

## Destination

Backups go to the existing Google Drive folder:
https://drive.google.com/drive/folders/1h0YzbZb7iGvi6pJXudTQ4hod9MTO_gHn

Configure the rclone remote named `gdrive` with this folder ID as its `root_folder_id`.

## Backup contents

- Complete Git history and refs in a Git bundle.
- Full PostgreSQL database dump in custom `pg_dump` format, including database schemas and rows that the database role can read.
- All Supabase Storage buckets and object contents, downloaded separately.
- Migrations and Edge Function source are included in the Git bundle.
- A manifest records the repository commit and backup date.

The Android signing keystore is not automatically exported from GitHub Actions secrets. GitHub secrets are write-only. Keep the original keystore file and its passwords/alias in a separate encrypted offline location or password manager. Do not assume the secret can be recovered from GitHub.

## Drive retention

- `current.gpg`: latest verified encrypted backup.
- `previous.gpg`: last current backup.
- `weekly/`: four most recent weekly snapshots.
- `current.sha256`: checksum for the current encrypted package.

The workflow uploads a temporary file and verifies it before rotating the existing current backup. It does not delete the previous good copy before a replacement has been checked.

## Required GitHub Actions secrets

Add these at Repository → Settings → Secrets and variables → Actions:

| Secret | Purpose |
|---|---|
| `SUPABASE_DB_URL` | Direct PostgreSQL connection string from Supabase Connect, including the database password. If direct IPv6 connectivity is unavailable on the runner, use the session pooler connection string. |
| `SUPABASE_SERVICE_ROLE_KEY` | Supabase service-role/secret key, used only by the backup runner to download private Storage objects. |
| `BACKUP_ENCRYPTION_PASSPHRASE` | A strong unique passphrase for GPG AES-256 encryption. Keep a separate copy in a password manager or offline safe. |
| `RCLONE_CONFIG` | Complete rclone config text for the Google Drive remote named `gdrive`, with `root_folder_id` set to the Drive folder ID above. |

Do not paste these values into chat, commit them, or put them in a notebook shared publicly. GitHub Actions secrets cannot be read back through GitHub APIs.

## Google Drive OAuth setup

Use Google Colab or a trusted computer to configure rclone with Google Drive OAuth. Create a remote named `gdrive`, complete Google's consent flow, and set its `root_folder_id` to `1h0YzbZb7iGvi6pJXudTQ4hod9MTO_gHn`. Copy the resulting rclone configuration text into the GitHub Actions secret `RCLONE_CONFIG`. Keep the config private because it contains an OAuth refresh token.

## Automation

- Every push to `main` that changes application/source files starts a backup.
- A weekly backup runs every Sunday at 02:00 UTC (04:00 South African time).
- Manual runs are available under Actions → Backup Student Module Hub to Google Drive. Enable the weekly snapshot option if that run should also enter the four-week snapshot rotation.

The workflow will stop with a clear error until the four required secrets are configured.

## Restore outline

1. Download `current.gpg`; if damaged, use `previous.gpg` or a weekly snapshot.
2. Decrypt with the separately stored passphrase: `gpg --output backup.tar.gz --decrypt current.gpg`.
3. Extract: `mkdir restore && tar -xzf backup.tar.gz -C restore`.
4. Restore the database dump to a recovered/new Supabase database using a compatible PostgreSQL client. Review Supabase-managed schemas and extensions before restoring; do not blindly overwrite a live production database.
5. Restore Storage objects to their original bucket names and paths using the Storage API or Supabase tooling.
6. Restore Git from `repository/all-refs.bundle`: `git clone all-refs.bundle Student-Module-Hub`.
7. Restore the Android signing keystore from the separate encrypted copy and re-enter its passwords and alias into GitHub Actions secrets.
8. Recreate Supabase Edge Functions and project settings from source/configuration, then re-enter OAuth provider secrets, database credentials, and other service credentials from the password manager.

This is a disaster-recovery package, not a one-click Supabase project clone. Review Auth provider settings, Edge Function secrets, cron jobs, Storage policies, and external OAuth configuration during recovery.
