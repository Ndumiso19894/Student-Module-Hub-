# DATA DICTIONARY — UNISA-Module-Research

Every column of every data file is documented here. Where a value could not be
established from an official Unisa source it is left **empty** rather than
guessed; `Unknown` is only used where the source page existed but did not
publish that value.

---

## 1. `database/unisa_modules_master.csv` (18 columns)

One row per **module code**. The code is the primary identifier and is unique
across the file.

| # | Column | Type | Meaning | Allowed values / notes |
|---|--------|------|---------|------------------------|
| 1 | `module_code` | text | Official Unisa module code, upper case, exactly as published | e.g. `PYC1501`, `HRENG82`, `SDENG3J`, `CAD161S` |
| 2 | `module_name` | text | Official module name, preserving Unisa's spelling, punctuation and capitalisation | never invented or "corrected" |
| 3 | `college` | text | Unisa college responsible for the subject | `College of Accounting Sciences`, `College of Agriculture and Environmental Sciences`, `College of Economic and Management Sciences`, `College of Education`, `College of Human Sciences`, `College of Law`, `College of Science, Engineering and Technology`, or empty |
| 4 | `department` | text | School within the college (not printed on subject pages; derived from `research_sources/subject_college_map.csv`) | e.g. `School of Science` |
| 5 | `qualification` | text | Qualification type(s) the module is published for, as printed on the page, e.g. `Under Graduate Degree`, `Honours`, `Diploma`. Multiple values separated by `; ` | empty if the page published none |
| 6 | `nqf_level` | integer 4–10 | NQF level of the module | empty when not published on the captured page |
| 7 | `credits` | integer | Module credit value | empty when not published |
| 8 | `semester_or_year` | text | Tuition period | `Semester`, `Year`, or empty |
| 9 | `offering_status` | controlled text | Offering status of the module, based **only** on what the capturing source says | `current_catalogue_listed` = appeared on a current catalogue page with no discontinuation note; `unverified_legacy_archive` = only in an archived copy of an official page; `unverified_static_mirror` = only on a static mirror of an official page; `phasing_out_last_offering` = current page says it is being replaced / offered until a stated year (caution note is attached); `unknown_needs_recheck` |
| 10 | `official_source_url` | URL | The exact official page the row was read from | every URL is registered in `research_sources/source_registry.csv` |
| 11 | `source_checked_date` | ISO date | Date the source page was checked | `YYYY-MM-DD` |
| 12 | `telegram_group_status` | controlled text | Outcome of Telegram group discovery for this module | `not_checked` (initial), `pending`, `found`, `not_found`, `verification_required`, `requires_admin_approval`, `link_expired`, `unclear` |
| 13 | `telegram_group_name` | text | Group title reported by the supported service | filled only from a real lookup |
| 14 | `telegram_invite_link` | URL | Invitation link reported by the supported service | `https://t.me/...` |
| 15 | `last_group_check` | ISO date | Date of the most recent group lookup | |
| 16 | `processing_status` | controlled text | Research state of the module | `not_processed`, `in_progress`, `researched`, `no_group`, `retry_pending`, `paused` |
| 17 | `last_processed_date` | ISO date | Date the module was last worked on in a daily batch | |
| 18 | `notes` | text | Free text: verification flags, conflicts between sources, missing data explanations | multiple notes separated by ` | ` |

---

## 2. `database/unisa_daily_queue.csv` (10 columns)

The daily work list. Written by `colab/select_daily_batch.py`, updated by the
lookup/collection steps. **Never more than five rows per `date_selected`.**

| # | Column | Type | Meaning |
|---|--------|------|---------|
| 1 | `date_selected` | ISO date | Day (SAST) the module entered the queue |
| 2 | `module_code` | text | Module being researched (foreign key to the master CSV) |
| 3 | `module_name` | text | Name copied from the master CSV at selection time |
| 4 | `group_search_status` | controlled text | `pending`, `found`, `not_found`, `verification_required`, `requires_admin_approval`, `unclear`, `skipped` |
| 5 | `group_link_status` | controlled text | `pending`, `available`, `not_available`, `expired`, `invalid` |
| 6 | `membership_status` | controlled text | `pending`, `unknown`, `member`, `not_member`, `requested`, `declined`, `left` |
| 7 | `material_collection_status` | controlled text | `not_started`, `in_progress`, `completed`, `nothing_permitted`, `blocked` |
| 8 | `date_joined` | ISO date | Date the account joined the group (only if joining was permitted) |
| 9 | `date_left` | ISO date | Date the account left the group (only if leaving was permitted) |
| 10 | `collection_notes` | text | What was collected, what was skipped and why |

---

## 3. `database/processed_modules.csv` (8 columns)

One row per module that has ever been selected, so repeat selection and retries
can be controlled.

| # | Column | Type | Meaning |
|---|--------|------|---------|
| 1 | `module_code` | text | Module code (foreign key) |
| 2 | `module_name` | text | Name at first selection |
| 3 | `first_researched_date` | ISO date | First time the module entered a daily batch |
| 4 | `last_researched_date` | ISO date | Most recent batch that included it |
| 5 | `times_selected` | integer | Number of times the module has been selected |
| 6 | `telegram_group_status` | controlled text | Latest known group discovery status |
| 7 | `last_outcome` | controlled text | Result of the last attempt (`selected`, `found`, `not_found`, …) |
| 8 | `notes` | text | Free text |

---

## 4. `database/telegram_groups.csv` (15 columns)

Group records discovered through the supported service. Duplicate groups are
prevented by checking `invite_link` before adding a row.

| # | Column | Type | Meaning |
|---|--------|------|---------|
| 1 | `group_id` | text | Local identifier (`<CODE>-<n>`), not a Telegram id |
| 2 | `module_code` | text | Module the group was found for |
| 3 | `group_name` | text | Group title exactly as returned by the service |
| 4 | `invite_link` | URL | Invitation link returned by the service |
| 5 | `link_type` | controlled text | `public_username` (`t.me/name`) or `private_invite` (`t.me/+…`) |
| 6 | `discovery_method` | controlled text | `unisagroupsbot_search`, `website_search`, `manual` |
| 7 | `discovery_date` | ISO date | When the group was first recorded |
| 8 | `last_checked_date` | ISO date | Last time the link/status was checked |
| 9 | `link_status` | controlled text | `found`, `not_found`, `expired`, `invalid`, `verification_required`, `requires_admin_approval`, `unclear` |
| 10 | `membership_status` | controlled text | `unknown`, `member`, `not_member`, `requested`, `declined`, `left` |
| 11 | `member_since` | ISO date | Date membership started |
| 12 | `date_left` | ISO date | Date membership ended |
| 13 | `search_attempts` | integer | How often the service was asked about this module (politeness control) |
| 14 | `source_url` | URL | `https://unisa-groups.co.za/` (the service that publishes the bot) |
| 15 | `notes` | text | Verification/approval requirements, observations |

---

## 5. `database/collection_history.csv` (10 columns)

One row per collection run per module.

| # | Column | Type | Meaning |
|---|--------|------|---------|
| 1 | `date` | ISO date | Collection date |
| 2 | `module_code` | text | Module being collected for |
| 3 | `group_name` | text | Source group |
| 4 | `files_collected` | integer | Number of new permitted files saved |
| 5 | `files_skipped_duplicate` | integer | Files skipped because an identical copy already existed |
| 6 | `permitted_only` | boolean | `true` only if every file was permitted to be collected |
| 7 | `material_types` | text | e.g. `notes; past_papers` |
| 8 | `source_notes` | text | Where the files came from and under what permission |
| 9 | `report_path` | path | Evening report for the run |
| 10 | `notes` | text | Free text |

---

## 6. Companion research files

### `database/module_subjects.csv` (3 columns)
| Column | Meaning |
|--------|---------|
| `module_code` | Module code |
| `subject_area` | Official Unisa subject area the module was listed under (50+ subject areas captured) |
| `source_keys` | Source keys from `source_registry.csv` that contributed the row |

### `research_sources/source_registry.csv` (6 columns)
| Column | Meaning |
|--------|---------|
| `source_key` | Short key used in staging files and the master database |
| `source_name` | Human-readable description of the page |
| `source_type` | `subject_page`, `subject_page_legacy`, `subject_page_mirror`, `module_page`, `qualification_page`, `index_page`, `index_page_legacy` |
| `url` | Exact URL |
| `captured_date` | Date the page was read |
| `access_notes` | How the page was obtained and any caveat about its currency |

### `research_sources/subject_college_map.csv` (4 columns)
| Column | Meaning |
|--------|---------|
| `subject_area` | Unisa subject area |
| `college` | College the subject belongs to |
| `department_or_school` | School inside the college |
| `mapping_confidence` | `high`, `medium`, `unknown` — medium rows are flagged in the master `notes` |

### `staging/*.tsv` (9 tab-separated columns, no header)
`module_code`, `module_name`, `subject_area`, `qualification_type`, `nqf_level`,
`credits`, `semester_or_year`, `source_key`, `offering_flag`
(`offering_flag` = `current` | `unverified_legacy` | `unverified_mirror` | `phasing_out` | `research_module`).

`research_module` marks a dissertation/thesis module that is the sole module of a postgraduate
research qualification: the status is `current_catalogue_listed`, but `nqf_level` and `credits`
stay blank because the official curriculum publishes only the qualification total (NQF 9 = 180
credits) and never a per-module figure. That total is recorded in the note column, never in the
`credits` column.
These are the raw capture records; `colab/build_database.py` merges them into the
master CSV so the provenance of every row stays visible.
