# Spike: docling conversion of the training decks (input to Story 9.1)

Date: 2026-10-30. Throwaway trial; no product code. Converted output was not committed (the decks are marked confidential).

## Inputs

`D:\luciad training\2. Presentation` holds two decks, each as two PDFs. There are no PPTX files.

| Deck | Pages | Versions |
|---|---|---|
| LuciadLightspeed Training | 302 | plain, and "with notes" |
| Lucy Training | 148 | plain, and "with notes" |

The "with notes" version is the plain slide plus typed annotations on the same page. Page counts match between the two versions.

Other material in the same folder:
- `1. Installation\LuciadLightspeed_2024.0.07\docs\articles`: 929 HTML developer-guide pages (faq, guide, howto, tutorial, userguide). Ready-made input for Story 3.5.
- `3. Exercises`: two small starter projects (5 and 10 Java files). Low value as examples.

## Setup

- docling 2.145.0 in a uv venv on Python 3.13 (`D:\tmp\docling-venv`). Python 3.14 was not tried.
- PyTorch 2.15.0 CPU build (the default wheel on Windows). An RTX 3080 Ti is available but unused.
- `PdfPipelineOptions`: OCR on, table structure on; export with `page_break_placeholder`, plus docling JSON for per-item page provenance.
- Models downloaded automatically on the first run.

## Results (first 25 pages of each "with notes" PDF)

- Both converted with status SUCCESS: 183 and 211 items.
- Time: 68 s for 25 Lucy pages (about 2.7 s/page on CPU). The first run took 224 s including the model download. Both full decks should take about 20 minutes on CPU.

What works:
- One `##` heading per slide; bullets, numbered lists and tables come through.
- Page breaks and JSON provenance give a page number for every item, enough for page citations.
- Luciad names arrive as plain text (`TLcyMain`, `TLcyDAFIFAddOn`, `com.luciad.lucy.TLcyMain`, `ILsp`/`TLsp` prefixes).

## Problems and fixes for 9.1

1. **Code blocks lose their line breaks.** docling joins each code block into one line, so `//` comments swallow the code after them and JavaParser cannot parse it. The PDF's own text layer keeps the breaks (checked with pypdfium2 on page 19). Fix: re-read each code block's text from the PDF text layer using docling's bounding box.
2. **Notes are mixed into slide text with no marker.** Fix: compare each page with the same page of the plain PDF; lines found only in the "with notes" version are notes. Checked on page 18 of the Lightspeed deck: it returned exactly the two annotation lines. Emit notes as a separate, labelled block. The notes are informal (for example "to check: maven build system") and one contains a local path from a personal machine, so they need a lower-trust label than slide text.
3. **Screenshot-only slides carry no text.** Many slides are just `<!-- image -->` (installer, developer portal). OCR did not add text for them. Skip sections with no text; do not create empty records.
4. **Nested bullets are flattened** into one level. Acceptable for search; not fixed.
5. **Small artifacts:** a stray slide number on page 1; `=` read as `二` in one config line; HTML entities (`&amp;`, `&lt;`) in the markdown. Unescape entities and drop lone numbers before the first heading.
6. **Slides contain API typos.** `TLcyBingMapsAddon` on a Lucy slide is UNKNOWN_IN_SCOPE in 2024.0; the real class is `TLcyBingMapsAddOn` (`check_symbols`). Linking must stay exact and report this as unresolved, as 9.2 requires.

## Open question for the owner

Both decks open with a statement that they are confidential and may not be reproduced without Luciad's written consent. Serving them to the team from the shared host is a reproduction question for the owner, alongside the existing corpus/legal release gate.
