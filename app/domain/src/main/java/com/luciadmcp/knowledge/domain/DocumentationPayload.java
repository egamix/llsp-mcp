package com.luciadmcp.knowledge.domain;

import java.util.List;

/** Ordered durable content contract. Parsing/persistence implementations belong to Stories 2.9-2.11. */

public record DocumentationPayload(String recordId, String sourceHash, List<Section> sections, String contentHash) {

    public static final int MAX_SECTIONS = 256, MAX_BLOCKS = 4096, MAX_BYTES = 1_048_576;

    public enum BlockKind { PARAGRAPH, CODE, TABLE, LIST, NOTE, PICTURE }

    /**
     * Story 3.13: a picture file the section shows. {@code relativePath} is {@code /}-separated and relative to
     * the source root, {@code sha256} hashes the file bytes, width and height are pixels (0 when unknown) and
     * {@code alt} is the source's alternative text. The block text holds the caption, or the alt text without one.
     */
    public record Picture(String relativePath, String sha256, String mediaType, int width, int height, String alt) {
        public Picture {
            if (relativePath == null || relativePath.isBlank() || relativePath.startsWith("/") || relativePath.contains("\\")
                    || java.util.Arrays.asList(relativePath.split("/", -1)).contains(".."))
                throw new IllegalArgumentException("invalid picture path");
            if (sha256 == null || !sha256.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("invalid picture hash");
            if (mediaType == null || !mediaType.matches("image/[a-z0-9.+-]+")) throw new IllegalArgumentException("invalid picture media type");
            if (width < 0 || height < 0 || alt == null) throw new IllegalArgumentException("invalid picture fields");
        }
        public List<String> fields() { return List.of(relativePath, sha256, mediaType, Integer.toString(width), Integer.toString(height), alt); }
        public static Picture fromFields(List<String> f) {
            if (f.size() != 6) throw new IllegalArgumentException("CORRUPT_CONTENT");
            return new Picture(f.get(0), f.get(1), f.get(2), Integer.parseInt(f.get(3)), Integer.parseInt(f.get(4)), f.get(5));
        }
    }

    public record Link(String label, String originalTarget, String sdkVersion, SourceLocator locator) {

        public Link { if (label == null || originalTarget == null || sdkVersion == null || locator == null) throw new IllegalArgumentException("link fields required"); }

    }

    public record Table(List<String> headers, List<List<String>> rows) {

        public Table { headers=List.copyOf(headers); rows=rows.stream().map(List::copyOf).toList(); int width=headers.size(); if (rows.stream().anyMatch(r -> r.size()!=width)) throw new IllegalArgumentException("ragged table"); }

    }

    public record ListItem(String text, List<ListItem> children) {

        public ListItem { if(text==null || children==null) throw new IllegalArgumentException("list item required"); children=List.copyOf(children); }

    }

    public record Block(BlockKind kind, String label, String text, List<Link> links,

            java.util.Optional<Table> table, List<ListItem> items, boolean ordered, java.util.Optional<Picture> picture) {

        public Block(BlockKind kind,String label,String text,List<Link> links) { this(kind,label,text,links,java.util.Optional.empty(),List.of(),false); }

        public Block(BlockKind kind,String label,String text,List<Link> links,java.util.Optional<Table> table,List<ListItem> items,boolean ordered) { this(kind,label,text,links,table,items,ordered,java.util.Optional.empty()); }

        /** A {@link BlockKind#PICTURE} block; {@code text} is the caption, or the alt text when there is none. */
        public static Block picture(String label,String text,Picture picture) { return new Block(BlockKind.PICTURE,label,text,List.of(),java.util.Optional.empty(),List.of(),false,java.util.Optional.of(picture)); }

        public Block { if (kind == null || label == null || text == null || links == null || table == null || items == null || picture == null) throw new IllegalArgumentException("block fields required"); links = List.copyOf(links); items=List.copyOf(items); if(table.isPresent() && kind!=BlockKind.TABLE || !items.isEmpty() && kind!=BlockKind.LIST || picture.isPresent() != (kind==BlockKind.PICTURE)) throw new IllegalArgumentException("block structure mismatch"); }

    }

    public record Citation(String sourceId, String sourceHash, String notes) {
        public Citation {
            if (sourceId == null || !sourceId.matches("s-[0-9a-f]{64}"))
                throw new IllegalArgumentException("invalid citation source ID");
            PreparationContext.hash(sourceHash);
            if (!java.util.Set.of("none", "only", "some", "not-applicable").contains(notes))
                throw new IllegalArgumentException("invalid notes coverage");
        }
    }

    public record Section(String id, String title, SourceLocator locator, List<Block> blocks,
            java.util.Optional<Citation> citation) {
        public Section(String id, String title, SourceLocator locator, List<Block> blocks) {
            this(id, title, locator, blocks, java.util.Optional.empty());
        }
        public Section {
            if (id == null || id.isBlank() || title == null || locator == null || blocks == null || citation == null)
                throw new IllegalArgumentException("section fields required");
            if (citation.isPresent() && (locator.kind() != SourceLocator.Kind.SOURCE || locator.lines().isEmpty()))
                throw new IllegalArgumentException("citation requires source lines");
            blocks = List.copyOf(blocks);
        }

    }

    public DocumentationPayload {

        if (recordId == null || recordId.isBlank() || sourceHash == null || !sourceHash.matches("[0-9a-f]{64}") || sections == null || contentHash == null) throw new IllegalArgumentException("payload fields required");

        sections = List.copyOf(sections);

        if (sections.size() > MAX_SECTIONS || sections.stream().mapToInt(s -> s.blocks().size()).sum() > MAX_BLOCKS) throw new IllegalArgumentException("PAYLOAD_TOO_LARGE");

        if (sections.stream().map(Section::id).distinct().count() != sections.size()) throw new IllegalArgumentException("duplicate section id");

        List<String> fields = canonicalFields(sections);

        long bytes = fields.stream().filter(java.util.Objects::nonNull).mapToLong(v -> v.getBytes(java.nio.charset.StandardCharsets.UTF_8).length).sum();

        if (bytes > MAX_BYTES) throw new IllegalArgumentException("PAYLOAD_TOO_LARGE");

        if (!contentHash.equals(ContentHashes.contentHash(fields))) throw new IllegalArgumentException("content hash mismatch");

    }

    public String searchableText() {
        java.util.ArrayList<String> text=new java.util.ArrayList<>();
        for(var section:sections) { text.add(section.title()); for(var block:section.blocks()) {
            text.add(block.label()); text.add(block.text()); block.links().forEach(link -> text.add(link.label()));
            block.table().ifPresent(table -> { text.addAll(table.headers()); table.rows().forEach(text::addAll); });
            searchableItems(text,block.items());
        } }
        return String.join("\n",text);
    }
    private static void searchableItems(List<String> text,List<ListItem> items) { for(var item:items) { text.add(item.text()); searchableItems(text,item.children()); } }
    private static final class BoundedFields extends java.util.ArrayList<String> {
        private long bytes;
        @Override public boolean add(String field) {
            if(size()>=65536 || field!=null && field.length()>MAX_BYTES) throw new IllegalArgumentException("PAYLOAD_TOO_LARGE");
            bytes+=field==null ? 0 : field.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            if(bytes>MAX_BYTES) throw new IllegalArgumentException("PAYLOAD_TOO_LARGE"); return super.add(field);
        }
        @Override public boolean addAll(java.util.Collection<? extends String> values) { for(String field:values)add(field);return !values.isEmpty(); }
    }

    public static List<String> canonicalFields(List<Section> sections) {

        java.util.ArrayList<String> fields = new BoundedFields();

        if(sections.size()>MAX_SECTIONS) throw new IllegalArgumentException("PAYLOAD_TOO_LARGE");
        fields.add(Integer.toString(sections.size()));

        for (Section s : sections) {

            fields.add(s.id()); fields.add(s.title()); locatorFields(fields, s.locator()); fields.add(Integer.toString(s.blocks().size()));

            for (Block b : s.blocks()) {

                // Blocks without a picture keep the original two markers, so payloads stored before 3.13 hash the same.
                fields.add(b.table().isPresent() ? "table" : b.picture().isPresent() ? "picture" : "absent");

                b.picture().ifPresent(p -> fields.addAll(p.fields()));

                if(b.table().isPresent()) { Table t=b.table().get(); fields.add(Integer.toString(t.headers().size())); fields.addAll(t.headers()); fields.add(Integer.toString(t.rows().size())); for(var row:t.rows()) fields.addAll(row); }

                fields.add(Boolean.toString(b.ordered())); listFields(fields,b.items(),0);

                fields.add(b.kind().name()); fields.add(b.label()); fields.add(b.text()); fields.add(Integer.toString(b.links().size()));

                for (Link l : b.links()) { fields.add(l.label()); fields.add(l.originalTarget()); fields.add(l.sdkVersion()); locatorFields(fields, l.locator()); }

            }
            s.citation().ifPresent(c -> fields.addAll(List.of("explanation-citation/1", c.sourceId(), c.sourceHash(), c.notes())));

        }

        return java.util.Collections.unmodifiableList(fields);

    }

    private static void listFields(java.util.List<String> f,List<ListItem> items,int depth) {

        if(depth>32) throw new IllegalArgumentException("PAYLOAD_TOO_LARGE");

        f.add(Integer.toString(items.size())); for(var item:items) { f.add(item.text()); listFields(f,item.children(),depth+1); }

    }

    private static void locatorFields(java.util.List<String> f, SourceLocator l) { f.add(l.kind().name()); f.add(l.relativePath()); f.add(l.anchor().orElse(null)); f.add(l.reason()); f.add(l.lines().map(r -> r.first()+":"+r.last()).orElse(null)); f.add(l.section().orElse(null)); var original=l.original().map(SourceLocator.OriginalDocument::fields).orElse(List.of()); f.add(Integer.toString(original.size())); f.addAll(original); }

}
