# GOOGLE COLAB INTEGRATION PLAN

Constraints taken as fixed:

* the existing Telegram collector, its session file and its credentials stay
  untouched — this project **adds** a research pipeline beside it;
* no new Telegram account, no re-login;
* free tooling only (Colab free tier, Python standard library + Telethon, which
  the collector already uses);
* Africa/Johannesburg time everywhere;
* minimal API calls.

## 1. Separation of concerns

```
existing collector (unchanged)
  └── downloads material from groups you already belong to
        ↓ writes files
new research pipeline (this project)
  ├── database/unisa_modules_master.csv      module catalogue
  ├── database/unisa_daily_queue.csv         today's five modules
  ├── database/telegram_groups.csv           discovered groups + links
  └── database/collection_history.csv        what was collected, when
```

The two never share code. The only points of contact are:

1. the **session file** — read-only use by `telegram_group_lookup.py`;
2. the **module code directory convention** — the collector already organises
   material by module code, which is the same key used here.

## 2. Step-by-step: first Colab session

```python
# 1. Get the project into Colab (Drive mount, git clone, or upload the folder)
from google.colab import drive
drive.mount('/content/drive')

# 2. Work in the project
%cd /content/drive/MyDrive/UNISA-Module-Research/colab

# 3. Rebuild + validate the database (no network needed)
!python build_database.py --stats
!python validate_database.py

# 4. Select today's five modules (writes the queue, SAST by default)
!python select_daily_batch.py
```

Nothing above touches Telegram.

## 3. Step-by-step: expand the catalogue (network step)

```python
!pip install -q playwright beautifulsoup4 lxml
!python -m playwright install chromium
!python unisa_module_harvest.py --subjects ECONOMICS PSYCHOLOGY LAW   # a few first
# or, once the parser looks right on a few pages:
!python unisa_module_harvest.py --all-subjects
!python build_database.py --stats
!python validate_database.py
```

The harvester caches every page under `research_sources/page_cache/`, writes
staging records, and logs failures to `reports/harvest_log.txt`. Review the log
before trusting a run: a page that failed is simply missing, never silently
filled in.

## 4. Step-by-step: group lookups on the existing session

```python
import os
os.environ['TELEGRAM_SESSION'] = '/content/drive/MyDrive/<where your session file lives>'
# your existing Telegram API id/hash, from where the collector already reads them
os.environ['TELEGRAM_API_ID']   = '...'
os.environ['TELEGRAM_API_HASH'] = '...'

!python telegram_group_lookup.py --session "$TELEGRAM_SESSION" --dry-run
!python telegram_group_lookup.py --session "$TELEGRAM_SESSION"     # 5 modules, 25 s apart
```

Do **not** paste those values into a notebook you share or commit. Keep them in
Colab secrets (`google.colab.userdata`) if you want them out of the cell body.

## 5. Suggested daily schedule (SAST)

| Time | Job | Command |
|---|---|---|
| 06:30 | Select the five modules | `python select_daily_batch.py` |
| 06:35 | Look up their groups (max 5 messages to the bot) | `python telegram_group_lookup.py` |
| 07:00 | Manual: review links, join only where permitted, record `date_joined` | — |
| daytime | Existing collector does its normal work | unchanged |
| 20:00 | Write the evening report from `collection_history.csv` | `python daily_report.py` (to be added with the collector integration) |
| next 06:00 | Manual: review memberships, leave only where appropriate | — |

Colab free tier disconnects idle notebooks, so either do this manually each
morning (recommended, and it keeps a human in the loop) or use a Colab
scheduled/triggered run. Do not add a daemon: the brief forbids automatic
joining/downloading until the rules have been checked.

## 6. Wiring the existing collector in later

Add one thin adapter (not included here, because the collector's code was not
modified or inspected):

```python
# pseudo-adapter — read the collector's output, write to this project's history
for module_code in today_queue_codes():
    files = collector_files_for(module_code)          # existing helper
    new, dupes = diff_against_collection_history(files)
    append_collection_history(module_code, new, dupes,
                              permitted_only=collector_permissions_ok(module_code))
```

Rules for the adapter:

* read the collector's files, do not rewrite them;
* never change the collector's session handling;
* write only to `database/collection_history.csv`;
* keep the collector's own download loop exactly as it is.

## 7. Failure handling

| Situation | Behaviour |
|---|---|
| Colab runtime dies mid-run | the queue row stays `pending`; re-running the lookup skips modules already checked today |
| Bot silent / slow | 45 s wait, then `unclear`; retried on a later day |
| Telegram FloodWait | the script stops for the run; respect the wait time, do not loop |
| Session invalid | stop and use the collector's existing recovery steps; never attempt a fresh login here |
| Harvest page layout change | page logged as "no module blocks found", no rows written |
