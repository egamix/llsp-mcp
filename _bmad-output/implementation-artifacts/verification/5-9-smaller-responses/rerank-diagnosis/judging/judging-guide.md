# Judging guide: 20 everyday-word queries (reranker diagnosis, Work Item 5.9)

Written 2026-12-16 before any pair was judged. Each pair is a query and one record (type, path, symbol, cited section,
up to 1,200 characters of its text). Pairs carry no rank and no run label.

The query is a task a Luciad SDK developer wants to do, in everyday words. Ask: would this developer use this record to
do the task?

| Grade | Meaning |
|---|---|
| 2 | Directly answers: the API class or method that does the task, the guide or tutorial section that explains how, or a sample that implements it. |
| 1 | Useful but partial: a piece needed along the way, the right mechanism in another context (for example a Lightspeed record without Lucy for a query that says Lucy), or an overview that points to the answer. |
| 0 | Not useful for this task. |

Rules:
- Judge from the given text, path and symbol only. Do not look anything up.
- A query that names Lucy wants a Lucy way to do it; a record for the same task without Lucy is at most 1.
- Several records can be 2 for the same query. Judge each pair on its own; do not compare with other pairs.
- When unsure between two grades, give the lower one.
- Give a one-line reason (at most 20 words) naming what in the record decides the grade.

Output: a JSON array, one object per pair, in the input order: `{"pair": "q1-01", "grade": 2, "reason": "..."}`.
