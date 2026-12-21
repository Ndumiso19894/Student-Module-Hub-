# UNISA undergraduate catalogue audit — 2027

**Audit date:** 21 December 2026  
**Repository branch:** `audit/unisa-undergraduate-catalogue-2027`  
**Scope:** completeness of the seven undergraduate college listings, entry-level classification, qualification codes and streams.  
**Production impact:** none. No production database, website, Drive folder or student documents were changed.

## Executive result

The official UNISA qualification browse page exposes seven undergraduate college groupings. All seven college-filtered listings were extracted. The full source snapshot contains 460 rows. After excluding 37 postgraduate entries, the undergraduate catalogue contains 423 rows across 124 distinct qualification codes. The per-college counts reconcile as follows:

| College | Listed entries | Undergraduate entries after scope review |
|---|---:|---:|
| College of Accounting Sciences | 12 | 12 |
| College of Agriculture and Environmental Sciences | 37 | 37 |
| College of Economic and Management Sciences | 37 | 37 |
| College of Education | 91 | 54 |
| College of Human Sciences | 235 | 235 |
| College of Law | 12 | 12 |
| College of Science, Engineering and Technology | 36 | 36 |
| **Total** | **460** | **423** |

The 460 rows contain 126 distinct five-digit qualification codes. After excluding 37 postgraduate entries (90148 streams and 90196), the undergraduate subset contains 423 college/qualification/stream rows and 124 distinct qualification codes. Multiple streams legitimately share one qualification code; the 411 rows must not be collapsed to 124 rows.

## Confirmed scope/classification discrepancy

The 2027 official All Qualifications page places postgraduate entries inside sections labelled “Advanced Certificates” and “Advanced Diploma”. The displayed title itself reveals that these are postgraduate qualifications. A separate UNISA registration catalogue also explicitly classifies PGCE streams under “Postgraduate Certificates”.

The corrected source snapshot contains:
- 36 streams of Postgraduate Certificate in Education, qualification code 90148.
- 1 Postgraduate Diploma in Adult and Community Education and Training, qualification code 90196.

These 37 entries are retained in a separate postgraduate register and excluded from undergraduate module-to-qualification mapping. The corrected College of Education undergraduate count is 54.

Detail-page evidence:
- PGCE 90148 / ENS is explicitly marked “Closed”, is NQF level 7, and requires an appropriate accredited bachelor's degree. This confirms its postgraduate status. The status of that one stream must not automatically be generalized to every stream without checking each detail page.
- Postgraduate Diploma 90196 is NQF level 8 and is marked “Open”. It is also postgraduate and must be excluded from undergraduate mapping.

## Completeness and accuracy findings

1. **College coverage:** all seven college filters returned the expected entry totals in the snapshot.
2. **Duplicate rows:** no duplicate composite rows were found when keyed by college + qualification code + stream code + displayed name.
3. **Streams:** shared codes are legitimate and must be retained at stream level. The undergraduate subset has 124 distinct qualification codes across 411 entries.
4. **Qualification naming:** the CSV preserves the names displayed by UNISA. Some names include stream/specialisation text and should not be shortened during the audit.
5. **Status:** an “Open” marker is an admissions indicator, not proof that a qualification is active/current in the academic catalogue. “Not marked Open” is not equivalent to closed, discontinued or phasing out. Qualification lifecycle status remains unresolved unless supported by the qualification detail page or an official phase-out notice.
6. **Legacy comparison:** the previously mentioned CSV was not available in the repository or accessible file library during this audit. Therefore no row-by-row comparison against that historical CSV has been claimed. A legacy myUnisa registration listing also shows a different PGCE stream set from the current browse-page extraction; the current 2027 college-filtered listing was retained as the primary source and the discrepancy is flagged for follow-up rather than silently reconciled.
7. **Non-undergraduate colleges:** UNISA's 2026 Student Rules identify the Graduate School of Business Leadership and College of Graduate Studies in addition to the seven undergraduate college groupings; the rules state that qualifications are not awarded in the College of Graduate Studies. The current undergraduate browse page itself exposes the seven college groupings audited here.

## Files

- `official_2027_all_qualification_listings_snapshot.csv`: complete 460-row source snapshot.
- `official_undergraduate_qualifications_2027.csv`: corrected 423-row undergraduate-only catalogue.
- `official_qualifications_2027_scope-reviewed.csv`: all 460 rows with undergraduate/postgraduate scope flags.
- `postgraduate_out_of_scope_register_2027.csv`: 37 excluded postgraduate entries.
- `curriculum_page_coverage_2027.csv`: one coverage row for every undergraduate qualification/stream entry.
- This report: audit findings and unresolved status items.

## Decision

Use only the 423 entries marked `UNDERGRADUATE — INCLUDE` in the scope-reviewed CSV. Keep the 37 postgraduate entries separately. The user has elected to proceed with this newly created catalogue rather than compare it with the older CSV. The mapping audit is continuing on this isolated branch; it is not approved for production until the remaining curriculum and lifecycle checks are completed.

## Official sources

- UNISA qualifications finder: https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/Qualifications
- UNISA all qualifications listing: https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/Qualifications/All-qualifications
- College of Education listing: https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/Qualifications/All-qualifications?cw_college=EDUCATION
- PGCE detail example (90148-ENS): https://unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/Qualifications/All-qualifications/Postgraduate-Certificate-in-Education-in-Senior-Phase-and-Further-Education-and-Training-Teaching-English-and-Social-Sciences-%2890148-%E2%80%93-ENS%29
- Postgraduate Diploma detail (90196): https://unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/Qualifications/All-qualifications/Postgraduate-Diploma-in-Adult-and-Community-Education-and-Training-%2890196%29
- UNISA Student Rules 2026: https://www.unisa.ac.za/static/myunisa/Content/Learner%20support%20%26%20regions/Documents/Unisa%20Student%20Rules_2026.pdf


## Lifecycle-status checks completed so far

A distinct-code status register has been generated for all 124 undergraduate qualification codes in the 2027 listing. Each is currently recorded as **listed in the 2027 admissions catalogue; lifecycle status not independently confirmed**. This is intentionally conservative: listing presence supports inclusion in the current admissions snapshot, but does not prove that every stream is fully active, accredited for every intake, or free of teach-out restrictions.

Official UNISA College of Education FAQ evidence confirms four qualifications are phasing out:
| Code | Qualification | Final year of offering | Scope treatment |
|---|---|---:|---|
| 90165 | Advanced Diploma Computer Integrated Education | 2026 | Not present in the 2027 undergraduate listing; retain in a phase-out/archive register |
| 90162 | Advanced Diploma in Intermediate Phase Natural Science and Technology Education | 2026 | Not present in the 2027 undergraduate listing; retain in a phase-out/archive register |
| 90166 | Advanced Diploma in Senior Phase Natural Science Education | 2026 | Not present in the 2027 undergraduate listing; retain in a phase-out/archive register |
| 90174 | Postgraduate Diploma Life Orientation | 2027 | Postgraduate; exclude from undergraduate mapping and retain in the postgraduate phase-out register |

The Education FAQ also instructs affected students to complete outstanding prerequisite and qualification modules before the final year of offering. These codes should not be silently added to the current undergraduate catalogue, but they should remain searchable as historical/teach-out qualifications for students who may still have outstanding modules.

The 2026 College of Agriculture and Environmental Sciences and College of Science, Engineering and Technology transitional-arrangement PDFs were checked. They document module-code replacements and curriculum transition rules for listed qualifications; they do **not** by themselves establish that the qualification is being phased out. For example, the CAES document includes transition rows for current listing entries such as 90098, 98366, 90112, 98005, 98053, 98055 and 98052. The CSET document includes curriculum transition information for 90156, 90153, 90136 and 90138. These should be tracked as curriculum-transition flags, not automatically marked as qualification phase-outs.

Sources:
- Education FAQ: https://www.unisa.ac.za/sites/corporate/default/Colleges/Education/Frequently-asked-questions
- UNISA transitional-arrangements index: https://w2.unisa.ac.za/CW/SITES/CORPORAT/DEFAULT/REGISTER/UNDERGRA/FIND_YOU/TRANSITI.HTM
- CAES 2026 transitional arrangements: https://w2.unisa.ac.za/CW/STATIC/CORPORAT/CONTENT/REGISTER/DOCUMENT/UNISA_CA.PDF
- CSET 2026 transitional arrangements: https://w2.unisa.ac.za/CW/STATIC/CORPORAT/CONTENT/REGISTER/DOCUMENT/UNISA_CS.PDF

## Remaining blockers to full approval

- **Detail-page verification not exhaustive:** all 124 undergraduate qualification codes are in the lifecycle register, but not all qualification detail pages have been individually checked for admission intake and teach-out status.
- **Detail-page verification not exhaustive:** 124 distinct undergraduate codes are in the status register, but not all 124 qualification detail pages have yet been individually verified for accreditation, admission intake, and teach-out status. The three undergraduate Education phase-outs above are positively evidenced; other qualifications remain unclassified rather than being assumed current or discontinued.
- **Full cross-college phase-out evidence:** the available official transitional PDFs are curriculum/module transition tables for CAES and CSET, not exhaustive qualification-level phase-out lists. Current detail-page and college notices are still required for the other colleges.

Therefore this is a substantial audit update, but **the catalogue is not yet approved for module-to-qualification mapping**. Continue to hold mapping until the historical CSV comparison and full lifecycle-status review are complete.


## Newly detected 90104 stream completeness issue

A fresh check of the current UNISA Education college-filtered qualifications listing surfaced 12 additional 90104 streams that were not present in the first 448-row CSV extraction: ALN, BLO, GLO, GEB, HSE, LEC, LLO, LAB, LOB, LGE, LLS and LSG. These have now been added as separate stream rows with a pending detail-page lifecycle flag. This correction is included in the 460-row source snapshot and increases the Education undergraduate stream set. This is an important correction: the first extraction was incomplete at stream level for qualification 90104, so the 448-row figure must not be treated as final.

The same current listing includes AGL. Earlier detail/curriculum evidence suggested a teach-out-only status for AGL, so its status has been downgraded to unresolved pending direct detail-page reconciliation. Do not treat AGL as confirmed teach-out or current/open until the conflicting sources are resolved.

Source: [UNISA Education college-filtered qualifications listing](https://www.unisa.ac.za/sites/myunisa/default/Register/Undergraduate-%26-honours-qualifications/Find-your-qualification-%26-choose-your-modules/All-qualifications?college=EDUCATION).