# RECOVERY GUIDE — rebuilding this project

This project is deliberately small enough that recovery is a copy-back, not a
reconstruction.

## 1. What must be preserved

| Item | Path | Why it matters |
|---|---|---|
| Module database | `database/unisa_modules_master.csv` | 921 researched modules; hours of verification |
| Companion subject map | `database/module_subjects.csv` | which Unisa subject each code came from |
| Raw captures | `staging/*.tsv` | provenance; lets the master be rebuilt and audited |
| Source registry | `research_sources/source_registry.csv` | every URL, with capture date and caveat |
| College map | `research_sources/subject_college_map.csv` | college/school attribution and confidence |
| Queue and history | `database/unisa_daily_queue.csv`, `processed_modules.csv`, `telegram_groups.csv`, `collection_history.csv` | research state; prevents re-researching and bot spam |
| Scripts and docs | `colab/`, `documentation/`, `reports/` | the system itself |

The whole folder is a few hundred kilobytes of text. Back it up by copying the
folder to Google Drive, a second device, or a Git remote that contains **no
secrets** (see §4).

## 2. Rebuild from the raw captures (no network)

```bash
cd UNISA-Module-Research/colab
python build_database.py --stats      # regenerates database/unisa_modules_master.csv
python validate_database.py           # must report 0 hard failures
```

If `build_database.py` is lost, the master CSV is still authoritative on its own:
it is plain CSV with a documented schema (`DATA_DICTIONARY.md`). The scripts are
conveniences, not the data.

## 3. Rebuild from scratch (worst case)

1. Recreate the folder tree from `documentation/README.md` §1.
2. Recreate the six CSV headers exactly as listed in `DATA_DICTIONARY.md`.
3. Re-run the capture: `python unisa_module_harvest.py --all-subjects` in Colab,
   then `build_database.py`.
4. Re-do the source register: every row's `official_source_url` and
   `source_checked_date` tell you which pages to re-check, and
   `DATA_SOURCES.md` lists the entry points.
5. Telegram state is the only thing that cannot be rebuilt from files — group
   memberships live in the Telegram account. Re-derive them with
   `telegram_group_lookup.py` and your own dialog list; do not "restore" them by
   rejoining groups blindly.

## 4. Secrets that must never be in this folder

* Telegram `api_id` / `api_hash` — read from environment variables only.
* Telethon `.session` files — live beside the collector, never inside this
  project, never in Git or Drive shares.
* Unisa myLife credentials — never requested or stored by this project.
* Bot or service tokens — none used.

If a session file or API hash is ever copied into this folder, treat it as
compromised: terminate the session from Telegram (Settings → Devices), create a
new one through the collector, and delete the copy from every backup and Drive
revision.

## 5. Verification after any restore

```bash
python validate_database.py
```

Expected: `hard failures: 0`, 921 module rows, unique codes, no day with more than
five queued modules. If the row count differs, check `staging/` completeness
first — a missing staging file is the usual cause.

## 6. Data currency after a long gap

Unisa's catalogue changes every year. After a gap longer than a semester:

1. `python build_database.py --stats` (sanity check);
2. re-harvest the subject pages in Colab;
3. diff the result against the old master: additions, disappearances and name
   changes all need a human decision;
4. promote `unverified_legacy_archive` rows only after seeing the module on a live
   page, and update `offering_status`, `official_source_url` and
   `source_checked_date` together — never one without the others.
