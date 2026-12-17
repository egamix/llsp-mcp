# Server image with GPU reranking (rerankDevice: gpu). See deploy/gpu/README.md.
#
# Build context: the GPU install of the server, made with
#   app/gradlew -p app -PonnxGpu=true :cli:installDist
#   docker build -f deploy/gpu/Dockerfile -t luciad-mcp-gpu app/cli/build/install
#
# The base image carries CUDA 12.8 (with cuBLAS) and cuDNN 9, which the ONNX Runtime 1.29 CUDA provider needs. It is
# under the NVIDIA Deep Learning Container License.
FROM nvidia/cuda:12.8.1-cudnn-runtime-ubuntu24.04

RUN apt-get update \
 && apt-get install -y --no-install-recommends openjdk-25-jre-headless unzip \
 && rm -rf /var/lib/apt/lists/*

COPY cli/ /opt/luciad-mcp/

# Unpack the native libraries at build time. At run time nothing is extracted, so the root filesystem can be
# read-only and /tmp can be noexec. ONNX Runtime still creates an empty folder in /tmp, so /tmp must be writable.
RUN set -e; N=/opt/luciad-mcp/native; L=/opt/luciad-mcp/lib; \
    mkdir -p $N/onnxruntime $N/tokenizers $N/sqlite $N/jna; \
    unzip -j -q $L/onnxruntime_gpu-*.jar 'ai/onnxruntime/native/linux-x64/libonnxruntime.so' \
        'ai/onnxruntime/native/linux-x64/libonnxruntime4j_jni.so' \
        'ai/onnxruntime/native/linux-x64/libonnxruntime_providers_shared.so' \
        'ai/onnxruntime/native/linux-x64/libonnxruntime_providers_cuda.so' -d $N/onnxruntime; \
    unzip -j -q $L/tokenizers-*.jar 'native/lib/linux-x86_64/cpu/libtokenizers.so' -d $N/tokenizers; \
    unzip -j -q $L/sqlite-jdbc-*.jar 'org/sqlite/native/Linux/x86_64/libsqlitejdbc.so' -d $N/sqlite; \
    unzip -j -q $L/jna-*.jar 'com/sun/jna/linux-x86-64/libjnidispatch.so' -d $N/jna; \
    apt-get purge -y --auto-remove unzip; \
    chown -R root:0 /opt/luciad-mcp; chmod -R a+rX,go-w /opt/luciad-mcp; \
    # cuBLAS and cuDNN must be on the loader path for the CUDA provider.
    ldconfig -p | grep -q libcublasLt.so.12; ldconfig -p | grep -q libcudnn.so.9

ENV DJL_OFFLINE=true \
    RUST_LIBRARY_PATH=/opt/luciad-mcp/native/tokenizers/libtokenizers.so \
    JAVA_OPTS="-Donnxruntime.native.path=/opt/luciad-mcp/native/onnxruntime -Dorg.sqlite.lib.path=/opt/luciad-mcp/native/sqlite -Dorg.sqlite.lib.name=libsqlitejdbc.so -Djna.boot.library.path=/opt/luciad-mcp/native/jna -Djna.nounpack=true -XX:-UsePerfData -Xmx2g"

# Any non-root user works; OpenShift replaces it with an arbitrary UID in group 0.
USER 10001:0
EXPOSE 8766
ENTRYPOINT ["/opt/luciad-mcp/bin/cli", "serve", "--config", "/config/application.yaml"]
