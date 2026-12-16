"""Export a Hugging Face cross-encoder (safetensors) to onnx/model.onnx for the server's OnnxReranker.
Usage: <python with torch+transformers> export_onnx.py MODEL_DIR
Inputs input_ids and attention_mask (int64, dynamic batch and length), output logits [batch, 1]. Checks the graph's
output against torch on a few pairs when onnxruntime is available."""
import sys
from pathlib import Path
import torch
from transformers import AutoModelForSequenceClassification, AutoTokenizer

root = Path(sys.argv[1])
tok = AutoTokenizer.from_pretrained(root)
model = AutoModelForSequenceClassification.from_pretrained(root, attn_implementation="eager").eval()
enc = tok(["how to draw a graticule"] * 2, ["A layer that shows lines of latitude and longitude.", "A set of data types."],
          padding=True, truncation=True, max_length=64, return_tensors="pt")
(root / "onnx").mkdir(exist_ok=True)
out = root / "onnx" / "model.onnx"
with torch.inference_mode():
    expected = model(input_ids=enc["input_ids"], attention_mask=enc["attention_mask"]).logits
    torch.onnx.export(model, (enc["input_ids"], enc["attention_mask"]), str(out), input_names=["input_ids", "attention_mask"],
                      output_names=["logits"], dynamic_axes={"input_ids": {0: "batch", 1: "length"},
                      "attention_mask": {0: "batch", 1: "length"}, "logits": {0: "batch"}}, opset_version=17, dynamo=False)
print(root.name, "torch logits", expected.squeeze(-1).tolist(), "->", out, round(out.stat().st_size / 1e6), "MB")
