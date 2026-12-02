# Student Module Hub — Backup Manifest

Backup date: **2026-12-02 UTC**  
Repository: `Ndumiso19894/Student-Module-Hub-`  
Production release: `main` at `20bd5000640cb24ed2b7b0fdd769f00b93cfe3b8`  
Android release: `org.studentmodulehub.app`, version `0.6.0`, versionCode `5`  
Supabase project: `kcejjvrbuuynwxobafzg`  
Destination: <https://drive.google.com/drive/folders/1h0YzbZb7iGvi6pJXudTQ4hod9MTO_gHn>  
Drive backup folder: `Student-Module-Hub-Backup` (ID `11Vocg3WHsij9eZPzIUkZnPSDyDNHHH-N`)

## Recovery conclusion

**The export and upload operation is complete to the limit of the authorised access, and the exported files passed the recorded integrity checks. This is a verified partial disaster-recovery backup, not a self-sufficient full production backup.**

The source history, original signed APK, generated images, public database schema and rows, Auth user metadata, all 22 Storage PDFs, Edge Function/migration source and project configuration are present. A full production cutover still requires the original Android private keystore, Supabase credentials and Auth password resets, Google Cloud/OAuth metadata and secrets, the Drive service-account key and study-library folder ID, and live restore/functional testing. A native `pg_dump` archive is not present because `SUPABASE_DB_URL` was unavailable. See `RECOVERY_GUIDE.md` section 12 and the gap register below.

## Folder summary

| Folder | Files | Bytes | Coverage | Restoration |
|---|---:|---:|---|---|
| `01-Source-Code` | 5 | 2,360,395 | Git bundle with all refs, main source archive, refs and history | Automatic from files |
| `02-Release-APK` | 4 | 16,667,076 | Original signed 0.6.0 / versionCode 5 APK and certificate metadata | APK install automatic; private signing key manual |
| `03-Generated-Images` | 21 | 1,808,314 | Nine WebP images, five vector drawables and five launcher icons | Automatic from files |
| `04-Supabase-Database` | 25 | 1,757,659 | Logical schema/data, JSON rows, Auth metadata, settings, encrypted sensitive archive | SQL/JSON restore automatic after preparation; passwords/native dump manual limitations |
| `05-Supabase-Storage` | 26 | 45,796,058 | Private bucket definition, 22 PDF objects and manifests | Automatic upload after bucket recreation |
| `06-Supabase-Functions-and-Migrations` | 24 | 107,476 | Three Edge Function sources, migrations, deployed metadata and secret names | Source automatic; secret values manual |
| `07-Google-Cloud-and-OAuth` | 2 | 7,141 | Known OAuth/Drive inventory and recreation instructions | Mostly manual in Google Cloud Console |
| `08-Android-Signing` | 2 | 2,231 | Public release certificate and fingerprints | Private keystore is manual and not included |
| `09-Project-Configuration` | 19 | 83,367 | Gradle, manifest, workflows, Supabase config, scripts and documentation | Files automatic; credentials manual |
| `10-Recovery-Guide` | 1 | 14,544 | RECOVERY_GUIDE.md covering all recovery areas | Documentation |
| `11-Backup-Manifests-and-Checksums` | 3 | 19,826 | Manifest, checksums, verification scripts/results and Drive verification | Verification |

## Key artifact checksums

| File | Bytes | SHA-256 |
|---|---:|---|
| `01-Source-Code/student-module-hub-all-refs.bundle` | 1,300,576 | `5289a59f30b008aa79e959ae3c3c0411f012ec0f77adec447b51238c91d7041b` |
| `01-Source-Code/student-module-hub-main-20bd500.tar.gz` | 1,010,983 | `91cd79f422438b14f821dd24272813f97dc59b93a3fd40e3a8f17f067284f423` |
| `02-Release-APK/Student-Module-Hub-0.6.0-versionCode5-release.apk` | 16,665,331 | `64613ff3811e4089c552282daf25c2c9cbc755f442aa6e8d33e7680a6fc4db59` |
| `03-Generated-Images/generated-images.tar.gz` | 903,602 | `afe9c9710fc6710e257a59b72bd0840516ba893011a1ffa4022ceafd52ded1d6` |
| `04-Supabase-Database/supabase-database-complete.tar.gz` | 209,753 | `9501c23686dbf5f571e761dfa9ff1552aaf48d2698911f2d471100318868adf7` |
| `04-Supabase-Database/encrypted/supabase-sensitive-exports.tar.gz.enc` | 69,728 | `71ea1659a5725ab119b1540bbcec318ff53cccbc33cca50be43d5d40cb37d91d` |
| `05-Supabase-Storage/storage-manifest-verified.json` | 10,218 | `0ecd8f4bb29bdcf279ca1d4722759175d6281487332f4307f25b87f9d19d9684` |
| `06-Supabase-Functions-and-Migrations/functions-and-migrations.tar.gz` | 20,063 | `cd7db679fa12380aac7e30ff202fc806d24ee8fac921221b7fd3169fe6327e1d` |
| `09-Project-Configuration/project-configuration.tar.gz` | 21,271 | `56d177ac66d07bd52615f827a1dbdf12707535d6aa6a51f86d94c8dee7ca5c88` |
| `10-Recovery-Guide/RECOVERY_GUIDE.md` | 14,544 | `10d4d57690682dd0beae077414ace1ecb86a7c32a416288fe06c3a52f7093105` |
| `11-Backup-Manifests-and-Checksums/VERIFICATION_RESULTS.txt` | 8,295 | `dd599849217864e9c580a705fefd7b3bbf200050e11ae767ba5067ca66995d29` |
| `11-Backup-Manifests-and-Checksums/DRIVE_UPLOAD_VERIFICATION.txt` | 6,291 | `a19d9f34cd6c8a6bc2458f7f6b85e914c2a3367979c2780e99538b082a9b079f` |

## Database coverage

The logical export contains 14 public tables and 1,053 rows. `data.sql` contains the 1,052 non-sensitive rows; the one `drive_importer_cron_auth` row is only in the encrypted archive. JSON exports contain the same non-sensitive rows.

| Table | Rows |
|---|---:|
| `colleges` | 8 |
| `qualifications` | 342 |
| `modules` | 494 |
| `documents` | 25 |
| `document_sources` | 25 |
| `drive_import_candidates` | 106 |
| `module_requests` | 0 |
| `profiles` | 2 |
| `student_reviews` | 0 |
| `telegram_groups` | 40 |
| `telegram_group_cancel_requests` | 8 |
| `telegram_collection_control` | 1 |
| `youtube_featured_video` | 1 |
| `drive_importer_cron_auth` | 1 |
| **Total** | **1,053** |

`schema.sql` is a catalog-derived logical schema with 14 tables, inline relationships/foreign keys, 12 secondary indexes, constraints, 3 functions, 2 triggers, RLS on 14 tables, 24 policies and 19 grant statements. `auth-config.json`, `database-settings.json` and `row-counts.json` preserve configuration metadata. The encrypted archive contains `full-database.sql`, two Auth user records and the private cron record. Password hashes are not available. No native `pg_dump` or byte-for-byte Supabase-managed-schema clone is claimed.

## Storage coverage

The private `study-materials` bucket definition and all 22 PDF objects are included under `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/`. Total object size: **45,768,285 bytes**. All 22 objects matched their manifest sizes and MD5 values after Drive download, and all 22 opened successfully with `pypdf` in strict mode. No objects were missing.

## Verification performed

- Git bundle verification passed; `main` resolves to the release commit.
- `student-module-hub-main-20bd500.tar.gz` passed gzip/tar integrity checks.
- `generated-images.tar.gz` passed gzip/tar integrity checks.
- `supabase-database-complete.tar.gz` passed gzip/tar integrity checks.
- `functions-and-migrations.tar.gz` passed gzip/tar integrity checks.
- `project-configuration.tar.gz` passed gzip/tar integrity checks.
- The original APK passed ZIP integrity testing and Androguard parsing/signature checks. Package/version and certificate fingerprints match `APK_METADATA.txt`.
- The 94-check local verification script completed with zero failures; supplemental archive, APK, encrypted-database and PDF checks also passed.
- The encrypted archive was decrypted with the separately held passphrase and all five expected members were listed. The complete SQL contains all 1,053 expected inserts.
- Drive copies of the source bundle/archive, APK, database archives, Storage objects, functions/migrations archive, generated-images archive and configuration archive were downloaded and checked. See `DRIVE_UPLOAD_VERIFICATION.txt`.
- `SHA256SUMS.txt` covers every file in this backup except itself, including this manifest.

These checks establish file integrity and content presence. They do **not** prove a successful live Supabase restore, Google OAuth cutover, RLS behaviour, Edge Function execution, signed rebuild or physical-device operation.

## Missing, inaccessible and manual-only components

| Component | Status | Recovery consequence / required action |
|---|---|---|
| Original Android private keystore, passwords and actual alias | **Not included / not exportable** | Restore from the owner's separate encrypted backup. The preserved APK can be installed, but a same-identity rebuild requires the original key. No replacement key was generated. |
| Native PostgreSQL `pg_dump` archive | **Not available** | `SUPABASE_DB_URL`/database password was not configured. Use the catalog-derived `schema.sql`, `data.sql`, JSON and encrypted `full-database.sql`; this is not a byte-for-byte managed-schema clone. |
| Auth passwords / password hashes | **Not available** | Two Auth user records are encrypted in the backup. Recreate users with preserved UUIDs where possible and require password recovery. |
| Google Cloud project metadata, consent screen, complete API/restrictions and Android OAuth client | **Not exported** | No Google Cloud Console/API connection was authorised. Verify/recreate manually using `07-Google-Cloud-and-OAuth/README.md`. |
| Google Web OAuth client secret | **Not exported** | Re-enter from the owner's secure record or regenerate in Google Cloud and update Supabase Auth. |
| Google service-account email/private key and study-library Drive folder ID | **Not exported** | Recreate/re-enter as Supabase Edge Function secrets and share the private library with the service account. The backup destination folder ID is not a substitute. |
| Supabase database password, service-role key and Edge Function secret values | **Not exported** | Recreate/re-enter from secure owner records or rotate. Only secret names are documented. |
| GitHub Actions secret values | **Not exportable** | Recreate signing, Google, Supabase, encryption and rclone secrets from secure records. |
| Live restore, Auth/RLS, Drive and physical-device functional tests | **Not performed** | Required before declaring a recovered production service operational. |
| Firebase configuration | **Not applicable** | No Firebase configuration exists in this repository/build. |
| Cron jobs, Realtime publication tables, custom Storage RLS policies | **None existed at export** | Recreate only if the recovered design requires them; absence is not an export failure. |

## Automatic versus manual restoration

| Area | Automatic from backup | Manual steps still required |
|---|---|---|
| Source and Git history | Clone the all-refs bundle or extract the `main` archive | Install JDK/Android SDK/Gradle and supply build secrets |
| Release APK | Install the preserved original APK after checksum/signature verification | Original private key for future same-identity builds |
| Generated images | Restore files into Android resource directories | None beyond normal build verification |
| Supabase database | Run logical schema/data SQL and JSON import | Create project, supply credentials, recreate Auth users, reset passwords, test RLS; native dump unavailable |
| Supabase Storage | Recreate private bucket and upload all 22 PDFs | Verify access through the application/Edge Function |
| Edge Functions and migrations | Deploy preserved source and reconcile migration history | Supply all secret values and test functions |
| Google Cloud/OAuth/Drive | Use the inventory and documented identifiers | Console verification/recreation, client secret, service-account key and library folder ID |
| Android signing | Verify certificate lineage against the public certificate | Restore original private keystore and passwords |
| Project configuration/automation | Restore Gradle, manifest, workflows and configuration files | Recreate repository secrets and review the temporary DR workflow before any reuse |

## Security handling

- Sensitive Auth, cron and complete-database exports are in `04-Supabase-Database/encrypted/supabase-sensitive-exports.tar.gz.enc` using AES-256-CBC, PBKDF2 with 600,000 iterations and a random salt.
- The encryption passphrase is not in the backup or on Google Drive. It must be held separately in a password manager/offline safe.
- Temporary plaintext Auth and cron JSON files were permanently removed from Drive after the encrypted archive was uploaded, downloaded and successfully decrypted. A subsequent Drive listing showed only the 15 non-sensitive JSON exports.
- No Supabase service-role key, database password, Google client secret/private key, Android private keystore or access token is intentionally stored in an ordinary unencrypted backup file.



## Full file inventory

Every payload file present at manifest generation is listed below with its size, modification time and SHA-256. `BACKUP_MANIFEST.md` and `SHA256SUMS.txt` are control files and are not self-hashed here; `SHA256SUMS.txt` includes the manifest and every other file except itself.

| Path | Bytes | Modified | SHA-256 |
|---|---:|---|---|
| `01-Source-Code/README.md` | 1,464 | 2026-12-02 05:17:02 UTC | `896d6f3ee4d857513660650a505aa14d5d6739a9ef645bf0002f1c88c6546d37` |
| `01-Source-Code/git-log.txt` | 45,751 | 2026-12-02 05:15:36 UTC | `14fbf3efc140a3a18258cd076ae80911ce390ecd7c5e50c269ecf50e51126236` |
| `01-Source-Code/repository-refs.txt` | 1,621 | 2026-12-02 05:15:36 UTC | `b9d3de7893ea2b4c7a82684d922c279d5142fa35098c83240daecbee8b023723` |
| `01-Source-Code/student-module-hub-all-refs.bundle` | 1,300,576 | 2026-12-02 05:15:36 UTC | `5289a59f30b008aa79e959ae3c3c0411f012ec0f77adec447b51238c91d7041b` |
| `01-Source-Code/student-module-hub-main-20bd500.tar.gz` | 1,010,983 | 2026-12-02 05:15:36 UTC | `91cd79f422438b14f821dd24272813f97dc59b93a3fd40e3a8f17f067284f423` |
| `02-Release-APK/APK_METADATA.txt` | 807 | 2026-12-02 05:12:27 UTC | `497388d4b0c595de9ff4c56b172468ae90c35b4f83c1439746dc6d3fbaf3b0fe` |
| `02-Release-APK/APK_SHA256.txt` | 157 | 2026-12-02 05:12:27 UTC | `802f67a4803e9477d81c7a703673d5c01bccf8d013560b0ba6f73b1079752324` |
| `02-Release-APK/README.md` | 781 | 2026-12-02 05:12:27 UTC | `f3e177a73b6132528367caa72445b3d76ee0d8ff4ebb7a3d09df1a2e5d3c7445` |
| `02-Release-APK/Student-Module-Hub-0.6.0-versionCode5-release.apk` | 16,665,331 | 2026-12-02 05:12:27 UTC | `64613ff3811e4089c552282daf25c2c9cbc755f442aa6e8d33e7680a6fc4db59` |
| `03-Generated-Images/README.md` | 753 | 2026-12-02 05:16:56 UTC | `d8d58712bf39164b9404ff369bdd4af7ebe69c69e62674bf76d495f4146c9118` |
| `03-Generated-Images/drawable-nodpi/avatar_student.webp` | 33,582 | 2026-12-02 05:11:20 UTC | `9d780ce31c636b3927a1ce1c1c0998c20b46d24b1a0f39887ef4f156848abc5b` |
| `03-Generated-Images/drawable-nodpi/category_assignments.webp` | 41,480 | 2026-12-02 05:11:20 UTC | `221ce4ea492f5351d7172b3afc0169f524b2dca1a0ae8bc9733bc329c68165b4` |
| `03-Generated-Images/drawable-nodpi/category_past_papers.webp` | 36,682 | 2026-12-02 05:11:20 UTC | `76b7d9e4aacd023ae24fc66ad86b0b5cc1d67606621b46c054145a98bc6bf039` |
| `03-Generated-Images/drawable-nodpi/category_research.webp` | 39,518 | 2026-12-02 05:11:20 UTC | `a42575a2d8266bf47683571d93dadcf016eb34a66da56665be72fdbd3c74b98e` |
| `03-Generated-Images/drawable-nodpi/category_study_materials.webp` | 44,744 | 2026-12-02 05:11:20 UTC | `6673fe62cb70533a1db990e73951ec01d264661138bd9b8b406815cc8067486d` |
| `03-Generated-Images/drawable-nodpi/decor_divider.webp` | 38,154 | 2026-12-02 05:11:20 UTC | `0e84b4d0b044629bcce17a9df089d0168d8f94652f7c6a11bedaa4413fdc63c5` |
| `03-Generated-Images/drawable-nodpi/graduation_background.webp` | 253,016 | 2026-12-02 05:11:20 UTC | `c92531283f15f46b03803b5036ce273ee00e34182267721dfa8a3de1800c1ad9` |
| `03-Generated-Images/drawable-nodpi/splash_academic.webp` | 172,714 | 2026-12-02 05:11:20 UTC | `9be9c209beb1fb73b86a28e3a86f7c0ee7ddb43ebc8108dc7a779df9cf5fd175` |
| `03-Generated-Images/drawable-nodpi/student_community.webp` | 165,672 | 2026-12-02 05:11:20 UTC | `15628323912385064b21e1021c3c912cb456d04fa467cd31f3777820812b67c9` |
| `03-Generated-Images/drawable/decor_wave.xml` | 621 | 2026-12-02 05:11:20 UTC | `5318ec243b15d03b720caff315194c79b70ac4bc3f96ff859c57316a7702e40a` |
| `03-Generated-Images/drawable/ic_symbol_badge.xml` | 698 | 2026-12-02 05:11:20 UTC | `d79b2da9cb340daae756a4b43a7945e2c10f4aa613cf5aec3bbcc2783fb042d0` |
| `03-Generated-Images/drawable/ic_symbol_book.xml` | 767 | 2026-12-02 05:11:20 UTC | `ed0ae15abebfa6d51929a23af37f206f4bc5eebe35ce0e1ac54fbf1686e7753f` |
| `03-Generated-Images/drawable/ic_symbol_cap.xml` | 536 | 2026-12-02 05:11:20 UTC | `fea4027c4bade007746edddadaf8b4c1efe55b1db4f867db338152d07d00e1b0` |
| `03-Generated-Images/drawable/ic_symbol_document.xml` | 812 | 2026-12-02 05:11:20 UTC | `16bb4fec86586985fb48b3c41abfaa5a1b80bf9cad47dd1e2ae4ef3e58f538b8` |
| `03-Generated-Images/generated-images.tar.gz` | 903,602 | 2026-12-02 05:18:46 UTC | `afe9c9710fc6710e257a59b72bd0840516ba893011a1ffa4022ceafd52ded1d6` |
| `03-Generated-Images/mipmap/mipmap-hdpi/ic_hub.png` | 6,301 | 2026-12-02 05:16:52 UTC | `3bdf45ce1fc5ce2979d187cfd6db578bfd8cfe8170683481355146235e601a3b` |
| `03-Generated-Images/mipmap/mipmap-mdpi/ic_hub.png` | 3,244 | 2026-12-02 05:16:52 UTC | `76b7fea448b92ece2f22a1cea9853ad692f1b8ea268678f5e0c0616f12df08bf` |
| `03-Generated-Images/mipmap/mipmap-xhdpi/ic_hub.png` | 10,204 | 2026-12-02 05:16:52 UTC | `ef53857caab56b43af74ecb1578ea5ac2d05a29751619ff8dcdccfa1ba89ea80` |
| `03-Generated-Images/mipmap/mipmap-xxhdpi/ic_hub.png` | 20,369 | 2026-12-02 05:16:52 UTC | `957f193d4eea35b89491585e03fa59b1506a1064a65f38380350b0199516a96b` |
| `03-Generated-Images/mipmap/mipmap-xxxhdpi/ic_hub.png` | 34,845 | 2026-12-02 05:16:52 UTC | `c07321bae62099295f0c143c2cc5aabe487c7b9ba74d1f212294ecdff6ca98a3` |
| `04-Supabase-Database/auth-config.json` | 3,427 | 2026-12-02 05:16:20 UTC | `6090792d30a65af3711dc4299f08394def70dc381081e999635eb49b2d1175a4` |
| `04-Supabase-Database/data.sql` | 705,567 | 2026-12-02 05:15:53 UTC | `281e537c2a2491d63c17db096024bd6531322ca3c6c76cbad30b6dba2f4b0a6a` |
| `04-Supabase-Database/database-settings.json` | 2,606 | 2026-12-02 05:16:27 UTC | `84dc145c1ef267f83838efff6c677df7052557b031a20a5593629d84fb007a6c` |
| `04-Supabase-Database/dump-status.txt` | 112 | 2026-12-02 05:21:21 UTC | `1c37b2746951e3f496dc69b7a2f4944b5aa678e38fac6ba0d6c85f0d15fb759b` |
| `04-Supabase-Database/encrypted/README.md` | 1,180 | 2026-12-02 05:17:43 UTC | `40762b6e9b375da9da5e4fd2459a8fb809a979decfcab8bed959eeeb6486917b` |
| `04-Supabase-Database/encrypted/supabase-sensitive-exports.tar.gz.enc` | 69,728 | 2026-12-02 05:17:13 UTC | `71ea1659a5725ab119b1540bbcec318ff53cccbc33cca50be43d5d40cb37d91d` |
| `04-Supabase-Database/json/colleges.json` | 1,905 | 2026-12-02 05:15:36 UTC | `9926a05174a2c3b1d2c32e30e294cfef648ff632f82fda75706c2038240f6d5c` |
| `04-Supabase-Database/json/document_sources.json` | 11,869 | 2026-12-02 05:15:36 UTC | `2d65727321ab1ee55b27a1322df76b12014482fb357803261dc4dc439f76a493` |
| `04-Supabase-Database/json/documents.json` | 11,442 | 2026-12-02 05:15:36 UTC | `63ec1ece4ac50b0fe08546d31e2fd2571a1371f975ac0baa723e7b5a77c18c10` |
| `04-Supabase-Database/json/drive_import_candidates.json` | 138,720 | 2026-12-02 05:15:36 UTC | `dd258ddaaa2da5b2a654b82e7d1be94c07d1a6c5e42b27529eab188945c232dd` |
| `04-Supabase-Database/json/export-summary.json` | 459 | 2026-12-02 05:15:36 UTC | `c72f29bf937554a656a6a5785a1946120001c6b72637d5f18c3cf638457c3aa8` |
| `04-Supabase-Database/json/module_requests.json` | 2 | 2026-12-02 05:15:36 UTC | `4f53cda18c2baa0c0354bb5f9a3ecbe5ed12ab4d8e11ba873c2f11161202b945` |
| `04-Supabase-Database/json/modules.json` | 355,454 | 2026-12-02 05:15:36 UTC | `6c5b2593fdd81c2945ca9695b70343975761d0db38ae67cd3cfc19069ba29db8` |
| `04-Supabase-Database/json/profiles.json` | 346 | 2026-12-02 05:15:36 UTC | `cc25ffaec8601a7fdcf61d5e9ed2fed30d6cd9861aff0aa66fe68eeb2e48ab25` |
| `04-Supabase-Database/json/qualifications.json` | 201,103 | 2026-12-02 05:15:36 UTC | `21438add94148d6f1bf48dd5d0aa39199979c29d970d1a07e81a5170ba13c52b` |
| `04-Supabase-Database/json/storage-buckets.json` | 353 | 2026-12-02 05:15:36 UTC | `5aed1f285817f38ebdaada36b5591cd54258721e2c98a438169c5e4620635f43` |
| `04-Supabase-Database/json/storage-manifest.json` | 6,984 | 2026-12-02 05:15:36 UTC | `795a19756e51abb429c7038265a59c02ccd74d7775215f522e587af6963f701e` |
| `04-Supabase-Database/json/student_reviews.json` | 2 | 2026-12-02 05:15:36 UTC | `4f53cda18c2baa0c0354bb5f9a3ecbe5ed12ab4d8e11ba873c2f11161202b945` |
| `04-Supabase-Database/json/telegram_collection_control.json` | 830 | 2026-12-02 05:15:36 UTC | `b9033bbf2c020487dcae42a0c0b7549e21ad6bf4074d177445e0a2d45ab27dcd` |
| `04-Supabase-Database/json/telegram_group_cancel_requests.json` | 1,375 | 2026-12-02 05:15:36 UTC | `10d0b68b279b402143c186ff98cf1bb136a27bde5e8a2b2244658bb4860be244` |
| `04-Supabase-Database/json/telegram_groups.json` | 16,070 | 2026-12-02 05:15:36 UTC | `25409f1a042cbe091f1a4692b13f4a12a4373e0b28d39a1712fd3242fc3ecb1f` |
| `04-Supabase-Database/json/youtube_featured_video.json` | 123 | 2026-12-02 05:15:36 UTC | `226abd5d51ce17d9d0c8315666b20f0bb89b4365970af1e87b5a1e4fabac864f` |
| `04-Supabase-Database/row-counts.json` | 563 | 2026-12-02 05:15:53 UTC | `5f4e39200d1c3dbfb77f657611875102949dae0dc576f8a234a4ed515384e79b` |
| `04-Supabase-Database/schema.sql` | 17,686 | 2026-12-02 05:16:09 UTC | `484b7db67cc88f42159061ecc4ceb055c9a36eb7e664c9e444dc121522812c7b` |
| `04-Supabase-Database/supabase-database-complete.tar.gz` | 209,753 | 2026-12-02 05:18:46 UTC | `9501c23686dbf5f571e761dfa9ff1552aaf48d2698911f2d471100318868adf7` |
| `05-Supabase-Storage/storage-buckets.json` | 353 | 2026-12-02 05:15:36 UTC | `5aed1f285817f38ebdaada36b5591cd54258721e2c98a438169c5e4620635f43` |
| `05-Supabase-Storage/storage-manifest-api-export.json` | 6,984 | 2026-12-02 05:15:36 UTC | `795a19756e51abb429c7038265a59c02ccd74d7775215f522e587af6963f701e` |
| `05-Supabase-Storage/storage-manifest-verified.json` | 10,218 | 2026-12-02 05:21:21 UTC | `0ecd8f4bb29bdcf279ca1d4722759175d6281487332f4307f25b87f9d19d9684` |
| `05-Supabase-Storage/storage-manifest.json` | 10,218 | 2026-12-02 05:09:58 UTC | `0ecd8f4bb29bdcf279ca1d4722759175d6281487332f4307f25b87f9d19d9684` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/12OqCvhLMlRZmMLMmq3VqkGxgvFlK-28T.pdf` | 3,532,205 | 2026-12-02 05:09:58 UTC | `e564f1110f340b4a57e1bfd77b6e26d0349643da8b8f425f669707afd06dc2b4` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/13_nQvhbAxwCfX81Uzj4apoJv2eNMH5M_.pdf` | 3,532,205 | 2026-12-02 05:09:58 UTC | `e564f1110f340b4a57e1bfd77b6e26d0349643da8b8f425f669707afd06dc2b4` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/145ahWOeiHNv5Ei7u8t4fpjC4cQHGeTWL.pdf` | 3,532,205 | 2026-12-02 05:09:58 UTC | `e564f1110f340b4a57e1bfd77b6e26d0349643da8b8f425f669707afd06dc2b4` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/16p_mXjGCiyxmmqTfidFLIYxmmdE3Pz8G.pdf` | 110,624 | 2026-12-02 05:09:58 UTC | `66f31e1ac40dea6c21c3720d2b9f9270206aace19d5188cac447942d44e96aab` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/16w2oWS3QIPaOx-InX2ljiHMF296cTB4I.pdf` | 291,434 | 2026-12-02 05:09:58 UTC | `f11ef055a15673b0c62b170a89401751a7131d82b5f6e8d7a97b0af809b429e9` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1D8luTk695f2WcQn4qoGJP2tjRR1ST4uR.pdf` | 687,354 | 2026-12-02 05:09:58 UTC | `5d97e1b5ec5fe52c0f6a0236e989ce396b98fb26bf21820a7dc7ccd5581688f7` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1GpMhY_jPU3fnXowewhRLzwcC5VBr_6RR.pdf` | 664,836 | 2026-12-02 05:09:58 UTC | `0ed96af657611b210bf791fa68eb3ca9c24e82f82fcd440724720de34663141f` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1HSul_GKRGgy7FXNy_s_U6akqOMo2SFC0.pdf` | 79,127 | 2026-12-02 05:09:58 UTC | `a5b369f94f89ced5dbb62ee908cb271a543c10e356d3b217d4e38aa90a940c7c` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1LmE5fWDUam0VYme8aaWdTRCihUDfBSsm.pdf` | 863,068 | 2026-12-02 05:09:58 UTC | `0ad80ddcffa8955a10e9d95a9689d14740326154b64b79a609e99c792be04b70` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1N-8zdK3fySrQfwJxcvfarq-Hs-tXp7xa.pdf` | 3,532,205 | 2026-12-02 05:09:58 UTC | `e564f1110f340b4a57e1bfd77b6e26d0349643da8b8f425f669707afd06dc2b4` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1SPqNLklDUYS3QeoIiC96VKpYbU247-wQ.pdf` | 3,532,205 | 2026-12-02 05:09:58 UTC | `e564f1110f340b4a57e1bfd77b6e26d0349643da8b8f425f669707afd06dc2b4` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1Vcezc3tUMGJeVeSkXG5WNYtEMJL3_I0y.pdf` | 131,316 | 2026-12-02 05:09:58 UTC | `b44461a13eee07456ff919dc015889d8b2f4c222e1290a8bc9724b9a940c7f4d` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1b9ydhm6FHP8VbH3n1u82sDsamXuZPV55.pdf` | 131,316 | 2026-12-02 05:09:58 UTC | `b44461a13eee07456ff919dc015889d8b2f4c222e1290a8bc9724b9a940c7f4d` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1cBkXNg9nHPWGC3RVB6izquzfjJ4wNW_V.pdf` | 3,532,205 | 2026-12-02 05:09:58 UTC | `e564f1110f340b4a57e1bfd77b6e26d0349643da8b8f425f669707afd06dc2b4` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1d_XzeWzVmVj1FXhQ_ztU6iuclptX-JO6.pdf` | 3,532,205 | 2026-12-02 05:09:58 UTC | `e564f1110f340b4a57e1bfd77b6e26d0349643da8b8f425f669707afd06dc2b4` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1eTY4J7sdUJapBn-jm4LG-ykVyZFVP1Bi.pdf` | 3,532,205 | 2026-12-02 05:09:58 UTC | `e564f1110f340b4a57e1bfd77b6e26d0349643da8b8f425f669707afd06dc2b4` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1fqJn8xEzLL7lZvlMLTTThvza08UxjeQA.pdf` | 3,532,205 | 2026-12-02 05:09:58 UTC | `e564f1110f340b4a57e1bfd77b6e26d0349643da8b8f425f669707afd06dc2b4` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1hv57bcboPvo6BOp-f8dUVdwXPADELiby.pdf` | 3,532,205 | 2026-12-02 05:09:58 UTC | `e564f1110f340b4a57e1bfd77b6e26d0349643da8b8f425f669707afd06dc2b4` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1o7Jg09ktzAi8XzZ7UxYiX6vAPRiiiFRS.pdf` | 131,316 | 2026-12-02 05:09:58 UTC | `b44461a13eee07456ff919dc015889d8b2f4c222e1290a8bc9724b9a940c7f4d` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1tFySV-OgQGxxmeZqQMUv7xjIEYYbex3z.pdf` | 291,434 | 2026-12-02 05:09:58 UTC | `f11ef055a15673b0c62b170a89401751a7131d82b5f6e8d7a97b0af809b429e9` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1unSXE0xOx0rrvu2g6TqjAiuq5Vnt75YD.pdf` | 3,532,205 | 2026-12-02 05:09:58 UTC | `e564f1110f340b4a57e1bfd77b6e26d0349643da8b8f425f669707afd06dc2b4` |
| `05-Supabase-Storage/study-materials/b745d160-ced0-4fa4-b48a-d483605d84b5/1zf8hifMhulMvTYpX6GHJ5bGzpa78x4Ms.pdf` | 3,532,205 | 2026-12-02 05:09:58 UTC | `e564f1110f340b4a57e1bfd77b6e26d0349643da8b8f425f669707afd06dc2b4` |
| `06-Supabase-Functions-and-Migrations/applied-migrations.json` | 1,817 | 2026-12-02 05:16:35 UTC | `7ab80b740cb0c00de3d4afe555cbd9cdf345991494e583ec9571c10c7d15c5ae` |
| `06-Supabase-Functions-and-Migrations/backend-migrations/20261113_stage4_prevent_cascade.sql` | 530 | 2026-12-02 05:11:20 UTC | `b0b63a7de6429f47b28a7ce417e730d1a857e88c77462dbbe232d92df5fb8c94` |
| `06-Supabase-Functions-and-Migrations/backend-migrations/20261126_drive_auto_import_candidates.sql` | 1,741 | 2026-12-02 05:11:20 UTC | `b816673188c09cac5c5559de8bd7d5e0b95afa6ee481293c54d2392f1f7eed1d` |
| `06-Supabase-Functions-and-Migrations/backend-migrations/20261126_drive_auto_import_suggested_titles.sql` | 90 | 2026-12-02 05:11:20 UTC | `e9ded2f7e07fa9356ad924b23b420e242008ca598bb6349523fb47e62ecd6536` |
| `06-Supabase-Functions-and-Migrations/backend-migrations/20261126_drive_importer_cron_auth.sql` | 1,050 | 2026-12-02 05:11:20 UTC | `fdd59f8cd38731edc9ee37b5a5b9ac645b5d85885be24cb1076aa9d75dde9c96` |
| `06-Supabase-Functions-and-Migrations/backend-migrations/20261126_increase_drive_importer_http_timeout.sql` | 684 | 2026-12-02 05:11:20 UTC | `351266059e8d1a7d7aba44a670429436f65fb47e6fa0f97165316dbc521a9017` |
| `06-Supabase-Functions-and-Migrations/backend-migrations/20261126_index_drive_import_candidate_document_fk.sql` | 133 | 2026-12-02 05:11:20 UTC | `996ef5293411c5b8810ad35d4ddcbbf1c706ef1a76587279c17af7a9d40c21f5` |
| `06-Supabase-Functions-and-Migrations/backend-migrations/20261126_private_drive_sources.sql` | 858 | 2026-12-02 05:11:20 UTC | `22760a238afe94937ca04fabd2161291f9e5e6b4da1a1eb308ee06ed0dc3b2f4` |
| `06-Supabase-Functions-and-Migrations/backend-migrations/20261126_schedule_drive_importer_every_five_minutes.sql` | 766 | 2026-12-02 05:11:20 UTC | `d6ca6a28159c59524b3722ae1f23a1319e674097c729f418292c08c38e7f19d6` |
| `06-Supabase-Functions-and-Migrations/backend-migrations/20261126_store_drive_pdfs_in_supabase_storage.sql` | 480 | 2026-12-02 05:11:20 UTC | `2147181194342e757eba0ebb587b961251b0f91ab07688d04398ef7c2c7db187` |
| `06-Supabase-Functions-and-Migrations/backend-migrations/20261126_unisa_catalogue_foundation.sql` | 3,490 | 2026-12-02 05:11:20 UTC | `4a0f31c547c9a0ca42e1102f88fbf4f92ae7ccd2fd33e7e8486191f5de0d8cb3` |
| `06-Supabase-Functions-and-Migrations/backend-migrations/20261201_module_cancel_and_requests.sql` | 2,288 | 2026-12-02 05:11:20 UTC | `2702578ebae483e40fc4f59c0f642679e6014ae801025820695bd260525c837a` |
| `06-Supabase-Functions-and-Migrations/backend-migrations/20261201_telegram_group_manager.sql` | 2,588 | 2026-12-02 05:11:20 UTC | `413894286deaf62d0e9e693467c594426cb58939cd70af0ce8f958db390f1703` |
| `06-Supabase-Functions-and-Migrations/backend-migrations/20261201_telegram_live_progress.sql` | 119 | 2026-12-02 05:11:20 UTC | `a7e72483acd07b5977217e856eef850a4f7a1ff9fa7264d8418eb01b60548798` |
| `06-Supabase-Functions-and-Migrations/backend-migrations/20261201_telegram_per_group_controls.sql` | 252 | 2026-12-02 05:11:20 UTC | `ff2e8c430c84d125a58d98575c693e247a877c0d4bf0593cfdbe868aac0cde55` |
| `06-Supabase-Functions-and-Migrations/backend-migrations/20261201_youtube_featured_video.sql` | 1,014 | 2026-12-02 05:11:20 UTC | `41d65d5f8a5d668e6aca170512465a448213b776afedc9cee7dd04579b969b85` |
| `06-Supabase-Functions-and-Migrations/backend-schema.sql` | 4,622 | 2026-12-02 05:11:20 UTC | `a3609f2e0f870b34ea0209d801d4e355ead83d83f714b6b447238dc11dc06612` |
| `06-Supabase-Functions-and-Migrations/deployed-edge-functions.json` | 1,663 | 2026-12-02 05:16:35 UTC | `574a1266f3915d6213d180c62627ac8503a88057c7483a1889dc471c74b2e9cd` |
| `06-Supabase-Functions-and-Migrations/edge-function-secret-names.json` | 1,400 | 2026-12-02 05:16:35 UTC | `89c1822f7b05a5b1f2f21d5ef9647f27b462ace86ab6e0ea2a214c4c912a4547` |
| `06-Supabase-Functions-and-Migrations/functions-and-migrations.tar.gz` | 20,063 | 2026-12-02 05:18:46 UTC | `cd7db679fa12380aac7e30ff202fc806d24ee8fac921221b7fd3169fe6327e1d` |
| `06-Supabase-Functions-and-Migrations/functions/drive-importer/index.ts` | 32,682 | 2026-12-02 05:11:20 UTC | `648af5118084f8fb19ee9f1aaf4f3c702ed5321838aa50675c655e0751b510d7` |
| `06-Supabase-Functions-and-Migrations/functions/drive-materials/index.ts` | 23,261 | 2026-12-02 05:11:20 UTC | `7061bd45ba30e716631f3a7f3b27115a77ed763f8cd7813a89582eaaf9bec3b2` |
| `06-Supabase-Functions-and-Migrations/functions/telegram-workflow-trigger/index.ts` | 3,240 | 2026-12-02 05:11:20 UTC | `65a24c3daf9b1e60cbbaba4f1b4eb3b13d1e3d48f940a211417ca92fda3bb7bd` |
| `06-Supabase-Functions-and-Migrations/supabase-migrations/20261201_student_reviews.sql` | 2,645 | 2026-12-02 05:11:20 UTC | `39de4758200faacf66216feac4341d4558361fb61927489519821d9b47e1ea3f` |
| `07-Google-Cloud-and-OAuth/README.md` | 3,431 | 2026-12-02 05:16:49 UTC | `535cf75e93252aa8370d1c5eeba087e752d944a71b5f5c81fc6d022905eb210a` |
| `07-Google-Cloud-and-OAuth/google-integration-inventory.json` | 3,710 | 2026-12-02 05:16:43 UTC | `5429669f9cf62ff06ba1140a4ecf26a4f441d4a831261283ec082f24fc2a2230` |
| `08-Android-Signing/README.md` | 1,264 | 2026-12-02 05:12:27 UTC | `133adcb0172f7b5e8188e547db59adf555e2f3edd2b293e8b2586944310ab1e4` |
| `08-Android-Signing/release-certificate-public.der` | 967 | 2026-12-02 05:12:27 UTC | `16b9425f9c8072f295a6631b409b830f2ef9e46a15f75145a455edecce17a900` |
| `09-Project-Configuration/README.md` | 14,182 | 2026-12-02 05:11:20 UTC | `413312304aecef8aaa4ab5b84e2a8ef330e64d16c66fb578948dcd167ffadea8` |
| `09-Project-Configuration/android/AndroidManifest.xml` | 1,320 | 2026-12-02 05:11:20 UTC | `da7216648108d9c3c913c1a5baa30f23557443e44d3ac6cd94ddb55eae3dc26e` |
| `09-Project-Configuration/android/build.gradle.kts` | 3,020 | 2026-12-02 05:11:20 UTC | `238061942998a2664033c9540b4a6de029061e4ce6245ca69daa212ac9eb4c30` |
| `09-Project-Configuration/build.gradle.kts` | 216 | 2026-12-02 05:11:20 UTC | `1686f9701d491e626cb36e28e0f6c724c05b78fd61e62a21bd2afd64f2aa845c` |
| `09-Project-Configuration/docs/BACKUP_RECOVERY.md` | 4,437 | 2026-12-02 05:11:20 UTC | `8d8a4e9fe1339afa7902cf65c7d7db51a91018d14c44d11815dd5b9d73d6deb0` |
| `09-Project-Configuration/docs/README.md` | 14,182 | 2026-12-02 05:11:20 UTC | `413312304aecef8aaa4ab5b84e2a8ef330e64d16c66fb578948dcd167ffadea8` |
| `09-Project-Configuration/export_supabase_storage.py` | 3,393 | 2026-12-02 05:11:20 UTC | `c5e716f79192180739a520fbb98ae2d5fed71a6442d1e463493294a15133ba9e` |
| `09-Project-Configuration/gradle.properties` | 321 | 2026-12-02 05:11:20 UTC | `b83282b3b74bfa9a75f1b8d539e721892e3edae149f0d008733b5bf02c2a8f33` |
| `09-Project-Configuration/gradle/wrapper/gradle-wrapper.properties` | 250 | 2026-12-02 05:11:20 UTC | `dc9af11849cae98dc0c2d6c3d981f90b6061ee5e81ac42ead59bbc12737ec4d4` |
| `09-Project-Configuration/project-configuration.tar.gz` | 21,271 | 2026-12-02 05:18:46 UTC | `56d177ac66d07bd52615f827a1dbdf12707535d6aa6a51f86d94c8dee7ca5c88` |
| `09-Project-Configuration/settings.gradle.kts` | 277 | 2026-12-02 05:11:20 UTC | `ebe0e76e44fba43636c5a81860c513716dca7d911c1b435f384ef5b0ba4a8b8c` |
| `09-Project-Configuration/supabase/config.toml` | 47 | 2026-12-02 05:11:20 UTC | `58821f05fda22159b21e6c2fa2db8ce945821ee8b54e813d427e92fb100fb402` |
| `09-Project-Configuration/workflows/android-catalogue-check.yml` | 1,396 | 2026-12-02 05:11:20 UTC | `4ea8090a2ec9cdae3cc3ce61501a49490969e5ede5cced48e48d99b67e14df81` |
| `09-Project-Configuration/workflows/backup-to-drive.yml` | 5,909 | 2026-12-02 05:11:20 UTC | `2420bb8d3ff28c91a40044323d531b43216ca8dd627ba128ecdd3479f85f5fe7` |
| `09-Project-Configuration/workflows/build-apk.yml` | 6,143 | 2026-12-02 05:11:20 UTC | `758ec1ff8e4d66e72dd1e4910de2c25abd9ee0647facdd2c7bf9569f3a90ff2d` |
| `09-Project-Configuration/workflows/deploy-supabase.yml` | 857 | 2026-12-02 05:11:20 UTC | `20483e6c65520c7a349f33e95fdd02d2cc3de4ff3ef5ea01370072b5347f4420` |
| `09-Project-Configuration/workflows/dr-export-temp.yml` | 3,287 | 2026-12-02 05:11:20 UTC | `bb72c94e9b362c5ed18f93aa73193b80393401a8ba6d5379da33b1223e11bffd` |
| `09-Project-Configuration/workflows/telegram-collector-syntax.yml` | 624 | 2026-12-02 05:11:20 UTC | `ac9c73028dfe52d6419ea594a13b843e2a5314a6b9f0cefe7277a20ebb745d6b` |
| `09-Project-Configuration/workflows/telegram-collector.yml` | 2,235 | 2026-12-02 05:11:20 UTC | `77414c5927ddf54fc16a529b2d905b43d476faf1ac0547bd6d68c31ee3cad013` |
| `10-Recovery-Guide/RECOVERY_GUIDE.md` | 14,544 | 2026-12-02 05:18:01 UTC | `10d4d57690682dd0beae077414ace1ecb86a7c32a416288fe06c3a52f7093105` |
| `11-Backup-Manifests-and-Checksums/DRIVE_UPLOAD_VERIFICATION.txt` | 6,291 | 2026-12-02 05:23:48 UTC | `a19d9f34cd6c8a6bc2458f7f6b85e914c2a3367979c2780e99538b082a9b079f` |
| `11-Backup-Manifests-and-Checksums/VERIFICATION_RESULTS.txt` | 8,295 | 2026-12-02 05:21:58 UTC | `dd599849217864e9c580a705fefd7b3bbf200050e11ae767ba5067ca66995d29` |
| `11-Backup-Manifests-and-Checksums/verify_backup.py` | 7,010 | 2026-12-02 05:18:26 UTC | `46d373c19db4ed7db984262047ee999e4d200ca82a9ed0a2dcc1c7c495610a41` |

## Verification commands

Run from the `Student-Module-Hub-Backup/` directory:

```sh
sha256sum -c 11-Backup-Manifests-and-Checksums/SHA256SUMS.txt
git bundle verify 01-Source-Code/student-module-hub-all-refs.bundle
gzip -t 01-Source-Code/student-module-hub-main-20bd500.tar.gz
gzip -t 04-Supabase-Database/supabase-database-complete.tar.gz
```

For the full restoration sequence and manual prerequisites, use `10-Recovery-Guide/RECOVERY_GUIDE.md`.
