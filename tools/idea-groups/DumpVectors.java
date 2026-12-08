import java.io.*;
import java.nio.*;
import java.nio.file.*;
import org.apache.lucene.index.*;
import org.apache.lucene.store.FSDirectory;

/** Reads a bundle's vector index: vectors.f32 (row-major float32) and passages.tsv (id, section, label). Read-only. */
public class DumpVectors {
    public static void main(String[] args) throws Exception {
        Path out = Files.createDirectories(Path.of(args[1]));
        try (var dir = FSDirectory.open(Path.of(args[0])); var reader = DirectoryReader.open(dir);
             var vec = new BufferedOutputStream(Files.newOutputStream(out.resolve("vectors.f32")), 1 << 20);
             var meta = Files.newBufferedWriter(out.resolve("passages.tsv"))) {
            int rows = 0, dim = -1;
            for (var leaf : reader.leaves()) {
                var r = leaf.reader();
                var values = r.getFloatVectorValues("vector");
                if (values == null) continue; // segment without vectors
                var live = r.getLiveDocs();
                var stored = r.storedFields();
                var it = values.iterator();
                for (int doc = it.nextDoc(); doc != org.apache.lucene.search.DocIdSetIterator.NO_MORE_DOCS; doc = it.nextDoc()) {
                    if (live != null && !live.get(doc)) continue; // deleted passage
                    float[] v = values.vectorValue(it.index());
                    dim = v.length;
                    var buf = ByteBuffer.allocate(4 * v.length).order(ByteOrder.LITTLE_ENDIAN);
                    for (float f : v) buf.putFloat(f);
                    vec.write(buf.array());
                    var d = stored.document(doc);
                    meta.write(clean(d.get("id")) + "\t" + clean(d.get("section")) + "\t" + clean(d.get("label")) + "\n");
                    rows++;
                }
            }
            System.out.println(rows + " x " + dim);
        }
    }

    /** Keeps one passage per line: tabs, CR and LF would shift labels against vector rows. */
    private static String clean(String value) {
        return value == null ? "" : value.replaceAll("[\t\r\n]", " ");
    }
}
