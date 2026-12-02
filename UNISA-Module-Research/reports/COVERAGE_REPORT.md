# Unisa Module Research — Coverage Report (Phase 2)

**Report date:** 2 December 2026
**Database it describes:** `database/unisa_modules_master.csv`
**Rebuilt:** 2026-12-02 05:50 UTC, once per research batch (12 batches, 12 dated snapshots)

---

## 1. Headline numbers (exact, from the file)

| Measure | Value |
|---|---|
| Unique module codes in master database | **921** |
| Rows in staging (`staging/batch01–batch12.tsv`) | 999 (upserted into 921 unique codes) |
| Subject areas represented (distinct `subject_area` in `module_subjects.csv`) | **98** |
| Registered sources (`research_sources/source_registry.csv`) | **62** (31 qualification curricula, 20 subject pages, 4 legacy subject pages, 1 static-mirror subject page, 2 legacy indexes, 2 module pages, 1 module index, 1 mobile module index) |
| Subjects mapped to college/school (`subject_college_map.csv`) | 100 |
| Distinct qualification *types* recorded | 22 |
| `current_catalogue_listed` | 879 |
| `phasing_out_last_offering` | 15 |
| `unverified_legacy_archive` | 15 |
| `unverified_static_mirror` | 12 |
| `unknown_needs_recheck` | 0 |
| Validation hard failures | **0** (`reports/QUALITY_CONTROL_RESULTS.txt`) |

Starting point for Phase 2 was **407** codes; this session added **514** net new codes
(1,026 module codes were read across the twelve batches, of which 999 staging rows were
deduplicated into 921).

Growth per batch:

| Batch | Rows | Content |
|---|---|---|
| 01–06 | 409 | Foundation subjects (psychology, IOP, financial accounting, LLB 98680, BA 99311, BSc 98801, horticulture, mathematics, 98302) |
| 07 | 122 | Social Work (BSW, SCK, SCW), Criminology, Policing, Security Management, Corrections, Labour Law, 5 master's/doctoral modules |
| 08 | 36 | Diploma in Accounting Sciences 98200, Adv. Certificate 90017, Adv. Diploma 98230, 9 master's dissertations |
| 09 | 105 | Marketing 98301/98202, BCom Business Management 98310, BEd Foundation Phase 90102, Tourism 98223 |
| 10 | 124 | Theology 90160, Arabic/Islamic Studies, Philosophy, BSc Life Sciences 98053 (GZB + BIT streams) |
| 11 | 85 | Communication Science 98051, BA elective pool 99311, Civil Engineering 90137/90142 |
| 12 | 118 | Agricultural Management 90097 + agriculture modules, BEd Intermediate Phase 90103, BEd Senior Phase 90104 |

## 2. Field completeness — what is and is not known

Read this table before using the data. Blank means **not published on the pages that were
captured**, not "no value".

| Column | Populated | Note |
|---|---|---|
| `module_name` | 921 / 921 (100%) | |
| `official_source_url` | 921 / 921 (100%) | every row keeps the page it came from |
| `college` / `department` | 920 / 921 (99.9%) | only `EWS2601` is unmapped (see §5) |
| `qualification` | 729 / 921 (79.2%) | qualification type (e.g. "Diploma", "Honours"), not a named qualification code |
| `semester_or_year` | 438 / 921 (47.6%) | 268 Semester, 170 Year, 483 blank |
| `nqf_level` | 224 / 921 (24.3%) | subject pages publish NQF level per module; many captured curricula tables do not |
| `credits` | 219 / 921 (23.8%) | as above |

Qualification-type distribution: Under Graduate Degree 490, blank 192, Diploma 122,
Advanced Diploma 39, Honours 23, combinations 20, Master's Degree 11, Post Graduate Diploma 6,
Certificate 3+6, Doctoral Degree 3, Advanced Certificate 1, B.Tech 2.

**Postgraduate research modules.** Master's dissertations (`DF…95` / `DF…91`) and doctoral
theses (`TF…04` / `TF…01`) are single-module qualifications. The official curriculum tables
state the *qualification* total (NQF 9 = 180 credits; NQF 10 as per qualification page) and do
**not** publish per-module credits, so `credits` and `nqf_level` are deliberately blank for
those rows and the note column says so. No qualification totals were copied into module fields.

## 3. Subject areas investigated (98)

Accounting Sciences · African Languages · African Politics · Afrikaans · Agricultural Economics ·
Agricultural Management · Ancient History · Ancient Near Eastern Culture · Animal Health ·
Animal Science · Anthropology · Applied Information Science · Applied Mathematics · Arabic ·
Archaeology · Archives and Records Management · Art History · Auditing · Biochemistry · Biology ·
Biotechnology · Botany · Business Management · Chemistry · Civil Engineering · Classical Culture ·
Communication Science · Computer Science · Corrections Management · Criminal Law · Criminology ·
Decision Sciences · Development Studies · Economics · Education · English Studies ·
Entrepreneurship · Finance · Financial Accounting · French · General · Genetics · Geography ·
History · Horticulture · Hospitality Management · Human Resource Management · Human Rights ·
Industrial and Organisational Psychology · Information Science · Information Systems ·
Internal Auditing · International Politics · Islamic Studies · Labour Law · Law · Linguistics ·
Management Accounting · Mandarin Chinese · Marketing and Retail Management · Mathematics ·
Mechanical and Industrial Engineering · Mercantile Law · Microbiology · Ministry ·
Molecular Biology · Music in History and Society · Operations Management · Philosophy · Physics ·
Physiology · Policing · Politics · Portuguese · Private Law · Psychology · Public Administration ·
Public Law · Public Relations · Religious Studies · Science and Technology Education ·
Security Management · Sepedi · Sign Language · Social Sciences · Social Work · Sociology ·
Statistics · Supply Chain Management · Taxation · Theology · Theory of Literature ·
Tourism Management · Visual Arts · Zoology · isiNdebele · isiXhosa · isiZulu

Distribution by college: Human Sciences 303, Science/Engineering/Technology 139,
Agriculture & Environmental Sciences 132, Law 107, Economic & Management Sciences 105,
Education 89, Accounting Sciences 37, unmapped 1.

Qualification curricula used as evidence (31 pages) include: BA 99311 (multiple streams),
BSc 98801 (CAS, CAM, CCS, EIS), BCom Marketing 98301, BCom Business Management 98310,
BBA 98316, BAccSci Financial Accounting 98302, BAccSci Taxation 98318, Diploma Accounting
Sciences 98200, Advanced Certificate 90017, Advanced Diploma 98230, Diploma Marketing 98202,
Diploma Tourism 98223, Diploma Security Management 98221, Diploma Agricultural Management 90097,
BA Criminology 98681, BSW 90088, LLB 98680, BA Communication Science 98051, BEd Foundation Phase
90102, BEd Intermediate Phase 90103, BEd Senior Phase & FET 90104, BTh 90160, BSc Life Sciences
98053 (GZB + BIT), Diploma Civil Engineering 90137, Advanced Diploma Civil Engineering 90142,
MSW 98630, DSW 90037, MA Criminal Justice 98629, PhD Criminal Justice 90039,
PhD Physics 98981, plus the master's dissertation pages (DFPHL95, DFISL95, DFSOC95, DFRLS95,
DFAFK95, DFCOM95, DFPHY91, DFTHL95, DFVAR95) and doctoral modules (TFSWK04, TFCSM01, TFPHY01).

## 4. Master's and doctoral coverage

| Module | Qualification | Level |
|---|---|---|
| DFPHL95, DFISL95, DFSOC95, DFRLS95, DFAFK95, DFCOM95, DFPHY91, DFTHL95, DFVAR95, DFSWK91 | MA / MSW (NQF 9) | dissertation |
| DFCSM91 | MA Criminal Justice | dissertation |
| TFSWK04, TFCSM01 | Doctoral (Social Work, Criminal Justice) | thesis |
| TFPHY01 | PhD Physics | thesis |

Where the discipline's dissertation code pattern was confirmed (`DF<disc>95` / `DF<disc>91`),
further master's streams exist that have **not** yet been opened individually; they are listed
in §5 as gaps rather than guessed.

## 5. Areas still not covered (named gaps)

1. **Compiled catalogue index.** `All-modules` is rendered client-side and returns an empty body
   to every fetch route available here; the mobile host returns an alphabetical name/code list
   without NQF/credits. There is therefore **no authoritative total** to measure against — the
   921 codes cannot honestly be expressed as "X% of the catalogue".
2. **College of Health Sciences.** No nursing, medical, public-health or medical-science modules
   were captured. This is an entire college missing from the database.
3. **Engineering beyond Civil.** Electrical, Mechanical, Mining, Industrial, Chemical and
   Metallurgical engineering programmes (and the BEngTech honours degrees 90150/90152) were
   identified but not enumerated.
4. **School of Computing.** Only COS1511, COS1512, COS1521, INF1511, INF1520 and related
   incidental codes are present; the full ICT diplomas/degrees (COS26xx–COS37xx, INF26xx–INF37xx,
   ICT, DSC streams, EUP/INS depth) are missing.
5. **Agriculture degrees.** Only the Diploma in Agricultural Management (90097) and a set of
   subject-page modules were captured; BSc Agriculture, Animal Health and Horticulture degrees are
   partial (horticulture has 2 modules).
6. **Honours and postgraduate diplomas (NQF 8).** 23 Honours and 6 PGDip rows exist mostly as
   incidental evidence, not as enumerated curricula (e.g. BCom Hons, BA Hons streams, PGCE,
   PGDip in Education/Accounting).
7. **Education didactics breadth.** Foundation and Intermediate Phase are strong; Senior Phase/FET
   subject-didactic modules (TMS37xx range), PGCE and BEd ECD remain partial.
8. **LLB / LLM depth.** The LLB 98680 set is present; LLM programmes and the full elective pool of
   Private/Public/Mercantile/Procedural law are not enumerated.
9. **Consumer Science, Music, Visual & Performing Arts, Journalism.** Present only as isolated
   codes from elective lists.
10. **NQF level and credits for 76%/75% of rows.** These fields exist mainly on subject pages; the
    subject pages for many disciplines were never captured, and curriculum tables often omit them.
11. **`EWS2601` college mapping.** Subject recorded as "General"; no college/school evidence, left blank.
12. **Automated harvester never executed.** `colab/unisa_module_harvest.py` (v2) is written and
    reviewed but has not run: this sandbox has no outbound access to `unisa.ac.za` and no
    Playwright/Telethon install. All 999 staging rows in this phase were produced from official
    pages retrieved as search-result content, with the source URL recorded on every row.

## 6. Method and integrity rules applied

- Every code, name, NQF level, credit value and qualification link came from an official Unisa
  page (or, for 12 rows, a clearly flagged static mirror of one); nothing was invented.
- Ambiguous search snippets were rejected: a value was only recorded when code, name and the
  attribute appeared in one contiguous block.
- Rows whose only evidence is an archived/legacy page are `unverified_legacy_archive` (15) or
  `unverified_static_mirror` (12); rows superseded from 2026 are `phasing_out_last_offering` (15)
  and carry a caution note.
- A dated snapshot of the database is written before every rebuild (12 in `backups/`).
- `validate_database.py` runs after every rebuild: 18-column order, unique codes, allowed status
  vocabulary, every source URL registered, no more than 5 modules per queue date. Current result:
  **0 hard failures, 0 warnings**.

## 7. Telegram lookup status

No joining, downloading or leaving was performed or automated.
`colab/telegram_group_lookup.py --dry-run` was executed for five codes selected by
`select_daily_batch.py` for 2026-12-02 — ADC3701, ADD3701, ADD3702, ADD3703, ADD3704 — with
output in `reports/DRY_RUN_BOT_TEST.txt`. Dry run is fully offline: it imports no Telegram
library, opens no session, sends no message and writes no file
(`database/telegram_groups.csv` remains header-only, 191 bytes).

## 8. Completeness statement

Coverage is **substantial but not complete, and cannot currently be measured as a percentage**.
Twelve batches raised the database from 407 to 921 verified codes across 98 subject areas and
all seven colleges except Health Sciences; foundation, accounting, law, education, communication,
theology, life sciences, agriculture (diploma level), social work, criminology, security
management and civil engineering curricula are enumerated. The gaps in §5 — particularly the
entire College of Health Sciences, computing, non-civil engineering, honours curricula and the
remaining ~75% of NQF/credit values — mean no claim of 100% catalogue coverage is made or implied.
