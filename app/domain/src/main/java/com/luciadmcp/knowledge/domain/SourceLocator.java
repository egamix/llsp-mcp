package com.luciadmcp.knowledge.domain;
import java.util.Optional;
/** Actual source position or explicit absence. Never synthesize an anchor from a symbol. */
public record SourceLocator(Kind kind, String relativePath, Optional<String> anchor, String reason, Optional<LineRange> lines, Optional<String> section, Optional<OriginalDocument> original) {
    public record OriginalDocument(String sourceKind, String relativePath, String sourceSha256,
            String converter, String worker, java.util.List<String> models, Optional<String> notesBaseline,
            Optional<String> notesBaselineSha256, LineRange range) {
        public OriginalDocument {
            if (!java.util.Set.of("pdf", "slide-deck").contains(sourceKind)) throw new IllegalArgumentException("invalid source kind");
            PreparationContext.path(relativePath); PreparationContext.hash(sourceSha256);
            if (converter == null || converter.isBlank() || worker == null || worker.isBlank() || models == null || models.isEmpty() || models.size()>128 || models.stream().anyMatch(String::isBlank) || range == null || notesBaseline == null || notesBaselineSha256 == null) throw new IllegalArgumentException("invalid conversion provenance");
            PreparationContext.text(converter); PreparationContext.text(worker); models=PreparationContext.strings(models);
            if(notesBaseline.isPresent()!=notesBaselineSha256.isPresent()) throw new IllegalArgumentException("incomplete notes baseline");
            notesBaseline.ifPresent(PreparationContext::path); notesBaselineSha256.ifPresent(PreparationContext::hash);
            if (!(sourceKind.equals("pdf") ? relativePath.toLowerCase(java.util.Locale.ROOT).endsWith(".pdf") : relativePath.toLowerCase(java.util.Locale.ROOT).endsWith(".pptx"))) throw new IllegalArgumentException("source extension mismatch");
        }
        public java.util.List<String> fields() {
            var f=new java.util.ArrayList<String>(java.util.Arrays.asList(sourceKind,relativePath,sourceSha256,converter,worker,notesBaseline.orElse(null),notesBaselineSha256.orElse(null),""+range.first(),""+range.last()));f.addAll(models);return f;
        }
        public static OriginalDocument fromFields(java.util.List<String> f) {
            if(f.size()<10)throw new IllegalArgumentException("invalid conversion provenance");
            return new OriginalDocument(f.get(0),f.get(1),f.get(2),f.get(3),f.get(4),f.subList(9,f.size()),Optional.ofNullable(f.get(5)),Optional.ofNullable(f.get(6)),new LineRange(Integer.parseInt(f.get(7)),Integer.parseInt(f.get(8))));
        }
    }
    public SourceLocator(Kind kind,String path,Optional<String> anchor,String reason,Optional<LineRange> lines,Optional<String> section) { this(kind,path,anchor,reason,lines,section,Optional.empty()); }
    public record LineRange(int first, int last) { public LineRange { if (first < 1 || last < first) throw new IllegalArgumentException("invalid line range"); } }
    public SourceLocator(Kind kind, String path, Optional<String> anchor, String reason) { this(kind,path,anchor,reason,Optional.empty(),Optional.empty()); }
    public enum Kind { SOURCE, ABSENT, EXTERNAL }
    public SourceLocator {
        if (kind == null || relativePath == null || anchor == null || reason == null || lines == null || section == null || original == null) throw new IllegalArgumentException("locator fields required");
        if (kind == Kind.SOURCE && (relativePath.isBlank() || relativePath.startsWith("/") || relativePath.contains("\\") || relativePath.contains(":") || java.util.Arrays.asList(relativePath.split("/")).contains(".."))) throw new IllegalArgumentException("source-relative path required");
        if(original.isPresent() && (kind!=Kind.SOURCE || lines.isEmpty() || anchor.isPresent())) throw new IllegalArgumentException("converted source requires markdown lines and no anchor");
        if (anchor.isPresent() && anchor.get().isBlank()) throw new IllegalArgumentException("empty anchor must be absent");
        if (kind == Kind.ABSENT && (reason.isBlank() || anchor.isPresent() || lines.isPresent() || section.isPresent())) throw new IllegalArgumentException("absent locator requires reason, no anchor");
    }
}
