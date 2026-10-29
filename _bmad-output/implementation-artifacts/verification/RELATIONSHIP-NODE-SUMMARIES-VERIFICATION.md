# Verification: get_relationships node summaries

Date: 2026-10-29. Branch `feat/relationship-node-summaries`. Spec: `../spec-relationship-node-summaries.md`.

## Automated

- `python tools/contracts/verify_contracts.py` (jsonschema 4.26.0): PASS, 136 checks. Adds the
  populated specimen `docs/contracts/get_relationships.summaries.example.json` (API type, API member,
  example and no-record node) and six adverse mutations, each rejected: missing `nodeSummaries`,
  guessed signature on a no-record node, kind on an example, reordered summaries, extra field,
  escaping locator path. The semantic check requires summary keys to equal `nodes` in order.
- `./app/gradlew -p app check`: BUILD SUCCESSFUL.
- `MvpConnectionTest` (over MCP HTTP, synthetic build):
  - API node `p.T` from seed `p.U`/`EXTENDS_CLASS`: record ID, `API`, `TYPE`, signature `public class T`,
    summary `First Local External Escape Empty.` (first sentence only), locator `p/T.html`; `get_record`
    on the ID returns FOUND.
  - Member node `p.T#run()`: `METHOD`, `void run()`, `Run first.`, anchor `run-real`.
  - Example node from seed `p.T`/`IN`/`USES_TYPE`: `EXAMPLE`, kind null, name
    `demo.Spinner#spinWidget(T)`, summary null (no Javadoc), locator with `lines`.
  - Empty: seed `p.U` with `THROWS_TYPE`, and unknown seed `q.Missing`: `nodes` and summaries both empty.
  - Missing documentation (`nodeWithoutStoredSectionsKeepsRecordFields`): a documentation source with
    no stored sections keeps record ID, type, kind and locator; signature and summary are null.

## Live build

Corpus: LuciadLightspeed 2024.0 index at `D:/tmp/luciad-test/luciad-index`, build
`b-df76eff3ce8e4c10a62038471010d15e0ae06ce5920e03182a33e3efaff19c29`. A distribution built from
this branch (`:cli:distZip`, unpacked to `D:/tmp/relsum`) served the index on port 8770. The AC
call was made over MCP HTTP at `http://127.0.0.1:8770/mcp`; the other two with `cli query` on the
same distribution and bundle. The existing server on port 8766 was not restarted (see Limitations).

| Call | Result |
|---|---|
| `get_relationships` seed `TLspIconStyle.Builder#worldSize(double)` | EXACT, 1 node, 1 `RETURN_TYPE` edge. Summary for `com.luciad.view.lightspeed.style.TLspIconStyle.Builder`: record `2c763e10…c6af`, `API`, `TYPE`, signature `public static class TLspIconStyle.Builder<B extends TLspIconStyle.Builder<B>> extends ALspStyle.Builder<B> implements …`, summary `Builder for icon styles.`, locator `com/luciad/view/lightspeed/style/TLspIconStyle.Builder.html#class-description`. Work charged 10. |
| `get_record` on `2c763e10…c6af` | FOUND, citation `com/luciad/view/lightspeed/style/TLspIconStyle.Builder.html`. |
| `get_relationships` seed `com.luciad.view.lightspeed.style.TLspIconStyle`, `IN`, `USES_TYPE` | EXACT, 5 nodes, 5 summaries in node order, all `EXAMPLE` with kind null and line-range locators (e.g. `samples.lightspeed.clustering.ClusterLayerFactory#createLayer(ILcdModel)`, `ClusterLayerFactory.java` L49-79); 1 of 5 has a summary block. Truncated with continuation (page size 10), response 5,558 bytes, work charged 84. |

## Limitations

- The 8766 server (PID 35464) still runs the previous build; stopping it was refused by the
  permission classifier, so the check used a separate 8770 server (stopped afterwards). Restart the
  8766 server from a fresh `installDist` to serve summaries there.
- `cli serve` needs `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=D:/tmp/jdk` in this shell too;
  without it Jetty's selector fails "Unable to establish loopback connection" (`HTTP_START_FAILED`).
