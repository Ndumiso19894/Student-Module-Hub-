# UNISA Module Research

Foundation for a Unisa module database, a five-modules-per-day research queue and
Telegram group discovery through the supported `unisa-groups.co.za` /
`@UnisaGroupsBot` route. Free-first, Colab-friendly, and designed to sit beside
an existing Telegram collector without touching it.

**Start here:** [`documentation/README.md`](documentation/README.md)
**Coverage and gaps:** [`reports/COVERAGE_REPORT.md`](reports/COVERAGE_REPORT.md)

## What is in the box

| File | What it is |
|---|---|
| `database/unisa_modules_master.csv` | 921 unique Unisa modules, 18 documented columns |
| `database/unisa_daily_queue.csv` | the daily five, seeded for 2026-12-02 |
| `database/processed_modules.csv` | repeat-selection control |
| `database/telegram_groups.csv` | discovered groups (empty until a lookup is run) |
| `database/collection_history.csv` | per-run collection record |
| `database/module_subjects.csv` | module code → Unisa subject area |
| `colab/build_database.py` | staging → master, with provenance |
| `colab/validate_database.py` | 16 quality checks + statistics |
| `colab/select_daily_batch.py` | five modules per day, idempotent |
| `colab/telegram_group_lookup.py` | bot lookups, dry-run first, no auto-join |
| `colab/unisa_module_harvest.py` | finish the catalogue in Colab (headless browser) |
| `research_sources/` | every source URL with capture date and caveat |

## The honest one-paragraph summary

921 unique module codes were read from official Unisa pages and are stored with
their source URL and check date; 879 of them appear on live catalogue pages, 27 came
only from archived or mirrored pages and are flagged for re-verification, and 15 are
flagged as last-offering/phasing-out. The Unisa catalogue index renders client-side
and could not be enumerated from this environment, so **98 subject areas were captured
(including master's dissertations and doctoral theses) and no authoritative total exists
to divide by**. Full account in `reports/COVERAGE_REPORT.md`, which names the missing
colleges and disciplines. This is a verified foundation with a working pipeline to
complete it — not a claim of a complete catalogue.

## Quick start (Colab)

```python
%cd /content/UNISA-Module-Research/colab
!python build_database.py --stats
!python validate_database.py
!python select_daily_batch.py
!python telegram_group_lookup.py --dry-run
```

No Telegram login is performed, no credentials are stored, and the existing
collector is left exactly as it is.
