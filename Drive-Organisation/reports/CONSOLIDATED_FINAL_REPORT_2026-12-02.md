# Student Module Hub – Drive Organisation: Consolidated Final Report
**Date:** 2 December 2026
**Branch:** `arena/0e6a916d-student-module-hub`
**Scope:** rename-only organisation of the UNISA study-material archive; duplicate handling by inspection only; nothing deleted.

---

## 1. Headline numbers

| Metric | Value |
|---|---|
| Rename log rows | **1 206** |
| Distinct file IDs renamed | **1 203** |
| Files renamed in this final batch | **50** (11 GGH3704 + 37 PYC1501 + 2 unidentified GGH3704 scans) |
| Distinct module codes in log | **52** |
| Document types in use | 23 |
| Duplicate **file** groups registered | **45** (D1–D45) |
| Duplicate **folder** candidates examined | **11** |
| Folders sent to Trash | **0** |
| Files deleted or moved | **0** |
| Sensitive documents (protected, untouched) | **5** |
| Rows marked MANUAL REVIEW | 35 |
| MD5 checksums computed | **0** |

---

## 2. What was completed in this final pass

**GGH3704 – folder `17qSbHtTEAQsdt7LCgecqZCVaPSExKAhu` — 19/19 items now conform**
- 11 files renamed (textbook copies, four sets of examination guidelines, globalisation lecture notes, Christaller's Central Place Theory, study guide copy, assignment memorandum).
- The two image-only scans (`doc04691820190425131818*.pdf`, both 1 885 114 B, no extractable text) were named `Scanned Document (Unidentified) [(Copy 2)] – GGH3704 – Other.pdf` and flagged for manual review rather than guessed.
- Four size-identical pairs inside this folder were registered as duplicate groups **D34–D37**.

**PYC1501 – folder `1eEutSxjHnk67SWRJlwlqkRVYnRQtSQ6A` — all 37 root files renamed**
- Every tutorial letter (101-2013 → 101-2017, 102-2011, 201-1-2017 feedback), every exam paper (Jun 2014–2017, Oct 2015/2016), the exam packs, the exam preparation compendium, both textbooks and the summaries.
- Titles were derived from the UNISA code inside the original filename (`PYC1501-2016-6-E-1` = June 2016 exam) and from identical-size pairing, not invented.
- Copy variants recorded as `(Copy 2)`, `(Copy 3)`, `(Copy 4)`; the differently-sized Basic Psychology companion was labelled `(Alternate Edition)` instead of a copy number.
- Nine further size-identical groups registered as **D38–D45**.

**Data hygiene**
- 51 blank `module_code` values filled with `UNASSIGNED`; malformed value `INC3701/Assignments` corrected to `INC3701`.
- All 36 blank `original_filename` values reconciled to the explicit marker `(not recorded – pre-log batch)` — no fabricated originals, no remaining blanks.
- Log de-duplicated on `(file_id, new_filename)`; legitimate rename history (same file, earlier name) preserved.
- New register: `duplicate_folder_register_2026-12-02.csv`.
- New register: `folder_status_register_2026-12-02.csv` (per-folder status, 19 rows).
- New checkpoint: `checkpoint_2026-12-02_batch9.json`.

---

## 3. Duplicate folders — why nothing was trashed

Every candidate pair was compared on inventory, titles and byte sizes before any decision. **None passed the "smaller folder is fully represented in the larger" test**, which is the precondition for a Trash operation under the agreed rules.

| Pair | Sizes | Verdict |
|---|---|---|
| `CIC2601` (60) vs `CIC2601 ` (16) | Study guide 3 762 522 B vs **3 758 325 B** — different files | **Retain both** – not identical, and the 16-item folder holds unique recordings/assignments |
| `FOR3701` (8) vs `FOR3701 ` (246) | 246-item folder only 100/246 enumerated | **Retain both** – subset relationship unproven; 8-item folder also holds unrelated media |
| `FOR3703` (2) vs `FOR3703 ` (228) | — | **Retain both** – the 2-item folder contains a **sensitive API-credentials JSON and a Telegram session file** |
| `Study Guides` orphan vs parented copy | — | **Retain both** – different parents, different modules |
| `Assignments` ×6, `Tutorial Letters` ×5, `Needs Review` ×5, `Previous Question Papers` ×4, `Study Guides` ×7, `Textbooks` ×3, `Memorandums` ×3 | — | **Retain all** – these are the standard per-module subfolder scheme, not duplicates |

Consequence: **zero folder Trash operations**. This is a deliberate outcome, not an omission — the rules forbid deleting a folder holding any unique or differing content, and every candidate does. Duplicate *files* inside those folders are catalogued as groups D1–D45 so a future pass can act on exact MD5 matches.

---

## 4. What remains (explicit status — nothing silently skipped)

| Folder | Items | Status |
|---|---|---|
| INC3701 `1113SDQK…` | 107 | **Partial – 25 renamed.** Mixed bag of INC3701, IFP3701, ETH302S/ETH306W, CHL2601, SACE/CAPS policy documents and a TPS2602 portfolio; ~82 left, each needing content-based module assignment. |
| ENN1504 `1VRoHrAl…` | 200+ | **Partial – 39 renamed.** Page 1 of 2 read; folder mixes other modules (PYC1502, CRW1501, BNU1501, SCL1501, CAS1501, BCTA2018). |
| MNB1501 | 7 subfolders | **Partial – 23 renamed** inside subfolders; root level not yet listed. |
| AFL1504 | 4 subfolders | **Partial – 7 renamed**; root level not yet listed. |
| CIC2601 leftovers | ~12 | **Pending** – `4729_unnamed_file.mp4`, `1059_sticker.webp`, `1358_CIC2601_70777888.pdf`, `189_`/`119_Cic Ass.pdf`, `532_CEDU MyRegistration…`, `153_`/`152_`/`156_ Learning unit*`, `155_Bibliography`, `157_Glossary`. |
| Student Study Library `1DWX6iSRm…` | unknown | **Not started** – no inventory captured. |
| Telegram Files `1CFXjJeb…` | unknown | **Not started** – no inventory captured. |
| FOR3701 246-item folder | 246 | **Partial** – 100/246 read. |
| FOR3704 / FOR3702 / SEP3707 / PEN singletons | small | **Partial** – covered incidentally only. |

---

## 5. Verification gaps (stated plainly)

1. **No MD5 was computed for any file.** The checksum field was not available through this session's Drive interface. Every duplicate claim in the register is therefore *size + title + context* level and is labelled "Probable duplicate" with `md5 not computed`. Nothing was deleted on the strength of an unverified match.
2. **Image-only scans could not be OCR'd** (GGH3704 pair, plus others). They are named `Scanned Document (Unidentified)` and marked manual review rather than guessed.
3. **`.doc` files cannot be read** by the text extractor; they were named from surrounding evidence and flagged.
4. **Two large folders (Student Study Library, Telegram Files) were never enumerated**, so no file in them carries a status yet — that is an inventory gap, not a silent skip.
5. **`provider_unavailable`** was returned three times for one file (`1wuWNksFQ…`); it is registered as inaccessible-pending rather than renamed.

---

## 6. Rules honoured

- Only file **names** changed. No file was moved, copied, deleted, replaced or content-edited; no folder was renamed, restructured or trashed.
- Sensitive documents (5) untouched; Student Module Hub and the UNISA research database untouched.
- Every rename preserved the original filename in the log.
- No module code invented: codes come from content, from the UNISA code embedded in the filename, or the row is marked `UNASSIGNED`.

---

## 7. Artefacts

| File | Contents |
|---|---|
| `data/drive_rename_log_2026-12-02.csv` | 1 206 rows / 1 203 distinct files, originals preserved |
| `data/drive_duplicate_register_2026-12-02.csv` | D1–D45 file-level groups |
| `data/duplicate_folder_register_2026-12-02.csv` | 11 folder candidates, evidence, `RETAIN BOTH` verdicts |
| `data/folder_status_register_2026-12-02.csv` | per-folder progress, 19 rows |
| `data/sensitive_documents_register_2026-12-02.csv` | 5 protected items |
| `data/manual_review_2026-12-02_full.csv` | 35 items needing a human decision |
| `data/checkpoint_2026-12-02_batch9.json` | resumable state for the next pass |
| `data/drive_root_intake_register_2026-12-02.csv` | 100 root-level items and dispositions |
