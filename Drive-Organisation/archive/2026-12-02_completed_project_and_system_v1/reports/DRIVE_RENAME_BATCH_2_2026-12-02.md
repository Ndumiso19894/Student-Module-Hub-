# Google Drive – Rename & Verification Report: Batch 2

**Date:** 2026-12-02
**Drive root:** `1gV343nbi5ByqKonOWlgVhtZQv72hevgn` (student-module-hub)
**Branch:** `arena/0e6a916d-student-module-hub`
**Preceding report:** `reports/DRIVE_RENAME_BATCH1_2026-12-02.md` (preserved, unchanged)

---

## 1. Batch 2 summary

| Metric | Batch 2 (this report) | Cumulative |
|---|---|---|
| Files renamed (confirmed by API response) | 65 | 121 |
| Renames with fresh metadata re-verification (id + md5 + size + parent) | 4 spot-checked, all unchanged | 10 |
| Renames where id was confirmed by the rename response | 65 of 65 | 121 of 121 |
| Files inspected by reading content | 61 | 141 |
| Files left untouched – image-only / no OCR | 9 | 18 |
| Files left untouched – title not established from content | 1 | 5 |
| Failed operations | 0 | 0 |
| Files moved, deleted, trashed, merged or edited | 0 | 0 |

Every rename followed the pattern `Full Document Title – MODULE CODE – DOCUMENT TYPE.ext`.
Original document contents were never altered; no file changed folder.

---

## 2. What was done in batch 2

### ENN1504 — 39 files renamed (largest single gain)
- 22 tutorial letters (101/3/2018, 101/3/2019, 101/3/2020, six variants of 101/3/2021, 201/2/2016,
  201/1/2018, 201/2/2018, 201/1/2019, 201/2/2020, 201/1/2021, 202/1/2018, 202/2/2018, 202/2/2020,
  202/1/2021, 203/2/2020).
- 2 examination papers (Sep/Oct 2021 main paper; Jan/Feb 2022 supplementary).
- 12 marked student assignments, named `Practising Workplace English Marked Assignment 0X Student NNNNNNNN – ENN1504 – Assignment.pdf`.
  Student numbers were read from the declaration pages where printed (e.g. `_ENN1504_02_MARK06510.pdf`
  → student 69614563, assignment 02), not assumed from the filename.
- 1 administrative notice (ADOVH webinar invitation, 27 August 2021).

### Four misfiled documents found inside ENN1504 (renamed with their **correct** module code, not moved)
| File | Actually belongs to |
|---|---|
| `101_2020_3_b.pdf` | SCL1501 – Skills Course for Law Students, TL 101/3/2020 |
| `101_2020_3_b(1).pdf` | BNU1501 – Basic Numeracy, TL 101/3/2020 |
| `201_2018_2_b_message_3993.pdf` | CRW1501 – Introduction to Criminal Law, TL 201/2/2018 |
| `202_2019_1_b.pdf` | PYC1502 – Psychology in Society, TL 202/1/2019 |

Same pattern as batch 1's `2602-AFL-MEMO (1).pdf` (actually AFL2602, filed under AFL1504).

### GGH3704 — 8 files renamed
Tutorial letter 101/3/2019, study guide (GGH3704/1/2018–2020), assignment 1 and 2 memorandums,
October/November 2019 examination guidelines, one marked assignment, and the prescribed textbook
identified from its title page as **Pacione, *Urban Geography: A Global Perspective*, 2nd edition,
Routledge 2005** — two copies, both renamed (Copy 2 suffix).

### PYC1501 — 11 files renamed
3 tutorial letters (101/3/2019, 202/1/2017, 201/3/2013) and 7 notes/summary/assignment packs,
including the Together We Pass 2015 study notes and the Stuvia 2011–2017 assignments compilation.

### AFL1504 — 4 files renamed (+3 already counted)
Tutorial letter 202/1/2018; the AFL2602 memorandum described above; Assignment 2 (Unique Number 801813);
and an exam-notes file whose extracted text is bullet glyphs only, renamed `Exam Notes – AFL1504 – Lecture Notes.pdf`
on **partial information** (folder + extract), flagged medium confidence.

### INC3701, COM1513, CUS3701 — 1 file each
INC3701 assignment 01 memorandum; COM1513 TL 101/3/2025; CUS3701 TL 101/0/2020.

---

## 3. Deliberate decision: image-only scans are left in place

Nine files in this batch have no text layer and the Drive integration has no OCR. Their existing
filenames already carry a module code and year/paper identifier (e.g. `PYC1501-2011-6-Exam Paper.pdf`).
Rewriting them from information that is *not* in the document would either invent detail or destroy
the only identifier they have, so they are logged as **MANUAL REVIEW REQUIRED** and left untouched.
They remain listed in the inventory and the manual-review register. No file has disappeared.

---

## 4. Verification method

1. Each `update_file` response echoed the same file id and the new name — id unchanged for all 65.
2. Fresh `get_file` on four spread across the batch confirmed id, md5, size and parent folder unchanged:

| File | md5 | bytes | parent |
|---|---|---|---|
| ENN1504 TL 101/3/2018 | `4d3903a28e594332dce008d0278ce61b` | 597,124 | `1VRoHrAlEYCIEQwL6W1_8mhH0Ti46jVe-` |
| Urban Geography textbook | `3b7cd94789c670d88166750149d15280` | 15,554,160 | `17qSbHtTEAQsdt7LCgecqZCVaPSExKAhu` |
| INC3701 assignment 01 memo | `73cb3a1333dab053d1093588bd55ae72` | 206,936 | `1lW7VZ0p0HkMiJpI1e09knyGE3epzXqsA` |
| ENN1504 TL 202/1/2021 | `45dd7b687b6ba66a82e566e2e1c27ce3` | 275,584 | `1VRoHrAlEYCIEQwL6W1_8mhH0Ti46jVe-` |

3. No operation failed, so no failure was logged to the failed-operation register.

---

## 5. Known data-quality limitation

For 8 files renamed in this batch the pre-rename filename was not written down before the rename call
was issued; those log rows carry `<not captured>` in the `original_filename` column. The file id, the
new name, the folder, the module and the type are all recorded exactly. This affects only the audit
trail, not the Drive contents:

`1fJSWxtA…`, `1x4DKqQ…`, `1woGCFQ0…`, `1kpnY2rL…`, `1d18-64A…`, `1pRKgIzt…`, `1Bx3olfZ…`, `1jeCbIrG…`

---

## 6. Files written / updated

| Deliverable | Path |
|---|---|
| Rename log (121 rows, append-only) | `data/drive_rename_log_2026-12-02.csv` |
| Folder inventory (46 rows) | `data/drive_inventory_batch1_2026-12-02.csv` |
| Duplicate register (17 groups) | `data/drive_duplicate_register_2026-12-02.csv` |
| Manual review register (9 rows) | `data/manual_review_2026-12-02_full.csv` |
| This report | `reports/DRIVE_RENAME_BATCH_2_2026-12-02.md` |

New duplicate groups added: **D16** (the two Urban Geography textbook copies, identical size,
possible content duplicate) and **D17** (six versions of ENN1504 TL 101/3/2021, different byte sizes,
possible content duplicate — one tutorial letter, not six documents).

---

## 7. Still to process

- ENN1504 pages 2+ of its listing (hash-named `4_…pdf` files, `37375287.pdf`, `doc046918…`,
  `2021 SepOct Examination rules.docx`, and the remaining marked assignments).
- ECS1501: Previous Question Papers (2), Needs Review (7), Others 4th page + 106 pending, Assignments remainder.
- MNB1501: Textbooks (3), Memorandums (10), Previous Question Papers (4), Tutorial Letters (2).
- ENG1504 Students folder (50+ files, page 1 only) and ENG1504 Assignments dump.
- GGH3704 remaining 10 files (exam guideline variants, globalisation notes, `253.pdf`, `1103.pdf`).
- INC3701 remainder; PYC1501 Notes docx/doc pair; PYC1501 Previous Question Papers (image-only).
- CIC2601 ×2, FOR3701 ×2, FOR3702, FOR3703 ×2, FOR3704, FOR2609 Telegram Files.
- PEN2601, PEN2602, PEN2604, PEN3705, PEN3707, SEP3707, PEN4804 beyond Study Guides.
- Telegram Imports and hash-named subfolders; root-level strays.
- `inventory_full_2026-12-02.csv` (all discovered files, one status each) — not yet built.
