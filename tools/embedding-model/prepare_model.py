"""Build the embedding model folder used by `cli embed`, `cli ingest --model` and `cli serve`.

Usage: python prepare_model.py <downloaded-dir> <model-dir>

<downloaded-dir> holds tokenizer.json, onnx/model_quantized.onnx and onnx/model_quantized.onnx_data from
https://huggingface.co/onnx-community/embeddinggemma-2-ONNX/tree/daa72c51243991dfcaf9f9137d2c573d8f7790c0
The script checks their SHA-256, sets accuracy_level=4 on every MatMulNBits node (int8 arithmetic; a query then
takes 25-60 ms instead of 200-340 ms) and checks that the result is the known patched file. No network access and
no packages are needed: the ONNX protobuf is edited directly. Never use the fp16 files: the model card says they
silently give wrong vectors.
"""
import hashlib
import shutil
import sys
from pathlib import Path

GRAPH = "onnx/model_quantized.onnx"
INPUTS = {
    "tokenizer.json": "4d777ef5bdc1aa36227abdfb77c3e49e7b9c892d16e1b6bda41c393504828be4",
    GRAPH: "d06edd601f851c633a2519304cbeb8dc6170d7ceb61b436625c17fb9b6e74953",
    "onnx/model_quantized.onnx_data": "278a7ff1248c3618e4bd11a607fc54f7bdc7778854230f3956d3f86bd9db4f3b",
}
PATCHED = "903fc9c1df518dc50e0f2c12765203e31386754a3c6afd3c231c463e9af6ac0e"
NODES = 146

# ONNX protobuf field numbers.
MODEL_GRAPH, GRAPH_NODE, NODE_OP_TYPE, NODE_ATTRIBUTE, ATTRIBUTE_NAME = 7, 1, 4, 5, 1


def read_varint(data, at):
    result = shift = 0
    while True:
        byte = data[at]
        at += 1
        result |= (byte & 127) << shift
        shift += 7
        if byte < 128:
            return result, at


def varint(value):
    out = bytearray()
    while True:
        byte = value & 127
        value >>= 7
        if not value:
            out.append(byte)
            return bytes(out)
        out.append(byte | 128)


def fields(data):
    """Yield (field number, value, raw bytes) for each protobuf field."""
    at = 0
    while at < len(data):
        start = at
        key, at = read_varint(data, at)
        wire = key & 7
        if wire == 0:
            value, at = read_varint(data, at)
        elif wire == 2:
            size, at = read_varint(data, at)
            value = data[at:at + size]
            at += size
        elif wire == 5:
            value = data[at:at + 4]
            at += 4
        elif wire == 1:
            value = data[at:at + 8]
            at += 8
        else:
            raise ValueError(f"unsupported wire type {wire}")
        yield key >> 3, value, data[start:at]


def message(number, value):
    return varint(number << 3 | 2) + varint(len(value)) + value


# AttributeProto: name="accuracy_level", i=4 (field 3), type=INT (field 20, value 2)
ACCURACY = message(ATTRIBUTE_NAME, b"accuracy_level") + varint(3 << 3) + varint(4) + varint(20 << 3) + varint(2)


def patch(model):
    patched = 0

    def node(data):
        nonlocal patched
        parts = list(fields(data))
        if not any(number == NODE_OP_TYPE and value == b"MatMulNBits" for number, value, _ in parts):
            return data
        for number, value, _ in parts:
            if number == NODE_ATTRIBUTE and any(n == ATTRIBUTE_NAME and v == b"accuracy_level" for n, v, _ in fields(value)):
                raise ValueError("node already has accuracy_level")
        patched += 1
        return data + message(NODE_ATTRIBUTE, ACCURACY)

    out = bytearray()
    for number, value, raw in fields(model):
        if number == MODEL_GRAPH:
            graph = b"".join(message(GRAPH_NODE, node(v)) if n == GRAPH_NODE else r for n, v, r in fields(value))
            raw = message(MODEL_GRAPH, graph)
        out += raw
    return bytes(out), patched


def sha256(path):
    with open(path, "rb") as file:
        return hashlib.file_digest(file, "sha256").hexdigest()


def main(source, target):
    for name, expected in INPUTS.items():
        actual = sha256(source / name)
        if actual != expected:
            sys.exit(f"{name}: SHA-256 {actual}, expected {expected}")
    model, patched = patch((source / GRAPH).read_bytes())
    if patched != NODES:
        sys.exit(f"patched {patched} MatMulNBits nodes, expected {NODES}")
    if hashlib.sha256(model).hexdigest() != PATCHED:
        sys.exit("patched model differs from the known file")
    (target / "onnx").mkdir(parents=True, exist_ok=True)
    for name in INPUTS:
        if name != GRAPH:
            shutil.copyfile(source / name, target / name)
    (target / GRAPH).write_bytes(model)
    print(f"{target}: {patched} nodes patched, SHA-256 {PATCHED}")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(Path(sys.argv[1]), Path(sys.argv[2]))
