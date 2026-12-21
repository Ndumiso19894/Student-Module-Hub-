# Module-to-qualification mapping — verification checkpoint

Baseline: the new 2027 undergraduate catalogue on this audit branch only. The older catalogue is not used.

## Correction to the initial unmatched report

The initial report classified 129 rows as having qualification source keys pointing to codes absent from the 2027 catalogue. That conclusion was incorrect. The earlier resolver failed to resolve some source keys against the new catalogue. Examples 98200, 98202, 98221, 98223, 98230, 98310, 98316 and 98681 are present in the new 2027 catalogue. They must not be excluded as absent or discontinued.

The initial unmatched file contained 365 rows. All 365 are preserved in the triage register, with the original reason retained for traceability and corrected classifications added as official curriculum checks progress.

## Official curriculum pages verified

Forty-four official UNISA curriculum pages/stream pages have now been checked. The mapping register counts only exact module links in official curriculum tables; codes appearing only in prerequisite, co-requisite or replacement notes are excluded. Module links were compared against the 921-row module master.

- Verified qualification-module relationships in register: 1440
- Unique module codes verified: 689
- The register retains separate rows for shared modules and stream-specific curricula.
- For qualification 98230, the five separate streams (FAC, AUI, TAX, MA1 and CT1) are kept distinct.
- Current curriculum pages may include new modules not yet in the existing 921-row master; such modules are not fabricated or added to the master by this mapping pass.

## Corrected triage of all 365 previously unmatched rows

- SUBJECT_OR_INDEX_SOURCE_ONLY — qualification not established: 108
- CURRICULUM_VERIFIED — exact module code found in official curriculum: 243
- POSTGRADUATE_OR_DOCTORAL_SOURCE — outside undergraduate mapping: 14

The triage register records source type, source qualification code, whether that code appears in the new 2027 catalogue, and the next review action. It corrects the earlier resolver's false “code absent” classification for current qualification codes.

The remaining code-98051 source record is not found in the 2027 snapshot. Its absence is not by itself proof of discontinuation; lifecycle/teach-out verification is still required.

## Additional findings from current curriculum pages

- The current Bachelor of Information Science (90188) curriculum lists replacement modules INS1511–INS1516, INS2611–INS2619 and INS3711–INS3719. Older module codes INS3703 and INS3705 appear in transition equivalences, not as current curriculum links. Do not treat those old codes as current assignments.
- The current Bachelor of Consumer Science Hospitality Management (98005 - HOM) curriculum includes HPM2602, HPM2603, HPM2604, HPS2601 and related hospitality modules. These have now been linked to that qualification despite older module-master status labels.
- The current Bachelor of Arts in Communication Studies (90186) uses the newer COM1511/COM2611/COM3711 series. Older COM1501/COM2601–COM2604 subject-list records are not automatically interchangeable.
- The current Bachelor of Arts in Ministry & Communication Studies (99311 - MCS) uses MNY and newer COM module codes; old CMM module codes are not assumed equivalent.
- The current BCom Economics (98305) curriculum has compulsory ECS3708, ECS3709 and ECS3711; the 2027 curriculum also changes module placements and replacements.

## Remaining verification work

- The 44 checked curricula are not a complete audit of all 124 undergraduate qualification codes or all streams.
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
