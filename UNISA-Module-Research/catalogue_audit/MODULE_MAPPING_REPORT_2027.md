# Module-to-qualification mapping — verification checkpoint

Baseline: the new 2027 undergraduate catalogue on this audit branch only. The older catalogue is not used.

## Correction to the initial unmatched report

The initial report classified 129 records as having qualification source keys that pointed to codes absent from the 2027 catalogue. That conclusion was incorrect: the source registry's qualification key was not being resolved against the new catalogue's code list. Examples 98200, 98202, 98221 and 98681 are all present in the 2027 catalogue. Those records must not be excluded as absent or discontinued.

The initial unmatched file had 365 rows. These have now been triaged using the source registry and the new catalogue, without treating subject-page membership as proof of a qualification relationship.

## Official curriculum pages checked

The following current UNISA myUnisa curriculum pages were fetched directly and their module codes compared against the 921-row module master:

| Qualification | Code | Exact module-code matches in module master |
|---|---:|---:|
| Bachelor of Arts in Criminology | 98681 | 52 |
| Diploma in Security Management | 98221 | 42 |
| Diploma in Marketing Management | 98202 | 29 |
| Diploma in Accounting Sciences | 98200 | 40 |

- Verified mapping rows: 163
- Unique module codes verified: 152
- Verification rule: exact module code appears in the official curriculum page. Subject similarity, module prefix, source-key association or college name alone is not sufficient.
- A module may legitimately occur in more than one curriculum. Each qualification relationship is recorded separately.
- Stream-specific qualifications must be verified against the correct stream page before stream assignments are confirmed. The four pages above do not resolve every stream or every module in the catalogue.

## Triage of all previously unmatched rows

- SUBJECT_PAGE_ONLY — qualification not established: 207
- CURRICULUM_VERIFIED — matched to current official qualification page: 111
- QUALIFICATION_SOURCE_UNRESOLVED: 33
- POSTGRADUATE_OR_DOCTORAL_SOURCE — outside undergraduate mapping: 14

The triage file preserves all 365 original module rows. It identifies the source type, extracts qualification codes where available, checks those codes against the new 2027 catalogue, and states the next review action. It does not silently drop postgraduate, legacy or subject-only records.

## Important limits

- The 4 curricula checked here are a verified first batch, not a complete audit of all 126 qualification codes.
- A code's presence in the 2027 admissions list establishes listing in that snapshot, not by itself that every historical module in its curriculum remains current.
- Where a curriculum page is legacy-hosted, inaccessible, or not stream-specific, the relationship remains unverified.
- No production data, website, Supabase tables, Drive files or module master rows have been changed. All outputs remain on `audit/unisa-undergraduate-catalogue-2027`.
