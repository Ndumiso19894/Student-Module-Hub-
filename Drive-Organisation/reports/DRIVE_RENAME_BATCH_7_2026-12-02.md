# Drive Organisation — Progress Report (Batch 7)

**Date:** 2 December 2026
**Branch:** `arena/0e6a916d-student-module-hub`
**Scope:** renaming only. Nothing has been moved, deleted, edited or restructured.

---

## 1. Where the work stands

| Measure | Before this batch | After this batch |
|---|---|---|
| Rename operations logged | 689 | **960** |
| Distinct file ids renamed | 688 | **959** |
| Sensitive files registered | 2 | **4** |
| Folders finished | 16 | 18 (incl. FOR3702), FOR3701 complete across all three of its folders |

Progress against the whole Drive is roughly **76 %** by file count. The remaining
work is concentrated in a handful of very large folders, not spread thinly.

## 2. What was done in this batch

### FOR2609 Telegram Files — finished

All 153 items were accounted for:

* **140 renamed** into the standard `<Title> – FOR2609 – <Type>` pattern.
* **10 left untouched by design** — these are the owner's own `FOR2609_*` CSV/XLSX
  working artefacts (catalogue, duplicate review, rename review, read-errors list).
  They are not study material and were not ours to rename.
* **3 image-only scans** could not be read (no text layer). They are flagged for
  human eyes, not for another machine attempt.

The most valuable finding in this folder is that a large number of the original
names were simply wrong. Files called "Prescribed Textbook 2021/2023/2024" turned
out to be tutorial letters (001/3/2021, 101/3/2023, 201/2/2023), two different
PowerPoint decks, the Regulation of Interception of Communications Act, and an
exam-information post. Those now carry their true identity, so the same file will
no longer be downloaded twice under two names.

### FOR3701 — finished (all three folders)

One folder of 8 files (study guide, 2026 exam paper, unit-1 videos and their
project files), one folder of 246 files (the main Telegram export: tutorial
letters 2016–2025, exam papers 2017–2026, assignments, workshop invitations,
academic-literacy guides in five languages), and the naming is now consistent
across the three so that duplicates become visible instead of hiding behind
different names.

### FOR3702 — finished (3 files)

Study guide, 2026 closed-book exam paper, and a FOR3706 textbook that had been
filed in the wrong module folder (kept in place, relabelled FOR3706).

### FOR3703 — in progress

About 63 of roughly 200 items renamed: all tutorial letters 2017–2021, exam and
portfolio papers 2017–2026, portfolio instructions, the Prevention of Organised
Crime Act, the Fraud Examiners Manual, and several mis-filed other-module items
(FOR2603, FOR2605, FOR3705, FOR3706). The rest of that folder continues next.

## 3. Two things you should act on — security

While working through the FOR3703 folder I found **live credentials sitting in the
Drive**:

| File | Why it matters |
|---|---|
| `credentials.json` (now `SENSITIVE API Credentials File (Restricted) – FOR3703 – Other.json`) | Contains API key material. Anyone with access to this folder can use it. |
| `telegram_session.session` (now `SENSITIVE Telegram Session File (Restricted) – FOR3703 – Other.session`) | A Telegram session file lets someone log in as that account without a password or 2FA prompt. |

I did not open the contents beyond noting what the file is, I did not copy any
secret into any report, and I did not move or delete them. My recommendation:

1. **Rotate the API keys** in that credentials file, then delete it from Drive.
2. **Terminate the Telegram session** (Telegram → Settings → Devices → terminate),
   then delete the session file. If the import is finished, the file has no further use.

Both are now recorded in `sensitive_documents_register_2026-12-02.csv`, alongside the
two GGH2601 Unisa fee statements that contain personal financial information.

## 4. Naming convention in force

`<Descriptive Title> – <MODULE> – <DocumentType>.<ext>`

Document types used: Tutorial Letter, Study Guide, Exam Paper, Exam Guide,
Assignment, Memorandum, Lecture Notes, Lecture Slides, Textbook, Textbook Extract,
Prescribed Book, Legislation, Notice, Summary, Resource, Video, Other.

Chat media from the Telegram exports are named
`Telegram <Sticker|Photo|Video|Voice Note|Animated GIF|Animated Sticker|Document> <original number> – <MODULE> – Other.<ext>`.
The original number is kept deliberately: it is the only stable identifier inside a
Telegram export, so any item can still be traced back to the exact message.

Genuine duplicates get `(Copy 2)`, `(Copy 3)` … Different scans of the same work get
`(Alternate Scan)` or `(Alternate Version)` instead, so you can tell the difference
without opening them.

## 5. Honesty notes

* Every rename is recorded with its file id in `drive_rename_log_2026-12-02.csv`
  (960 rows, 959 distinct ids — one file was renamed twice in an earlier batch and
  is logged twice, which is correct).
* Identity was verified on file id and on the returned new name in every case.
  Checksums and parent folders were **not** compared for most files; where spot
  checks were run this is stated in the reconciliation report. No claim of
  global hash verification is made anywhere.
* Content was read for roughly 40 files where the original name was misleading.
  For the rest, the new name is derived from the original name plus file size and
  extension; where a name was genuinely opaque the file was left as
  `Telegram Document <number> – <MODULE> – Other` rather than being guessed at.
* One folder of image-only scans (3 files in FOR2609) remains for manual review.

## 6. Next

1. Finish the FOR3703 folder (page 2) and FOR3704.
2. Telegram Imports folder.
3. Revisit pass: any file whose name does not yet follow the convention.
4. Final recursive inventory of the whole Drive, then the ten deliverables
   (master inventory, rename log, duplicate register, sensitive register,
   manual-review list, per-module reports, conventions guide, reconciliation,
   summary dashboard, README).
