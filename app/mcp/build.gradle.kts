// MCP server: the read tools over MCP on Micronaut (HTTP with Netty, or stdio), plus /health.
dependencies {
    val micronaut = platform(libs.micronaut.platform)
    api(project(":domain"))
    api(project(":retrieval"))
    api(libs.mcp.sdk)
    api(libs.jackson)
    implementation(libs.json.schema)

    implementation(micronaut)
    annotationProcessor(micronaut)
    annotationProcessor(libs.micronaut.inject.java)
    implementation(libs.micronaut.mcp.server)
    implementation(libs.micronaut.http.server.jetty)
    implementation(libs.micronaut.management)
    implementation(libs.micronaut.jackson.databind)
    runtimeOnly(libs.logback.classic)
    runtimeOnly(libs.yaml)

    testAnnotationProcessor(micronaut)
    testAnnotationProcessor(libs.micronaut.inject.java)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.logback.classic)
    testRuntimeOnly(libs.junit.platform.launcher)
}
tasks.processResources { from(rootProject.file("../docs/contracts")) { include("*.schema.json"); into("contracts") } }
