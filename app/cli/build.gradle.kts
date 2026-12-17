plugins { application }
// cli -> config, all ingest.*, mcp (AD-1). The composition root: ingest | serve | validate
// entrypoints; the only module allowed to wire ingest and serving together.
dependencies {
    api(project(":config"))
    api(project(":ingest-javadoc"))
    api(project(":ingest-examples"))
    api(project(":ingest-guides"))
    api(project(":ingest-trainings"))
    api(project(":mcp"))

    // Test-only (Story 1.2). AD-1: `cli` has no banned-group entry, so JUnit as a test
    // dependency is permitted; :checkDependencyDirection still passes. These jars never reach
    // any runtime/serving classpath.
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

application {
    mainClass.set("com.luciadmcp.knowledge.cli.CliMain")
    // Lucene uses SIMD for vector math only when this module is readable; without it building the vector
    // index and scoring vector queries fall back to plain loops. Native access is for SQLite, ONNX Runtime, the
    // tokenizers and Lucene; without it Java 25 prints a warning for each.
    applicationDefaultJvmArgs = listOf("--add-modules", "jdk.incubator.vector", "--enable-native-access=ALL-UNNAMED")
}
