# Google Drive renaming — batch 1 report

**Date:** 2 December 2026
**Drive folder:** `1gV343nbi5ByqKonOWlgVhtZQv72hevgn` (`student-module-hub`)
**Authorised by:** your approval message of 2 December 2026 (six pilot renames + full collection)
**Renames performed:** **56** — all verified, **0 failures, 0 deletions, 0 moves, 0 folder changes**

---

## 1. Controlled rename test — passed

| Check | Result |
|---|---|
| File renamed | `ECS1501 Study Guide Semester 1.pdf` → `Economics 1A Only Study Guide – ECS1501 – Study Guide.pdf` |
| File ID after rename | `1e9YczoOF-UwJgSPYplyAo1kWy5D7v7BY` — **unchanged** |
| MD5 after rename | `bd34e45fd8ccec321ee6212f335d72c7` — **unchanged** |
| Size after rename | 712,538 bytes — **unchanged** |
| Parent folder after rename | `1LHPuJn19RSfbayhHO1tJAhABejKHBNHS` (ECS1501/Study Guides) — **unchanged** |

Only the `name` field changed. The remaining five approved pilot files were then renamed, each returning the same ID with an unchanged hash.

## 2. What was renamed

Full detail, one row per file: `data/drive_rename_log_2026-12-02.csv` (56 rows, all marked verified).

| Module | Files renamed |
|---|---|
| ECS1501 | 40 |
| MNB1501 | 7 |
| AFL1504 | 3 |
| CBC1501 | 1 |
| PEN4804 | 1 |
| ECS101-6 (legacy code, printed on the document) | 1 |
| ECS1500 | 1 |
| MNALLEQ (departmental general tutorial letter) | 1 |
| INC3701 | 1 |

By document type: 31 Tutorial Letter, 11 Study Guide, 8 Examination Paper, 3 Lecture Notes, 1 Assignment, 1 Memorandum, 1 Other.

Examples of what the filenames concealed:

| Was | Actually |
|---|---|
| `STUDY GUIDE 501.pdf` | Tutorial Letter 501/3/2019 — a tutorial letter, not a study guide |
| `101 cbc Tutorial letter.pdf` | **CBC1501** material filed in ECS1501 — a different module |
| `178.pdf` | "Study Unit 4 Quiz" — ECS1501 |
| `ECS1016_Study_notes_2.pdf` | Printed module code is **ECS101-6**, with "Economics 1A" as the title |
| `TL 2015 301_2015_4_e.pdf` | General Tutorial Letter 301/4/2015 for code **MNALLEQ**, not MNB1501 |
| `ECS1500 - ECS1500 – Exam Pack ... Email unisastudentsham@gmail.com.pdf` | ECS1500 exam pack — the wrong module entirely, sitting in ECS1501/Others |
| `AFL1504 - After the completion of this module you should be able to - 2009.pdf` (two files, same name) | Two different guides: "Guide for Zulu" and "Guide for 7 Languages" |

The two AFL1504 files had **identical filenames** but different content; they are now distinguishable.

## 3. Duplicate register

`data/drive_duplicate_register_2026-12-02.csv` — 15 groups.

- **3 confirmed duplicate clusters** (byte-identical MD5) — all in `Telegram Imports`: `f54eb1f1…` (9+ copies, 3,532,205 B), `6a1abf01…` (3 copies, 131,316 B), `45e745cf…` (2 copies, 291,434 B).
- **11 possible duplicates** (different hash, same document): the `_message_` tutorial-letter twins (1 byte apart), the two 2018 tutorial letters, the two MNB1501 2018-2020 study guides, two scans of *Economics for South African Students* 5th edition, two Travis exam packs, the 2019 exam pack pair, and four copies of the May 2017 paper.
- **1 confirmed non-duplicate**: the two Assignment 2 files (same Unique Number 737707, different answer grids).

No duplicate was moved or deleted. Nothing was quarantined, because you asked for deletion to stay off the table and moving was reserved for confirmed duplicates — and every candidate pair fails the byte-identical test, so none is yet *confirmed* beyond the Telegram hash clusters.

## 4. Manual-review register

`data/manual_review_2026-12-02_full.csv` — **32 items**, all left untouched.

Main reasons: image-only scans (no OCR in this connection), a title that is not printed on the extractable page, or a module code that appears only in the folder name.

## 5. Totals

| Measure | Count |
|---|---|
| Files discovered (folders enumerated) | 213 (plus 460 PDFs known to exist account-wide, most in folders not yet enumerated) |
| Files successfully inspected (read) | 59 |
| Readable text extracted | 51 |
| Image-only / no text layer | 8 |
| **Files successfully renamed** | **56** |
| Already correctly named | 0 — none followed the convention |
| Scanned files needing OCR/manual review | 32 |
| Possible duplicates | 11 groups |
| Confirmed duplicates | 3 groups (byte-identical) |
| Files that could not be processed | 125 within the folders enumerated, plus every folder listed as "not started" in the inventory |
| Failed rename operations | **0** |

## 6. Coverage — read this before approving batch 2

I did **not** finish the whole collection. Completed in this batch: ECS1501 (Study Guides, Tutorial Letters, most of Others, part of Assignments), MNB1501 (Study Guides, Tutorial Letters, part of Textbooks and PQP), AFL1504/Study Guides, PEN4804/Study Guides, INC3701/Study Guides, PYC1501/Study Guides.

**Not started (24 folders, the majority of the 460 PDFs):** COM1513, ENG1504, ENN1504, GGH2601, GGH3704, CUS3701, CIC2601 ×2, FOR3701 ×2, FOR3702, FOR3703 ×2, FOR3704, FOR2609, PEN2601, PEN2602, PEN2604, PEN3705, PEN3707, SEP3707, `Telegram Imports`.

The limiting factor is mechanical, not a decision of mine: each document needs its own read call to identify it honestly, and roughly 300 documents remain. `ECS1501/Others` alone has a fourth page of files that I have not enumerated.

`data/drive_inventory_batch1_2026-12-02.csv` records the exact state of all 41 folders — found, inspected, renamed, manual review, not yet processed — so batch 2 resumes from a known point rather than re-doing work.

## 7. Structure and integrity

- No file moved between folders; every `parents` value is what it was.
- No folder renamed, merged or deleted — the duplicate `CIC2601`, `FOR3701`, `FOR3703` folders and the trailing-space names are untouched, as instructed.
- No PDF content cropped, compressed, converted or edited. Every rename touched metadata only, evidenced by unchanged MD5 hashes.
- The UNISA Module Research database and the Student Module Hub app were not touched.

## 8. Next batch, on your word

1. Continue with the 24 unenumerated folders, module by module, reading before renaming.
2. Finish `ECS1501/Others` (4th page, ~106 files) and the remaining ECS1501 / MNB1501 subfolders.
3. Decide the 11 possible-duplicate pairs — keep both, or quarantine the smaller copy in a `Duplicate review` folder (still no deletion).
4. Obtain OCR (e.g. `ocrmypdf` in Colab) if the 32 manual-review scans are to be named too.
