package com.luciadmcp.knowledge.cli.pipeline;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource;
import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.search.lucene.LuceneLexicalIndex;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Local check of part C on a published bundle (Work Item 5.9), keyword search only: ranks before and after the parent text for
 * the 5 plain "create" phrasings and for 10 types drawn at random (seed 10) from those with parent text. Runs only with
 * {@code -Dluciad.bundle=<bundle folder>}; it builds two keyword indexes (minutes), so the normal test run skips it.
 */
class ParentTextOnBundleCheck {
    @TempDir Path temp;

    /** The phrasings, written before the build. */
    static final List<String> CREATE = List.of(
            "let the user click on the map to create an object",
            "user clicks on the map and a new object is created there",
            "interactively create new objects on the map and add them to a layer",
            "controller that creates a new shape when the user clicks, in a Lucy add-on",
            "Lucy create a new object by clicking on the map and insert it into a layer");

    private static int rank(LuceneLexicalIndex index, String query, Set<String> wanted) {
        var hits = index.search(new LexicalIndex.Query(query, 100, 1000, 5000, 5000, Map.of("approval", "APPROVED"), Optional.empty())).hits();
        for (int i = 0; i < hits.size(); i++) if (wanted.contains(hits.get(i).recordId())) return i + 1;
        return 0;
    }

    @Test void rankBeforeAndAfter() {
        String bundle = System.getProperty("luciad.bundle");
        assumeTrue(bundle != null && !bundle.isBlank(), "no bundle given");
        try (var source = new SqliteSymbolSource(Path.of(bundle, "catalog.sqlite"))) {
            var parents = ParentText.from(source);
            LuceneLexicalIndex.build(temp.resolve("plain"), source);
            LuceneLexicalIndex.build(temp.resolve("parent"), source, parents);
            var binding = LexicalIndex.Binding.of(source);
            try (var plain = new LuceneLexicalIndex(temp.resolve("plain"), binding); var with = new LuceneLexicalIndex(temp.resolve("parent"), binding)) {
                var wanted = new HashSet<String>();
                source.forEachRecord((record, sections) -> {
                    if (ParentText.isType(record) && (record.symbol().get().owner().endsWith(".ALcyLspCreateControllerModel")
                            || record.symbol().get().owner().endsWith(".TLcyLspCreateControllerActiveSettable"))) { wanted.add(record.id()); System.out.println("CHECK wanted " + record.symbol().get().owner()); }
                });
                System.out.println("CHECK create records " + wanted.size());
                int up = 0;
                for (String query : CREATE) {
                    int before = rank(plain, query, wanted), after = rank(with, query, wanted);
                    System.out.println("CHECK create \"" + query + "\" keyword rank before " + before + " after " + after + " (0 = not in the top 100)");
                }
                // 10 types with parent text, drawn with seed 10; the query is the parent's first sentence.
                var withText = new ArrayList<Map.Entry<String, String>>();
                source.forEachRecord((record, sections) -> ParentText.of(record, sections.getFirst(), parents)
                        .ifPresent(text -> withText.add(Map.entry(record.id(), text))));
                withText.sort(Map.Entry.comparingByKey());
                Collections.shuffle(withText, new Random(10));
                int better = 0, drawn = 0;
                for (var entry : withText) {
                    if (drawn == 10) break;
                    drawn++;
                    int before = rank(plain, entry.getValue(), Set.of(entry.getKey())), after = rank(with, entry.getValue(), Set.of(entry.getKey()));
                    var name = source.knowledgeRecord(entry.getKey()).orElseThrow().symbol().orElseThrow().owner();
                    boolean moved = after != 0 && (before == 0 || after < before);
                    if (moved) better++;
                    System.out.println("CHECK type " + name + " keyword rank before " + before + " after " + after + " query: " + entry.getValue());
                }
                System.out.println("CHECK types moved up " + better + " of " + drawn + ", types with parent text " + withText.size());
            }
        }
    }
}
