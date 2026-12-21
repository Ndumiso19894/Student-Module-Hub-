# Module-to-qualification mapping — initial candidate pass

Baseline: `official_undergraduate_qualifications_2027.csv` on this audit branch only. Historical catalogue comparison is not used.

## Results

- Qualification listing rows: 448
- Unique qualification codes: 126
- Existing module master rows reviewed: 921
- Provisional module–qualification relationships: 576
- Unique modules with at least one candidate: 556
- Unique qualifications with candidate links: 13
- Modules without a candidate link: 365
- Candidate links with a module-college / qualification-college mismatch: 138

## Method and safeguards

Candidates were created only when an existing module-to-source-key record points to a source registry entry typed `qualification_page`, and the qualification code extracted from that source URL exists in the new 2027 catalogue. Links were deduplicated by module code + qualification code. Where one qualification code has multiple streams, all listed stream codes are retained; no individual stream is selected automatically.

**These are not approved mappings.** Every row is marked provisional. Each relationship still needs its official qualification curriculum page checked for the exact module code, and stream-specific rules must be verified. College mismatches are explicitly flagged for review. The underlying module master, catalogue, production database and website were not changed.

## Files

- `module_qualification_candidates_2027.csv`: source-key-based candidate relationships.
- `module_qualification_unmatched_2027.csv`: modules for which no candidate relationship could be safely derived from the available qualification-page source keys.

## Next validation pass

1. Fetch official curriculum pages for each candidate qualification code.
2. Confirm exact module codes and stream combinations against the page contents.
3. Reject unrelated or stale source-key links, including college mismatches unless the official curriculum supports them.
4. Investigate unmatched modules using their official subject pages and curriculum sources.
5. Keep accepted mappings separate from candidates until independently confirmed.
