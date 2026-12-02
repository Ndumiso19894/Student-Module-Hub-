# tools/

Operational scripts for the permanent Drive renaming system. See
`../RENAMING_SYSTEM.md` for the full description.

```bash
# from the repository root
python3 Drive-Organisation/tools/bootstrap_registries.py          # rebuild registries from history
python3 -m unittest discover -s Drive-Organisation/tools/tests -v # dry-run acceptance tests

cd Drive-Organisation/tools
python3 -m drive_renamer.cli "SHOW PROCESSING STATUS"
```

Notes:

* Nothing here talks to Google Drive. A listing snapshot (`--listing file.json`) is the
  only input, which is why dry runs are trustworthy.
* `bootstrap_registries.py` is idempotent and only *reads* the 2026-12-02 historical
  CSVs. Running it again does not alter the rename log or the inventory.
* Renames are applied outside this tool, through the Drive connector, using file IDs.
