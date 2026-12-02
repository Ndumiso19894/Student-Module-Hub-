# DATA SOURCES — what was consulted, how, and how trustworthy it is

Captured on **2026-12-02** (SAST). Every URL below is also machine-readable in
`research_sources/source_registry.csv`.

## 1. The official catalogue and how it behaves

| Entry point | URL | Result |
|---|---|---|
| All modules index | `https://www.unisa.ac.za/sites/corporate/default/Register-to-study-through-Unisa/Subjects-&-modules/All-modules` | Page shell returned; the module list is built client-side, so the body was empty. The index **could not be enumerated**. |
| All subjects index | `.../Subjects-&-modules/All-subjects` | Same behaviour — empty body. |
| Individual subject page, e.g. `.../All-subjects/ECONOMICS` | — | Direct fetch failed (server refused the request); content was obtained through the search-engine snapshot of the same official URL. |
| Legacy subject index | `https://w2.unisa.ac.za/CW/SITES/CORPORAT/DEFAULT/REGISTER/SUBJECTS/ALL_SUBJ.HTM` | Readable. Lists roughly 250 subject areas — this defines the full target list, of which 64 were captured. |
| Individual module page | `.../All-modules/General-Principles-of-Criminal-Law-%E2%80%93-CRW2601` | Readable through the search snapshot; carries full metadata (qualification type, period, NQF, credits, purpose, prerequisites). |

**Consequence:** the catalogue is not a flat HTML document. Any claim that "all
Unisa modules" were harvested would be false from this environment. The
`colab/unisa_module_harvest.py` script exists to finish the job in Google Colab,
which can run a headless browser against the same URLs.

## 2. Sources actually used for the 921 captured modules

Twenty-four distinct official URLs contributed rows:

* Subject pages (current catalogue): ECONOMICS, ENGLISH STUDIES, PHYSICS,
  INFORMATION SCIENCE, PSYCHOLOGY, INDUSTRIAL AND ORGANISATIONAL PSYCHOLOGY,
  POLITICS, CLASSICAL CULTURE, ANCIENT NEAR EASTERN CULTURE, FINANCIAL
  ACCOUNTING, MINISTRY (preview host), HORTICULTURE (preview host).
* Module pages (current catalogue): CRW1501, CRW2601.
* Qualification curricula (current): Bachelor of Laws (98680); Bachelor of Arts
  99311 streams; Bachelor of Science 98801 streams.
* Archived/mirror copies of official pages (flagged, **not** treated as current):
  AFRICAN POLITICS, LINGUISTICS, ZOOLOGY, HOSPITALITY MANAGEMENT, MECHANICAL AND
  INDUSTRIAL ENGINEERING, SCIENCE AND TECHNOLOGY EDUCATION, plus the
  legacy-hosted curricula (98302 FA1, 98316 BBA, 98801 BACH-*).

All of these are listed with their exact URLs and caveats in
`research_sources/source_registry.csv`.

### Multi-stream qualification pages

Two source keys cover several curricula: `QUALBA` (BA 99311 — five streams read)
and `QUALBSC` (BSc 98801 — seven streams read). A curriculum table publishes
module codes and names only, not credits or NQF level, so those fields stay blank
for those rows. The URL in `official_source_url` is the representative stream page
for the group; the exact list of streams consulted is recorded in the
`access_notes` column of the source registry. If you need a single-stream citation
for a specific row, open the All-qualifications index and pick the stream that
lists that module — the module code is authoritative, not the page.

## 3. Verification vocabulary

| `offering_status` | Meaning | Safe to treat as "currently offered"? |
|---|---|---|
| `current_catalogue_listed` | Read from a live official catalogue page (or the current curriculum page) with no discontinuation note | **Provisionally yes** — it is listed for the current catalogue. Listing is not a guarantee that the module runs in every semester or that it is open to new registrations in 2027. |
| `unverified_legacy_archive` | Only found in an archived copy of an official page | No — re-verify on the live site first |
| `unverified_static_mirror` | Only found on a static mirror (the mirror no longer serves content) | No — re-verify |
| `unknown_needs_recheck` | Status could not be established | No |

The same rule is applied in the `notes` column of any affected row, so a legacy
row can never be mistaken for a verified one.

## 4. What was deliberately **not** used as module authority

* Third-party course sites, blogs, study-note shops, PDF dumps and social media
  posts. Some appeared in search results and were ignored for module data.
* The 2015 "my Modules @ Unisa" brochure and its mirrors — a historical
  document. It is a legitimate record of *historical* modules only, and none of
  its codes were imported as current.
* Lecture-timetable PDFs and exam papers, which show what ran in a given year but
  are not a catalogue.

## 5. Telegram-group sources

| Source | URL | Use |
|---|---|---|
| UNISA Groups service | `https://unisa-groups.co.za/` | The supported way to find a module's Telegram group; publishes the bot |
| Bot procedure article | `https://unisa-groups.co.za/2023/joining-groups-using-unisagroupsbot/` | Documents `/search <module code>` |
| Website procedure article | `https://unisa-groups.co.za/2023/unisa-group-search/` | Documents the same search on the website |
| Community rules | `https://unisa-groups.co.za/rules/` | Rules that constrain joining/collecting |
| Verification requirement | `https://unisa-groups.co.za/2023/why-you-need-unisa-email-verification/` | Explains @mylife.unisa.ac.za verification that some groups require |

No group data has been imported yet; `database/telegram_groups.csv` starts empty
on purpose. See `TELEGRAM_DISCOVERY.md`.

## 6. Currency rule

Every row records `source_checked_date`. Nothing in this database should be
treated as current after **2027-06-02** without a re-check — Unisa changes its
catalogue annually, and modules are regularly replaced (the site itself carries
notes such as "Offered from 2026" and "To be offered until 2026").
