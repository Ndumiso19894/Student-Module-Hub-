# Official UNISA undergraduate qualifications snapshot

- Snapshot date: 21 December 2026.
- Source: official UNISA 2027 All Qualifications listing, filtered by each of the seven undergraduate colleges.
- Full official listing snapshot: 460 rows.
- Correct undergraduate catalogue: 423 rows.
- Postgraduate entries retained separately: 37.
- Distinct undergraduate qualification codes: 124.
- Duplicate composite rows: 0.
- Distinct undergraduate qualification codes: 124.

## Important finding

The official browse listing places 36 Postgraduate Certificate in Education streams (code 90148) under “Advanced Certificates” and one Postgraduate Diploma (code 90196) under “Advanced Diploma”. These 37 entries are postgraduate qualifications and must not be included in undergraduate module mapping. The corrected 2027 undergraduate snapshot contains 423 rows across 124 distinct qualification codes.

## Files

- [Full 460-row source listing snapshot](official_2027_all_qualification_listings_snapshot.csv)
- [Corrected undergraduate catalogue — 423 entries](official_undergraduate_qualifications_2027.csv)
- [Scope-reviewed 460-row catalogue](official_qualifications_2027_scope-reviewed.csv)
- [37 postgraduate out-of-scope entries](postgraduate_out_of_scope_register_2027.csv)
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

The module mapping work is being checked against official curriculum pages. The [curriculum page coverage inventory](curriculum_page_coverage_2027.csv) tracks every undergraduate qualification/stream entry, including entries whose official detail pages still need verification. Subject-page membership, shared module prefixes and college labels are not enough to establish a qualification relationship. Stream-specific modules must be matched to the exact stream curriculum.

No production data, website, Drive folder or student documents were changed.

Official source: https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/Qualifications/All-qualifications
