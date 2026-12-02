# Drive Rename — Batch 5 Report (GGH2601) and Batch 6 Status (FOR2609)

**Date:** 2026-12-02 · **Branch:** `arena/0e6a916d-student-module-hub`

---

## 1. Reconciliation of the batch-4 figures — answered

| Question | Answer |
|---|---|
| Are the 181 `ECS1501/Others` renames distinct files? | Yes. 181 is the folder total: 39 renamed in batches 1–3 plus 142 in batch 4. The "+142" that took the log from 166 to 308 rows is exactly the batch-4 work. |
| Was anything counted twice? | No. 308 rows at that point were **307 distinct file IDs**, because `1OUtyXZ_w…` was renamed once in batch 2/3 and refined again in batch 4. It is logged as two operations on one file, which is correct history. |
| Does `ECS1501/Others` reconcile? | 181 renamed + 12 active manual review = **193**, matching the fully enumerated folder. |
| Verification status | All rows carry `verified_id_unchanged = yes` (rename-in-place). `verified_md5_unchanged` and `verified_parent_unchanged` are recorded as `not_checked` except where a live re-read was done — no md5 verification is claimed. Five renamed files were re-read live (name, parent, md5, size confirmed unchanged). |
| Batch-3 folders re-checked | `ECS1501/Needs Review` (7 files, all renamed) and `ECS1501/Previous Question Papers` (2 files, both renamed) — no new files, nothing renamed twice. |
| Checkpoint vs reality | The checkpoint was stale at 308. It has been rewritten (batch 6) to match the log. |

See `Drive-Organisation/reports/RECONCILIATION_BATCH4_2026-12-02.md` for the full table.

## 2. GGH2601 — completed (160 of 162 files renamed)

GGH2601 was the largest folder so far: **162 files**. All were inspected, and 160 renamed to the standard pattern:

- Portfolio set: guidelines (2 variants), portfolio questions, Semester 2 2018 portfolio (2 variants), portfolio copies — de-duplicated with `(Copy N)`.
- Tutorial letters: 101-3-2018, 101-3-2019, 101-3-2020 plus additional-material variants, each with its duplicate copies.
- Assignment support: `Assignment 2 Document 1–19`, `Task 3 Assignment 1 Document`, `Assignment 2 Generic Feedback` memorandum.
- Academic readings (~55 journal articles / reports) titled from their own text, e.g. *The Role of Local Economic Development in Poverty Alleviation – Sicelo Midvaal*, *Agrarian Reform and Poverty Reduction in South Africa – Phase 2 Research Report 2013*, *Decentralisation and Urban Service Delivery in Africa – UNU-WIDER Working Paper 2012-049*, *Ending Preventable Maternal Mortality – USAID Vision for Action 2015*.
- Reference/study-skills set: Harvard guide (3 copies), Harvard UCT 2015, footnote referencing, geography glossary, reference guide (6 copies).
- Textbooks: *African Diversity and Development* (3 copies).
- 19 files formerly named `Document 1.docx … Document 20.docx` were read and renamed `Reading Document N – GGH2601 – Other` — they are the module's collected source texts. (No Document 15 exists.)

**Two files could not be named and sit in manual review:**
- `1gxaOBkrQKaIkWdukdcJ3EpPI_Ml4XHZK` — `CutlerDTheDeterminants.pdf`, image-only scan, no text layer.
- `1wuWNksFQAqbeEuKCp1onBSvSu0mfuze` — `9789241508193_eng.pdf`, reader unavailable on three attempts; not retried further.

**Two files were found to belong to other modules and were named accordingly:** `GGH2603 2019 Semester 2 Assignment 3 – GGH2603 – Assignment.pdf` and `GGH2602 May June 2016 Exam Answers – GGH2602 – Memorandum.pdf`. They remain in the GGH2601 folder (nothing was moved) but are now self-describing.

**Personal documents noticed in GGH2601:** two Unisa fee statements (`Unisa Fee Statement – GGH2601 – Other.pdf` and its copy) contain a student name, postal address and account reference. They were renamed neutrally rather than described; consider deleting them from the shared folder.

## 3. Cumulative position

| Measurement | Value |
|---|---|
| Log rows (rename operations) | **590** |
| Distinct Drive file IDs renamed | **589** |
| Folders completed | ECS1501/Others, Assignments, Needs Review, Previous Question Papers, Tutorial Letters · ENG1504/Students · CIC2601 ×2 · PEN2601, PEN2602, PEN2604, PEN3705, PEN3707 · SEP3707 · **GGH2601** |
| Manual review open | 24 (of 30 recorded; 6 resolved) |

## 4. FOR2609 Telegram Files — assessed, not yet renamed

`1fT6VK2hchft4jz1iPL7R3uo1bDAG4-5e` holds **153 files** and is not a clean folder. Findings:

- It carries **two naming regimes**: a readable one (`FOR2609 - Tutorial Letter 10132021 - 2021.pdf`) and a raw Telegram one (`18740_FOR2609 PRESCRIBED BOOK.pdf`, `11405_FOR2609-2017-6-E-2.pdf`).
- It carries the artefacts of an earlier organising attempt inside the Drive folder itself: `FOR2609_Rename_Log.csv`, `FOR2609_Rename_Review.csv`, `FOR2609_Rename_Review_v2.csv`, `FOR2609_Duplicate_Review.csv`, `FOR2609_Duplicate_Review_Final.csv`, `FOR2609_Duplicate_Report.csv`, `FOR2609_Unique_Catalogue.csv`, `FOR2609_Unique_Catalogue_Final.csv`, `FOR2609_PDF_Organising_Report.xlsx`, `FOR2609_PDF_Read_Errors.csv`. **Nothing was moved or deleted** — these are untouched and should be reviewed before anything else is done there.
- Duplicate density is high. Same-bytes groups found: `FOR2609 PRESCRIBED BOOK.pdf` ×13, `CRW2603 PRESCRIBED BOOK 5TH EDITION.pdf` ×7, `FOR2609 BOOK.pdf` ×7, `FOR2609_MAY_JUNE_EXAM_2020.pdf` ×5, exam paper 2024 (334 839 B) ×4, "Assignment 02 (Questions)" ×4, "Tutorial letter 201" ×4, plus ~15 further exact-size pairs/triples.
- Several files are for **other modules** (CRW2603 textbook, FOR2602 lesson, TRW/forensic adverts) and several are official notices rather than study material (proctoring guide, invigilator app guide, QR code sheets, trainee advert, syllabus).

**Plan for FOR2609 (next pass):** keep the existing `FOR2609 - …` prefix style rather than re-imposing the `– MODULE –` pattern on 150 files (it would churn names the owner already recognises), then: (a) append `(Copy N)` to every exact duplicate group so no two files share a name; (b) give the raw `NNNNN_` Telegram files descriptive names from content; (c) mark the non-FOR2609 items with their true module code; (d) leave the aux CSV/XLSX artefacts alone and report them separately.

## 5. Next folders

FOR2609 Telegram Files (plan above), then FOR3701 ×2, FOR3702, FOR3703 ×2, FOR3704, GGH3704, INC3701, MNB1501, PYC1501, AFL1504, ENN1504, Telegram Imports — followed by the final recursive inventory and reconciliation report.

**Nothing has been moved, deleted, edited or restructured at any point in this work. Only files have been renamed.**
