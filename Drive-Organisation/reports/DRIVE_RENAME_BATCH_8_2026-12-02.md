# Drive Rename — Batch 8 (2026-12-02)

## Headline

- **FOR3703 is finished.** The large folder `FOR3703 ` (id `1fJ5xb9jhhfysGlP1R5SE0MqbND7kawhy`) held **228 files** across 3 pages. All 228 now follow the naming convention, except the hidden `.download_manifest.json`.
- **FOR3704 is finished** (2 files).
- **Telegram Imports → FOR3701** (23 files) finished — and this closed a folder that was still marked "pending recheck" in batch 7.
- **Telegram Imports → `b745d160-…`** (22 hash-named PDFs) finished, but only after reading the files to find out what they were (details below).
- Rename log now stands at **1 156 rows / 1 155 distinct file ids**.

## What was in FOR3703

| Page | Files | Fate |
|---|---|---|
| 1 | 100 | 56 done in batch 7, the other 44 done here (docs, exam papers, textbooks) |
| 2 | 100 | mostly chat media: 44 voice notes, 15 stickers, 12 animated stickers, 12 videos/GIFs, 7 placeholder stickers, 3 screenshots, 1 QR code |
| 3 | 28 | 9 animated stickers, 2 stickers, 7 documents, 4 voice notes, 5 videos, 3 placeholder stickers |

Media naming used `Telegram <Voice Note|Sticker|Animated Sticker|Photo|Video|GIF> <original number> – FOR3703 – Other.<ext>`. Where the export had already lost the number (`mp4.mp4`, `sticker.webp`, `animation.gif.mp4`, `AnimatedSticker.tgs`), the file is named `… Unnumbered …` rather than given an invented number. Where the only "number" was a placeholder ID (`-2147483648_-210073.webp`), the trailing ID is used and the file is labelled a sticker.

Notable content found in FOR3703: `October November 2021 Examination Paper (QA Draft).docx` (a marked-up exam draft), a `FOR3703` Telegram study-group QR code, and the module's `Tutorial Letter 001-4-2017` in four copies plus an alternate scan.

## What was in Telegram Imports/`b745d160-…`

The folder name is a bare UUID and all 22 files were named `<drive-id>.pdf`, so nothing could be inferred from names. Six files were read to identify the rest:

| Bytes | Copies | Identified as |
|---|---|---|
| 3 532 205 | 12 | Chapter 1 of a South African police-law textbook ("Introduction to South African law and criminal prosecution") |
| 131 316 | 3 | FOR2609 Assignment 02 (questions) |
| 291 434 | 2 | FOR2609 Tutorial Letter 201/1/2024 |
| 863 068 | 1 | FOR2609 lecture slides, 22 October 2025 |
| 687 354 | 1 | FOR2609 lecture slides (Godfrey Thenga, undated) |
| 664 836 | 1 | FOR2609 lecture slides, 29 August 2025 |
| 110 624 | 1 | FOR2609 exam QR code / access code sheet, 18 October 2023 |
| 79 127 | 1 | FOR2609 Assignment 2, April 2025 |

The textbook chapter is the one item I could not tag to a module — it is used by more than one FOR module and the extract does not name one. It is named with **`UNASSIGNED`** in the module slot and listed in the manual-review register. That is deliberate: I would rather have an obviously incomplete tag than a confident wrong one.

## Deliberately not renamed

- `Telegram Imports/🔐🎭Sniff Files Vpn🎭🔐` — 25 `.ehi/.hc/.hat/.sip/.sksplus/.v2` proxy-config files with names like `3 udate_msg14127.ehi`. They are not study material and no module code applies. Left byte-for-byte untouched and logged for a decision.
- `FOR3703/.download_manifest.json` — the collector's own manifest, hidden file, useful as provenance.
- `telegram_collector_state_v2.json` — collector state, not a document.
- `telegram_account.session` at Drive root — **not** renamed so it stays obvious to you. It is now the 5th row of the sensitive register. Please log the Telegram session out; a session file is a password-equivalent.

## The Drive root is a much bigger, messier place than the module archive

A root-level sweep found **100+ items** that have nothing to do with UNISA modules: backups (`STUDENT HUB BACKUP`), app builds (`Mr2Odds-1.6.88.apk`, a 70 MB git bundle), football-betting models and 30-odd generated betting documents, spreadsheets, folders for unrelated projects, two "Untitled spreadsheet" files, and two *more* module containers that were never in the folder map:

- **`Student Study Library`** (`1DWX6iSRmAcDRZpGT_aL9XaQLw9V2YxUB`)
- **`Telegram Files`** (`1CFXjJebAZ37cvE2ksx10rkEvct6afuIu`)

Both are flagged `NEW_SCOPE_NOT_INVENTORIED`. I did **not** rename anything at root: guessing a module for a betting spreadsheet or a backup zip would make the log worse, not better. Instead: `Drive-Organisation/data/drive_root_intake_register_2026-12-02.csv` (100 rows) records every root item with a disposition (`KEEP_AS_IS`, `RENAME_SUGGESTED`, `DUPLICATE_CANDIDATE`, `SENSITIVE`, `NEW_SCOPE_NOT_INVENTORIED`, `OUT_OF_SCOPE`) so you can decide in one pass.

## Honest limitations

- For 36 of the FOR3703 page-1 files the original filename was no longer in context when the log was written. Their rows carry an **empty `original_filename`** instead of a reconstruction. The current (new) name and the file id are correct.
- Duplicate groups added this batch (D24–D33) are built on **byte size plus, where stated, identical opening text**. No md5 was computed, so "identical size" is not proof of identical content.
- The 170-rename figure for this batch is what the log adds up to; ~5 calls failed on the way (404s caused by my own id typos, and two transient 500s) and were retried with ids re-read from a fresh listing. Nothing was renamed twice.
