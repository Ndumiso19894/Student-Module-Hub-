# Module-to-qualification verification — 2027 catalogue

## Corrected baseline

The new 2027 catalogue contains **448 listing rows and 126 unique qualification codes**. The first mapping pass was too restrictive: it only extracted qualification codes from source URLs and missed codes that were recorded in the source registry's qualification-page names. The corrected pass reads both the source name and URL.

- Module master records reviewed: 921
- Provisional source-key candidate relationships: 690
- Unique modules with at least one candidate: 667
- Modules with no qualifying source-key match in the existing research registry: 254
- Candidate relationships with module-college label mismatch: 165

The 254-row no-source-key list is **not a final unmatched-module verdict**. Official curriculum pages were searched and scraped independently; many of these modules appear in current qualification curricula and have now been identified. The list records only the gap in the pre-existing source-key registry.

## Official curriculum verification completed

Current official myUnisa curriculum pages were scraped for 45 qualification/stream pages, including agriculture, animal welfare, social work, criminology, forensic science, psychology, business administration, development studies, accounting, horticulture, hospitality, information science, industrial and organisational psychology, education streams, engineering, theology, security management, physical sciences and selected BA 99311 streams.

The 30 pages processed in the three detailed comparison batches produced **199 module–qualification matches** against the 254-module no-source-key queue before cross-page deduplication. Additional selected BA stream pages were also examined. Examples of newly verified matches include:

- Agriculture: AES4702 → 98027; AME1501, AME2601, AME2603, AME2605, AME2701, AME2703, AME3702 and AME3703 → 90082 streams; PTP3701 and PTP3702 → 90097.
- Animal welfare and social work: ANB1501 and AWD1501 → 90098; BSW1501–1503, BSW2601–2605 and later BSW modules → 90088.
- Criminology and policing: CMY modules appear in 98681, 90002, 90180 and 98316 curricula, depending on the exact module and level.
- Business and commerce: FAC1501 appears in 98225 and 98202; IOP modules appear in 98308, 98316 and 99301; several COM modules appear in selected 99311 streams.
- Horticulture and hospitality: HOR/PMS/LDS modules appear in 98025; HPM/HPS modules appear in 98005 and the 90104 HST stream.
- Theology: THE1501–1503, THE2601–2604 and THE3701–3705 appear in 90160.
- Security: SEP3711–3713 appear in 98235.
- Education and engineering: SCN1501 appears in 90138; PHY1509 in 90101; TMS3733 in 90104 HST.

## Critical safeguards and remaining work

1. A source-key candidate is not an approved mapping. The source keys were not consistently qualification-specific; 138 candidates have college-label mismatches and need review.
2. Qualification code alone is insufficient where a code has multiple streams. The BA 99311 listing has 216 stream rows; selected streams were scraped, but this is not yet a complete stream-by-stream audit.
3. Some official module pages identify postgraduate, honours, doctoral or short-learning-programme modules. These must not be assigned to undergraduate qualifications. Examples include honours/PGDip/doctoral codes in the HAI/HAPL/HR/TF/SEP480x families, plus short-course code SCIAM01.
4. Some modules are explicitly replaced or repeat-student-only, including COM1502, COM2601–COM2604 in the relevant qualification transition notices. These need lifecycle labels rather than active curriculum placement.
5. The 254 no-source-key modules still require a consolidated, deduplicated mapping table from the curriculum pages. Modules not found in the selected page set remain unresolved, not presumed unrelated.
6. The current Firecrawl connected-app credit allowance has been exhausted. No more Firecrawl requests should be made until the allowance resets or the user adds credits. Existing results are retained; this does not affect GitHub access.

No production data, website, module master, or original catalogue was modified. All outputs remain on this audit branch.
