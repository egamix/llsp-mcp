package com.luciadmcp.knowledge.cli.pipeline;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Optional;

/**
 * Story 3.5 guide coverage for the ingestion report: whether the allowlist was found, how many files were
 * selected, skipped and failed, how many sections were stored, and per file the names that resolved exactly,
 * ambiguously or not at all. Written by {@link GuidesStage} into the build's staging folder and embedded
 * verbatim as the report's {@code guides} object, so a resumed run reports the same numbers. Deterministic.
 *
 * @param allowlist        {@code FOUND} or {@code NOT_FOUND}
 * @param patterns         usable allowlist globs
 * @param filesSkipped     files under {@code --guides} not read: matching no glob, or not {@code .html}/{@code .md}
 * @param files            one entry per selected file, in path order
 */
record GuidesReport(String allowlist, int patterns, long filesSkipped, List<FileEntry> files) {
    static final String FILE = "guides-report.json";

    /**
     * @param sectionsStored  GUIDE records stored for the file
     * @param sectionsFailed  sections lost to a failure (too large, identity clash)
     * @param exact           names linked to exactly one catalog record
     */
    record FileEntry(String path, String status, long sectionsStored, long sectionsFailed, long exact, long ambiguous, long unresolved,
            List<String> warnings, String sourceKind, String originalSource, Pictures pictures) {
        FileEntry(String path,String status,long stored,long failed,long exact,long ambiguous,long unresolved,List<String> warnings) { this(path,status,stored,failed,exact,ambiguous,unresolved,warnings,"guide",null); }
        FileEntry(String path,String status,long stored,long failed,long exact,long ambiguous,long unresolved,List<String> warnings,String sourceKind,String originalSource) { this(path,status,stored,failed,exact,ambiguous,unresolved,warnings,sourceKind,originalSource,Pictures.NONE); }
        FileEntry { warnings = List.copyOf(warnings); }
    }

    /**
     * Story 3.13 picture coverage: every {@code <img>} found, those stored as picture blocks, and those left out
     * by the general rule: outside the page content (logos, navigation), icons (larger side at most 64 pixels)
     * and unresolved (file missing, outside the root, not a picture).
     */
    record Pictures(long found, long stored, long outsideContent, long icons, long unresolved) {
        static final Pictures NONE = new Pictures(0, 0, 0, 0, 0);
        Pictures plus(Pictures o) { return new Pictures(found + o.found, stored + o.stored, outsideContent + o.outsideContent, icons + o.icons, unresolved + o.unresolved); }
        String toJson() {
            return "{\"found\":" + found + ",\"stored\":" + stored + ",\"outsideContent\":" + outsideContent
                    + ",\"icons\":" + icons + ",\"unresolved\":" + unresolved + "}";
        }
    }

    GuidesReport { files = List.copyOf(files); }

    long sectionsStored() { return files.stream().mapToLong(FileEntry::sectionsStored).sum(); }

    String toJson() {
        var out = new StringBuilder("{\"allowlist\":").append(IngestionReport.quote(allowlist))
                .append(",\"patterns\":").append(patterns)
                .append(",\"filesSelected\":").append(files.size())
                .append(",\"filesSkipped\":").append(filesSkipped)
                .append(",\"filesFailed\":").append(files.stream().filter(f -> f.status().equals("FAILED")).count())
                .append(",\"sectionsStored\":").append(sectionsStored())
                .append(",\"sectionsFailed\":").append(files.stream().mapToLong(FileEntry::sectionsFailed).sum())
                .append(",\"names\":{\"exact\":").append(files.stream().mapToLong(FileEntry::exact).sum())
                .append(",\"ambiguous\":").append(files.stream().mapToLong(FileEntry::ambiguous).sum())
                .append(",\"unresolved\":").append(files.stream().mapToLong(FileEntry::unresolved).sum())
                .append("},\"pictures\":").append(files.stream().map(FileEntry::pictures).reduce(Pictures.NONE, Pictures::plus).toJson())
                .append(",\"files\":[");
        for (int i = 0; i < files.size(); i++) {
            var f = files.get(i);
            if (i > 0) out.append(',');
            out.append("{\"path\":").append(IngestionReport.quote(f.path())).append(",\"status\":").append(IngestionReport.quote(f.status()))
                    .append(",\"sourceKind\":").append(IngestionReport.quote(f.sourceKind())).append(",\"originalSource\":").append(f.originalSource()==null?"null":IngestionReport.quote(f.originalSource()))
                    .append(",\"sectionsStored\":").append(f.sectionsStored()).append(",\"sectionsFailed\":").append(f.sectionsFailed())
                    .append(",\"exact\":").append(f.exact()).append(",\"ambiguous\":").append(f.ambiguous())
                    .append(",\"unresolved\":").append(f.unresolved()).append(",\"pictures\":").append(f.pictures().toJson()).append(",\"warnings\":[");
            for (int w = 0; w < f.warnings().size(); w++) out.append(w > 0 ? "," : "").append(IngestionReport.quote(f.warnings().get(w)));
            out.append("]}");
        }
        return out.append("]}").toString();
    }

    void write(BuildContext context) {
        try {
            Files.createDirectories(context.stagingDir());
            Path target = context.stagingDir().resolve(FILE), temp = Files.createTempFile(context.stagingDir(), "guides-", ".tmp");
            try {
                Files.writeString(temp, toJson(), StandardCharsets.UTF_8);
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temp); }
        } catch (IOException e) { throw new UncheckedIOException("GUIDES_REPORT_WRITE_FAILED", e); }
    }

    /** The JSON written by the guides stage of this build, or empty when the stage has not run. */
    static Optional<String> restore(Path stagingDir) {
        Path file = stagingDir.resolve(FILE);
        try {
            if (!Files.isRegularFile(file) || Files.size(file) > 16L * 1024 * 1024) return Optional.empty();
            String json = Files.readString(file, StandardCharsets.UTF_8);
            return json.startsWith("{\"allowlist\":") && json.endsWith("]}") ? Optional.of(json) : Optional.empty();
        } catch (IOException | RuntimeException e) { return Optional.empty(); }
    }
}
