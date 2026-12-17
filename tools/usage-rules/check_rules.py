"""Usage-rule measurement through a running server (Work Item 5.10, plan review 2026-12-14).

  python tools/usage-rules/check_rules.py names   <url> <name> ...       rules per name, as check_symbols returns them
  python tools/usage-rules/check_rules.py sample  <url> <catalog.sqlite> <n> <seed>
      checks n random API member and type names one per call and prints every distinct rule
      sentence as JSON lines (text, forImplementers, name, and recordId or class), for manual classification.

Only the standard library is used. The server must serve read-tools/5.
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
        verdicts, _, error, classes = self.call({"symbols": names, "limits": {"work": 50000, "executionMillis": 5000}})
        if error:
            raise RuntimeError(error)
        return verdicts, classes

    def call(self, arguments):
        """One check_symbols call: its verdicts in full form, the bytes of the text the client reads, the error and
        data.classRules (empty for a server without it)."""
        res = self.rpc("tools/call", {"name": "check_symbols", "arguments": {**arguments, "contractVersion": "read-tools/5"}})
        text = "".join(c.get("text", "") for c in res.get("content", []) if c.get("type") == "text")
        body = json.loads(text) if text else res["structuredContent"]
        error = body.get("error") or None
        data = body.get("data") or {}
        classes = {name: {**entry, "rules": [{"text": r["text"], "forImplementers": r.get("forImplementers", False)}
                                             for r in entry["rules"]]} for name, entry in data.get("classRules", {}).items()}
        return [full(v) for v in data.get("verdicts", [])], len(text.encode("utf-8")), error, classes


def full(v):
    """A verdict with what read-tools/5 leaves out put back: name, recordId, and on each rule recordId and
    forImplementers. ``usageRules`` is None for a name without rules computed (not an exact SDK name, or out of budget).
    """
    record = v.get("recordId") or v.get("selectedRecordId")
    out = {"name": v.get("qualifiedName") or v.get("input"), "proof": v.get("proof"), "recordId": record,
           "usageRulesTruncated": v.get("usageRulesTruncated", False), "usageRules": None,
           "ruleClasses": v.get("ruleClasses", [])}
    if record and "usageRules not computed" not in v.get("reason", ""):
        out["usageRules"] = [{"text": r["text"], "recordId": r.get("recordId", record),
                              "forImplementers": r.get("forImplementers", False)} for r in v.get("usageRules") or []]
    return out


def names(url, symbols):
    c = Client(url)
    verdicts, classes = c.check(symbols)
    for v in verdicts:
        print(f"\n{v['name']}  {v['proof']}  truncated={v['usageRulesTruncated']}  ruleClasses={v['ruleClasses']}")
        for r in v.get("usageRules") or []:
            print(f"  [{r['recordId'][:8]}{' impl' if r['forImplementers'] else ''}] {r['text']}")
    for name, entry in classes.items():
        print(f"\n{name}  truncated={entry.get('truncated', False)}")
        for r in entry["rules"]:
            print(f"  [{'impl' if r['forImplementers'] else 'call'}] {r['text']}")


def sample_names(catalog, seed):
    db = sqlite3.connect(f"file:{catalog}?mode=ro", uri=True)
    keys = [k for (k,) in db.execute(
        "select canonical_key from records where kind in ('TYPE','METHOD','CONSTRUCTOR','FIELD','ENUM_CONSTANT')")]
    random.Random(seed).shuffle(keys)
    return keys


def sample(url, catalog, n, seed):
    keys = sample_names(catalog, seed)
    c, seen, counts, cut = Client(url), set(), [], 0
    for i in range(n):  # one name per call, so no sentence is held back as already returned
        verdicts, classes = c.check(keys[i:i + 1])
        for v in verdicts:
            if v["usageRules"] is None:
                continue
            rules = v["usageRules"] + [{**r, "class": name} for name in v["ruleClasses"] for r in classes[name]["rules"]]
            counts.append(len(rules))
            cut += bool(v["usageRulesTruncated"]) or any(classes[n].get("truncated", False) for n in v["ruleClasses"])
            for r in rules:
                if r["text"] not in seen:
                    seen.add(r["text"])
                    print(json.dumps({"name": v["name"], **r}))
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
