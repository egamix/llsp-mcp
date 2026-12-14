package com.luciadmcp.knowledge.ingest.examples;

import com.luciadmcp.knowledge.domain.*;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Turns one SDK configuration file ({@code .cfg}, {@code .xml}, {@code .properties}, {@code .xsd}, {@code .sld},
 * launch scripts and similar) into one searchable example record. The record cites the file's path relative to the
 * SDK install and carries the text verbatim. Every fully qualified {@code com.luciad.} class name in the file
 * becomes a type usage, so the record links to the API records of the classes it configures (for example the
 * add-on classes in a Lucy add-ons file). Nothing is parsed beyond that.
 */
public final class ConfigFileExtractor {
    /** Version of the record format; change it when the title, blocks or links change. */
    public static final String RECIPE = "config-records/2";
    /** Files larger than this are left out: in the SDK they are data, not configuration. */
    public static final int MAX_BYTES = 512 * 1024;
    private static final Pattern LUCIAD_CLASS = Pattern.compile("\\bcom\\.luciad(?:\\.[a-z_][a-z0-9_]*)+\\.[A-Z][A-Za-z0-9_]*(?:\\$[A-Za-z0-9_]+)*");

    public record Result(Optional<JavaExampleExtractor.Example> example, List<String> issues) {}

    public Result extract(String sdkVersion, String relativePath, byte[] bytes) {
        if (bytes.length > MAX_BYTES)
            return new Result(Optional.empty(), List.of(relativePath + ": configuration file not stored: larger than " + MAX_BYTES + " bytes"));
        String text = decode(bytes);
        if (text.startsWith("﻿")) text = text.substring(1);
        if (text.indexOf('\0') >= 0)
            return new Result(Optional.empty(), List.of(relativePath + ": configuration file not stored: binary content"));
        if (text.isBlank()) return new Result(Optional.empty(), List.of());

        var usages = new ArrayList<JavaExampleExtractor.Usage>();
        var classes = new LinkedHashSet<String>();
        String[] lines = text.split("\r?\n", -1);
        for (int i = 0; i < lines.length; i++) {
            var m = LUCIAD_CLASS.matcher(lines[i]);
            while (m.find()) {
                String name = m.group().replace('$', '.');
                if (classes.add(name)) usages.add(new JavaExampleExtractor.Usage(JavaExampleExtractor.UsageKind.TYPE, name, "", i + 1));
            }
        }
        var blocks = new ArrayList<DocumentationPayload.Block>();
        // The tokenizer keeps "TLcyLOSAddOn.cfg" as one word, so the base name is written once on its own.
        String fileName = relativePath.substring(relativePath.lastIndexOf('/') + 1);
        int dot = fileName.lastIndexOf('.');
        String baseName = dot > 0 ? fileName.substring(0, dot) : fileName;
        blocks.add(paragraph("summary", kind(relativePath) + " " + baseName + ": " + relativePath));
        if (!classes.isEmpty()) blocks.add(paragraph("luciad classes", String.join(", ", classes)));
        blocks.add(new DocumentationPayload.Block(DocumentationPayload.BlockKind.CODE, "source", text, List.of()));

        String id = KnowledgeRecord.exampleId(sdkVersion, relativePath, "", "config");
        int lastLine = Math.max(1, text.endsWith("\n") ? lines.length - 1 : lines.length);
        try {
            var locator = new SourceLocator(SourceLocator.Kind.SOURCE, relativePath, Optional.empty(), "",
                    Optional.of(new SourceLocator.LineRange(1, lastLine)), Optional.empty());
            var record = new KnowledgeRecord(id, sdkVersion, KnowledgeRecord.RecordType.EXAMPLE, KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT,
                    Optional.empty(), locator,
                    new KnowledgeRecord.Governance(KnowledgeRecord.Approval.APPROVED, "samples", "local SDK configuration file",
                            "shipped SDK configuration"),
                    new KnowledgeRecord.Applicability("LuciadLightspeed", List.of(sdkVersion), List.of()));
            var sections = List.of(new DocumentationPayload.Section("example", relativePath, locator, blocks));
            var payload = new DocumentationPayload(id, ContentHashes.sourceHash(bytes), sections,
                    ContentHashes.contentHash(DocumentationPayload.canonicalFields(sections)));
            return new Result(Optional.of(new JavaExampleExtractor.Example(record, payload, usages)), List.of());
        } catch (IllegalArgumentException e) {
            return new Result(Optional.empty(), List.of(relativePath + ": configuration file not stored: " + e.getMessage()));
        }
    }

    /** UTF-8 when valid; otherwise ISO-8859-1, the encoding of Java {@code .properties} files. */
    static String decode(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, StandardCharsets.ISO_8859_1);
        }
    }

    static String kind(String relativePath) {
        String name = relativePath.substring(relativePath.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
        String ext = name.lastIndexOf('.') < 0 ? "" : name.substring(name.lastIndexOf('.') + 1);
        if (ext.equals("xml") && name.contains("addons")) return "Lucy add-ons file";
        return switch (ext) {
            case "cfg" -> "Lucy configuration file";
            case "properties" -> "Properties file";
            case "xsd" -> "XML schema";
            case "sld" -> "Styled Layer Descriptor (SLD) style";
            case "xml" -> "XML configuration file";
            case "bat", "sh", "cmd" -> "Launch script";
            case "json" -> "JSON configuration file";
            default -> "Configuration file";
        };
    }

    private static DocumentationPayload.Block paragraph(String label, String text) {
        return new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH, label, text, List.of());
    }
}
