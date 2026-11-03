// ingest.guides -> domain, catalog.sqlite, search.lucene, embeddings.onnx (AD-1). Story 3.5 parses
// allowlisted guide HTML with JSoup and converted-deck markdown by hand; names are linked to the catalog.
dependencies {
    api(project(":domain"))
    api(project(":catalog-sqlite"))
    api(project(":search-lucene"))
    api(project(":embeddings-onnx"))

    // AD-10 static HTML parsing. Kept 'implementation' so JSoup types never leak past this module.
    implementation(libs.jsoup)
    implementation(libs.jackson)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
