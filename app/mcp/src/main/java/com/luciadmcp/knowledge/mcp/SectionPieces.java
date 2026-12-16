package com.luciadmcp.knowledge.mcp;

import com.luciadmcp.knowledge.domain.DocumentationPayload;
import com.luciadmcp.knowledge.domain.SourceLocator;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A section cut into pieces (Work Item 5.9, part D), so a section larger than a response can still be read. A text block
 * (code, paragraph or note, with or without links) is cut at its line breaks; a line longer than {@link #FRAGMENT} characters
 * is cut further after ", " (at a space when that is not enough). Every other block is one piece of its own. A block link
 * goes with the piece whose text holds its label. The pieces of a section, joined (with a line break where a piece starts a
 * new line, and without one where it continues a cut line), hold exactly its text and links. Position {@code n} is the n-th
 * fragment.
 */
final class SectionPieces {
    /** Fragments of a section a cursor can name: more than this is not cut. */
    static final int MAX_ATOMS = 65535;
    /** A line longer than this is cut into fragments of about this many characters. */
    static final int FRAGMENT = 2000;

    /** {@code text} is null for a block that is not cut; {@code newLine}: the fragment starts a line of its block. */
    private record Atom(int block, int line, String text, boolean newLine) { }

    private final DocumentationPayload.Section section;
    private final List<Atom> atoms = new ArrayList<>();
    /** Per block, the atom each link goes with (index into the block's links). */
    private final List<int[]> linkAtoms = new ArrayList<>();
    private int codeBlock = -1, codeLines;

    SectionPieces(DocumentationPayload.Section section) {
        this.section = section;
        int codeBlocks = 0;
        for (int b = 0; b < section.blocks().size(); b++) {
            var block = section.blocks().get(b);
            if (!splittable(block)) { atoms.add(new Atom(b, 0, null, true)); linkAtoms.add(null); continue; }
            int first = atoms.size();
            String[] lines = block.text().split("\n", -1);
            for (int l = 0; l < lines.length; l++) {
                var parts = fragments(lines[l]);
                for (int f = 0; f < parts.size(); f++) atoms.add(new Atom(b, l, parts.get(f), f == 0));
            }
            // Links go with the fragment that holds their label, in order; one whose label is not found goes with the first.
            var links = block.links();
            int[] where = new int[links.size()];
            int from = first;
            for (int k = 0; k < where.length; k++) {
                where[k] = first;
                for (int a = from; a < atoms.size(); a++)
                    if (atoms.get(a).text().contains(links.get(k).label())) { where[k] = a; from = a; break; }
            }
            linkAtoms.add(where);
            if (block.kind() == DocumentationPayload.BlockKind.CODE) { codeBlocks++; codeBlock = b; codeLines = lines.length; }
        }
        if (codeBlocks != 1) codeBlock = -1;
    }

    private static boolean splittable(DocumentationPayload.Block block) {
        boolean text = block.kind() == DocumentationPayload.BlockKind.CODE
                || block.kind() == DocumentationPayload.BlockKind.PARAGRAPH || block.kind() == DocumentationPayload.BlockKind.NOTE;
        return text && block.table().isEmpty() && block.items().isEmpty() && block.picture().isEmpty();
    }

    /** A line as fragments that join to it: cut after ", ", else after a space, else at the length. */
    static List<String> fragments(String line) {
        var out = new ArrayList<String>();
        int at = 0;
        while (line.length() - at > FRAGMENT) {
            int limit = at + FRAGMENT, cut = line.lastIndexOf(", ", limit - 2) + 2;
            if (cut <= at + 1) cut = line.lastIndexOf(' ', limit - 1) + 1;
            if (cut <= at) { cut = limit; if (Character.isHighSurrogate(line.charAt(cut - 1))) cut--; }
            out.add(line.substring(at, cut));
            at = cut;
        }
        out.add(line.substring(at));
        return out;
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
            if (atom.text() == null) { blocks.add(block); i++; continue; }
            int j = i;
            var text = new StringBuilder();
            while (j < to && atoms.get(j).block() == atom.block()) {
                var a = atoms.get(j);
                if (j > i && a.newLine()) text.append('\n');
                text.append(a.text());
                j++;
            }
            if (atom.block() == codeBlock) { firstCode = atom.line(); lastCode = atoms.get(j - 1).line(); }
            var links = new ArrayList<DocumentationPayload.Link>();
            int[] where = linkAtoms.get(atom.block());
            for (int k = 0; k < where.length; k++) if (where[k] >= i && where[k] < j) links.add(block.links().get(k));
            blocks.add(new DocumentationPayload.Block(block.kind(), block.label(), text.toString(),
                    links, block.table(), block.items(), block.ordered(), block.picture()));
            i = j;
        }
        return new DocumentationPayload.Section(section.id(), section.title(), narrowed(firstCode, lastCode), blocks, section.citation());
    }

    /** The section's lines narrowed to the code lines of the piece, when the one code block is the section's lines. */
    private SourceLocator narrowed(int firstCode, int lastCode) {
        var locator = section.locator();
        if (firstCode < 0 || codeBlock < 0 || locator.lines().isEmpty()) return locator;
        int count = codeLines;
        String text = section.blocks().get(codeBlock).text();
        if (count > 1 && text.endsWith("\n")) count--;
        var range = locator.lines().get();
        if (range.last() - range.first() + 1 != count) return locator;
        int first = Math.min(firstCode, count - 1), last = Math.min(lastCode, count - 1);
        return new SourceLocator(locator.kind(), locator.relativePath(), locator.anchor(), locator.reason(),
                Optional.of(new SourceLocator.LineRange(range.first() + first, range.first() + Math.max(first, last))), locator.section(), locator.original());
    }
}
