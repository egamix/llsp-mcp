"""Usage-rule measurement through a running server (Work Item 5.10, plan review 2026-12-14).

  python tools/usage-rules/check_rules.py names   <url> <name> ...       rules per name, as check_symbols returns them
  python tools/usage-rules/check_rules.py sample  <url> <catalog.sqlite> <n> <seed>
      checks n random API member and type names one per call and prints every distinct rule
      sentence as JSON lines (text, recordId, forImplementers, name), for manual classification.

Only the standard library is used. The server must serve read-tools/4.
"""
import json
import random
import sqlite3
import sys
import urllib.request


class Client:
    def __init__(self, url):
        self.url, self.session, self.next_id = url, None, 1
        self.rpc("initialize", {"protocolVersion": "2025-03-26", "capabilities": {},
                                "clientInfo": {"name": "rule-check", "version": "1"}})
        self.post({"jsonrpc": "2.0", "method": "notifications/initialized"})

    def post(self, body):
        req = urllib.request.Request(self.url, json.dumps(body).encode(), method="POST", headers={
            "Content-Type": "application/json", "Accept": "application/json, text/event-stream",
            **({"Mcp-Session-Id": self.session} if self.session else {})})
        with urllib.request.urlopen(req, timeout=120) as r:
            self.session = r.headers.get("Mcp-Session-Id") or self.session
            text = r.read().decode()
        if not text.strip():
            return None
        if text.lstrip().startswith("{"):
            return json.loads(text)
        data = [l[5:].strip() for l in text.splitlines() if l.startswith("data:")]
        return json.loads(data[-1]) if data else None

    def rpc(self, method, params):
        self.next_id += 1
        out = self.post({"jsonrpc": "2.0", "id": self.next_id, "method": method, "params": params})
        if "error" in out:
            raise RuntimeError(out["error"])
        return out["result"]

    def check(self, names):
        res = self.rpc("tools/call", {"name": "check_symbols", "arguments": {
            "contractVersion": "read-tools/4", "symbols": names, "limits": {"work": 50000, "executionMillis": 5000}}})
        body = res.get("structuredContent") or json.loads(res["content"][0]["text"])
        return body["data"]["verdicts"]


def names(url, symbols):
    c = Client(url)
    for v in c.check(symbols):
        print(f"\n{v['input']}  {v['proof']}  truncated={v.get('usageRulesTruncated')}")
        for r in v.get("usageRules") or []:
            print(f"  [{r['recordId'][:8]}{' impl' if r['forImplementers'] else ''}] {r['text']}")


def sample(url, catalog, n, seed):
    db = sqlite3.connect(f"file:{catalog}?mode=ro", uri=True)
    keys = [k for (k,) in db.execute(
        "select canonical_key from records where kind in ('TYPE','METHOD','CONSTRUCTOR','FIELD','ENUM_CONSTANT')")]
    random.Random(seed).shuffle(keys)
    c, seen, counts, cut = Client(url), set(), [], 0
    for i in range(n):  # one name per call, so no sentence is held back as already returned
        for v in c.check(keys[i:i + 1]):
            if v.get("usageRules") is None:
                continue
            counts.append(len(v["usageRules"]))
            cut += bool(v.get("usageRulesTruncated"))
            for r in v["usageRules"]:
                if r["text"] not in seen:
                    seen.add(r["text"])
                    print(json.dumps({"name": v["input"], **r}))
    counts.sort()
    q = lambda p: counts[min(len(counts) - 1, int(p * len(counts)))] if counts else 0
    print(f"names with rules computed {len(counts)}, with at least one rule {sum(1 for x in counts if x)}, "
          f"cut by the cap {cut}; rules per name median {q(0.5)}, p90 {q(0.9)}, max {q(1.0)}; "
          f"distinct sentences {len(seen)}", file=sys.stderr)


if __name__ == "__main__":
    if sys.argv[1] == "names":
        names(sys.argv[2], sys.argv[3:])
    else:
        sample(sys.argv[2], sys.argv[3], int(sys.argv[4]), int(sys.argv[5]))
