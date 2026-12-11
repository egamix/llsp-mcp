// embeddings.onnx -> domain (AD-1). Implements Embedder (AD-21) with the in-process model.
// -PonnxGpu=true swaps in the GPU build of ONNX Runtime (CUDA 12, cuDNN 9) so rerankDevice: gpu can work. It is the
// same API with a larger native library; the default stays the CPU build.
val onnxGpu = providers.gradleProperty("onnxGpu").map { it.toBoolean() }.getOrElse(false)
dependencies {
    api(project(":domain"))
    implementation(if (onnxGpu) libs.onnxruntime.gpu else libs.onnxruntime)
    implementation(libs.djl.tokenizers)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
