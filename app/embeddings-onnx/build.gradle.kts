// embeddings.onnx -> domain (AD-1). Implements Embedder (AD-21) with the in-process model.
dependencies {
    api(project(":domain"))
    implementation(libs.onnxruntime)
    implementation(libs.djl.tokenizers)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
