# Five-Module Private Telegram Group Feasibility Test

**Date:** 2 December 2026
**Module codes in scope:** ADC3701, ADC3702, ADC3703, ADC3704, ADD3704
**Outcome:** Steps 1 and 2 completed. **Step 3 (live lookup) NOT EXECUTED — blocked before any
bot contact.** Zero messages sent, zero groups joined, zero files downloaded, no account setting
changed.
**Phase 2 master database and its backups:** untouched (still 921 rows, 442,232 bytes,
mtime 2026-12-02 05:51:26 UTC; backups unchanged).

---

## Step 1 — Module verification

### 1a. Presence in the research database (`database/unisa_modules_master.csv`, 921 codes)

| Code | In research DB | Module name | NQF | Credits | Status |
|---|---|---|---|---|---|
| ADC3701 | **yes** | Application of ICT in Educational Leadership and Management | 7 | 24 | `current_catalogue_listed` |
| ADC3702 | **no** | — | — | — | — |
| ADC3703 | **no** | — | — | — | — |
| ADC3704 | **no** | — | — | — | — |
| ADD3704 | **yes** | Teaching matter and materials and structures as part of Natural Science and Technology in the Intermediate Phase | 7 | 24 | `current_catalogue_listed` |

### 1b. Are the three "missing" codes real? Yes — confirmed on official Unisa pages

Checking the codes themselves (rather than assuming they were typos) showed that all three exist
officially; the research database has a **genuine gap**, not an invalid request:

| Code | Official name | Qualification / level | Source |
|---|---|---|---|
| ADC3702 | Introduction to Computer integrated Education | Advanced Diploma in Computer Integrated Education (90165); Advanced Diploma · Year module · NQF 7 · 24 credits | `unisa.ac.za/…/All-qualifications/Advanced-Diploma-in-Computer-Integrated-Education-(90165)` and `…/All-modules/Introduction-to-Computer-integrated-Education-–-ADC3702` |
| ADC3703 | Teaching and learning with ICT in a resource limited settings | Advanced Diploma · Year · NQF 7 · 24 credits | `…/Subjects-&-modules/All-subjects/SCIENCE-AND-TECHNOLOGY-EDUCATION` |
| ADC3704 | Teaching and learning with ICT in resource rich settings | Advanced Diploma · Year · NQF 7 · 24 credits | same subject page |

**Consequence:** no substitution is needed — all five requested codes are real, current Unisa
modules. The three gaps should be staged as a correction batch *after* approval; per Step 4's
instruction not to overwrite the Phase 2 database, nothing was written to `staging/` or to the
master for this test.

### 1c. Exclusion check against the Student Module Hub app (read-only)

Source: Supabase export `google_drive/modules.json` (494 module rows, 335 distinct codes) plus the
app's curriculum seeds `backend/seeds/unisa_verified_module_curricula_2026*.sql`.

| Code | In app catalogue | Result |
|---|---|---|
| ADC3701 | no | usable |
| ADC3702 | no | usable |
| ADC3703 | no | usable |
| ADC3704 | no | usable |
| ADD3704 | no | usable |

No code is duplicated between the test set and the app, so the five stand as
**ADC3701, ADC3702, ADC3703, ADC3704, ADD3704**. The app was read, never modified.

---

## Step 2 — Lookup mechanism inspection

`colab/telegram_group_lookup.py` (1 file, documented in `documentation/TELEGRAM_DISCOVERY.md`):

- **Bot:** `@unisagroupsbot`, message format `/search <MODULE_CODE>` (case-insensitive per the
  site's own examples).
- **Session:** a pre-existing Telethon session only — the script never creates an account and
  never logs in interactively.
- **Credentials:** `TELEGRAM_API_ID` / `TELEGRAM_API_HASH` are read from environment variables and
  never stored in the project.
- **Guard rails in code:** `MAX_LOOKUPS = 5`, one bot message per module per day (tracked in
  `telegram_groups.csv` via `last_checked_date`), `DEFAULT_DELAY = 25` s between messages,
  join only on the explicit `--request-join` flag and never for groups needing verification or
  approval.
- **Dry run:** implemented and verified offline on 2026-12-02 for five codes
  (`reports/DRY_RUN_BOT_TEST.txt`).
- **Live command for this test:**
  `python colab/telegram_group_lookup.py --date 2026-12-02 --module-code ADC3701 --module-code ADC3702 --module-code ADC3703 --module-code ADC3704 --module-code ADD3704`

---

## Step 3 — Live lookup attempt: blocked

Three independent preconditions were checked. Two fail, so no bot message was sent.

### (1) Session file — AVAILABLE in Google Drive ✅

Found in Drive folder `1Wd8YudP57Qpl5N6C8UC6HJQcBwJMZyau`
(`MyDrive/student-module-hub/.telegram_collector_private/`):

| File | Size | Modified |
|---|---|---|
| `telegram_account.session` | 151,552 B | 2026-12-02 02:38 UTC |
| `telegram_session_backup_20261201_053215.session` | 49,152 B | 2026-12-01 05:21 UTC |
| 6 further dated `.session` / `.session-journal` backups | — | 2026-11-05 → 2026-12-01 |

It was **not downloaded**: it is an authentication key store, and it would otherwise be persisted
into the workspace snapshot. No re-authentication was attempted.

### (2) API credentials — NOT AVAILABLE in this environment ❌

```
TELEGRAM_API_ID = unset
TELEGRAM_API_HASH = unset
TELEGRAM_SESSION = unset
```
No `.env` file exists in the repository. The collector's own README confirms the credentials and
session live in `MyDrive/student-module-hub/.telegram_collector_private/` and in **GitHub Actions
secrets** — neither is reachable from this sandbox, and Telethon cannot construct a client without
them. Per your instruction, no credential or token was requested.

### (3) Network egress to Telegram — BLOCKED ❌

```
== TCP ==
api.telegram.org:443      connected
149.154.167.51:443        connected
== HTTPS (TLS) ==
https://api.telegram.org  -> URLError: <urlopen error TLS/SSL connection has been closed (EOF) (_ssl.c:992)>
https://pypi.org/simple/  -> 200
```

The egress proxy accepts the TCP handshake but resets TLS to any host outside the allowlist
(`api.telegram.org` and `unisa.ac.za` both fail; only `pypi.org`/`github.com` complete TLS).
`telethon` is also not installed (pip is present but PEP 668 requires `--break-system-packages`).

**Exact error:** `urllib.error.URLError: <urlopen error TLS/SSL connection has been closed (EOF)
(_ssl.c:992)>`

---

## Step 4 — Results recorded (for every requested field)

Because no bot contact was possible, every field below is recorded as not determinable, with the
reason, rather than guessed:

| Module | Bot accepted search? | Group found? | Invite link returned? | Link valid/accessible? | Verification / approval / access restriction | Exact error |
|---|---|---|---|---|---|---|
| ADC3701 | **not sent** | unknown | none | n/a | n/a | `TELEGRAM_API_ID/TELEGRAM_API_HASH unset`; TLS to api.telegram.org reset: `TLS/SSL connection has been closed (EOF) (_ssl.c:992)` |
| ADC3702 | **not sent** | unknown | none | n/a | n/a | same |
| ADC3703 | **not sent** | unknown | none | n/a | n/a | same |
| ADC3704 | **not sent** | unknown | none | n/a | n/a | same |
| ADD3704 | **not sent** | unknown | none | n/a | n/a | same |

`database/telegram_groups.csv` remains header-only (191 bytes) — no lookup was recorded, because
none happened. `database/unisa_daily_queue.csv` unchanged.

---

## Step 5 — Stopped for your approval

No group was joined, no join request was sent, nothing was downloaded, no account setting was
touched, and no unrelated message was sent. I am not proceeding further.

**To complete the test, one of these is needed:**

1. **Run it in Colab (recommended — same place the collector is authenticated).** The session is
   already in Drive and the credentials already exist in that environment:
   ```python
   !pip install -q telethon
   import os
   os.environ["TELEGRAM_API_ID"]  = "<from your existing Colab secrets>"
   os.environ["TELEGRAM_API_HASH"]= "<from your existing Colab secrets>"
   !python colab/telegram_group_lookup.py --session telegram_account \
       --module-code ADC3701 --module-code ADC3702 --module-code ADC3703 \
       --module-code ADC3704 --module-code ADD3704
   ```
   (Dry run first with `--dry-run`; both are in `documentation/COLAB_INTEGRATION.md`.)
2. **Or give this sandbox Telegram network access** (`api.telegram.org` TLS, i.e. MTProto) — the
   credentials would still have to come from the existing environment, and I would not ask for
   them in chat.

Also awaiting your decision on the database gap: add ADC3702, ADC3703 and ADC3704 to
`staging/batch13.tsv` from the official pages above (NQF 7, 24 credits, Year), rebuild, validate,
and take a dated backup — or leave the master frozen at 921 rows for now.
