# Module-to-qualification mapping — verification checkpoint

Baseline: the new 2027 undergraduate catalogue on this audit branch only. The older catalogue is not used.

## Correction to the initial unmatched report

The initial report classified 129 rows as having qualification source keys pointing to codes absent from the 2027 catalogue. That conclusion was incorrect. The earlier resolver failed to resolve some source keys against the new catalogue. Examples 98200, 98202, 98221, 98223, 98230, 98310, 98316 and 98681 are present in the new 2027 catalogue. They must not be excluded as absent or discontinued.

The initial unmatched file contained 365 rows. All 365 are preserved in the triage register, with the original reason retained for traceability and corrected classifications added as official curriculum checks progress.

## Official curriculum pages verified

Thirty-seven official UNISA myUnisa curriculum pages have now been checked. Only module links in the actual curriculum table were counted; codes mentioned only in prerequisites, co-requisites or replacement notes were excluded. Extracted curriculum links were compared against the 921-row module master.

- Verified qualification-module relationships in register: 1325
- Unique module codes verified: 670
- Verified pages cover 37 qualification/stream curricula. Stream-specific pages are kept distinct; a module is not assigned to a stream based only on its shared qualification code.
- A module may appear in more than one curriculum. Each qualification relationship is retained separately.

## Corrected triage of all 365 previously unmatched rows

- SUBJECT_OR_INDEX_SOURCE_ONLY — qualification not established: 120
- CURRICULUM_VERIFIED — exact module code found in official curriculum: 230
- POSTGRADUATE_OR_DOCTORAL_SOURCE — outside undergraduate mapping: 14
- LEGACY_QUALIFICATION_NOT_IN_2027_SNAPSHOT — lifecycle review: 1

The triage register records source type, source qualification code, whether that code appears in the new 2027 catalogue, and the next review action. It corrects the earlier resolver's false “code absent” classification for current qualification codes.

The remaining code-98051 source record is not found in the 2027 snapshot. Its absence is not by itself proof of discontinuation; lifecycle/teach-out verification is still required.

## Remaining verification work

- The 37 checked curricula are not a complete audit of all 124 undergraduate qualification codes or all streams.
- Subject/index-only rows still require module-by-module searching across current official qualification curriculum pages. A subject-page listing does not prove a qualification relationship.
- Master's/doctoral source rows must remain outside undergraduate mapping.
- Legacy qualification codes need lifecycle/teach-out review.
- No candidate relationship is accepted solely from a module prefix, source key, or subject area.

## Files

- [Verified curriculum mappings](verified_curriculum_mappings_2027.csv)
- [Corrected triage of all unmatched modules](module_unmatched_triage_2027.csv)
- [Original provisional candidate mappings](module_qualification_candidates_2027.csv)
- [Original unmatched list](module_qualification_unmatched_2027.csv)

No production data, website, Supabase tables, Drive files or module master rows have been changed. All outputs remain on `audit/unisa-undergraduate-catalogue-2027`.
