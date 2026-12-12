# Offline NEET NCERT ingestion — source manifest

This manifest tracks the NCERT PDFs supplied for JARVIS's fully offline NEET mode.
The PDFs remain user-provided source files; do not commit textbook page text or figures
to this repository. The Android app must bundle or locally import the approved source
material before it can answer from it without internet access.

## Current upload batch (2026-12-12)

| Local upload | Subject | Class | Source title / scope | Status |
|---|---|---:|---|---|
| kebo115.pdf | Biology | 11/12 edition to verify | Chapter 15 — Body Fluids and Circulation | Received; chapter identified |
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

The repository already contains an offline learning engine/coordinator and an on-device
SQLite knowledge store. These can process text passed into the coordinator. The supplied
PDFs have not yet been bundled into the Android app or ingested into its database by this
manifest alone. The next implementation step is a local PDF import/extraction pipeline,
then a bundled initial content pack and tests proving retrieval in airplane mode.
