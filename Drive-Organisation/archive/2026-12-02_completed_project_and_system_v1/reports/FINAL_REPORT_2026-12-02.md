# Student Module Hub — Drive Organisation: Final Report (2026-12-02)

## 1. What was done

A Google Drive archive of UNISA study material was normalised to one filename convention without moving, deleting, editing or restructuring a single file.

**Convention:** `<Descriptive Title> – <MODULE> – <DocumentType>.<ext>`

Document types in use: `Tutorial Letter`, `Study Guide`, `Exam Paper`, `Assignment`, `Memorandum`, `Textbook`, `Lecture Slides`, `Legislation`, `Other`.
Duplicates get `(Copy N)`; a visibly different scan gets `(Alternate Scan)`; different content under the same title gets `(Alternate Version)`.

**Totals:** 1 156 logged rename operations over 1 155 distinct files (one file was renamed twice, by design, in batch 4).
Chat media were renamed too, keeping the export's message number as the traceable key: `Telegram Voice Note 22476 – FOR3703 – Other.oga`.

## 2. Folders completed

ECS1501 (Assignments, Others, Study Notes, Prescribed, Exams) · ENG1504 · CIC2601 · PEN2601/2602/2604/3705/3707 · SEP3707 · GGH2601 · FOR3702 · FOR3701 (three separate folders) · FOR3703 (228 files) · FOR3704 · Telegram Imports subfolder `b745d160-…` (22 files) · FOR2609 (140 of 153).

## 3. Folders not completed

| Folder | Why |
|---|---|
| FOR2609 | 10 files are your own CSV/XLSX artefacts; 3 are image-only scans with no text layer |
| Telegram Imports / Sniff Files Vpn | 25 proxy-config files, not study material, no module applies |
| GGH3704, INC3701, MNB1501, PYC1501, AFL1504, ENN1504 | known folders, not yet processed |
| Student Study Library, Telegram Files (root) | discovered in batch 8, never inventoried |
| RPL and the rest of the root | see root intake register |

## 4. Security findings (act on these)

1. **`telegram_account.session`** at Drive root — a live Telegram session file. Treat as a password. Log the session out, then delete.
2. **`SENSITIVE Telegram Session File (Restricted) – FOR3703 – Other.session`** — second session file, same account family.
3. **`SENSITIVE API Credentials File (Restricted) – FOR3703 – Other.json`** — live API keys. Rotate them.
4. **Two GGH2601 fee statements** — personal and financial detail; renamed neutrally, contents never copied into any report.

Total: 5 rows in the sensitive register. No sensitive content was reproduced anywhere in this repository.

## 5. The ten deliverables

| # | Deliverable | Path |
|---|---|---|
| 1 | Rename log (every operation, id-stable) | `Drive-Organisation/data/drive_rename_log_2026-12-02.csv` |
| 2 | Folder map (117 folders → parent + name) | `Drive-Organisation/data/folder_map.json` |
| 3 | Duplicate register (33 groups D1–D33) | `Drive-Organisation/data/drive_duplicate_register_2026-12-02.csv` |
| 4 | Sensitive documents register (5 rows) | `Drive-Organisation/data/sensitive_documents_register_2026-12-02.csv` |
| 5 | Manual review queue (35 rows) | `Drive-Organisation/data/manual_review_2026-12-02_full.csv` |
| 6 | Root intake register (100 root items with dispositions) | `Drive-Organisation/data/drive_root_intake_register_2026-12-02.csv` |
| 7 | Checkpoints, batch 1–8 | `Drive-Organisation/data/checkpoint_2026-12-02_batch*.json` |
| 8 | Batch reports 1–8 + reconciliation | `Drive-Organisation/reports/` |
| 9 | Naming convention + inventory sample | `Drive-Organisation/reports/PILOT_REPORT_2026-12-02.md`, `inventory_pilot_2026-12-02.csv` |
| 10 | This final report | `Drive-Organisation/reports/FINAL_REPORT_2026-12-02.md` |

## 6. What is still open

1. Recursive inventory of **Student Study Library** and **Telegram Files**.
2. GGH3704, INC3701, MNB1501, PYC1501, AFL1504, ENN1504.
3. A decision on the root: 100 items are catalogued but untouched — most are not study material.
4. Duplicate resolution: 33 groups are *identified*, none deleted. Nothing in this project deletes anything.
5. The 35 manual-review rows, including the `UNASSIGNED` textbook chapter and the three image-only FOR2609 scans.

## 7. Verification status — read this before quoting numbers

- Renames are confirmed by the API response for each call, and every logged file id is unchanged from the id returned by a listing.
- **No md5/hash verification was performed.** The `verified_md5_unchanged` column says `not_checked` for almost every row on purpose. Five live spot checks were done in batch 4 only.
- `verified_parent_unchanged` says `not_checked` except for those spot checks. Nothing was moved by me; the API call used only renames.
- Byte sizes in the duplicate register come from Drive listings, not from downloading the files.
