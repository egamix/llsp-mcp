"""Offline schema and independently framed known-answer checks for preparation formats."""
import copy
import hashlib
import json
import unittest
from pathlib import Path

import jsonschema

ROOT = Path(__file__).resolve().parents[2]
CONTRACTS = ROOT / "docs/contracts"
FIXTURES = CONTRACTS / "fixtures/contextual"
CONTEXT_DIGEST = "ab095fc52f9767a86ed7910107734119510768e3984cad6aa568ead5e40473c1"
OUTPUT_DIGEST = "4d7c5f20f536c4da49265fbfc77a61fd1cc2ae2844ad146514bd1fa18b8524dc"


def digest(domain, fields):
    result = hashlib.sha256()
    for value in [domain] + fields:
        value = value.encode("utf-8")
        result.update(str(len(value)).encode("ascii") + b":" + value)
    return result.hexdigest()


def frame(label, values):
    return [label, str(len(values))] + values


def descriptor_fields(descriptor):
    return frame("hierarchy", descriptor["hierarchy"]) + [
        "null" if descriptor["page"] is None else str(descriptor["page"]),
        "null" if descriptor["slide"] is None else str(descriptor["slide"]),
        descriptor["section"], str(descriptor["notes"]).lower()]


def evidence_fields(evidence):
    return [evidence["sourceId"], evidence["sourceHash"], str(evidence["first"]),
            str(evidence["last"])] + descriptor_fields(evidence["descriptor"])


def load(name):
    return json.loads((FIXTURES / name).read_text(encoding="utf-8"))


class ContextualPreparationTest(unittest.TestCase):
    def setUp(self):
        self.context = load(f"{CONTEXT_DIGEST}/manifest.json")
        self.analysis = load("analysis.example.json")
        self.schemas = {name: json.loads((CONTRACTS / f"{name}.schema.json").read_text())
                        for name in ("context", "analysis-package")}

    def test_positive_schemas_and_separate_approval(self):
        for schema in self.schemas.values():
            jsonschema.Draft202012Validator.check_schema(schema)
        jsonschema.validate(self.context, self.schemas["context"])
        jsonschema.validate(self.analysis, self.schemas["analysis-package"])
        approval = load("approval.example.json")
        jsonschema.validate(approval, self.schemas["analysis-package"]["$defs"]["approval"])
        self.assertEqual(approval["outputDigest"], OUTPUT_DIGEST)
        self.assertEqual(approval["contextDigest"], CONTEXT_DIGEST)
        self.assertNotIn("approved", self.analysis)

    def test_independent_context_and_source_known_answers(self):
        context = self.context
        units = context["units"]
        self.assertEqual(sorted(u["id"] for u in units), [u["id"] for u in units])
        input_fields, unit_frames = [], []
        for unit in units:
            content = (FIXTURES / CONTEXT_DIGEST / "sources" / unit["sourceHash"]).read_bytes()
            self.assertEqual(hashlib.sha256(content).hexdigest(), unit["sourceHash"])
            self.assertEqual(len(content), unit["bytes"])
            self.assertEqual(len(content.decode().split("\n")), unit["lines"])
            self.assertEqual("s-" + digest("context-source/1", [context["sdkVersion"], unit["path"]]), unit["id"])
            input_fields += [unit["id"], unit["path"], unit["sourceHash"], str(unit["bytes"])]
            fields = [unit[k] for k in ("id", "path", "sourceHash")] + [str(unit["bytes"]), str(unit["lines"])]
            fields += [unit[k] for k in ("kind", "packageName", "membership", "application")]
            for label, key in (("imports", "imports"), ("records", "recordIds"), ("shared", "sharedSourceIds"), ("entries", "entryHints")):
                fields += frame(label, unit[key])
            unit_frames += frame("unit", fields + descriptor_fields(unit["descriptor"]))
        self.assertEqual(digest("context-input/1", input_fields), context["inputDigest"])
        fields = [context[k] for k in ("sdkVersion", "profile", "layoutDigest", "recipeDigest", "inputDigest")]
        self.assertEqual(digest("context/1", fields + [str(len(units))] + unit_frames + frame("issues", context["issues"])), CONTEXT_DIGEST)

    def test_independent_multisource_output_and_approval_hashes(self):
        output = self.analysis
        provider = output["provider"]
        fields = [output["contextDigest"], provider["name"], provider["model"], provider["configurationDigest"], output["recipeDigest"], str(len(output["claims"]))]
        all_evidence = []
        for claim in output["claims"]:
            self.assertGreaterEqual(len(claim["evidence"]), 2)
            fields += [claim[k] for k in ("id", "classification", "concept", "explanation")] + [str(len(claim["evidence"]))]
            for ref in claim["evidence"]:
                fields += evidence_fields(ref)
                all_evidence += evidence_fields(ref)
            fields += [str(len(claim["apiMentions"]))]
            for mention in claim["apiMentions"]:
                fields += [mention["token"], str(len(mention["evidence"]))]
                for ref in mention["evidence"]:
                    fields += evidence_fields(ref)
                    all_evidence += evidence_fields(ref)
        fields += [str(len(output["associations"]))]
        for association in output["associations"]:
            fields += [association[k] for k in ("type", "fromClaim", "targetSourceId")] + [str(len(association["evidence"]))]
            for ref in association["evidence"]:
                fields += evidence_fields(ref)
                all_evidence += evidence_fields(ref)
        self.assertEqual(digest("analysis-package/1", fields + frame("issues", output["issues"])), OUTPUT_DIGEST)
        self.assertEqual(digest("analysis-evidence/1", all_evidence), load("approval.example.json")["evidenceDigest"])
        # A stale but syntactically valid approval fails binding; syntax confers no authority.
        stale = load("stale-approval.invalid.json")
        jsonschema.validate(stale, self.schemas["analysis-package"]["$defs"]["approval"])
        self.assertNotEqual(stale["outputDigest"], OUTPUT_DIGEST)

    def test_adverse_schemas(self):
        with self.assertRaises(jsonschema.ValidationError):
            jsonschema.validate(load("embedded-approval.invalid.json"), self.schemas["analysis-package"])
        for name, original in (("context", self.context), ("analysis-package", self.analysis)):
            for key, value in (("version", "unknown/999"), ("approval", True), ("digest", "bad")):
                bad = copy.deepcopy(original)
                bad[key] = value
                with self.assertRaises(jsonschema.ValidationError):
                    jsonschema.validate(bad, self.schemas[name])
        for field in ("page", "slide"):
            bad = copy.deepcopy(self.context)
            bad["units"][0]["descriptor"][field] = 0
            with self.assertRaises(jsonschema.ValidationError):
                jsonschema.validate(bad, self.schemas["context"])

    def test_agent_draft_schema_and_independent_acceptance_identity(self):
        schema = json.loads((CONTRACTS / "analysis-draft.schema.json").read_text())
        jsonschema.Draft202012Validator.check_schema(schema)
        draft, selection, expected = (load(name) for name in (
            "analysis-draft.example.json", "analysis-selection.example.json", "acceptance.expected.json"))
        jsonschema.validate(draft, schema)
        jsonschema.validate(selection, schema["$defs"]["selection"])
        ids = sorted(selection["sourceIds"])
        configuration = digest("analysis-acceptance-configuration/1", ["synthetic", "unknown", str(len(ids))] + ids)
        recipe = hashlib.sha256((FIXTURES / "agent-analysis-recipe.txt").read_bytes()).hexdigest()
        self.assertEqual(configuration, expected["configurationDigest"])
        self.assertEqual(recipe, expected["recipeDigest"])
        fields = [CONTEXT_DIGEST, "synthetic", "unknown", configuration, recipe, str(len(draft["claims"]))]
        for claim in draft["claims"]:
            fields += [claim[k] for k in ("id", "classification", "concept", "explanation")] + [str(len(claim["evidence"]))]
            for ref in claim["evidence"]:
                fields += evidence_fields(ref)
            fields += [str(len(claim["apiMentions"]))]
            for mention in claim["apiMentions"]:
                fields += [mention["token"], str(len(mention["evidence"]))]
                for ref in mention["evidence"]:
                    fields += evidence_fields(ref)
        fields += [str(len(draft["associations"]))]
        for association in draft["associations"]:
            fields += [association[k] for k in ("type", "fromClaim", "targetSourceId")] + [str(len(association["evidence"]))]
            for ref in association["evidence"]:
                fields += evidence_fields(ref)
        self.assertEqual(digest("analysis-package/1", fields + frame("issues", draft["issues"])), expected["digest"])
        for extra in ("approval", "approved", "provider", "contextDigest", "digest", "usage"):
            bad = copy.deepcopy(draft)
            bad[extra] = True
            with self.assertRaises(jsonschema.ValidationError):
                jsonschema.validate(bad, schema)
        for key in draft:
            bad = copy.deepcopy(draft)
            del bad[key]
            with self.assertRaises(jsonschema.ValidationError):
                jsonschema.validate(bad, schema)
        for invalid in ([], [ids[0], ids[0]], ["foreign"]):
            with self.assertRaises(jsonschema.ValidationError):
                jsonschema.validate({"sourceIds": invalid}, schema["$defs"]["selection"])


if __name__ == "__main__":
    unittest.main()
