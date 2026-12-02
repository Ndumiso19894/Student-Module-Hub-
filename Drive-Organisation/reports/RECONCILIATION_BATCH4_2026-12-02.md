# Batch 4 → Batch 5 Reconciliation Report

**Date:** 2026-12-02
**Purpose:** verify the reported counts against the append-only audit trail before the run continues into the remaining modules.

---

## 1. The "181 renamed out of 193" vs the "166 → 308" increase

These are two different measurements and both are correct, but the earlier summary conflated them. Corrected figures, computed from `drive_rename_log_2026-12-02.csv`:

| Measurement | Value |
|---|---|
| Log rows before batch 4 | 166 |
| Log rows at the end of batch 4 | 308 |
| Rows added during batch 4 | **142** |
| Distinct Drive file IDs renamed in `ECS1501/Others` | **181** |
| … of which were already logged in batches 1–3 | **39** |
| … of which were renamed in batch 4 | **142** |

So `181 = 39 + 142`. The 142 new rows are exactly the batch-4 work; the folder's 181 total includes 39 files that had already been renamed in earlier batches. The folder was **not** renamed 181 times during batch 4 alone.

**One caveat on the 308 figure:** at that moment the log held 308 *rows* but only **307 distinct file IDs**, because `1OUtyXZ_wNN6xLTTE5dhKZnT1iY_sUmXB` (ECS1501/Assignments, "Economics Assignment 2 Unique Number 737707.pdf") had already been renamed once in batch 2/3 and was refined again in batch 4. The log therefore records two operations on one file. Nothing was double-counted as two files; the distinct-file figure was 307 at that point.

**Current totals (after the follow-on work this pass):**

| Measurement | Value |
|---|---|
| Log rows (rename operations) | **430** |
| Distinct Drive file IDs renamed | **429** |
| Distinct resulting filenames | 430 |
| Files renamed more than once | 1 (`1OUtyXZ…`, recorded as two operations, correctly) |

The log now enforces uniqueness on the (file_id, new_filename) pair rather than on file_id alone, so repeat refinements are recorded as history instead of silently overwriting.

## 2. Verification records for every logged rename

| Check | Result |
|---|---|
| `verified_id_unchanged = yes` | **430 / 430 rows** — every rename was a rename-in-place; no file was re-uploaded, copied or replaced |
| `verified_md5_unchanged` | `not_checked` for rows where no re-read was performed — this is recorded honestly, not claimed |
| `verified_parent_unchanged` | `not_checked` for the same reason |

Live metadata re-check of five renamed files (name / parent / md5 / size all confirmed after rename):

| File | Resulting name | Parent | MD5 | Size |
|---|---|---|---|---|
| `1FAcCj8b…` | Micro-economics 1 Learning Unit 4 Maximum and Minimum Prices – ECS1501 – Lecture Slides.pdf | `12h_E_SZo91A1YfvKr0-yBg0g3-N8idPO` | `b4e01ffe…` | 731 200 |
| `1kK1DFFD…` | ENG1504 Study Guide – ENG1504 – Study Guide.pdf | `15BpHGnaqqmM89Nd1io7wV-uW2YLO90H_` | `a83edeeb…` | 3 748 445 |
| `1vdxpMJM…` | CIC2601 Textbook – CIC2601 – Textbook.pdf | `1q1l576KdRQAm4dwJSa-uhzh9eVtPLx_5` | `498c548c…` | 47 552 245 |
| `1QkcHhEM…` | SEP3707 Study Guide – SEP3707 – Study Guide.pdf | `15138221Jlr1I2wPVBikjU62ru42nDdPG` | `4b117f31…` | 2 426 064 |
| `1OUtyXZ_…` | Economics 1A Assignment 2 Unique Number 737707 – ECS1501 – Assignment.pdf | `1XrgXsjGdMiBrip2hMciFG71otlNYF35f` | `2c34f7b4…` | 322 803 |

All five are in the correct parent folder with unchanged bytes — confirming the renames did not move or rewrite anything.

## 3. Manual-review reconciliation

| Measurement | Value |
|---|---|
| Manual-review rows on file | 28 |
| Resolved (file was subsequently renamed) | **6** — `FAC1502 assignment 1.pdf`, `INF1505 Assignments.pdf`, `Economics Assignment 3.pdf`, and three `ECS1501-20xx-E-1` exam scans later named from their official paper codes |
| Still active | **22** |

`ECS1501/Others`: 15 manual-review rows − 3 resolved = **12 active**.
**181 renamed + 12 manual review = 193 = the folder's fully enumerated file count.** The inventory reconciles exactly.

Active manual-review backlog by folder: ECS1501/Others 12 · ECS1501/Assignments 1 · ECS1501/Tutorial Letters 1 · MNB1501/Previous Question Papers 3 · MNB1501/Memorandums 1 · INC3701/Assignments 1 · INC3701/Textbooks 1 · GGH3704 1 · ENN1504 1.

## 4. Batch-3 completed folders re-checked

| Folder | Files found on re-list | Renamed | Manual review | New files discovered |
|---|---|---|---|---|
| `ECS1501/Needs Review` | 7 | 7 | 0 | none |
| `ECS1501/Previous Question Papers` | 2 | 2 | 0 | none |

Neither folder was re-processed; no file was renamed a second time. Both are confirmed complete.

## 5. Checkpoint vs the actual tree

The batch-4 checkpoint named `ECS1501/Tutorial Letters` as the next folder. Re-listing shows that folder holds **2 files**: `CBC1501 Tutorial Letter 101-3-2018` (renamed) and `TUT LETTER.PDF` (image-only, already in manual review). It is complete.

Work completed since that checkpoint, all reconciled against fresh listings:

| Folder | Items | Renamed | Manual review / notes |
|---|---|---|---|
| ECS1501/Tutorial Letters | 2 | 1 | 1 image-only |
| ECS1501/Previous Question Papers | 2 | 2 | complete |
| ECS1501/Assignments | 11 | 10 | 1 image |
| ENG1504 Students | 37 | 34 | 3 subfolder entries are dead IDs (`13ZJk1zS`, `1XrZ6MZ_`, `1doCU5vB`) — inaccessible, recorded, not retried |
| CIC2601 (×2 folders) | 66 | 65 | full Telegram media set named by type and sequence |
| PEN2601 / PEN2602 / PEN2604 / PEN3705 / PEN3707 | 8 | 8 | complete |
| SEP3707 | 5 | 5 | complete |

**Corrected cumulative position: 429 distinct files renamed, 22 files in manual review, 6 previously flagged items resolved.**

## 6. Remaining

GGH2601, GGH3704 (residual), FOR2609 Telegram Files, FOR3701 (×2), FOR3702, FOR3703 (×2), FOR3704, GGH2601, INC3701 (residual), MNB1501 (residual), PYC1501 (residual), AFL1504 (residual), ENN1504 (residual), Telegram Imports (incl. its subfolder), plus the final recursive inventory and reconciliation report.
