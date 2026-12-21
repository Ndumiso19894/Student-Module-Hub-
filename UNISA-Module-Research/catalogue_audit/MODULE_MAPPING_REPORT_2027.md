# Module-to-qualification mapping — verification checkpoint

Baseline: the new 2027 undergraduate catalogue on this audit branch only. The older catalogue is not used.

## Correction to the initial unmatched report

The initial report classified 129 rows as having qualification source keys pointing to codes absent from the 2027 catalogue. That conclusion was incorrect. The earlier resolver failed to resolve some source keys against the new catalogue. Examples 98200, 98202, 98220, 98221, 98223, 98230, 98308, 98310, 98316 and 98681 are present in the new 2027 catalogue. They must not be excluded as absent or discontinued.

The initial unmatched file contained 365 rows. All 365 are preserved in the triage register, with the original reason retained for traceability and corrected classifications added as official curriculum checks progress.

## Official curriculum pages verified

Sixty-one official UNISA curriculum pages/stream pages have now been checked. Only exact module links in official curriculum tables are counted; codes appearing only in prerequisite, co-requisite or replacement notes are excluded. Module links were compared against the 921-row module master.

- Verified qualification-module relationships in register: 1,657
- Unique module codes verified: 743
- The register retains separate rows for shared modules and stream-specific curricula.
- For qualification 98230, the five separate streams (FAC, AUI, TAX, MA1 and CT1) are kept distinct.
- For qualification 90104, CAT, HST, TEC, AGM, LAN, MNT, MLS and MSS checked streams are kept distinct.
- For qualification 98801, MCS, MAP, CAP and STP checked streams are kept distinct. The AMP stream still needs its own page check.
- For qualification 99311, HAR, ANA, ARA, ESE and MCS stream curriculum pages have been checked; these do not verify all 99311 streams.
- Current curriculum pages may include new modules not yet in the existing 921-row master; such modules are not fabricated or added to the master by this mapping pass.

## Corrected triage of all 365 previously unmatched rows

- EDUCATION_PHASEOUT_MODULE_CANDIDATE — historical mapping review: 8
- CURRICULUM_VERIFIED — exact module code found in official curriculum: 263
- UNDERGRADUATE_OR_CERTIFICATE_CURRICULUM_PENDING — no exact current curriculum match: 35
- UNVERIFIED_STATIC_MIRROR — no current official curriculum evidence: 12
- POSTGRADUATE_MODULE_TYPE — outside undergraduate mapping: 28
- POSTGRADUATE_OR_DOCTORAL_SOURCE — outside undergraduate mapping: 14
- LEGACY_ARCHIVE — no current curriculum match: 2
- NQF8_UNCLASSIFIED — qualification type needs confirmation: 1
- TRANSITION_EQUIVALENCE_VERIFIED — historical credit only: 2

The remaining rows without an exact current curriculum match are no longer treated as one undifferentiated group. The triage file adds the module master qualification type, NQF level and offering status, then separates postgraduate, static-mirror, legacy, phase-out candidates and remaining undergraduate/certificate review cases.

## Education phase-out modules

The College of Education confirms that Advanced Diploma Computer Integrated Education (90165), Advanced Diploma in Intermediate Phase Natural Science and Technology Education (90162), and Advanced Diploma in Senior Phase Natural Science Education (90166) had their final year of offering in 2026. These are historical/teach-out qualifications, not active 2027 admissions qualifications.

- ADC3701 is explicitly listed in the 90165 curriculum.
- ADS3701 and ADS3705 are explicitly listed in the 90166 curriculum.
- ADD3701–ADD3705 are Advanced Diploma modules with matching Intermediate Phase Natural Science and Technology subject descriptions. They are candidates for 90162, but the direct 90162 curriculum page has not been independently verified. They remain candidate-only, not confirmed mappings.

See [Education phase-out module candidate register](education_phaseout_module_candidates_2027.csv).

## Additional findings from current curriculum pages

- The current Bachelor of Information Science (90188) curriculum lists replacement modules INS1511–INS1516, INS2611–INS2619 and INS3711–INS3719. Older module codes INS2602, INS3703 and INS3705 appear in transition equivalences, not as current curriculum links. These are recorded separately as historical credit equivalences.
- The current Bachelor of Consumer Science Hospitality Management (98005 - HOM) curriculum includes HPM2602, HPM2603, HPM2604, HPS2601 and related hospitality modules. These have now been linked to that qualification despite older module-master status labels.
- The current Bachelor of Arts in Communication Studies (90186) uses the newer COM1511/COM2611/COM3711 series. Older COM1501/COM2601–COM2604 subject-list records are not automatically interchangeable.
- The current Bachelor of Arts in Ministry & Communication Studies (99311 - MCS) uses MNY and newer COM module codes; old CMM module codes are not assumed equivalent.
- The current BCom Economics (98305) curriculum has compulsory ECS3708, ECS3709 and ECS3711; the 2027 curriculum also changes module placements and replacements.
- The BSc Physics streams (98801 MAP, CAP and STP) include PHY1506, PHY1604, PHY2601/2602/2606 and PHY3702/3703/3707/3708/3709. PHY2604 is now verified in the 98801 AMP stream; PHY1502 is not listed in the 98801 physics streams checked and remains unassigned.
- BEd 90104 CAT, HST and TEC curricula explicitly include TMS3706, TMS3733, TMS3705, TMS3710 and HPS3703 where shown in the respective stream tables. A co-requisite mention alone was not counted as a module assignment.
- The current BCom in Industrial and Organisational Psychology (98308) curriculum includes IOP3707; it is now mapped to that qualification.
- CRI2601 is in the current Diploma in Policing (98220) curriculum. The qualification page also lists official phased-out module replacements, now recorded separately.
- BA 99311 Ancient History streams HAR, ANA and ARA include CLS3701 and CLS3706; the ESE stream includes ENG3705. These are now mapped to the relevant streams.

## Remaining verification work

The undergraduate/certificate-scope records still awaiting a curriculum match need further official-page searches. The Diploma in Nature Conservation (98024 - NCO) curriculum verifies ANS1501, ANS2601 and ANS3701; the 90082 Animal Science stream verifies ASA1501. These mappings are now included. The Higher Certificate in Education (90093) FIP, SMS and SPF streams were checked: IED1501 is listed in all three, and TEC1501 is listed in SPF. PHY1509 is not listed in these three current streams and remains unresolved. The 8 Education Advanced Diploma phase-out candidates need their historical qualification links recorded separately. Postgraduate, static-mirror and legacy records must not be forced into the current undergraduate mapping.

- Complete checks of the remaining 99311 streams, including other Ancient History, English, Communication Studies, Ministry and Linguistics combinations.
- Complete remaining BEd 90104 streams and the 98801 AMP stream.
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
