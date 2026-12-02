# COVERAGE REPORT — Unisa module database

Generated 2026-12-02. Companion machine output: `reports/QUALITY_CONTROL_RESULTS.txt`.

## 1. Headline numbers

| Measure | Value |
|---|---|
| **Unique module codes captured** | **407** |
| **Currently offered (listed on a live official catalogue page)** | **376** |
| **Historical / unverified (archived or mirror sources only)** | **31** (19 legacy archive + 12 static mirror) |
| Offering status unknown | 0 |
| Subject areas captured | **64** |
| Subject areas in the official subject index | ~250 (legacy index) |
| Colleges represented | **7 of 7** |
| Rows with NQF level | 155 (38%) |
| Rows with credits | 155 (38%) |
| Rows with qualification text | 157 (39%) |
| Rows with more than one qualification association | 19 |
| Distinct official source URLs | 24 |

## 2. Coverage by college

| College | Modules captured | Comment |
|---|---|---|
| Human Sciences | 125 | Strongest area: law-adjacent humanities, languages, psychology, philosophy, geography-adjacent social sciences |
| Science, Engineering and Technology | 97 | Chemistry, mathematics, statistics, computing, physics core of the BSc curricula |
| Law | 56 | Full LLB curriculum captured, including all NQF 8 electives |
| Agriculture and Environmental Sciences | 39 | Horticulture subject page + geography/environmental modules from BSc curricula |
| Economic and Management Sciences | 38 | Economics, IOP, business management, finance, public administration (partial) |
| Education | 27 | Science and Technology Education subject page only |
| Accounting Sciences | 18 | First- and second-level BCompt modules; NQF/credits largely missing |

## 3. What is definitely missing

1. **Most subject areas.** 64 of ~250 subject areas were captured. Nothing from
   Auditing, Taxation, Management Accounting, Criminology, Security Management,
   Social Work, Sociology at honours level, Anthropology at honours level, Music,
   Visual Arts, Theology (except Ministry), Islamic Studies beyond one module,
   African languages beyond NQF 5, Engineering (civil/electrical/chemical/mine),
   Agriculture (plant/animal production), Microbiology, Biochemistry, Genetics,
   Botany, Environmental Sciences proper, Consumer Science, Tourism, Public
   Health, Health Studies, and others.
2. **Master's and doctoral modules.** The brief asked for honours,
   postgraduate-diploma, master's and doctoral level. Honours (NQF 8) and
   postgraduate-diploma modules **are** captured; **no master's or doctoral
   module codes are in the database**. Dissertation/thesis modules (for example
   `TFPHY01 - Thesis: Physics` seen on a doctoral curriculum page) were not
   captured because the master's/doctoral curriculum pages were not reached.
3. **Qualification-code associations.** Only five curricula were read in detail
   (LLB 98680, BA 99311, BSc 98801, BCompt 98302, BBA 98316). For the other 300+
   modules the `qualification` column carries the published qualification *type*
   (e.g. "Honours"), not the qualification code and name.
4. **Credits and NQF level for 62% of rows.** Subject pages publish these;
   curriculum pages do not. Since most rows came from curricula, the fields are
   blank. They are blank on purpose — not guessed from the module code's first
   digit, which would be an inference, not a source.
5. **Historical catalogue.** Only incidental historical rows (31) exist, from
   archived copies of current pages. A deliberate historical sweep (pre-2016
   codes such as `BAN361W`, `CTH323K`, discontinued modules) has not been done.
6. **Semester availability.** Unisa publishes "Offered from 2026"-style notes and
   semester availability per module; only the `Semester`/`Year` period was
   captured, not which semester(s) a module runs in.

## 4. Why the gaps exist (access limitation, not effort)

* `.../Subjects-&-modules/All-modules` and `.../All-subjects` return a page
  **shell**; the lists are rendered client-side, so the full index cannot be
  enumerated by fetching HTML.
* Direct requests to individual subject pages were refused by the server; the
  rows that exist were recovered from search-engine snapshots of those exact
  official URLs, which limits how many pages could be reached and how much text
  was available per page (module blocks whose headings were elided in the
  snapshot could not be used).
* The legacy mirror `maintenance.unisa.ac.za/wwwol/...` now returns HTTP 500, and
  legacy `w2.unisa.ac.za` subject pages are partly removed (404).
* No paid scraping service, proxy pool or API was used, per the brief.

## 5. How to close the gaps (concrete)

```bash
# in Google Colab, which can run a headless browser
!pip install -q playwright beautifulsoup4 lxml && !python -m playwright install chromium
!python unisa_module_harvest.py --all-subjects
!python build_database.py --stats
!python validate_database.py
```

The harvester walks the official subject index, renders each page, extracts every
`**Name - CODE**` block with its qualification type / period / NQF / credits, and
writes staging TSVs that merge cleanly. Expect the subject count to rise from 64
toward 250 and module count to rise into the low thousands. For honours/master's/
doctoral coverage, add the master's and doctoral curriculum pages
(`.../Master's-&-doctoral-degrees`) to the harvest list.

## 6. Honest statement of completeness

> The database contains **407 unique Unisa modules read from official Unisa
> pages**, with 376 of them listed on live catalogue pages at the time of
> capture. It is **not** a complete Unisa catalogue, and this project does not
> claim that it is. Sixty-four of roughly 250 subject areas were reached, no
> master's or doctoral modules were captured, and only 38% of rows carry NQF
> level and credits. All 31 rows derived from archived or mirrored pages are
> flagged as unverified and must be re-checked before use.

## 7. Quality control status

`validate_database.py` ran 16 checks: **0 failures, 0 warnings**. It verified
column order, code uniqueness, code-family conformance (407/407 recognised),
presence of names/sources/check-dates, source-registry consistency, controlled
vocabularies, re-verification notes on every unverified row, and — across files —
that queue and processed records reference existing modules and that no day
exceeds five modules.

## 8. Telegram status

No group lookups have been performed from this project, so
`database/telegram_groups.csv` is empty by design and every module carries
`telegram_group_status = not_checked`. The supported procedure
(`/search <module code>` to `@UnisaGroupsBot`) is documented in
`documentation/TELEGRAM_DISCOVERY.md` and implemented — but **not yet executed** —
in `colab/telegram_group_lookup.py`. Treat that script as untested against the
live bot until a dry run and a single-module run have been observed.
