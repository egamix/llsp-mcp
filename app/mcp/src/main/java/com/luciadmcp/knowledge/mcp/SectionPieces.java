package com.luciadmcp.knowledge.mcp;

import com.luciadmcp.knowledge.domain.DocumentationPayload;
import com.luciadmcp.knowledge.domain.SourceLocator;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A section cut into pieces at line boundaries (Work Item 5.9, part D), so a section larger than a response can still be
 * read. A text block (code, paragraph or note without links) is cut at its line breaks; every other block is one piece of its own.
 * The pieces of a section, joined with line breaks, hold exactly its text. Position {@code n} is the n-th line (or whole block).
 */
final class SectionPieces {
    /** Lines of a section a cursor can name: more than this is not cut. */
    static final int MAX_ATOMS = 65535;

    private record Atom(int block, int line) { }

    private final DocumentationPayload.Section section;
    private final List<Atom> atoms = new ArrayList<>();
    private final List<String[]> lines = new ArrayList<>();
    private int codeBlock = -1;

    SectionPieces(DocumentationPayload.Section section) {
        this.section = section;
        int codeBlocks = 0;
        for (int b = 0; b < section.blocks().size(); b++) {
            var block = section.blocks().get(b);
            if (!splittable(block)) { lines.add(null); atoms.add(new Atom(b, -1)); continue; }
            String[] parts = block.text().split("\n", -1);
            lines.add(parts);
            for (int l = 0; l < parts.length; l++) atoms.add(new Atom(b, l));
            if (block.kind() == DocumentationPayload.BlockKind.CODE) { codeBlocks++; codeBlock = b; }
        }
        if (codeBlocks != 1) codeBlock = -1;
    }

    private static boolean splittable(DocumentationPayload.Block block) {
        boolean text = block.kind() == DocumentationPayload.BlockKind.CODE
                || block.kind() == DocumentationPayload.BlockKind.PARAGRAPH || block.kind() == DocumentationPayload.BlockKind.NOTE;
        return text && block.links().isEmpty() && block.table().isEmpty() && block.items().isEmpty() && block.picture().isEmpty();
    }

    int size() { return atoms.size(); }

    /** The section from position {@code from} to the end. */
    DocumentationPayload.Section from(int from) { return piece(from, atoms.size()); }

    /** Positions {@code from} up to, not including, {@code to}; the section itself when that is all of it. */
    DocumentationPayload.Section piece(int from, int to) {
        if (from == 0 && to == atoms.size()) return section;
        var blocks = new ArrayList<DocumentationPayload.Block>();
        int firstCode = -1, lastCode = -1;
        for (int i = from; i < to; ) {
            var atom = atoms.get(i);
            var block = section.blocks().get(atom.block());
            if (atom.line() < 0) { blocks.add(block); i++; continue; }
            int j = i;
            while (j < to && atoms.get(j).block() == atom.block()) j++;
            int last = atoms.get(j - 1).line();
            if (atom.block() == codeBlock) { firstCode = atom.line(); lastCode = last; }
            String[] parts = lines.get(atom.block());
            blocks.add(new DocumentationPayload.Block(block.kind(), block.label(), String.join("\n", List.of(parts).subList(atom.line(), last + 1)),
                    block.links(), block.table(), block.items(), block.ordered(), block.picture()));
            i = j;
        }
        return new DocumentationPayload.Section(section.id(), section.title(), narrowed(firstCode, lastCode), blocks, section.citation());
    }

    /** The section's lines narrowed to the code lines of the piece, when the one code block is the section's lines. */
    private SourceLocator narrowed(int firstCode, int lastCode) {
        var locator = section.locator();
        if (firstCode < 0 || codeBlock < 0 || locator.lines().isEmpty()) return locator;
        String[] parts = lines.get(codeBlock);
        int count = parts.length - (parts.length > 1 && parts[parts.length - 1].isEmpty() ? 1 : 0);
        var range = locator.lines().get();
        if (range.last() - range.first() + 1 != count) return locator;
        int first = Math.min(firstCode, count - 1), last = Math.min(lastCode, count - 1);
        return new SourceLocator(locator.kind(), locator.relativePath(), locator.anchor(), locator.reason(),
                Optional.of(new SourceLocator.LineRange(range.first() + first, range.first() + Math.max(first, last))), locator.section(), locator.original());
    }
}
