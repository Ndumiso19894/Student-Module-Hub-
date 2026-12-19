import os
os.environ.setdefault("SUPABASE_URL","https://example.supabase.co")
os.environ.setdefault("SUPABASE_SERVICE_ROLE_KEY","test-key")
from mega_pdf_content_renamer_v2 import classify

cases = [
    ("PEN2601", "UNISA\nPEN2601\nSTUDY GUIDE\nIntroduction to Corrections Management\n\nContents", "PEN2601 Study Guide_Introduction to Corrections Management.pdf"),
    ("PEN2601", "PEN2601\nTUTORIAL LETTER 101\n2025\nDear Student", "PEN2601 Tutorial Letter 101 2025.pdf"),
    ("PEN2601", "PEN2601\nASSIGNMENT 2\n2025\nAnswer all questions", "PEN2601 Assignment 2 2025.pdf"),
    ("PEN2601", "PEN2601\nASSIGNMENT 2 MEMORANDUM\n2025\nQuestion 1", "PEN2601 Assignment 2 Memorandum 2025.pdf"),
    ("PEN2601", "PEN2601\nPREVIOUS QUESTION PAPER\nOCTOBER 2024\nQuestion 1", "PEN2601 Previous Question Paper October 2024.pdf"),
]
for module, text, expected in cases:
    actual, confidence, reason = classify(text, module)
    assert actual == expected, (expected, actual, reason)
# Questions/instructions must never become an invented study-guide title.
text = "PEN2601 STUDY GUIDE\nAnswer all questions in the spaces provided\nExplain the following concepts"
actual, _, _ = classify(text, "PEN2601")
assert actual == "PEN2601 Study Guide.pdf", actual
print("6 academic naming fixtures passed")
