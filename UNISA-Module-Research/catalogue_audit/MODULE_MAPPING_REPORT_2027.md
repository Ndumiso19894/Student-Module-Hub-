# Module-to-qualification mapping — verification checkpoint

Baseline: the new 2027 undergraduate catalogue on this audit branch only. The older catalogue is not used.

## Correction to the initial unmatched report

The initial report classified 129 rows as having qualification source keys pointing to codes absent from the 2027 catalogue. That conclusion was incorrect. The earlier resolver failed to resolve some source keys against the new catalogue. Examples 98200, 98202, 98221 and 98681 are all present in the new 2027 catalogue. They must not be excluded as absent or discontinued.

The initial unmatched file contained 365 rows. All 365 are preserved in the triage register, with the original reason retained for traceability and a corrected classification added.

## Official curriculum pages verified

Four official UNISA myUnisa curriculum pages were fetched directly. Exact module codes were compared against the 921-row module master:

| Qualification | Code | Mapping rows in module master |
|---|---:|---:|
| Bachelor of Arts in Criminology | 98681 | 52 |
| Diploma in Security Management | 98221 | 42 |
| Diploma in Marketing Management | 98202 | 29 |
| Diploma in Accounting Sciences | 98200 | 40 |

- Verified qualification-module relationships: 163
- Unique module codes appearing in these four curricula: 152
- 111 previously unmatched module rows now have an exact curriculum match.
- A module may appear in more than one curriculum. Each qualification relationship is retained separately.
- Verification rule: exact module code appears in the official qualification curriculum. Subject similarity, module prefix, source-key association or college label alone is insufficient.

Official curriculum sources:
- [Bachelor of Arts in Criminology (98681)](https://www.unisa.ac.za/sites/myunisa/default/Register/Undergraduate-&-honours-qualifications/Find-your-qualification-&-choose-your-modules/All-qualifications/Bachelor-of-Arts-in-Criminology-(98681))
- [Diploma in Security Management (98221)](https://www.unisa.ac.za/sites/myunisa/default/Register/Undergraduate-&-honours-qualifications/Find-your-qualification-&-choose-your-modules/All-qualifications/Diploma-in-Security-Management-(98221))
- [Diploma in Marketing Management (98202)](https://www.unisa.ac.za/sites/myunisa/default/Register/Undergraduate-&-honours-qualifications/Find-your-qualification-&-choose-your-modules/All-qualifications/Diploma-in-Marketing-Management-(98202))
- [Diploma in Accounting Sciences (98200)](https://www.unisa.ac.za/sites/myunisa/default/Register/Undergraduate-&-honours-qualifications/Find-your-qualification-&-choose-your-modules/All-qualifications/Diploma-in-Accounting-Sciences-(98200))

## Corrected triage of all 365 previously unmatched rows

- Exact curriculum match verified: 111
- Qualification code is present in the 2027 catalogue; exact curriculum check still pending: 29
- Subject/index source only; no qualification relationship established: 207
- Master's/doctoral source; outside undergraduate mapping: 14
- Legacy qualification code not found in the 2027 catalogue; lifecycle review required: 4

The four legacy-code rows point to qualification code 98051 (Bachelor of Arts in Communication Science). Its absence from the new 2027 undergraduate snapshot is not by itself proof of discontinuation. These four module records remain in a lifecycle-review category and are not deleted.

The triage register records the source type, source qualification code, whether that code appears in the new 2027 catalogue, and the next review action. It corrects the earlier resolver's false “code absent” classification for 29 current qualification-code rows.

## Remaining verification work

- The four curricula above are only the first verified batch. The full 2027 catalogue contains 124 distinct undergraduate qualification codes across multiple streams.
- The 29 qualification-source rows need exact module membership checks against their current curriculum pages.
- The 207 subject/index-only rows need module-by-module searching across current official curriculum pages. A subject-page listing does not prove a module belongs to a particular qualification.
- The 14 postgraduate/doctoral rows must remain outside undergraduate mapping.
- The 4 code-98051 records need official lifecycle/teach-out review; do not silently map them to another qualification.
- Stream-specific qualifications must be checked against the exact stream page before stream assignments are confirmed.

## Files

- [Verified curriculum mappings](verified_curriculum_mappings_2027.csv)
- [Corrected triage of all unmatched modules](module_unmatched_triage_2027.csv)
- [Original provisional candidate mappings](module_qualification_candidates_2027.csv)
- [Original unmatched list](module_qualification_unmatched_2027.csv)

No production data, website, Supabase tables, Drive files or module master rows have been changed. All outputs remain on `audit/unisa-undergraduate-catalogue-2027`.
