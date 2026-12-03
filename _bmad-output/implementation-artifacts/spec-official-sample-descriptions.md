---
title: 'Search official Luciad sample descriptions'
type: 'feature'
created: '2026-12-03'
status: 'done'
route: 'oneshot'
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent">

## Intent

Index the official descriptions and usage instructions from the installed LuciadLightspeed Samples page. A coding agent can find each description in ordinary search, open the matching Java entry point and its existing source comments, and navigate to approved AI explanations that cite the sample. Cite the original HTML card by file and line range.

</frozen-after-approval>

## Implementation Notes

- Place the installed page at `docs/samples.html` inside the allowlisted guides input. Ingestion creates one authoritative guide per launcher, with an HTML line citation and a link to the existing full Java example. Java example records carry the authored Javadoc.
- Use the approved batch's frozen sample ownership and exact citation evidence to link existing explanations. Two approved explanations cite code owned by three sample applications.
- The parser read all 218 official cards with no dropped cards. The synthetic MCP roundtrip verified ordinary search, the exact HTML citation lines, the Java Javadoc, and traversal in both directions.
- Guide, catalog, search, MCP, and CLI suites passed. The domain suite has a pre-existing recipe digest fixture mismatch. This change preserves the base recipe digest and fingerprints the official page separately when present.
- Windows reported file-read failures during the full SDK scan. The activated build `b-2eac4731f9557091ac4cd53ce299feae6a473dd3195c0b7a4d211c188e0b607e` was derived from the admitted previous bundle and the exact installed Samples page. The catalog comparison accounted for all previous record and edge IDs, 218 added records, and 222 added edges. The search index reused the existing segments and indexed all 218 new records.
- The live MCP served all 218 descriptions. Ordinary searches found Thematic Mapping, Animated Style, and Geoid. All four links to previously approved AI explanations passed in both directions. Both earlier ordinary explanation searches still passed. The default CLI uses the verified runtime, and the previous bundle and runtime remain available.

## Review Triage Log

- Fixed the two MCP schema enums and added a feature-specific input fingerprint to prevent reuse of an older checkpoint for the same HTML.
- Matched cited files by frozen application ownership and retained the citation section ID on the edge. The serving graph uses the existing endpoint proof contract.
- Routed link failures through the ingestion report and preserved optional-SDK handling. Restored metadata-only SQL length checks for both endpoints.
- The card record retains the authored text and code blocks. The HTML citation locates the original links and webpage controls.
