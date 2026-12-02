# DAILY WORKFLOW

The intended cycle, in South Africa Standard Time (Africa/Johannesburg).
Everything that touches Telegram, joining or downloading keeps a human in the
loop until the relevant rules have been read and the process proven.

## Morning (≈06:30–07:30)

1. **Select five modules**
   ```bash
   python select_daily_batch.py
   ```
   Rules applied: current modules only, never more than five, no repeat within
   the cooldown window, previously unsuccessful modules eligible again after the
   cooldown, stable ordering so the choice is reproducible.

2. **Search for their groups** (one `/search <code>` per module, 25 s apart,
   maximum five messages):
   ```bash
   python telegram_group_lookup.py --dry-run     # confirm the plan
   python telegram_group_lookup.py               # do it
   ```
   Results land in `telegram_groups.csv` and update the queue row:
   `group_search_status`, `group_link_status`.

3. **Check links and membership** (manual, Telegram app):
   * open each link; an expired link becomes `link_expired` in
     `telegram_groups.csv` and `expired` in the queue's `group_link_status`;
   * if the group requires Unisa e-mail verification or admin approval, record it
     and stop — do not look for a workaround;
   * set `membership_status` to `member` / `not_member` as observed.

4. **Join only where permitted.** Read the group's pinned rules first. After
   joining, set `membership_status=member`, `date_joined=<today>` in both
   `telegram_groups.csv` and the queue row.

## During the day

* Collect only material you are permitted to collect, through the existing
  collector or manually.
* Keep the module-code folder convention: one folder per code.
* Skip duplicates: the collector already deduplicates by content; record how many
  files were skipped as duplicates.
* Log the run in `collection_history.csv`: `date`, `module_code`, `group_name`,
  `files_collected`, `files_skipped_duplicate`, `permitted_only`,
  `material_types`, `source_notes`.

## Evening (≈20:00)

Produce the daily report (manual until the collector adapter exists):

* which of the five modules produced a usable group;
* how many permitted files were collected per module;
* which group searches failed, and why (`not_found` vs `verification_required`
  vs `expired`);
* what will be retried, and when (cooldown makes it automatic).

Update the queue's `material_collection_status` for each row:
`completed`, `nothing_permitted`, `blocked`, etc.

## Following morning

1. Review memberships: leave groups only where the rules allow it and where the
   material has been reviewed. Record `date_left`.
2. Modules that produced nothing are not re-selected immediately; the cooldown
   handles the retry, and `processed_modules.csv` keeps the history.
3. Start the next batch.

## Weekly housekeeping

```bash
python build_database.py --stats     # if new staging rows were added
python validate_database.py          # ensures nothing drifted
```

Then re-check a sample of `unverified_legacy_archive` rows against the live
catalogue and promote them to `current_catalogue_listed` only if the live page
still lists them (update `official_source_url` and `source_checked_date` too).
