package com.luciadmcp.knowledge.cli.pipeline;

import com.luciadmcp.knowledge.domain.IndexManifest;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * The machine-readable summary of one ingestion run (Story 1.4), written to a fixed path at the end
 * of every run — including aborted runs — so a failure is diagnosable without reading logs by hand.
 *
 * <p>The JSON is deterministic: field order is fixed, lists preserve their given order, and nothing
 * time- or run-varying is included, so two runs over identical inputs produce byte-identical report
 * content. It is a diagnostic artifact only; it does not implement activation or the active-index
 * pointer (Epic 6).
 *
 * @param manifest             the build identity and compatibility fingerprints
 * @param aborted              whether the run stopped early (fail-fast, or a build-invalidating failure)
 * @param activationOccurred   whether the ACTIVATION stage ran to completion
 * @param stages               per-stage throughput (ran / skipped-on-resume / completed / not-run)
 * @param failures             every failure collected during the run
 * @param relationshipResolution exact/ambiguous/unresolved relationship counts, grouped jointly by
 *                                relationship type then resolution kind (structurally present; zero
 *                                under stub stages)
 * @param guides               Story 3.5 guide coverage JSON written by {@link GuidesStage}, or null when the
 *                             guides stage has not run for this build
 * @param embeddings           embedding coverage JSON, or null for a build without vectors
 * @param reusedFrom           the build whose records were copied, or null when the sources were read
 */
record IngestionReport(
        IndexManifest manifest,
        boolean aborted,
        boolean activationOccurred,
        List<StageEntry> stages,
        List<FailureEntry> failures,
        ResolutionSummary relationshipResolution, CoverageSnapshot coverage, String guides, String embeddings, String reusedFrom,
        String javadocPictures) {

    IngestionReport(IndexManifest manifest, boolean aborted, boolean activationOccurred, List<StageEntry> stages, List<FailureEntry> failures,
            ResolutionSummary relationshipResolution, CoverageSnapshot coverage, String guides, String embeddings) {
        this(manifest, aborted, activationOccurred, stages, failures, relationshipResolution, coverage, guides, embeddings, null);
    }

    IngestionReport(IndexManifest manifest, boolean aborted, boolean activationOccurred, List<StageEntry> stages, List<FailureEntry> failures,
            ResolutionSummary relationshipResolution, CoverageSnapshot coverage, String guides, String embeddings, String reusedFrom) {
        this(manifest, aborted, activationOccurred, stages, failures, relationshipResolution, coverage, guides, embeddings, reusedFrom, null);
    }

    public IngestionReport {
        stages = List.copyOf(stages);
        failures = List.copyOf(failures);
    }

    /** One stage's throughput line. */
    record StageEntry(PipelineStage stage, StageStatus status) {
    }

    /** One failure: which stage, how severe, and the offending file (null when not file-attributable). */
    record FailureEntry(PipelineStage stage, FailureSeverity severity, String file, String message) {
    }

    /**
     * Relationship-resolution counts. Totals plus a joint breakdown by relationship type and
     * resolution kind: one {@link ResolutionCell} per (type, kind) combination actually observed.
     * With Story-1.3 stub stages there are no relationships, so the totals are zero and {@code cells}
     * is empty; the shape is fixed here for Epics 2–3 to populate.
     *
     * @param exact      count of exactly-resolved relationships
     * @param ambiguous  count of ambiguously-resolved relationships
     * @param unresolved count of unresolved relationships
     * @param cells      per-(relationship-type, resolution-kind) breakdown (empty under stubs)
     */
    record ResolutionSummary(long exact, long ambiguous, long unresolved, List<ResolutionCell> cells) {

        ResolutionSummary {
            cells = List.copyOf(cells);
        }

        static ResolutionSummary from(java.util.List<com.luciadmcp.knowledge.domain.ReferenceResolution> resolutions) {
            java.util.Map<String, long[]> counts = new java.util.TreeMap<>();
            long[] totals = new long[3];
            for (var r : resolutions) {
                int status = switch (r.status()) { case EXACT -> 0; case AMBIGUOUS -> 1; case UNRESOLVED -> 2; };
                totals[status]++;
                counts.computeIfAbsent(r.relationshipType().name() + ":" + r.kind().name(), key -> new long[3])[status]++;
            }
            java.util.List<ResolutionCell> cells = new java.util.ArrayList<>();
            counts.forEach((key, values) -> {
                String[] parts = key.split(":");
                cells.add(new ResolutionCell(parts[0], parts[1], values[0], values[1], values[2]));
            });
            return new ResolutionSummary(totals[0], totals[1], totals[2], cells);
        }

        /** The zero summary used while stages are stubs and no relationships exist yet. */
        static ResolutionSummary empty() {
            return new ResolutionSummary(0, 0, 0, List.of());
        }
    }

    /** One relationship-type × resolution-kind cell and its status counts. */
    record ResolutionCell(String relationshipType, String resolutionKind, long exact, long ambiguous, long unresolved) {
    }

    /** Writes the deterministic JSON to {@code path}, creating parent directories as needed. */
    public void writeTo(Path path) {
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, toJson(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("failed to write ingestion report to " + path, e);
        }
    }

    /** Serializes to deterministic JSON: fixed field order, ordered lists, escaped strings. */
    public String toJson() {
        StringBuilder sb = new StringBuilder(512);
        sb.append("{\n");
        sb.append("  \"reportVersion\": 2,\n");
        field(sb, "  ", "profile", manifest.profile()).append(",\n");
        field(sb, "  ", "runtimeFingerprint", manifest.runtimeDigest()).append(",\n");
        field(sb, "  ", "recipeFingerprint", manifest.recipeDigest()).append(",\n");
        field(sb, "  ", "capabilityFingerprint", manifest.capabilityFingerprint()).append(",\n");
        field(sb, "  ", "technicalRatification", "PENDING").append(",\n");
        field(sb, "  ", "completion", aborted ? "ABORTED" : failures.isEmpty() && coverage != null && coverage.completeForProfile() ? "COMPLETE_FOR_PROFILE" : "PARTIAL").append(",\n");
        sb.append("  \"coverage\": ").append(coverage==null ? "{\"availability\":\"UNAVAILABLE\",\"reason\":\"MISSING_CORRUPT_OR_MISMATCHED_SNAPSHOT\",\"pages\":null,\"records\":null,\"sections\":null,\"independentExpectations\":null}" : coverage.toJson()).append(",\n");
        field(sb, "  ", "buildId", manifest.buildId()).append(",\n");
        field(sb, "  ", "sdkVersion", manifest.sdkVersion()).append(",\n");
        field(sb, "  ", "relationshipScope", new com.luciadmcp.knowledge.domain.RelationshipScope(manifest.sdkVersion()).boundary()).append(",\n");
        field(sb, "  ", "toolchainFingerprint", manifest.toolchainFingerprint()).append(",\n");
        sb.append("  \"aborted\": ").append(aborted).append(",\n");
        sb.append("  \"activationOccurred\": ").append(activationOccurred).append(",\n");

        sb.append("  \"stages\": [");
        for (int i = 0; i < stages.size(); i++) {
            StageEntry s = stages.get(i);
            sb.append(i == 0 ? "\n" : ",\n");
            sb.append("    {\"stage\": ").append(quote(s.stage().name()))
                    .append(", \"status\": ").append(quote(s.status().name())).append("}");
        }
        sb.append(stages.isEmpty() ? "],\n" : "\n  ],\n");

        sb.append("  \"failures\": [");
        for (int i = 0; i < failures.size(); i++) {
            FailureEntry f = failures.get(i);
            sb.append(i == 0 ? "\n" : ",\n");
            sb.append("    {\"stage\": ").append(quote(f.stage().name()))
                    .append(", \"severity\": ").append(quote(f.severity().name()))
                    .append(", \"file\": ").append(f.file() == null ? "null" : quote(f.file()))
                    .append(", \"message\": ").append(quote(f.message())).append("}");
        }
        sb.append(failures.isEmpty() ? "],\n" : "\n  ],\n");

        ResolutionSummary r = relationshipResolution;
        if (r == null) {
            sb.append("  \"relationshipResolution\": null");
        } else {
            sb.append("  \"relationshipResolution\": {\n");
            sb.append("    \"exact\": ").append(r.exact()).append(",\n");
            sb.append("    \"ambiguous\": ").append(r.ambiguous()).append(",\n");
            sb.append("    \"unresolved\": ").append(r.unresolved()).append(",\n");
            cells(sb, r.cells()).append("\n");
            sb.append("  }");
        }
        // Story 3.5: guide coverage as written by the guides stage, or null when it has not run.
        sb.append(",\n  \"guides\": ").append(guides == null ? "null" : guides);
        // Builds without vectors keep their report bytes.
        if (embeddings != null) sb.append(",\n  \"embeddings\": ").append(embeddings);
        if (reusedFrom != null) sb.append(",\n  \"reusedFrom\": ").append(quote(reusedFrom));
        // Javadoc pictures, when the catalog stage found any; other builds keep their report bytes.
        if (javadocPictures != null) sb.append(",\n  \"javadocPictures\": ").append(javadocPictures);
        sb.append("\n");

        sb.append("}\n");
        return sb.toString();
    }

    private static StringBuilder cells(StringBuilder sb, List<ResolutionCell> list) {
        sb.append("    \"cells\": [");
        for (int i = 0; i < list.size(); i++) {
            ResolutionCell c = list.get(i);
            sb.append(i == 0 ? "\n" : ",\n");
            sb.append("      {\"relationshipType\": ").append(quote(c.relationshipType()))
                    .append(", \"resolutionKind\": ").append(quote(c.resolutionKind()))
                    .append(", \"exact\": ").append(c.exact())
                    .append(", \"ambiguous\": ").append(c.ambiguous())
                    .append(", \"unresolved\": ").append(c.unresolved()).append("}");
        }
        sb.append(list.isEmpty() ? "]" : "\n    ]");
        return sb;
    }

    private static StringBuilder field(StringBuilder sb, String indent, String key, String value) {
        return sb.append(indent).append(quote(key)).append(": ").append(quote(value));
    }

    /** JSON string literal with the mandatory escapes. */
    static String quote(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 2);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }
}
