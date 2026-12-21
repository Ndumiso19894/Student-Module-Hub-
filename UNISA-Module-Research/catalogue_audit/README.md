# Official UNISA undergraduate qualifications snapshot

- Snapshot date: 21 December 2026.
- Source: official UNISA 2027 All Qualifications listing, filtered by each of the seven undergraduate colleges.
- Raw extracted entries: 448.
- Scope-reviewed undergraduate entries: 411.
- Postgraduate entries to retain separately: 37.
- Duplicate composite rows: 0.
- Distinct undergraduate qualification codes: 124.

## Important finding

The official browse listing places 36 Postgraduate Certificate in Education streams (code 90148) under “Advanced Certificates” and one Postgraduate Diploma (code 90196) under “Advanced Diploma”. These are postgraduate qualifications and must not be included in undergraduate module mapping.

The College of Education therefore has 42 undergraduate entries in this snapshot, not 79. The other six college counts are unchanged.

## Files

- [Raw 448-entry extraction](official_undergraduate_qualifications_2027.csv)
- [Scope-reviewed CSV — 411 undergraduate entries plus 37 postgraduate exclusions](official_qualifications_2027_scope-reviewed.csv)
- [Distinct-code lifecycle status register — 124 codes](qualification_lifecycle_status_2027.csv)
- [Confirmed Education phase-out register](confirmed_phaseout_register_2027.csv)
- [Initial provisional module mapping candidates](module_qualification_candidates_2027.csv)
- [Verified curriculum mappings — first batch](verified_curriculum_mappings_2027.csv)
- [Corrected triage of all 365 unmatched module rows](module_unmatched_triage_2027.csv)
- [Module mapping and verification report](MODULE_MAPPING_REPORT_2027.md)
- [Full qualification catalogue audit report](AUDIT_REPORT_2027.md)

## CSV fields and interpretation

The raw file preserves the section heading shown on UNISA's browse page. The scope-reviewed file corrects the qualification type using the displayed qualification name and adds an explicit scope classification and audit note. Shared qualification codes with distinct stream codes are retained as separate entries.

“Open” is an admissions marker, not a lifecycle status. “Not marked Open” does not mean discontinued or phasing out. The detailed lifecycle-status audit is conservative: presence in the 2027 listing is recorded, but this alone does not establish that every historical module in a qualification remains current.

The module mapping work is being checked against official curriculum pages. Subject-page membership, shared module prefixes and college labels are not enough to establish a qualification relationship. Stream-specific modules must be matched to the exact stream curriculum.

No production data, website, Drive folder or student documents were changed.

Official source: https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/Qualifications/All-qualifications
