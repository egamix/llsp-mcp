# Local release for this comparison

Root on this machine:

`D:/luciad training/1. Installation/LuciadLightspeed_2024.0.07`

The MCP source label used for the same release is `2024.0`. Change the root when the user
selects another installation; do not assume this path exists on other machines.

Paths below are relative to that root:

| Purpose | Path |
|---|---|
| API reference | `docs/reference/LuciadLightspeed/` |
| Concept, guide and tutorial articles | `docs/articles/` |
| Documentation navigation | `docs/documentationoverview.html` |
| Java sample sources | `samples/src/` |
| Sample launch/configuration context | `samples/index.xml`, `samples/resources/` |
| Installed SDK libraries for project compilation | `lib/` |

Useful starting articles, loaded only when relevant:

- First application: `docs/articles/tutorial/firstapp/first_application.html`
- Model concepts: `docs/articles/tutorial/model/model_introduction.html`
- Lucy architecture: `docs/articles/tutorial/lucy/architecture/main_lucy_concepts.html`

An API class's qualified name maps to its package directories under the API root, ending
in its documented class filename. Locate the actual file for nested types rather than
guessing filename or anchor conventions. Resolve article/sample links relative to the
document that contains them.
