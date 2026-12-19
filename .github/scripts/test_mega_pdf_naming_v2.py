import os
os.environ.setdefault("SUPABASE_URL","https://example.supabase.co")
os.environ.setdefault("SUPABASE_SERVICE_ROLE_KEY","test-key")
from mega_pdf_content_renamer_v2 import classify

cases = [
 ("PEN2601","PEN2601\\nSTUDY GUIDE\\nIntroduction to Corrections Management\\nContents","", "PEN2601 Study Guide_Introduction to Corrections Management.pdf"),
 ("PEN2601","PEN2601\\nTUTORIAL LETTER 101\\n2025","", "PEN2601 Tutorial Letter 101 2025.pdf"),
 ("PEN2601","PEN2601\\nASSIGNMENT 2\\n2025\\nSemester 1\\nAnswer all questions","", "PEN2601 Assignment 2 Semester 1 2025.pdf"),
 ("PEN2601","PEN2601\\nASSIGNMENT 2 MEMORANDUM\\n2025\\nSemester 2","", "PEN2601 Assignment 2 Semester 2 2025 Memorandum.pdf"),
 ("PEN2601","PEN2601\\nPREVIOUS QUESTION PAPER\\nOCTOBER 2024","", "PEN2601 Previous Question Paper October 2024.pdf"),
 ("PEN2601","PEN2601\\nEXAMINATION PAPER\\nSEMESTER 2\\n2025","", "PEN2601 Previous Question Paper Semester 2 2025.pdf"),
 ("AME2603","AME2603\\nASSIGNMENT 1\\n2024","AME2603 S1 ASSIGNMENT 1 2024.pdf", "AME2603 Assignment 1 Semester 1 2024.pdf"),
 ("AME2603","AME2603\\nASSIGNMENT 2\\n2025","AME2603 S1 ASSIGNMENT 2 2025.pdf", "AME2603 Assignment 2 Semester 1 2025.pdf"),
 ("AME4802","AME4802\\nASSIGNMENT 3\\n2026","Assignment 3_AME4802.pdf", "AME4802 Assignment 3 2026.pdf"),
]
for module, page, oldname, expected in cases:
 actual, confidence, reason=classify(page,module,oldname)
 assert actual==expected,(expected,actual,reason)
actual,_,_=classify("PEN2601 STUDY GUIDE\\nTo be undertaken in each phase within the cycle. (50)\\nAnswer all questions","PEN2601")
assert actual=="PEN2601 Study Guide.pdf",actual
print(f"{len(cases)+1} academic naming fixtures passed")
