# Linked results (Work Item 4.4)

Measured 2026-12-04 on the hybrid 2024.0 test build through MCP, port 8770, with the 20 committed
[search tasks](4-3-search-comparison-tasks.json). Links read the stored relationships; nothing was rebuilt.

| Check | Result |
| --- | --- |
| Result lists that differ from the version without links, both modes | 0 of 40 |
| Exact names ranked first | 130 of 130 |
| Hybrid, four requests at once, p50 / p95 | 149 / 178 ms (before: 143 / 176 ms) |
| Response size, 10 results | 17.1 KB (13.6 KB without links) |
| Hits whose links were dropped by a limit | 0 of 100 |
| `read-tools/3` responses with link fields | 0 of 20 |

Which of the first five hits have a stored link:

| Hit | With a link | Without |
| --- | --- | --- |
| API class or interface | 8 | 1 |
| API method, field or constructor | 11 | 19 |
| Sample class or method | 20 | 17 |
| Guide section | 13 | 8 |
| Explanation | 2 | 0 |
| Narrative | 0 | 1 |
| Total | 54 | 46 |

The stored links are class and method relationships and approved explanations. No link joins a guide section to a
sample, or one sample to another. For example, `labelling data` returns the basic labelling article with its six API
types and no sample, while `TLspLabelPlacer` returns two articles, two samples and an explanation.

Common-word searches used the whole default work limit, which would have left nothing for links. Search now leaves
245 of 5,000 for them.

Not measured: whether agents fetch linked records or write better code with them.
