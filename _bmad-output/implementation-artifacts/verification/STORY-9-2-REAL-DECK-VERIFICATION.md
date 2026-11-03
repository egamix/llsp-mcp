# Story 9.2 — actual training-deck verification

Verified locally on 2026-11-03 against the owner's two PDF training decks (302 and 148 pages), each paired with its plain PDF for notes separation, and the installed LuciadLightspeed 2024.0.07 Javadoc. Proprietary content and generated Markdown remain outside Git.

## Results

- Offline Docling conversion completed for both decks. Rerunning reported both UNCHANGED and preserved both Markdown files byte-for-byte.
- Parser: 278 and 146 sections, zero failures or warnings.
- Full isolated ingestion, publication and activation succeeded: 424 sections stored, zero guide failures or warnings.
- Independently checked every stored section's original PDF SHA-256 and inclusive page range against the source PDF bytes and frozen Markdown markers. Markdown positions remain separate; no fabricated anchors.
- Stored content retains 97 labelled informal NOTE blocks and 103 CODE blocks.
- Source-kind filtering passed for browse and text search over the real catalog. Fetch and SEE_ALSO relationship calls passed response-schema validation and returned linked guide evidence.
- Database resolution counts agree with the ingestion report: 543 EXACT, 0 AMBIGUOUS, 11 UNRESOLVED; the 543 exact resolutions have 543 stored edges. Unresolved mentions remain explicit.
- Self-contained retained-context preparation/reopen/section selection passed for both Markdown units.

## Reproduction artifacts

Local validation root: `D:/tmp/story-9-2-real`; converted input: `D:/tmp/guides-converted-9-2`; converter log: `D:/tmp/story-9-2-conversion.log`.

The root contains the isolated application configuration/index, ingestion report, temporary `RealDeckCheck.java` harness and its `check.log`. The harness checks all stored sections and exercises the same ReadTools dispatch used by the MCP endpoint. No running production service or configured serving index was changed.

Build: `b-33844215c3cd503c1554b33c82c051d3e330b6d0f9ceaa451da3d7c23f15a1de`.

Javadoc discovery separately reported size-limit warnings for two index pages. These were not converted-guide failures. This check validates the actual PDF path; PPTX remains covered by synthetic tests. Technical contract ratification remains separate and pending.
