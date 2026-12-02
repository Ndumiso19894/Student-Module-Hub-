# Correction Batch 2026-12-02 — ADC3702, ADC3703, ADC3704

**Status:** staged and validated, **not merged**. The master database is still 921 rows.
**Batch file:** `staging/correction_batch_2026-12-02.tsv` (1 header row + 3 data rows, 14 columns)
**Validator:** `colab/validate_correction_batch.py` → 21 checks, **0 hard failures**
**Validation output:** `reports/CORRECTION_BATCH_2026-12-02_VALIDATION.txt`

---

## 1. Why this batch exists

The five-module Telegram feasibility test (2026-12-02) used ADC3702, ADC3703 and ADC3704, which were
absent from the 921-row master database. Re-checking the codes themselves (rather than assuming they
were typos) showed all three are **current, official Unisa modules** of the Advanced Diploma in
Computer Integrated Education (90165). The database had a real gap; this batch stages the evidence
without touching the baseline.

## 2. Sources re-checked on 2026-12-02

| Key | Source | URL |
|---|---|---|
| `SCIEDLIVE` | Science and Technology Education subject page (live host) — module title, Year module, NQF level, credits | `https://www.unisa.ac.za/sites/corporate/default/Register-to-study-through-Unisa/Subjects-&-modules/All-subjects/SCIENCE-AND-TECHNOLOGY-EDUCATION` |
| `QUALCIE90165` | Advanced Diploma in Computer Integrated Education (90165) curriculum — qualification relationship | `https://www.unisa.ac.za/sites/corporate/default/Register-to-study-through-Unisa/Undergraduate-&-honours-qualifications/Find-your-qualification-&-choose-your-modules/All-qualifications/Advanced-Diploma-in-Computer-Integrated-Education-(90165)` |
| `ADCMOD3702` | ADC3702 individual module page (ADC3702 only; no equivalent page was observed for 3703/3704, so none is cited) | `https://www.unisa.ac.za/sites/corporate/default/Register-to-study-through-Unisa/Subjects-&-modules/All-modules/Introduction-to-Computer-integrated-Education-%E2%80%93-ADC3702` |

All three keys were added to `research_sources/source_registry.csv` (now 65 sources), each with
captured date and access note. The older `SCIED` key (static-mirror capture of the same subject page)
is retained unchanged alongside them.

## 3. Staged rows

| module_code | module_name | qualification_type | qualification_code | NQF | Credits | Period | Flag |
|---|---|---|---|---|---|---|---|
| ADC3702 | Introduction to Computer integrated Education | Advanced Diploma | 90165 | 7 | 24 | Year | `current` |
| ADC3703 | Teaching and learning with ICT in a resource limited settings | Advanced Diploma | 90165 | 7 | 24 | Year | `current` |
| ADC3704 | Teaching and learning with ICT in resource rich settings | Advanced Diploma | 90165 | 7 | 24 | Year | `current` |

`subject_area` = Science and Technology Education (existing subject, mapped to College of Education /
School of Education with `high` confidence — no new mapping row was needed).

### Column schema (14)

The first ten columns are exactly the staging format used by `batch07`–`batch12`, so a future merge
is mechanical:

1. `module_code` 2. `module_name` 3. `subject_area` 4. `qualification_type` 5. `nqf_level`
6. `credits` 7. `semester_or_year` 8. `source_key` 9. `offering_flag` 10. `source_url`

Four correction-only columns follow, because the standard staging format has nowhere to record the
qualification code or the verification narrative:

11. `qualification_code` — `90165`
12. `qualification_name` — Advanced Diploma in Computer Integrated Education
13. `verification_note` — which page supports which attribute, with the URLs inline
14. `verified_date` — `2026-12-02`

No field is inferred. Credits, NQF level and tuition period come from the subject page; curriculum
membership comes from the qualification page; the module page corroborates ADC3702 only, and the note
says so.

## 4. Validation performed

`python colab/validate_correction_batch.py` — read-only against the database:

```
[PASS] batch file exists (staging/correction_batch_2026-12-02.tsv)
[PASS] header matches the documented 14-column schema
[PASS] no duplicate column names
[PASS] batch contains data rows (3)
[PASS] no required field is blank (blanks: [])
[PASS] module codes are unique within the batch
[PASS] every module code matches the Unisa code pattern
[PASS] master database readable (921 rows, not modified by this script)
[PASS] all codes are absent from the master database (already present: [])
[PASS] nqf_level is an integer between 1 and 10 (bad: [])
[PASS] credits is a positive integer (bad: [])
[PASS] semester_or_year is Semester or Year (bad: [])
[PASS] offering_flag uses the documented vocabulary (bad: [])
[PASS] source registry readable (65 sources)
[PASS] every source_key is registered (missing: [])
[PASS] source_url matches the registry entry (mismatches: [])
[PASS] every URL cited in the batch is registered (unregistered: [])
[PASS] verified_date is ISO yyyy-mm-dd (bad: [])
[PASS] verification_note cites at least one source URL (missing: [])
[PASS] qualification_code is numeric (bad: [])
[PASS] module names carry no stray leading/trailing whitespace

checks run   : 21
hard failures: 0
```

**Negative control:** the same validator was run against a deliberately corrupted copy
(`/tmp/bad_batch.tsv`: duplicate code, `nqf_level=seven`, `credits=twenty-four`,
`semester_or_year=Trimester`). Result: 4 `FAIL` lines, `hard failures: 4`, exit code 1 — the checks
are not vacuous, and the report there was suppressed with `--no-write` so no junk landed in `reports/`.

## 5. What was deliberately not done

- **Not merged.** `database/unisa_modules_master.csv` is untouched:
  `sha256 703d09315a2cd5c5889430ca763f7cbf8c494eeab9fb003113dc2d35b55cedb3`, 921 rows, 442,232 bytes,
  mtime 2026-12-02 05:51:26 UTC — identical before and after this task.
- **No rebuild** (`build_database.py` was not run), so no new pre-build snapshot was created and
  `backups/2026-12-02_055126_phase2-complete` is unmodified.
- `database/telegram_groups.csv` unchanged (`sha256 7aedfa4c…bd8de`, header-only, 191 bytes).
- No new subject→college mapping row; no change to the queue, the processed list, the harvester or any
  collector file.
- **One small guard added to `colab/build_database.py`:** `read_staging()` now skips any file whose name
  starts with `correction_` and prints `skipping pending correction batch (not merged): …`. Without it,
  the next ordinary rebuild would have hit the 14-column file and aborted with *"expected 9 or 10
  tab-separated fields, got 14"*. Verified after the patch: `read_staging()` still reads its 999 rows,
  returns no ADC3702/03/04, and the master checksum is unchanged.

## 6. Merge procedure when you approve it

```bash
cd UNISA-Module-Research
python3 colab/make_backup.py --label pre-correction-merge     # dated snapshot first
# promote the batch: write columns 1-10 of this file into staging/batch13.tsv
#   (the build ignores correction_*.tsv by design, so promoting = copying columns 1-10)
python3 colab/build_database.py --stats                        # expect 924 unique codes
python3 colab/validate_database.py                             # expect 0 hard failures
```

Expected outcome after merge: **924** unique module codes (921 + 3), all
`current_catalogue_listed`, subject area "Science and Technology Education" rising by three, college
total for Education rising from 89 to 92.
