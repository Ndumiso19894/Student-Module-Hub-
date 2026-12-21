# Module-to-qualification mapping — verification checkpoint

Baseline: the new 2027 undergraduate catalogue on this audit branch only. The older catalogue is not used.

## Correction to the initial unmatched report

The initial report classified 129 rows as having qualification source keys pointing to codes absent from the 2027 catalogue. That conclusion was incorrect. The earlier resolver failed to resolve some source keys against the new catalogue. Examples 98200, 98202, 98221, 98223, 98230, 98310, 98316 and 98681 are present in the new 2027 catalogue. They must not be excluded as absent or discontinued.

The initial unmatched file contained 365 rows. All 365 are preserved in the triage register, with the original reason retained for traceability and corrected classifications added as official curriculum checks progress.

## Official curriculum pages verified

Twelve official UNISA myUnisa curriculum pages were fetched directly. Only module links in the actual curriculum table were counted; codes mentioned only in prerequisites, co-requisites or replacement notes were excluded. The extracted curriculum links were compared against the 921-row module master.

| Qualification | Code | Stream | Matching module records |
|---|---:|---|---:|
| Bachelor of Arts in Criminology | 98681 | General | 52 |
| Diploma in Security Management | 98221 | General | 42 |
| Diploma in Marketing Management | 98202 | General | 29 |
| Diploma in Accounting Sciences | 98200 | General | 40 |
| Diploma in Tourism Management | 98223 | General | 14 |
| Bachelor of Commerce in Business Management | 98310 | BSM | 34 |
| Bachelor of Business Administration | 98316 | BBA | 137 |
| Advanced Diploma in Accounting Sciences | 98230 | FAC | 5 |
| Advanced Diploma in Accounting Sciences | 98230 | AUI | 10 |
| Advanced Diploma in Accounting Sciences | 98230 | TAX | 5 |
| Advanced Diploma in Accounting Sciences | 98230 | MA1 | 10 |
| Advanced Diploma in Accounting Sciences | 98230 | CT1 | 6 |

- Verified qualification-module relationships in register: 384
- Unique module codes verified: 235
- Newly added relationships after the first checkpoint: 221
- Exact curriculum-table links only. Subject similarity, module prefix, source-key association or college label alone is insufficient.
- A module may appear in more than one curriculum. Each qualification relationship is retained separately.
- For qualification 98230, the five separate streams (FAC, AUI, TAX, MA1 and CT1) are kept distinct. Do not combine their stream-specific module lists.

## Corrected triage of all 365 previously unmatched rows

- SUBJECT_OR_INDEX_SOURCE_ONLY — qualification not established: 189
- CURRICULUM_VERIFIED — exact module code found in official curriculum: 159
- POSTGRADUATE_OR_DOCTORAL_SOURCE — outside undergraduate mapping: 14
- LEGACY_QUALIFICATION_NOT_IN_2027_SNAPSHOT — lifecycle review: 3

The triage register records the source type, source qualification code, whether that code appears in the new 2027 catalogue, and the next review action. It corrects the earlier resolver's false “code absent” classification for current qualification codes.

The four code-98051 records point to the Bachelor of Arts in Communication Science, which was not found in the 2027 snapshot. Their absence is not by itself proof of discontinuation; lifecycle/teach-out verification is still required.

## Remaining verification work

- The twelve curricula above are a verified first batch, not a complete audit of all 124 undergraduate qualification codes.
- Qualification-source rows not yet matched need exact module membership checks against the correct current curriculum page.
- Subject/index-only rows need module-by-module searching across current official curriculum pages. A subject-page listing does not prove a module belongs to a particular qualification.
- Master's/doctoral source rows must remain outside undergraduate mapping.
- Stream-specific qualifications must be checked against the exact stream page before stream assignments are confirmed.
- No candidate relationship is accepted solely from a module prefix or subject area.

## Files

- [Verified curriculum mappings](verified_curriculum_mappings_2027.csv)
- [Corrected triage of all unmatched modules](module_unmatched_triage_2027.csv)
- [Original provisional candidate mappings](module_qualification_candidates_2027.csv)
- [Original unmatched list](module_qualification_unmatched_2027.csv)

No production data, website, Supabase tables, Drive files or module master rows have been changed. All outputs remain on `audit/unisa-undergraduate-catalogue-2027`.
