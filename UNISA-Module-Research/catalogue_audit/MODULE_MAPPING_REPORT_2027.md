# Module-to-qualification mapping — verification checkpoint

Baseline: the new 2027 undergraduate catalogue on this audit branch only. The older catalogue is not used.

## Correction to the initial unmatched report

The initial report classified 129 rows as having qualification source keys pointing to codes absent from the 2027 catalogue. That conclusion was incorrect. The earlier resolver failed to resolve some source keys against the new catalogue. Examples 98200, 98202, 98220, 98221, 98223, 98230, 98308, 98310, 98316 and 98681 are present in the new 2027 catalogue. They must not be excluded as absent or discontinued.

The initial unmatched file contained 365 rows. All 365 are preserved in the triage register, with the original reason retained for traceability and corrected classifications added as official curriculum checks progress.

## Official curriculum pages verified

Seventy official UNISA curriculum pages/stream pages have now been checked. Only exact module links in official curriculum tables are counted; codes appearing only in prerequisite, co-requisite or replacement notes are excluded. Module links were compared against the 921-row module master.

- Verified qualification-module relationships in register: 1,668
- Unique module codes verified: 745
- The register retains separate rows for shared modules and stream-specific curricula.
- For qualification 98230, the five separate streams (FAC, AUI, TAX, MA1 and CT1) are kept distinct.
- For qualification 90104, CAT, HST, TEC, AGM, LAN, MNT, MLS and MSS checked streams are kept distinct.
- For qualification 98801, MCS, MAP, CAP, STP and AMP checked streams are kept distinct.
- For qualification 99311, HAR, ANA, ARA, ESE and MCS stream curriculum pages have been checked; these do not verify all 99311 streams.
- Current curriculum pages may include new modules not yet in the existing 921-row module master; such modules are not fabricated or added to the master by this mapping pass.

## Corrected triage of all 365 previously unmatched rows

- EDUCATION_PHASEOUT_MODULE_CANDIDATE — historical mapping review: 8
- CURRICULUM_VERIFIED — exact module code found in official curriculum: 265
- UNDERGRADUATE_OR_CERTIFICATE_CURRICULUM_PENDING — no exact current curriculum match: 18
- UNVERIFIED_STATIC_MIRROR — no current official curriculum evidence: 12
- POSTGRADUATE_MODULE_TYPE — outside undergraduate mapping: 33
- TRANSITION_EQUIVALENCE_VERIFIED — historical credit only: 13
- POSTGRADUATE_OR_DOCTORAL_SOURCE — outside undergraduate mapping: 14
- LEGACY_ARCHIVE — no current curriculum match: 2

Current curriculum links and historical transition equivalences are kept separate. An official transition statement does not make an older module code a current module; it only records the credit relationship within the named qualification.

## Official module transition findings

- Bachelor of Theology (90160) confirms historical CMM-to-current-module equivalences, including CMM1501 → THE1502, CMM2601 → MNY2605, and CMM3701/3703/3704 → MNY3701/3703/3702.
- Bachelor of Business Administration (98316) lists the COM1501/1502 and COM2601–2604 replacement series. These old codes are recorded as historical credit, not current curriculum modules.
- BA Community Development (98618) confirms COM1501 → COM1511, COM1502 → COM1512 and COM2603 → COM2613.
- BA Political Leadership and Citizenship (99304) confirms COM1502 → COM1514.
- BA International Relations (99302) confirms COM2602 → COM2613.
- Bachelor of Information Science (90188) records INS2602, INS3703 and INS3705 as transition equivalences, not current curriculum links.

## Additional findings from current curriculum pages

- The current Bachelor of Information Science (90188) curriculum lists replacement modules INS1511–INS1516, INS2611–INS2619 and INS3711–INS3719. Older module codes INS2602, INS3703 and INS3705 appear in transition equivalences, not as current curriculum links.
- The current Bachelor of Consumer Science Hospitality Management (98005 - HOM) curriculum includes HPM2602, HPM2603, HPM2604, HPS2601 and related hospitality modules. These have now been linked to that qualification despite older module-master status labels.
- The current Bachelor of Arts in Communication Studies (90186) uses the newer COM1511/COM2611/COM3711 series. COM3704 is separately confirmed as an elective in six 99311 BA streams and BA Psychology 90180. Older COM1501/COM2601–COM2604 subject-list records are not automatically interchangeable outside the explicit qualification-specific transition records.
- The current Bachelor of Arts in Ministry & Communication Studies (99311 - MCS) uses MNY and newer COM module codes; old CMM module codes are not assumed equivalent except where a current qualification page explicitly provides a transition.
- The current BCom Economics (98305) curriculum has compulsory ECS3708, ECS3709 and ECS3711; the 2027 curriculum also changes module placements and replacements.
- The BSc Physics streams (98801 MAP, CAP, STP and AMP) include PHY2604 in AMP. PHY1502 is not listed in the physics streams checked and remains unassigned.
- BEd 90104 CAT, HST and TEC curricula explicitly include TMS3706, TMS3733, TMS3705, TMS3710 and HPS3703 where shown in the respective stream tables. A co-requisite mention alone was not counted as a module assignment.
- The current BCom in Industrial and Organisational Psychology (98308) curriculum includes IOP3707; it is now mapped to that qualification.
- CRI2601 is in the current Diploma in Policing (98220) curriculum. The qualification page also lists official phased-out module replacements, now recorded separately.
- BA 99311 Ancient History streams HAR, ANA and ARA include CLS3701 and CLS3706; the ESE stream includes ENG3705. These are now mapped to the relevant streams.
- Diploma in Nature Conservation (98024 - NCO) verifies ANS1501, ANS2601 and ANS3701; the 90082 Animal Science stream verifies ASA1501.
- Higher Certificate in Education (90093) FIP, SMS and SPF streams list IED1501; SPF also lists TEC1501.

## Remaining verification work

The remaining current-scope modules are listed individually in the triage file. They are not assigned by subject similarity or module prefix. The 8 Education Advanced Diploma phase-out candidates are separated from active 2027 mappings.

- Complete checks of the remaining 99311 streams, including other Ancient History, English, Communication Studies, Ministry and Linguistics combinations.
- Complete remaining BEd 90104 streams.
- Investigate current/legacy Agriculture, Animal Science, Horticulture, Engineering, Classical/Ancient History and Education modules.
- Keep Honours, postgraduate diplomas and doctoral modules outside the undergraduate mapping.
- Keep static mirror and legacy archive rows unassigned until current official evidence is found.
- No candidate relationship is accepted solely from a module prefix, source key, or subject area.

## Files

- [Verified curriculum mappings](verified_curriculum_mappings_2027.csv)
- [Corrected triage of all unmatched modules](module_unmatched_triage_2027.csv)
- [Official transitional module equivalences](official_module_equivalences_2027.csv)
- [Education phase-out module candidates](education_phaseout_module_candidates_2027.csv)
- [Original provisional candidate mappings](module_qualification_candidates_2027.csv)
- [Original unmatched list](module_qualification_unmatched_2027.csv)

No production data, website, Supabase tables, Drive files or module master rows have been changed. All outputs remain on `audit/unisa-undergraduate-catalogue-2027`.
