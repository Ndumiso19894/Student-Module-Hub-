# Google Drive study-material pilot — identification, renaming proposals and duplicates

**Date:** 2 December 2026
**Drive folder:** `1gV343nbi5ByqKonOWlgVhtZQv72hevgn` (`My Drive/student-module-hub`)
**Scope:** pilot of 15 documents in the ECS1501 and PEN4804 trees
**Status:** **read-only. No file in Google Drive has been renamed, moved or deleted.** The proposals
below are waiting for your approval.

---

## 1. What was actually done

| Step | Result |
|---|---|
| Opened the folder and enumerated it | 29 items at the root: 27 folders + the two collector/system folders (`.telegram_collector_private`, `Telegram Imports`) |
| Enumerated the pilot subtrees | `ECS1501` (6 subfolders), `PEN4804` (1 subfolder), with per-file IDs, sizes and MD5 hashes |
| Read the documents | 15 PDFs read through the Drive text-extraction API; 8 yielded readable text, 7 are image-only scans |
| Identified titles/types | from the printed text on page 1 (and the index page where present), never from the filename |
| Renamed anything | **no** |
| Moved or deleted anything | **no** |
| Modified the UNISA research database or the app | **no** |

## 2. Inventory of the pilot files

Full data with IDs, sizes, hashes, printed module codes and the exact textual evidence for every
identification: `data/inventory_pilot_2026-12-02.csv`.

| # | Drive file ID | Original filename | Folder | Type | Size |
|---|---|---|---|---|---|
| 1 | `1e9YczoOF-UwJgSPYplyAo1kWy5D7v7BY` | ECS1501 Study Guide Semester 1.pdf | ECS1501/Study Guides | application/pdf | 712,538 |
| 2 | `1lo-JZcQbUkj4ZMP7KyI-_Jb0n_PyVp2F` | STUDY GUIDE 501.pdf | ECS1501/Study Guides | application/pdf | 12,303,913 |
| 3 | `1OJX8MrVGG6jo7CIV7Rzban4bhWbgSLl6` | 101 cbc Tutorial letter.pdf | ECS1501/Tutorial Letters | application/pdf | 1,332,953 |
| 4 | `1fx7WbC8RXzuX7AdyQg5VXC3iVc7X0qH9` | TUT LETTER.PDF | ECS1501/Tutorial Letters | application/pdf | 2,964,992 |
| 5 | `1pckvN0BnyQwIBCaWUkzkwIyGDlqd9uCa` | PEN4804 Study guide.pdf | PEN4804/Study Guides | application/pdf | 2,425,940 |
| 6 | `1OUtyXZ_wNN6xLTTE5dhKZnT1iY_sUmXB` | ECS1501 - Economics Assignment 2 (ECS 1501).pdf | ECS1501/Assignments | application/pdf | 322,803 |
| 7 | `1a0kaBPRongCoCsTHnMcscSJhznEid4_B` | ECS1501 - Economics Assignment 2 (ECS 1501).pdf | ECS1501/Assignments | application/pdf | 321,844 |
| 8 | `1yOC_vY1ubX-diHYQq5LEBVBGoFIY6eOR` | Economics Assignment 3.pdf | ECS1501/Assignments | application/pdf | 321,690 |
| 9 | `1FjslWpne3OgrXuIbXMEVUrS185QWmqX_` | FAC1502 assignment 1.pdf | ECS1501/Assignments | application/pdf | 94,483 |
| 10 | `1VGM-XGptsRQ-srKa4P0VrkJ4Hg7P6Zic` | INF1505 Assignments.pdf | ECS1501/Assignments | application/pdf | 1,280,595 |
| 11 | `11r0CMBKZ3sJhsK2-22Eu3hIXmpWb5ODK` | ECS1501-2018-10-E-1.pdf | ECS1501/Others | application/pdf | 460,693 |
| 12 | `1PWMPRjCwe9R9fQC9QleiGK1ursQS6x4o` | ECS1501-2018-10-E-1 (1).pdf | ECS1501/Others | application/pdf | 727,299 |
| 13 | `1CpRsGrAW63lx1b1XDwMiWXdILhoprunV` | ECS1501-2019-10-E-1.pdf | ECS1501/Others | application/pdf | 2,239,708 |
| 14 | `1Rqqub2s3FDdMWDdXGEz53W1WhM1LA8A5` | ECS1501-Exam-Pack-2018.pdf | ECS1501/Others | application/pdf | 5,028,029 |
| 15 | `1rWXMefa6cy7_VeURdNpAmIhFAjquVja0` | ECS1501-Exam-Pack-2018_message_18709.pdf | ECS1501/Others | application/pdf | 5,028,028 |

Non-PDF material in the pilot folders: one PNG (`image_2020-02-12_03-59-13.png`, 3,272 B) and
six Word/Excel files in `ECS1501/Assignments` and `ECS1501/Others` — noted, not processed.

## 3. Proposed filenames (8 proposals, 2 on hold)

Full table with evidence and module-code source: `data/rename_proposals_2026-12-02.csv`.

| # | Original | Proposed | Conf. | Status |
|---|---|---|---|---|
| 1 | ECS1501 Study Guide Semester 1.pdf | **Economics 1A Only Study Guide – ECS1501 – Study Guide.pdf** | High | ready |
| 2 | STUDY GUIDE 501.pdf | **Economics 1A Tutorial Letter 501-3-2019 – ECS1501 – Tutorial Letter.pdf** | High | ready |
| 3 | 101 cbc Tutorial letter.pdf | **Communication in Business Contexts Tutorial Letter 101-3-2018 – CBC1501 – Tutorial Letter.pdf** | High | ready, but folder is wrong (CBC1501 file in ECS1501) |
| 5 | PEN4804 Study guide.pdf | **Strategic Corrections Management Edition 3 – PEN4804 – Study Guide.pdf** | High | ready |
| 6 | ECS1501 - Economics Assignment 2 (ECS 1501).pdf | **Economics Assignment 2 Unique Number 737707 – ECS1501 – Assignment.pdf** | High | ready |
| 7 | ECS1501 - Economics Assignment 2 (ECS 1501).pdf | **Economics Assignment 2 Unique Number 737707 (Answer Set 2) – ECS1501 – Assignment.pdf** | High | **hold** — same assignment, different answers |
| 8 | Economics Assignment 3.pdf | **Economics Assignment 3 Unique Number 705559 – ECS1501 – Assignment.pdf** | Medium | **hold** — no module code printed on the document |
| 14 | ECS1501-Exam-Pack-2018.pdf | **Exam Pack 2014-2017 with Suggested Solutions – ECS1501 – Examination Paper.pdf** | High | ready |

### Why these titles

- **#1** Page 1: "ECONOMICS 1A / Only study guide for ECS1501 / Department of Economics / UNISA /
  © 2017 … ECS1501/1/2018-2018", then a contents page of learning units. The filename's "Semester 1"
  is not on the document, so it is dropped.
- **#2** Page 1: "ECS1501/501/3/2019 / Tutorial Letter 501/3/2019 / Economics 1A / ECS1501 /
  Semesters 1 and 2 … contains the prescribed content". **It is a tutorial letter, not a study
  guide** — the filename is wrong.
- **#3** Page 1: "CBC1501/101/3/2018 / Tutorial Letter 101/3/2018 / Communication in Business Contexts
  / CBC1501". A different module entirely, filed in ECS1501.
- **#5** Title page: "Strategic Corrections Management / Edition 3 / PEN4804 / Study guide 1 of 1 /
  Study units 1 to 8", compiled by J Kriel. Edition preserved as required.
- **#6/#7** Body text: "Economics Assignment 2 (ECS 1501) / Unique Number: 737707".
- **#8** Body text: "Economics Assignment 3 / Unique No: 705559" — no module code anywhere.
- **#14** Page 1 is an index ("May/June 2017 / Suggested Solutions / … / October/November 2014"),
  page 2 begins the written paper. Papers plus solutions, so "Examination Paper" with the range in
  the title; the "2018" in the filename is not printed on the document and was not carried over.

Characters avoided on purpose: `/ \ : * ? " < > |` and leading/trailing spaces. "501/3/2019" and
"101/3/2018" are written with hyphens because Drive rejects slashes in names.

## 4. Duplicate findings

Full detail: `data/duplicates_pilot_2026-12-02.csv`. All 15 pilot files have **distinct MD5 hashes** —
there is no byte-identical pair inside the pilot.

| Group | Files | Classification | Evidence | Recommendation |
|---|---|---|---|---|
| D1 | ECS1501-Exam-Pack-2018.pdf (5,028,029 B) vs ECS1501-Exam-Pack-2018_message_18709.pdf (5,028,028 B) | **Possible duplicate** | Different MD5, 1-byte size difference, but identical opening 800 characters (same index page, same first question) | Keep the larger file; move the other to a review folder after approval — do not delete |
| D2 | ECS1501-2018-10-E-1.pdf (460,693 B) vs ECS1501-2018-10-E-1 (1).pdf (727,299 B) | **Possible duplicate** | Same filename stem, different size and hash, both image-only scans | Needs a visual/OCR comparison before any action |
| D3 | The two "Economics Assignment 2 (ECS 1501)" files | **NOT duplicates** | Same printed title and Unique Number 737707, but the answer grids differ (Q5 = "3" vs blank; Q15 = "4" vs blank) | Keep both; you decide which answer set is correct |

Nothing was moved or deleted. There is no "confirmed duplicate" in this pilot yet, because the only
candidate pairs fail the byte-identical test and cannot be text-compared without OCR.

## 5. Documents needing manual review (7)

Also in `data/manual_review_2026-12-02.csv`.

| Drive file ID | Filename | Why |
|---|---|---|
| `1fx7WbC8RXzuX7AdyQg5VXC3iVc7X0qH9` | TUT LETTER.PDF | Image-only, no text layer |
| `1FjslWpne3OgrXuIbXMEVUrS185QWmqX_` | FAC1502 assignment 1.pdf | CamScanner scan; only the stamp is extractable |
| `1VGM-XGptsRQ-srKa4P0VrkJ4Hg7P6Zic` | INF1505 Assignments.pdf | Image-only |
| `11r0CMBKZ3sJhsK2-22Eu3hIXmpWb5ODK` | ECS1501-2018-10-E-1.pdf | Scanned exam paper |
| `1PWMPRjCwe9R9fQC9QleiGK1ursQS6x4o` | ECS1501-2018-10-E-1 (1).pdf | Scanned exam paper |
| `1CpRsGrAW63lx1b1XDwMiWXdILhoprunV` | ECS1501-2019-10-E-1.pdf | Scanned exam paper |
| `1yOC_vY1ubX-diHYQq5LEBVBGoFIY6eOR` | Economics Assignment 3.pdf | Module code not printed (folder inference only) |

**OCR is not available through this connection.** The extraction API returns text only from PDFs that
already carry a text layer; a scanned page comes back empty, and it refuses to guess. Those seven
documents stay untouched until they can be OCR'd (for example with `ocrmypdf` in Colab) or checked by eye.

## 6. Does Drive renaming actually work?

**Not yet demonstrated, because nothing was renamed.** What I can state precisely:

- The Drive connection exposes an update operation that changes a file's `name` field in place and
  leaves the file ID, content and parent folder untouched — that is the operation needed here.
- The connection also supports moving a file to another folder, and creating a folder, so a
  "Duplicate review" folder is possible without deleting anything.
- Until an actual rename is executed and re-read, I will not claim renaming works. After your approval
  I will rename **one** pilot file, re-read its metadata to prove the ID and hash are unchanged, and
  only then continue with the rest of the batch.

## 7. Structural observations (no changes made)

- **Duplicate module folders at the root:** `CIC2601` (×2), `FOR3701` (×2, one named `"FOR3701 "`),
  `FOR3703` (×2, one with a trailing space).
- **Trailing spaces in folder names:** `FOR3701 `, `FOR3703 `, `FOR3704 `, `PEN2602 `, `SEP3707 `.
- **Files filed under the wrong module:** the CBC1501 tutorial letter sits in ECS1501/Tutorial Letters;
  FAC1502 and INF1505 material sits in ECS1501/Assignments.
- `ECS1501/Others` holds **at least 100 files** (drive listing caps a page at 100 — pagination is
  needed to finish counting), and `ECS1501` already has a `Needs Review` folder that could receive
  the duplicates once approved.

## 8. Limitations

1. No OCR: 7 of 15 pilot documents cannot be identified from their contents.
2. Large listings truncate in one call, so whole-tree counts are not yet exact; per-folder pagination
   is required for the full inventory. 460 PDFs exist across the Drive account; the study-material
   tree is a subset of that, not the same number.
3. Full-text comparison of D1/D2 needs either download or OCR; both are out of scope here.
4. Filenames must avoid `/`, so "501/3/2019" becomes "501-3-2019" — a representation choice, not a
   change to the printed title.

## 9. Counts for this pilot

| Measure | Count |
|---|---|
| Files inspected | 15 |
| Text-extracted successfully | 8 |
| Identified with High confidence | 7 |
| Identified with Medium confidence | 1 |
| Unidentifiable (image-only) | 6 |
| Renaming proposals written | 8 (6 ready, 2 on hold) |
| Possible duplicate groups | 2 |
| Explicitly not duplicates | 1 |
| Manual-review items | 7 |
| Files renamed | **0** |
| Files moved | **0** |
| Files deleted | **0** |

## 10. What I need from you

1. **Approve the 6 "ready" renames** (or amend any title), and say whether #7 and #8 should be renamed
   or left alone.
2. **Confirm the D1/D2 handling:** may I create a `Duplicate review` folder and move D1's smaller copy
   there (nothing deleted), or would you rather I leave both in place until OCR is available?
3. **Decide the misplaced files:** leave the CBC1501 / FAC1502 / INF1505 documents where they are, or
   approve a move into their own module folders in a later batch (structure changes were excluded from
   this pilot).

Nothing further will be renamed, moved or deleted until you answer.
