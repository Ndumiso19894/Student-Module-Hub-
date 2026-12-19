import os
os.environ.setdefault("SUPABASE_URL","https://example.supabase.co")
os.environ.setdefault("SUPABASE_SERVICE_ROLE_KEY","test-key")
from mega_pdf_content_renamer_v2 import classify, extract_exam_session, safe_text

cases = [
    ("AME4801", "AME4801\nSTUDY GUIDE\nAgricultural Market Analysis\nContents", "", "AME4801 Study Guide.pdf"),
    ("AME4801", "AME4801\nTUTORIAL LETTER 101\n2025", "", "AME4801 Tutorial Letter 101.pdf"),
    ("AME4801", "AME4801\nEXAMINATION PAPER\nMay/June 2024\nInstructions", "", "AME4801 May-June 2024 Examination.pdf"),
    ("AME4801", "AME4801\nEXAMINATION PAPER\nOct/Nov 2024\nInstructions", "", "AME4801 October-November 2024 Examination.pdf"),
    ("AME4801", "AME4801\nMEMORANDUM\nOCT/NOV 2024", "", "AME4801 October-November 2024 Memorandum.pdf"),
    ("AME4801", "AME4801\nPREVIOUS QUESTION PAPER\nOctober 2024", "", "AME4801 October-November 2024 Examination.pdf"),
    ("AME4801", "AME4801\nMEMORANDUM\nMay/June 2024", "", "AME4801 May-June 2024 Memorandum.pdf"),
    ("AME4801", "AME4801\nMEMO\nNo exam session or year", "", None),
    ("AME4801", "AME4801\nMEMORANDUM OF ANSWERS\nOctober 2024", "", "AME4801 October-November 2024 Memorandum.pdf"),
    ("AME4801", "AME4801\nASSIGNMENT 2\n2025\nSemester 2", "", "AME4801 Assignment 02 2025.pdf"),
    ("AME4801", "AME4801\nPORTFOLIO TASK\n2025", "", None),
    ("AME4801", "AME4801\nTEXTBOOK\nAgricultural Economics\n2nd Edition\nContents", "", "Agricultural Economics 2nd Edition.pdf"),
    ("AME4802", "UNIVERSITY EXAMINATIONS\nOct/Nov 2026\nAME4802\nAgricultural Policy Analysis\n100 Marks", "", "AME4802 October-November 2026 Examination.pdf"),
    ("PEN2601", "PEN2601\nTUTORIAL LETTER\n2025", "", None),
    ("PEN2601", "PEN2601\nEXAMINATION PAPER\n2024", "", None),
    ("PEN2601", "PEN2601\nASSIGNMENT 1\n2025\nSemester 1", "", "PEN2601 Assignment 01 2025.pdf"),
]
for module, page, oldname, expected in cases:
    actual, confidence, reason = classify(page, module, oldname)
    assert actual == expected, (expected, actual, reason)

# Explicitly test month-pair parsing, including full and abbreviated cover-page forms.
session_cases = {
    'May/June 2024': 'May-June',
    'MayJune2023': 'May-June',
    'OctNov2022': 'October-November',
    'Oct/Nov 2024': 'October-November',
    'October-November 2024': 'October-November',
    'May & June 2024': 'May-June',
    'October 2024': 'October-November',
    'May 2024': 'May-June',
    'June 2024': 'May-June',
    'November 2024': 'October-November',
    'Jan 2024': 'January-February',
    'February 2024': 'January-February',
}
for source, expected in session_cases.items():
    actual = extract_exam_session(source)
    assert actual == expected, (source, expected, actual)

# Original filenames may supply an exam session/year when the PDF cover is incomplete.
actual, _, reason = classify("AME4801\nEXAMINATION PAPER\nExam material", "AME4801",
                             "AME4801_May_June_2024_Exam_Paper.pdf")
assert actual == "AME4801 May-June 2024 Examination.pdf", (actual, reason)


# Regression: filenames can be misleading; reject revision-class advertisements.
actual, _, reason = classify("MNG 2602 FINAL REVISION CLASS\nMAY JUNE 2021 ECP PAPER\nDATE: 24 NOVEMBER 2021\nFEE: R100\nON ZOOM", "MNG2602", "MNG 2602 MAY JUNE 2021 MEMO.pdf")
assert actual is None, (actual, reason)

# Regression: some genuine exam covers say only "MODULE October YEAR Examination".
actual, _, reason = classify("MNE3702 October 2023 Examination\nCorporate Entrepreneurship\n70 Marks", "MNE3702", "MNE3702-Exam-Oct2023 Paper.Final.pdf")
assert actual == "MNE3702 October-November 2023 Examination.pdf", (actual, reason)

# Regression: use the title adjacent to edition metadata, not authors or chapter headings.
book_text = "T Brevis and M Vrba (editors)\nMANAGEMENT PRINCIPLES\n\nCONTEMPORARY MANAGEMENT PRINCIPLES\nEditors\n\nContemporary management principles\nFirst edition 2014\nPrint fourth edition 2014\n© Juta and Company Ltd, 2014"
actual, _, reason = classify(book_text, "MNG2601", "MNG2601 Prescribed Book.pdf")
assert actual == "Contemporary management principles 4th Edition.pdf", (actual, reason)

print(f"{len(cases) + 4} approved naming fixtures passed; assignments and unsupported types are skipped")

# Aggressive evidence-based recognition regressions.
actual, _, reason = classify("MNE3702\nCorporate Entrepreneurship\n70 Marks", "MNE3702", "MNE3702-Exam-Oct2023 Paper.Final.pdf")
assert actual == "MNE3702 October-November 2023 Examination.pdf", (actual, reason)
actual, _, reason = classify("RORA TUTORIALS MEMOS-2016\nMNG2602\nSOLUTIONS", "MNG2602", "MNG2602-%202016%20Memo-1.pdf")
assert actual is None, (actual, reason)

# Assignment covers can identify their parent as Tutorial Letter 101.
assignment_cover = ("BAR CODE\nUniversity of South Africa\nTutorial Letter 101/0/2025\n"
                    "Mathematical Modelling\nAPM1514\nSolutions: Assignment 08\n")
actual, confidence, reason = classify(assignment_cover, "APM1514", "APM1514_ASSIGNMENT_8_Solutions.pdf")
assert actual == "APM1514 Assignment 08 Memorandum 2025.pdf", (actual, reason)
assignment_questions = ("University of South Africa\nTutorial Letter 101/0/2025\n"
                        "APM1514\nProblems: Assignment 04\nDue date 30 June 2025")
actual, confidence, reason = classify(assignment_questions, "APM1514", "APM1514_TL_101_ASSIGNMENT04.pdf")
assert actual == "APM1514 Assignment 04 2025.pdf", (actual, reason)
assert safe_text("APM1514\x00 Tutorial Letter 101") == "APM1514 Tutorial Letter 101"
actual, confidence, reason = classify("IRIS troubleshooting for students\nHow to access myUnisa", "APM1514", "IRIS_FAQ.pdf")
assert actual is None and confidence == 0.0, (actual, confidence, reason)
print("Additional assignment-priority, memorandum, null-byte and safe-fallback regressions passed.")

# Assignment year must come from the filename's assignment year, not a parent tutorial-letter year.
actual, confidence, reason = classify(
    "AME2603\nTutorial Letter 101/0/2023\nAssignment 2 questions",
    "AME2603", "AME2603 S1 ASSIGNMENT 2 2024.pdf")
assert actual == "AME2603 Assignment 02 2024.pdf", (actual, reason)
print("Assignment-year priority regression passed.")
