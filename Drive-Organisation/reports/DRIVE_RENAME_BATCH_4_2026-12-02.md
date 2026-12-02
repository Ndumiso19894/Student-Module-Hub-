# Drive Rename — Batch 4 Report (ECS1501 / Others)

**Date:** 2026-12-02
**Folder:** `ECS1501/Others` (`12h_E_SZo91A1YfvKr0-yBg0g3-N8idPO`) — 193 files, fully enumerated across 4 `list_files` pages (50/50/50/43).
**Renames executed in this batch:** 73
**Cumulative renames:** 239
**Failures:** 0
**Files moved / deleted / content-edited:** 0

---

## 1. What was renamed

### 1.1 Micro-economics 1 — Learning Unit lecture-deck series (PDF + PPTX pairs)

| Learning Unit | PDF | PPTX |
|---|---|---|
| LU1 Defining Economics, Scarcity, Opportunity Cost and the PPC | ✓ | ✓ |
| LU2a Economic Systems | ✓ | ✓ |
| LU2b Economic Systems Part 2 | — | ✓ |
| LU3a Demand and Supply Part 1 | ✓ | ✓ |
| LU3b Demand and Supply Part 2 | ✓ | ✓ |
| LU4 Changes in Demand and Supply | ✓ | ✓ |
| LU4 Maximum and Minimum Prices | ✓ | ✓ |
| LU5a Elasticity | ✓ | ✓ |
| LU5b Elasticity Part 2 | ✓ | ✓ |
| LU6a Utility | ✓ | ✓ |
| LU6b Indifference Approach | ✓ | ✓ |
| Study Units 4 and 5 | — | ✓ |
| Study Unit 7 | — | ✓ |
| LU8 Market Structures | ✓ | ✓ |
| LU9 Market Structures Part 2 | ✓ | ✓ |
| Study Unit 8 | — | ✓ |
| Study Unit 9 | — | ✓ |
| Study Unit 10 The Labour Market | ✓ | ✓ (×2 → Copy 2) |
| LU10 Factors of Production (ExtraClasses 2016) | ✓ | — |
| Revenue, Cost, Profit, TR, AR, MR | — | ✓ |

Also: *A Brief Overview of Macroeconomics* (Mohr & Fourie 4th ed.) PDF + PPTX; *Fundamental Economic Concepts Unit 1*; *The Economic Problem: Scarcity and Choice*.

### 1.2 Study aids, quizzes and memoranda
- Study Unit 5, 6, 7, 8, 9, 10 Quizzes (PDF) — confirmed by reading the header block of each ("ECS 1501 / Study Unit N Quiz").
- Topic 2 Quiz — Economist's Toolkit; Perfect Competition Chapter 11 MCQs (`1_tb11.pdf`); Cost of Production Ch22 MCQs; Computer Literacy Quiz Part 1 (65 questions — misfiled, no module code).
- May–June 2018 suggested solutions; Old Examination Answers May–June 2009 (×2 → Copy 2); WISDOM 2019 Elijah Mwape; Basic Economics Formulas; Measuring the Performance of the Economy.
- Study Notes 2013 Together We Pass (Copy 2); Tutorial Letter 101-3-2019 (Copy 2); TL 103-2-2018; TL 201-1-2018 (Copy 2); TL 501-3-2019 (Copy 2); ECS1501 Exam Pack 2018 Together We Pass.
- Calculation of Short Run Costs (DOCX + PDF); Weighted Marginal Utility.xlsx; Language Devices and Their Effects (misfiled, language module).

### 1.3 Textbooks and textbook chapters
- *Economics for South African Students* 5th ed. (Van Schaik, Mohr & Fourie) — two scans → Copy 2.
- *Introduction to Business Management* 10th ed. (Copy 3) — `4_6001573908275266812.pdf`, 12.3 MB, confirmed from the preface.
- .doc chapters: Ch2 Demand and Supply, Ch3 Elasticity, Ch5 Production and Costs, Ch6 Long Run Cost Curve, Ch7 Perfect Competition, Ch8 Monopoly and Monopolistic Competition.

---

## 2. Naming convention applied
`Full Title – CODE – Type.ext`
- CODE omitted where the document carries no module code (generic economics/language/IT material).
- `(Copy 2)`, `(Copy 3)` appended for same-title files **in the same folder**.
- Unicode en dashes; original file extension preserved.

## 3. Not renamed (11) — logged to `manual_review_2026-12-02_full.csv`
| Reason | Files |
|---|---|
| Image-only scan (no text layer, no OCR available) | `V5.pdf`; ECS1501 exam papers 2011-6, 2011-10, 2012-6, 2016-6, 2017-6, 2018-6; two CamScanner scans; `4_5882111866838189603.pdf` |
| Text extraction failed | `Study  Unit  1,2,3.docx` (2.7 MB) |
| Content not ECS1501 | `MARCH2018 - MODULE - 2018.pdf` (accounting assessment) |

None of these were retried, per the standing rule that failed/empty extractions go straight to manual review.

## 4. Duplicate register additions
- **D20** — LU4 pair disambiguated (Max/Min Prices vs Changes in Demand and Supply) → resolved.
- **D21** — Exam Pack 2018 ×2, 1 byte apart → open (type token should be *Exam Pack*, not *Examination Paper*).
- **D22** — TL 501-3-2019 present in `Study Guides` and `Others` → resolved with (Copy 2).
- **D23** — Economics for South African Students 5th ed. ×2 → resolved with (Copy 2).

## 5. Verification
- 239 log rows, 239 unique file ids, 239 unique new filenames.
- Every rename was an in-place `update_file` name change; parent folder, file id and bytes untouched (nothing moved or copied).
- `verified_id_unchanged = yes` for all rows; md5/parent columns recorded as `not_checked` where no re-read was performed.

## 6. Checkpoint
`data/checkpoint_2026-12-02_batch4.json` — `renamed_and_confirmed_total = 239`, `remaining_in_folder ≈ 82`.
Next: continue `ECS1501/Others` (remaining ~82 files: timetables, internship adverts, 2014–2017 exam papers, `DOC-`/`WA000x` scans, remaining images), then the whole untouched tree.
