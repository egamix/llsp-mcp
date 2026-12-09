package com.luciadmcp.knowledge.ingest.guides;

import com.luciadmcp.knowledge.domain.PictureFiles;
import com.luciadmcp.knowledge.domain.ContentHashes;
import com.luciadmcp.knowledge.domain.DocumentationPayload;
import com.luciadmcp.knowledge.domain.SourceLocator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Story 3.5: one converted deck (Story 9.1 markdown) to {@code GUIDE} records, one per {@code ## } section.
 * The YAML header is provenance, not content: only its {@code source} names the deck when there is no
 * {@code # } title. {@code <!-- page: N -->} / {@code <!-- slide: N -->} markers give each section a
 * {@code pages}/{@code slides} block with its first and last page; {@code <!-- notes -->} ...
 * {@code <!-- /notes -->} becomes a {@code NOTE} block labelled {@code notes} in the section it sits in.
 * Content before the first {@code ## } is a preamble record titled by the deck. The citation carries the
 * file path, the heading as section and the markdown line range; markdown has no anchors.
 */
public final class MarkdownGuideExtractor {
    private static final Pattern MARKER = Pattern.compile("^<!--\\s*(page|slide)\\s*:\\s*(\\d{1,9})\\s*-->$");
    private static final Pattern MARKER_LIKE = Pattern.compile("^<!--\\s*(?:page|slide)\\s*:.*");
    private static final Pattern NOTES_OPEN = Pattern.compile("^<!--\\s*notes\\s*-->$");
    private static final Pattern NOTES_CLOSE = Pattern.compile("^<!--\\s*/notes\\s*-->$");
    private static final Pattern COMMENT = Pattern.compile("^<!--.*-->$");
    private static final Pattern LIST_ITEM = Pattern.compile("^\\s*(?:([-*+])|(\\d{1,9})[.)])\\s+(.*)$");
    private static final Pattern HEADING = Pattern.compile("^(#{1,6})\\s+(.*?)(?:\\s+#+)?\\s*$");
    private static final Pattern TABLE_SEPARATOR = Pattern.compile("^\\|?\\s*:?-{1,}:?\\s*(\\|\\s*:?-{1,}:?\\s*)*\\|?\\s*$");
    private static final Pattern LINK = Pattern.compile("\\[([^\\]]*)\\]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)");
    private static final Pattern HEADER_FIELD = Pattern.compile("^(\\w+):\\s*(.*)$");
    /** Story 9.4: a line that is only a picture, {@code ![caption](<path>)} or {@code ![caption](path)}. */
    private static final Pattern PICTURE = Pattern.compile("^!\\[((?:[^\\]\\\\]|\\\\.)*)\\]\\((?:<([^<>]+)>|([^()\\s<>]+))\\)$");
    private static final String TITLE_SEPARATOR = " > ";

    /** A section being collected: heading (null for the preamble), its blocks, raw text and its extent. */
    private static final class Section {
        final String heading; final int headingLine;
        final List<DocumentationPayload.Block> blocks = new ArrayList<>();
        final StringBuilder text = new StringBuilder();
        int firstLine, lastLine, firstPage, lastPage;
        Section(String heading, int line) { this.heading = heading; this.headingLine = line; this.firstLine = line; this.lastLine = line; }
        void touch(int line, int page) {
            if (firstLine == 0) firstLine = line;
            lastLine = line;
            if (page > 0) { if (firstPage == 0) firstPage = page; lastPage = page; }
        }
    }

    public GuideSection.Result extract(String sdk,String relativePath,String markdown,byte[] bytes) {
        return extract(sdk,relativePath,markdown,bytes,PictureFiles.NONE);
    }
    /**
     * Story 9.4: as {@link #extract(String, String, String, byte[])}; a picture line becomes a picture block in its
     * section, resolved from the markdown file's folder. Without picture files, picture lines are skipped.
     */
    public GuideSection.Result extract(String sdk,String relativePath,String markdown,byte[] bytes,PictureFiles files) {
        try { return extractChecked(sdk,relativePath,markdown,bytes,files); }
        catch(IllegalArgumentException e) { return invalid(relativePath,e.getMessage()); }
    }
    private GuideSection.Result extractChecked(String sdk, String relativePath, String markdown, byte[] bytes, PictureFiles files) {
        var failures = new ArrayList<String>();
        var warnings = new ArrayList<String>();
        var pictures = files == PictureFiles.NONE ? null : new Pictures(files, relativePath);
        long picturesFound = 0, icons = 0, unresolved = 0;
        String[] lines = markdown.split("\r?\n", -1);
        int start = 0;
        Map<String, String> header = new HashMap<>();
        var models = new ArrayList<String>();
        boolean malformedHeader=false;
        if (lines.length > 0 && lines[0].strip().equals("---")) {
            int end = -1;
            for (int i = 1; i < lines.length; i++) if (lines[i].strip().equals("---")) { end = i; break; }
            if (end < 0) return new GuideSection.Result(List.of(), List.of(relativePath + ": malformed markdown header: no closing '---'"), List.of());
            for (int i = 1; i < end; i++) {
                Matcher m = HEADER_FIELD.matcher(lines[i]);
                if (m.matches()) {
                    if(header.put(m.group(1), unquote(m.group(2).strip()))!=null)malformedHeader=true;
                } else if(lines[i].startsWith("  - ") && header.containsKey("models")) models.add(unquote(lines[i].substring(4).strip()));
                else if(!lines[i].isBlank()) malformedHeader=true;
            }
            start = end + 1;
        }

        boolean converted=header.containsKey("sourceSha256") || header.containsKey("converter") || header.containsKey("models") || header.containsKey("sourceKind") && !"guide".equals(header.get("sourceKind"));
        if(converted)try {
            if(malformedHeader)throw new IllegalArgumentException("duplicate or malformed header field");
            new SourceLocator.OriginalDocument(header.get("sourceKind"),header.get("source"),header.get("sourceSha256"),header.get("converter"),header.get("worker"),models,Optional.ofNullable(header.get("notesBaseline")),Optional.ofNullable(header.get("notesBaselineSha256")),new SourceLocator.LineRange(1,1));
        } catch(RuntimeException e) { return invalid(relativePath,"invalid conversion provenance: "+e.getMessage()); }
        String unit = "pages";
        int page = 0;
        boolean notes = false, fence = false;
        String fenceLabel = "code";
        var buffer = new ArrayList<String>();   // paragraph, list, table, code or notes lines being collected
        String bufferKind = null;               // "text", "list", "table", "code", "notes"
        String title = null;
        var sections = new ArrayList<Section>();
        Section current = new Section(null, 0);
        current.firstLine = 0;
        current.lastLine = 0;
        sections.add(current);

        for (int i = start; i < lines.length; i++) {
            int lineNo = i + 1;
            String raw = lines[i];
            String line = raw.strip();
            if (fence) {
                if (line.startsWith("```")) { flush(current, bufferKind, buffer, fenceLabel); bufferKind = null; fence = false; current.touch(lineNo, page); }
                else { buffer.add(raw); current.touch(lineNo, page); }
                continue;
            }
            Matcher marker = MARKER.matcher(line);
            if (marker.matches()) {
                flush(current, bufferKind, buffer, fenceLabel); bufferKind = null;
                if (notes) { notes = false; warnings.add(relativePath + ": line " + lineNo + ": unclosed notes block ended at the next " + marker.group(1) + " marker"); }
                unit = marker.group(1).equals("slide") ? "slides" : "pages";
                int next=Integer.parseInt(marker.group(2));
                if(converted && (next<1 || next<=page || !marker.group(1).equals(header.get("sourceKind").equals("pdf")?"page":"slide")))return invalid(relativePath,"invalid or out-of-order page/slide marker at line "+lineNo);
                page = next;
                continue;
            }
            if(converted && page==0 && !line.isEmpty() && !COMMENT.matcher(line).matches())return invalid(relativePath,"content without page/slide marker at line "+lineNo);
            if (NOTES_OPEN.matcher(line).matches()) {
                flush(current, bufferKind, buffer, fenceLabel); bufferKind = "notes";
                notes = true;
                continue;
            }
            if (NOTES_CLOSE.matcher(line).matches()) {
                if (notes) { flush(current, bufferKind, buffer, fenceLabel); bufferKind = null; notes = false; }
                else warnings.add(relativePath + ": line " + lineNo + ": '<!-- /notes -->' without an opening notes marker");
                continue;
            }
            if (notes) {
                // Notes keep their lines as written; headings and fences inside them are note text.
                if (!line.isEmpty()) { buffer.add(line); current.text.append(line).append('\n'); current.touch(lineNo, page); }
                continue;
            }
            if (line.startsWith("```")) {
                flush(current, bufferKind, buffer, fenceLabel); bufferKind = "code";
                String lang = line.substring(3).strip();
                fenceLabel = lang.isEmpty() ? "code" : "code " + lang.toLowerCase(java.util.Locale.ROOT);
                fence = true;
                current.touch(lineNo, page);
                continue;
            }
            if(converted && MARKER_LIKE.matcher(line).matches())return invalid(relativePath,"malformed page/slide marker at line "+lineNo);
            if (COMMENT.matcher(line).matches()) continue;
            Matcher heading = HEADING.matcher(line);
            if (heading.matches()) {
                flush(current, bufferKind, buffer, fenceLabel); bufferKind = null;
                int level = heading.group(1).length();
                String text = heading.group(2).strip();
                if (level == 2 && !text.isEmpty()) {
                    current = new Section(text, lineNo);
                    current.touch(lineNo, page);
                    sections.add(current);
                } else if (level == 1 && title == null && current.heading == null && !text.isEmpty()) {
                    title = text;
                } else if (!text.isEmpty()) {
                    current.blocks.add(GuideSection.paragraph("heading", text));
                    current.text.append(text).append('\n');
                    current.touch(lineNo, page);
                }
                continue;
            }
            if(converted && page==0 && !line.isEmpty())return invalid(relativePath,"content without page/slide marker at line "+lineNo);
            Matcher picture = PICTURE.matcher(line);
            if (picture.matches()) {
                flush(current, bufferKind, buffer, fenceLabel); bufferKind = null;
                if (pictures == null) continue;
                picturesFound++;
                String caption = picture.group(1).replaceAll("\\\\(.)", "$1").strip();
                String src = picture.group(2) != null ? picture.group(2) : picture.group(3);
                var resolved = pictures.resolve(src.replace(" ", "%20"), caption);
                switch (resolved.verdict()) {
                    case ICON -> icons++;
                    case UNRESOLVED -> { unresolved++; warnings.add(relativePath + ": picture not found: " + src); }
                    case KEPT -> {
                        var kept = resolved.picture().orElseThrow();
                        current.blocks.add(DocumentationPayload.Block.picture(Pictures.LABEL, pictures.text(caption, kept), kept));
                        current.touch(lineNo, page);
                    }
                }
                continue;
            }
            if (line.isEmpty()) { flush(current, bufferKind, buffer, fenceLabel); bufferKind = null; continue; }
            String kind = line.startsWith("|") ? "table" : LIST_ITEM.matcher(raw).matches() ? "list"
                    : "list".equals(bufferKind) && Character.isWhitespace(raw.charAt(0)) ? "list" : "text";
            if (!kind.equals(bufferKind)) { flush(current, bufferKind, buffer, fenceLabel); bufferKind = kind; }
            buffer.add(raw);
            current.text.append(line).append('\n');
            current.touch(lineNo, page);
        }
        if (fence) warnings.add(relativePath + ": unclosed code fence runs to the end of the file");
        if (notes) warnings.add(relativePath + ": unclosed notes block runs to the end of the file");
        flush(current, bufferKind, buffer, fenceLabel);

        if (title == null) {
            String source = header.getOrDefault("source", "");
            String name = source.isBlank() ? relativePath : source;
            name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
            title = name.contains(".") ? name.substring(0, name.lastIndexOf('.')) : name;
        }
        String sourceHash = ContentHashes.sourceHash(bytes);
        var out = new ArrayList<GuideSection>();
        var keys = new HashMap<String, Integer>();
        for (Section s : sections) {
            if (s.blocks.isEmpty()) continue; // heading-only or marker-only: nothing to cite
            String key = s.heading == null ? "" : s.heading;
            if (s.heading != null) { int n = keys.merge(key, 1, Integer::sum); if (n > 1) key = key + "#" + n; }
            var blocks = new ArrayList<DocumentationPayload.Block>();
            if (s.firstPage > 0) blocks.add(GuideSection.paragraph(unit, s.firstPage == s.lastPage ? Integer.toString(s.firstPage) : s.firstPage + "-" + s.lastPage));
            blocks.addAll(s.blocks);
            String heading = s.heading == null ? title : s.heading;
            String sectionTitle = s.heading == null ? title : title + TITLE_SEPARATOR + s.heading;
            try {
                out.add(GuideSection.of(sdk, relativePath, key, sectionTitle, Optional.empty(), heading,
                        Optional.of(new SourceLocator.LineRange(Math.max(1, s.firstLine), Math.max(Math.max(1, s.firstLine), s.lastLine))),
                        sourceHash, blocks, mentions(s.text.toString()), converted ? Optional.of(new SourceLocator.OriginalDocument(
                            header.get("sourceKind"),header.get("source"),header.get("sourceSha256"),header.get("converter"),header.get("worker"),models,
                            Optional.ofNullable(header.get("notesBaseline")),Optional.ofNullable(header.get("notesBaselineSha256")),new SourceLocator.LineRange(s.firstPage,s.lastPage))) : Optional.empty()));
            } catch (IllegalArgumentException e) {
                failures.add(relativePath + ": section '" + heading + "' not stored: " + e.getMessage());
            }
        }
        if (out.isEmpty() && failures.isEmpty()) warnings.add(relativePath + ": no guide content found");
        return new GuideSection.Result(out, failures, warnings, new GuideSection.PictureCounts(picturesFound, 0, icons, unresolved));
    }

    private static GuideSection.Result invalid(String path,String message) { return new GuideSection.Result(List.of(),List.of(path+": "+message),List.of()); }

    private static List<NameMention> mentions(String text) {
        var out = new ArrayList<NameMention>();
        var rest = new StringBuilder();
        Matcher m = LINK.matcher(text);
        int at = 0;
        while (m.find()) {
            var link = NameMention.javadocLink(m.group(1), m.group(2));
            if (link == null) continue;
            out.add(link);
            rest.append(text, at, m.start()).append(' ');
            at = m.end();
        }
        rest.append(text.substring(at));
        out.addAll(NameMention.names(rest.toString()));
        return NameMention.distinct(out);
    }

    private static void flush(Section s, String kind, List<String> buffer, String codeLabel) {
        if (kind == null || buffer.isEmpty()) { buffer.clear(); return; }
        switch (kind) {
            case "text" -> s.blocks.add(GuideSection.paragraph("text", String.join(" ", buffer.stream().map(String::strip).toList())));
            case "notes" -> s.blocks.add(GuideSection.note("notes", String.join("\n", buffer)));
            case "code" -> {
                String code = String.join("\n", buffer).stripTrailing();
                if (!code.isBlank()) { s.blocks.add(GuideSection.code(codeLabel, code)); s.text.append(code).append('\n'); }
            }
            case "list" -> {
                var items = new ArrayList<DocumentationPayload.ListItem>();
                boolean ordered = false;
                for (String raw : buffer) {
                    Matcher m = LIST_ITEM.matcher(raw);
                    if (m.matches()) { items.add(new DocumentationPayload.ListItem(m.group(3).strip(), List.of())); ordered |= items.size() == 1 && m.group(2) != null; }
                    else if (!items.isEmpty()) {
                        var last = items.removeLast();
                        items.add(new DocumentationPayload.ListItem(last.text() + " " + raw.strip(), List.of()));
                    }
                }
                if (!items.isEmpty()) s.blocks.add(GuideSection.list(items, ordered));
            }
            case "table" -> table(s, buffer);
            default -> throw new IllegalStateException(kind);
        }
        buffer.clear();
    }

    private static void table(Section s, List<String> rows) {
        var cells = rows.stream().map(MarkdownGuideExtractor::cells).toList();
        List<String> headers = List.of();
        List<List<String>> body = cells;
        if (rows.size() >= 2 && TABLE_SEPARATOR.matcher(rows.get(1).strip()).matches()) {
            headers = cells.get(0);
            body = cells.subList(2, cells.size());
        }
        s.blocks.add(GuideSection.table(headers, body));
    }

    private static List<String> cells(String row) {
        String r = row.strip();
        if (r.startsWith("|")) r = r.substring(1);
        if (r.endsWith("|") && !r.endsWith("\\|")) r = r.substring(0, r.length() - 1);
        var out = new ArrayList<String>();
        for (String c : r.split("(?<!\\\\)\\|", -1)) out.add(c.strip().replace("\\|", "|"));
        return out;
    }

    private static final com.fasterxml.jackson.databind.ObjectMapper HEADER_JSON=new com.fasterxml.jackson.databind.ObjectMapper()
            .enable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private static String unquote(String value) {
        if(value.startsWith("\""))try {
            var parsed=HEADER_JSON.readTree(value);
            if(!parsed.isTextual())throw new IllegalArgumentException("invalid header string");return parsed.textValue();
        } catch(java.io.IOException e) { throw new IllegalArgumentException("invalid header string",e); }
        return value;
    }
}
