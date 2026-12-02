# Permanent incremental Drive renaming system

**Status:** active · **Created:** 2026-12-02 · **Baseline commit:** `53b32f7`
**Drive root:** `1gV343nbi5ByqKonOWlgVhtZQv72hevgn` (`student-module-hub`)

This system takes over from the completed 2026 reorganisation. The project itself is
finished: every folder below the root has been enumerated and every file has a final
status. Nothing here restarts that work — the purpose of this layer is to keep the
library consistent when **new** UNISA modules are added, without ever disturbing the
folders that are already done.

---

## 1. What is frozen

| Registry | Rows | Meaning |
|---|---|---|
| `data/processed_folder_registry.csv` | 69 | Every folder below the root, keyed on folder ID, status `PROCESSED — DO NOT REPROCESS AUTOMATICALLY` (or an explicit exclusion status). |
| `data/processed_file_registry.csv` | 1 477 | Every known file, keyed on file ID: 1 437 renamed, 25 VPN, 10 project data, 4 left for manual review, 1 system file. |
| `data/drive_renaming_master_registry.csv` | 1 546 | One row per folder and per file — the single place to look anything up. |
| `data/renaming_exceptions_registry.csv` | 47 | Blocked reads, over-cap files, image-only scans, unresolved legacy labels, exclusions. |
| `data/incremental_processing_history.csv` | 1 | One row per run of this system, forever. |
| `data/rename_log` / `data/inventory` (2026-12-02) | 1 447 / 1 437 | **Historical record, preserved byte-for-byte. Never regenerated.** |

`protected_from_reprocessing = YES` on all 69 folders and all 1 477 files. That flag,
not a filename pattern, is what keeps them closed.

## 2. The skip rule

* Every registered folder ID is skipped by every scan.
* Every registered file ID is skipped by every scan.
* Old names are not "improved"; completed OCR/extraction/classification is not repeated.
* Manual-review items stay closed until you name them.

A folder is only reconsidered after an explicit `REOPEN MODULE:` or `REOPEN FOLDER ID:`
instruction, and even then an already-renamed file is never renamed a second time.

## 3. Commands

Run from the repository root through the CLI. The CLI is read-only: it builds a plan
CSV and never touches Drive. Applying the plan is a separate, deliberate step.

```bash
cd Drive-Organisation/tools
python3 -m drive_renamer.cli "SHOW PROCESSING STATUS"
python3 -m drive_renamer.cli "SCAN NEW MODULES    --listing ../plans/listing.json"
python3 -m drive_renamer.cli "SCAN NEW FOLDERS    --listing ../plans/listing.json"
python3 -m drive_renamer.cli "REOPEN MODULE: INC3701"
python3 -m drive_renamer.cli "REOPEN FOLDER ID: <folder id>"
python3 -m drive_renamer.cli "RENAME REMAINING FILES: INC3701"
python3 -m drive_renamer.cli "BACKUP RENAMING SYSTEM --label <label>"
python3 -m drive_renamer.cli "RECORD RESULTS --plan ../plans/plan_x.csv --results ../plans/results_x.csv"
```

| Command | Effect |
|---|---|
| `SCAN NEW MODULES` | Discovers only root-level folders whose IDs are absent from the registry. Reports everything else as skipped. |
| `SCAN NEW FOLDERS` | Same test, recursive over the whole tree. |
| `REOPEN MODULE: CODE` | Authorises exactly one module and lists its outstanding items. |
| `REOPEN FOLDER ID: ID` | Authorises exactly one folder. VPN and root folders are refused. |
| `RENAME REMAINING FILES: CODE` | Lists outstanding files for that module. **Refused (exit 1) without a prior reopen.** |
| `SHOW PROCESSING STATUS` | Registry summary. Never modifies anything. |
| `BACKUP RENAMING SYSTEM` | New dated snapshot with a SHA-256 manifest, verified on creation. Never overwrites an older snapshot. |
| `RECORD RESULTS` | Writes applied renames back into the registries after you have applied them through the Drive connector. |

## 4. Incremental workflow for a new module

1. **Export a listing.** Use the Drive connector to list the root's child folders, and
   the contents of any folder you may need. Save it as JSON:
   ```json
   {"root_id": "1gV343nbi5ByqKonOWlgVhtZQv72hevgn",
    "folders": [{"id": "...", "name": "NEW1501", "parent_id": "..."}],
    "files":   [{"id": "...", "name": "paper.pdf", "parent_id": "...", "size": "12345"}]}
   ```
2. **Plan:** `SCAN NEW MODULES --listing <file>` → writes `plans/plan_*.csv`.
3. **Read the plan.** `RENAME` rows have a proposed name; `SKIP_*` rows explain why a
   file was left alone; `REVIEW_NEEDS_CONTENT` rows need the document read first.
4. **Read the content** of the files that need a title (via the connector's text
   extraction), then re-run the plan with the confirmed titles.
5. **Apply** the renames with `update_file` (file IDs only, never name matching).
6. **Verify** each rename against fresh metadata.
7. **Record:** `RECORD RESULTS --plan … --results …` writes the registry rows, the
   master registry, any failures as exceptions, and one row in the processing history.
8. **Back up** if the batch was significant.

## 5. Naming convention (unchanged)

`<Title> – <MODULE_CODE> – <DocumentType>.<ext>`

* Variants: `(Copy N)`, `(Alternate Version)`, `(Alternate Scan)`, `(Alternate Layout)`.
* Telegram media: `Telegram <Kind> <number> – <MODULE> – Other.<ext>`.
* `UNASSIGNED` only where no code is evidenced. Dates come from UNISA paper codes
  (`-2018-10-E-1` → October 2018). Module codes, years and editions are never invented.
* Folders are never renamed.

## 6. Permanently excluded

| Exclusion | Scope |
|---|---|
| **VPN configuration** | Folder `1Q_kczju5tJeaKw19ibSrW3HTCGpHy2qk` and every `.hc`, `.ehi`, `.hat`, `.sip`, `.sksplus`, `.v2`, `.ovpn` file anywhere. Never opened, read, renamed, moved, deleted, backed up or reported on beyond its filename. |
| **Application artefacts** | `Student Study Library` — protected under the no-APK-change rule. |
| **System files** | `.telegram_collector_private`, `telegram_collector_state_v2.json`. |
| **Project data** | The ten FOR2609 rename/catalogue spreadsheets — working data, not study material. |

## 7. Safety guarantees

* No delete, no trash, no move, no folder rename, no content edit — the config lists
  these as forbidden operations and the CLI has no code path for any of them.
* The engine has **no Drive client**: planning is pure computation over a listing
  snapshot, so a dry run cannot change Drive.
* Snapshots are append-only: an existing archive directory is never overwritten.
* `RECORD RESULTS` is the only writer of registry rows, and it records failures too.

## 8. File map

```
Drive-Organisation/
├── RENAMING_SYSTEM.md                  this document
├── config/renaming_config.json         root id, convention, exclusions, commands, rule flags
├── data/                               registers (historical + permanent)
├── plans/                              listing snapshots and generated plans
├── archive/<date>_<label>/             immutable snapshots + MANIFEST.csv (SHA-256)
├── reports/                            batch, verification and dry-run reports
└── tools/
    ├── bootstrap_registries.py         rebuilds the permanent registries from history
    ├── drive_renamer/
    │   ├── config.py                   configuration loader
    │   ├── registry.py                 CSV registry layer, protection rules
    │   ├── naming.py                   convention helpers, VPN detection, date derivation
    │   ├── engine.py                   planning (read-only), reopening, authorisations
    │   ├── backup.py                   snapshots, manifests, verification
    │   └── cli.py                      the six commands
    └── tests/test_dry_run.py           10 dry-run acceptance tests
```

## 9. Verification

```bash
python3 -m unittest discover -s Drive-Organisation/tools/tests -v
```

Ten tests cover: processed folders skipped, processed files skipped, a new module
detected, unfinished files not auto-reopened, VPN excluded, reopening scoped to one
module, authorisation required for remaining files, planning unable to write to Drive,
completed modules fully protected, conforming names left alone.
