---
source: "layers.pptx"
sourceKind: "slide-deck"
sourceSha256: "1111111111111111111111111111111111111111111111111111111111111111"
converter: "docling 2"
worker: "worker/1"
models:
  - "heron"
---
<!-- slide: 1 -->
# Demo layers
Synthetic training deck for the demo SDK.
<!-- slide: 2 -->
## Creating a layer
1. Create a TLspDemoLayerBuilder with newBuilder().
2. Set the body styles, then call build().
3. Add the layer to the view with addLayer.
<!-- notes -->
Remind students that bodyEditable must be set before build.
<!-- /notes -->
<!-- slide: 3 -->
## Prerequisites
A view must exist before layers are added.
