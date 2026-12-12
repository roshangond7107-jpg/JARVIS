# Offline NEET NCERT ingestion — source manifest

This manifest tracks the NCERT PDFs supplied for JARVIS's fully offline NEET mode.
The PDFs remain user-provided source files; do not commit textbook page text or figures
to this repository. The Android app must bundle or locally import the approved source
material before it can answer from it without internet access.

## Current upload batch (2026-12-12)

| Local upload | Subject | Class | Source title / scope | Status |
|---|---|---:|---|---|
| kebo115.pdf | Biology | 11 | Chapter 15 — Body Fluids and Circulation | Received; chapter identified |
| kech202.pdf | Chemistry | 11 | Unit 8 — Organic Chemistry: Some Basic Principles and Techniques | Received; unit identified |
| kech203.pdf | Chemistry | 11 | Unit 9 — Hydrocarbons | Received; unit identified |
| lech201.pdf | Chemistry | 12 | Unit 6 — Haloalkanes and Haloarenes | Received; duplicate copy |
| lech201 (1).pdf | Chemistry | 12 | Unit 6 — Haloalkanes and Haloarenes | Received; duplicate copy |
| lech202.pdf | Chemistry | 12 | Unit 7 — Alcohols, Phenols and Ethers | Received |
| lech203.pdf | Chemistry | 12 | Unit 8 — Aldehydes, Ketones and Carboxylic Acids | Received |
| lech204.pdf | Chemistry | 12 | Unit 9 — Amines | Received |
| lech205.pdf | Chemistry | 12 | Unit 10 — Biomolecules | Received |
| lech2ps.pdf | Chemistry | 12 | Part II book/front matter; extracted file is only 14 pages and is not a complete usable textbook | Received; inspect/replace with full book if intended |

## Coverage gaps after this batch

- Biology: only one chapter supplied; remaining Class 11 and 12 NCERT chapters are pending.
- Chemistry Class 11: Units 8 and 9 supplied; all other relevant units are pending.
- Chemistry Class 12: Units 6–10 supplied; Units 1–5 are pending.
- Physics Class 11 and 12: no textbook files supplied yet.

## Ingestion rules

1. Keep subject, class, book/part, unit/chapter, source filename, edition and page
   provenance with every imported chunk.
2. Deduplicate identical source files by content hash; never index the two Unit 6 copies
   twice. Keep the original filenames in the audit record.
3. Extract text and page images/tables locally; preserve equations, diagrams, labels,
   tables and page numbers. Flag OCR uncertainty instead of silently guessing.
4. Store source-grounded chunks on-device in SQLite. Queries must work in airplane mode.
5. Build concept links, glossary entries, formula/reaction indexes, and NCERT-based
   question cards from extracted source content. Keep generated material linked to
   its source page(s).
6. Validate retrieval against source passages and chapter coverage before marking a
   chapter complete. A 20-pass pipeline is a repeatable processing/verification
   workflow, not a claim that repeated passes create model training or guaranteed
   mastery.
7. Never report a chapter as learned merely because a PDF was uploaded or parsed.
   Report separate states: received, parsed, indexed, verified, available offline.
8. Do not depend on cloud APIs, internet downloads, or server calls for NEET learning.

## Current implementation boundary

The repository contains an offline learning engine/coordinator, an on-device SQLite
knowledge store, and an initial local PDF importer using PDFBox-Android. The importer
reads a user-selected PDF through Android's document picker URI, hashes it locally,
extracts text page-by-page, and stores page-specific records. Re-importing the same
document uses stable hash/page IDs to replace existing page records instead of duplicating
them. The importer has a 100 MB and 1,200-page safety limit.

Important remaining work: wire the importer into the app's NEET UI/document picker,
run Android CI/build tests, verify retrieval in airplane mode, add page-level regression
tests, and package or import the rest of the user's books. Image-only/scanned pages are
flagged as empty; a bundled offline OCR engine is not yet present. Text extraction does
not preserve diagrams as searchable visual knowledge. The PDFs themselves have not yet
been imported into the user's installed app, so no chapter is marked learned by this code
change alone.
