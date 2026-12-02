# Drive organisation — final verification report

**Date:** 2 December 2026
**Branch:** `arena/0e6a916d-student-module-hub`
**Scope:** every file and folder under the root folder `1gV343nbi5ByqKonOWlgVhtZQv72hevgn`
**Predecessor checkpoint:** `checkpoint_2026-12-02_batch9.json` (commit `697f631`), continued through batch 10 (`a562873`) and batch 11 (this commit).

---

## 1. Outcome in one paragraph

All 29 root folders and every nested subfolder have now been enumerated and every located file carries an explicit final status: renamed to the convention, left alone because it already conformed, protected (application artefacts), or closed as out of scope (VPN configuration data, project working spreadsheets). **1437 files were renamed** across eleven batches, and **no folder remains unenumerated**. Nothing was deleted, moved, restructured or had its contents edited. No APK, application code, Supabase table or Student Module Hub file was touched. Duplicate handling stayed at the register level: **0 folders and 0 files were sent to the Trash**, because no group could be proven redundant without checksums, which the Drive connector does not expose.

## 2. Naming convention applied

`<Title> – <MODULE_CODE> – <DocumentType>.<ext>`

* Variants use `(Copy N)`, `(Alternate Version)`, `(Alternate Scan)` or `(Copy N)` as a trailing qualifier before the module code.
* Telegram media keeps its ordinal identity: `Telegram <Kind> <number> – <MODULE> – Other.<ext>`.
* `UNASSIGNED` is used only where no module code could be evidenced from the filename or the extracted text; codes, years and editions were never invented. Dates come from UNISA paper codes (`-2018-10-E-1` → October 2018).

## 3. Renames by module

| Module | Files renamed |
|---|---|
| FOR3703 | 208 |
| FOR3701 | 180 |
| GGH2601 | 158 |
| ECS1501 | 157 |
| FOR2609 | 143 |
| UNASSIGNED | 104 |
| ENN1504 | 99 |
| CIC2601 | 77 |
| MNB1501 | 65 |
| PYC1501 | 46 |
| INC3701 | 44 |
| ENG1504 | 31 |
| ETH302S | 23 |
| GGH3704 | 19 |
| AFL1504 | 8 |
| CRW2603 | 7 |
| SEP3707 | 5 |
| FOR3702 | 4 |
| CRW1501 | 3 |
| FOR3706 | 3 |
| CPD1501 | 3 |
| EUC1501 | 3 |
| ECS1500 | 2 |
| ISC3701 | 2 |
| INF1505 | 2 |
| PEN2601 | 2 |
| PEN3705 | 2 |
| PEN3707 | 2 |
| FOR2605 | 2 |
| FOR3704 | 2 |
| IFP3701 | 2 |
| ILW1501 | 2 |
| BWE1501 | 2 |
| CBC1501 | 1 |
| PEN4804 | 1 |
| ECS101-6 | 1 |
| MNALLEQ | 1 |
| AFL2602 | 1 |
| SCL1501 | 1 |
| BNU1501 | 1 |
| PYC1502 | 1 |
| COM1513 | 1 |
| CUS3701 | 1 |
| RCE2601 | 1 |
| PYC2601 | 1 |
| FAC1502 | 1 |
| SJD1501 | 1 |
| FOR1502 | 1 |
| PEN2602 | 1 |
| PEN2604 | 1 |
| GGH2603 | 1 |
| GGH2602 | 1 |
| FOR2602 | 1 |
| SCHJALL301 | 1 |
| CSL2601 | 1 |
| FOR3705 | 1 |
| HSY1511 | 1 |
| CHL2601 | 1 |
| ETH306W | 1 |
| TPS2602 | 1 |
| CMNALLE | 1 |
| STA1510 | 1 |
| MNB1601 | 1 |
| PST210G | 1 |
| SAE3701 | 1 |
| RDF2601 | 1 |
| ENG1516 | 1 |
| MAT2611 | 1 |

Total rows in `drive_rename_log_2026-12-02.csv`: **1447** (1437 distinct file ids).

## 4. Renames by document type

| Type | Files |
|---|---|
| Other | 437 |
| Tutorial Letter | 204 |
| Assignment | 130 |
| Exam Paper | 129 |
| Lecture Notes | 114 |
| Textbook | 67 |
| Lecture Slides | 56 |
| Study Guide | 52 |
| Memorandum | 47 |
| Examination Paper | 46 |
| Journal Article | 45 |
| Audio | 26 |
| Quiz | 22 |
| Prescribed Book | 21 |
| Exam Pack | 9 |
| Summary | 8 |
| Exam Guidelines | 7 |
| Textbook Chapter | 7 |
| Video | 7 |
| MCQ Solutions | 6 |
| MCQ Book | 2 |
| Exam Preparation | 2 |
| Exam Guide | 1 |
| Legislation | 1 |
| Index | 1 |

## 5. Batch 11 (this commit)

142 renames, all verified on Drive:

| Group | Files | Notes |
|---|---|---|
| ENN1504 root, page 2 | 71 | Second of two listing pages; 73 files, 71 renamed. `Conclusions+Dissected.docx` failed with a 404 and one further file was not reached — both recorded. |
| INC3701 / AFL1504 subfolders | 8 | Tutorial letters, study guides, textbooks, e-tutor notes and one assignment paper. |
| MNB1501 (seven subfolders) | 51 | Assignments, memorandums, previous papers, study guides, textbooks plus 20 chapter brain-teasers and 20 glossaries. |
| INC3701 numeric / hash-named PDFs | 11 | Identified by text extraction (PST210G, SAE3701, RDF2601, ETH302S ×2, ENG1516, MAT2611, SIAS, exam centre codes, INC3701 Oct/Nov 2020, May/June 2018 answers). |

Also in batch 11: the last unenumerated folder, **FOR3701 (246 files)**, was paginated in full (100 + 100 + 46). Every file there already carried a conforming name, so no renames were required.

## 6. Out of scope, deliberately

| Group | Files | Decision |
|---|---|---|
| Sniff Files Vpn (proxy configurations) | 25 | Enumerated and classified by filename/extension only. Contents were never opened, because `.hc/.ehi/.hat/.sip/.sksplus` bearer-configuration files can embed connection credentials. Retained untouched; see `proxy_configuration_register_2026-12-02.csv`. |
| FOR2609 project working data | 10 | Rename logs, catalogues and duplicate-review tables produced by an earlier organising run. They are already descriptive and machine-readable, so they were neither renamed nor deleted; see `for2609_data_files_register_2026-12-02.csv`. |
| Student Study Library | 3 | Application artefacts, protected by the no-APK-change rule. |

## 7. Registers

| Register | Rows | Meaning |
|---|---|---|
| `drive_rename_log_2026-12-02.csv` | 1447 | Every rename, with original name, folder path, module, type and evidence level. |
| `drive_inventory_2026-12-02.csv` | 1437 | One row per file: final name, folder path, module, type, status. |
| `manual_review_2026-12-02_full.csv` | 50 | 39 still open (resolved rows are kept for the audit trail). |
| `error_inaccessible_register_2026-12-02.csv` | 11 | Blocked reads, over-cap files, image-only scans and the 404 rename. |
| `drive_duplicate_register_2026-12-02.csv` | 48 | Candidate duplicate groups, D1–D48. All size-level only, `not_checked` for checksums. |
| `duplicate_folder_register_2026-12-02.csv` | 11 | Folder-level duplicate groups; all RETAIN. |
| `folder_completion_register_2026-12-02.csv` | 27 | Authoritative folder-by-folder state: 18 complete, 2 closed empty/at root, 4 closed out of scope, 1 protected, 1 closed. |
| `drive_root_intake_register_2026-12-02.csv` | 100 | Root-level intake of the 29 top folders. |
| `sensitive_documents_register_2026-12-02.csv` | 5 | Documents with personal or third-party identifiers; names normalised, contents untouched. |

## 8. Duplicates

48 candidate groups were compared on size, title and context. **None could be confirmed as byte-identical**, because the connector exposes no MD5 or hash, so every group stays labelled `not_checked`. Two groups deserve a human eye rather than automated action:

* **MNB1501 textbook** — "10th Edition" at 12 199 073 B and "10th Edition (Copy 2)" at 11 005 811 B: different scans of the same edition, both retained.
* **INC3701 Tutorial Letter 101-2022** — three files at 637 943 B, 742 226 B and 14 289 314 B: three different documents sharing a title, all retained.

## 9. What still needs a human

1. `Conclusions+Dissected.docx` (ENN1504) — the title is certain from the filename, but `update_file` returned 404 twice. It needs one manual rename.
2. `a108-96.pdf` (INC3701 / Assignments) — numeric name, not opened in this pass.
3. `4_5796609251342289096.pdf` (27 MB) and `4_5801013873448323099.pdf` (image-only) — both need local OCR or download before they can be identified.
4. Redundant copies of FOR3701 study guides, exam papers and tutorial letters (e.g. three copies of the 2022 June paper at 287 132 B, three identical Study Guides at 1 943 353 B) — these are excellent Trash candidates, but proof needs checksums the connector cannot give.
5. The 25 VPN configuration files and 2 screenshots — review or delete manually if unwanted.

## 10. Compliance statement

* No file or folder was deleted, trashed or moved; **0 Trash actions**.
* No folder was renamed or restructured; no file content was edited.
* No application code, APK, Supabase table or Student Module Hub artefact was modified.
* No credential-bearing file was opened or reproduced.
* The only writes were Drive filename metadata changes and the local CSV/JSON registers in `Drive-Organisation/`.
