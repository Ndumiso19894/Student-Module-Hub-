# Running the Telegram lookup test on Android

This runs one **lookup-only** test of `@UnisaGroupsBot` for five Unisa module codes, from the
notebook `colab/telegram_private_group_lookup_test.ipynb`.

It never joins a group, never sends a join request, never downloads anything and never changes your
Telegram account. It sends five `/search` messages, records the bot's replies, saves one report, and
stops.

## What you need

| Requirement | Detail |
|---|---|
| Google account | The one that owns Drive folder `1Wd8YudP57Qpl5N6C8UC6HJQcBwJMZyau` (`student-module-hub/.telegram_collector_private`) |
| Session file | `telegram_account.session` already sits in that folder — do not rename, move or re-create it |
| Colab secrets | `TELEGRAM_API_ID` and `TELEGRAM_API_HASH`, the same values the collector already uses |
| Timing | Not while the collector is mid-run (two clients can lock the same session database) |

## Steps on the phone

1. In Chrome, open <https://colab.research.google.com> and sign in with that Google account.
2. `File` → `Open notebook` → `Upload` → choose `telegram_private_group_lookup_test.ipynb`.
3. Tap the **key icon** in the left sidebar → **Add new secret**:
   - name `TELEGRAM_API_ID`, value = your existing numeric API ID
   - name `TELEGRAM_API_HASH`, value = your existing API hash
   - switch **Notebook access** on for both
   Never paste these into a cell, a chat or a file.
4. Run the cells in order (`Runtime` → `Run all` works too):
   - **Step 1** mounts Drive (a permission popup appears — allow it)
   - **Step 2** installs Telethon only if missing
   - **Step 3** loads the secrets and prints only lengths
   - **Step 4** copies the session into the Colab runtime and deletes it again in Step 9
   - **Step 5** confirms the account and the bot
   - **Step 6** is the single execution cell: five lookups, 25 s apart
   - **Step 7** prints the results table
   - **Step 8** saves `TELEGRAM_LOOKUP_TEST_<date>.md`
   - **Step 9** removes the runtime copy
5. If any setup cell prints `STOP`, read the line under it and fix that one thing. The lookup cell
   refuses to run until the account is confirmed.

## What the result table means

| Column | Established here? |
|---|---|
| Bot accepted the lookup | yes |
| Group found | yes |
| Invitation link returned | yes |
| Link opened successfully | **no** — you must tap it |
| Account joined | **no** — never attempted |
| Messages accessible | **no** — needs a join first |

## Where the report lands

`Step 8` writes to the first writable location it finds:

1. `<project>/reports/` if the research project is present in the runtime
   (set `PROJECT_DIR_OVERRIDE` in Step 5 if it lives somewhere unusual),
2. otherwise `MyDrive/student-module-hub/UNISA-Module-Research/reports/`,
3. otherwise it prints the report instead of saving it.

The report holds the results and the bot's verbatim replies. It holds no credentials, no session
bytes, no phone number and no auth key.

## If something goes wrong

| Message | Do this |
|---|---|
| `STOP — TELEGRAM_API_ID is missing` | Key icon → check the secret name and that Notebook access is on |
| `STOP — no session file found` | Re-run Step 1; confirm the signed-in Google account owns the folder; or set `OVERRIDE_SESSION_PATH` in Step 4 |
| `not_authorized` | Do not log in from this notebook. Restore the newest dated `.session` backup from the same Drive folder, or re-authorise in your usual collector environment |
| `database is locked` | A collector run is using the session — wait, then re-run Steps 5–6 |
| `FloodWaitError` | Stop for the day; the one-lookup-per-module-per-day rule exists for this reason |

## After the test

Do nothing automatic. Read the table, pick **one** module whose invitation you want to try by hand,
and treat the join as a separate step that needs your explicit go-ahead. Nothing in this notebook
performs a join.
