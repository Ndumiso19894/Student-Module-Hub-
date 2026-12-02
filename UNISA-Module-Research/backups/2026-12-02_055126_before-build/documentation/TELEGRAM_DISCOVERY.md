# TELEGRAM GROUP DISCOVERY — supported procedure and safe design

## 1. What the supported service actually is

UNISA students' Telegram groups are indexed by **unisa-groups.co.za**, a
third-party community site that also runs the Telegram bot **@UnisaGroupsBot**.
It is not an official Unisa service and it is not affiliated with the university,
but it is the *supported* discovery route for these groups, and it is the one the
project brief nominates.

Documented procedure (from the site's own articles, checked 2026-12-02):

1. Open `https://t.me/unisagroupsbot` and press **Start**.
2. Send `/search <MODULE CODE>` — the site's examples are `/search AUI4863` and
   `/search mat1502`, so the code is not case-sensitive.
3. The bot replies with a **Telegram Group** button.
4. Tapping it opens the group. Some groups require Unisa e-mail verification
   (`@mylife.unisa.ac.za`), group rules acceptance, or administrator approval.

The same search exists on the website (`https://unisa-groups.co.za/`, search box
labelled "Search for a Module / Degree").

There is **no public API**. The website and bot are the interface.

## 2. What this project automates, and what it refuses to automate

Implemented in `colab/telegram_group_lookup.py`:

| Step | Automated? | Notes |
|---|---|---|
| Choose the day's five modules | Yes | `select_daily_batch.py` |
| Send `/search <code>` to the bot | Yes, opt-in | One message per module per day; 25 s pause between modules; hard cap of 5 |
| Capture group name + invite link | Yes | From the bot's reply text and inline button URLs |
| Detect "not found" | Yes | Recorded as `not_found`, never as "no group exists" for certain |
| Detect verification/approval requirement | Yes | Recorded as `verification_required` / `requires_admin_approval`; the module is then left alone |
| Join a group | **No** | Deliberate. Joining is a manual action in Telegram after reading the group's rules |
| Leave a group | **No** | Deliberate. Leaving is manual and only where permitted |
| Bulk-download files | **No** | Deliberate — copyright and community rules |
| Bypass verification/approval | **Never** | Refused by design |

The reason for the manual gate is simple: the service's rules and each group's
rules govern what a member may do. Automating joins and downloads before those
rules have been read would put the account at risk of a ban and would breach the
brief's instruction to check the rules first.

## 3. Guard rails built into the lookup script

* **Existing session only.** `--session` points at the Telethon session file the
  existing Colab collector already uses. The script never creates an account,
  never shows a login prompt and never writes credentials to disk.
* **Credentials stay in the environment.** `TELEGRAM_API_ID` / `TELEGRAM_API_HASH`
  are read from environment variables and are never printed or logged.
* **Rate limiting.** `--max-lookups` (default 5), `--delay` (default 25 s), and a
  persistent `search_attempts` counter per module in `telegram_groups.csv`.
  A module already checked today is skipped, so a re-run cannot spam the bot.
* **Dry run first.** `--dry-run` prints the exact messages that would be sent and
  changes nothing.
* **Duplicate protection.** A group is stored once per invite link; a second
  module pointing at the same group updates the existing record instead of
  creating a duplicate.
* **Honest statuses.** `unclear` is a valid outcome. The script never converts a
  missing reply into "group found".

## 4. Membership checks

`membership_status` is only ever set from a real observation:

* `member` — the account was observed inside the group;
* `not_member` — the group is known but the account is not in it;
* `requested` / `declined` — a join request was submitted or refused;
* `unknown` — the default until one of the above is observed.

The current collector can list its dialogs, so a later integration step can set
`member` automatically by comparing the group's entity/title with the dialogs of
the authenticated session. That check is read-only and safe to automate; it is
not yet wired in because the session is not available to this project.

## 5. Politeness and legal notes

* Do not message the bot repeatedly for the same code. One lookup per module per
  day is the built-in ceiling; several days apart is better.
* Do not join groups whose rules forbid collectors, and do not redistribute
  copyrighted material collected from them.
* Group invite links expire or are revoked. `link_status` distinguishes
  `expired` (the link itself fails) from `not_found` (the service has no group),
  because the two require different follow-up.
* If a group requires verification, the correct next step is to verify the
  Unisa e-mail address through the service's own flow — never to look for a
  workaround.
