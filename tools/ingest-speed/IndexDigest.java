import org.apache.lucene.index.*;
import org.apache.lucene.search.DocIdSetIterator;
import org.apache.lucene.store.FSDirectory;
import org.apache.lucene.util.BytesRef;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;

/**
 * Prints one digest line per part of a Lucene index, in document order: commit data, stored fields, and per field
 * its postings (terms, docs, freqs, positions, offsets, payloads), norms and doc values. Two indexes whose lines
 * are all equal give the same search results, ties included. Run from source:
 * {@code java -cp "<cli>/lib/*" tools/ingest-speed/IndexDigest.java <index folder> [--by-id]}. With {@code --by-id},
 * document numbers are replaced by the stored {@code id} field and each list is sorted, so two indexes with the same
 * content in a different document order print the same lines (doc-values and norms lines included).
 */
public class IndexDigest {
    static String[] ids;

    public static void main(String[] args) throws Exception {
        try (var dir = FSDirectory.open(Path.of(args[0])); var reader = DirectoryReader.open(dir)) {
            if (args.length > 1 && args[1].equals("--by-id")) {
                ids = new String[reader.maxDoc()];
                var s = reader.storedFields();
                for (int i = 0; i < ids.length; i++) ids[i] = s.document(i).get("id");
            }
            var lines = new TreeMap<String, String>();
            lines.put("docs", Integer.toString(reader.maxDoc()) + " max, " + reader.numDocs() + " live");
            var commit = new TreeMap<>(reader.getIndexCommit().getUserData());
            lines.put("commit data", digest(d -> d.update(commit.toString().getBytes(StandardCharsets.UTF_8))));
            var stored = reader.storedFields();
            lines.put("stored fields", digest(d -> {
                var docs = new TreeMap<String, String>();
                for (int i = 0; i < reader.maxDoc(); i++) {
                    var b = new StringBuilder();
                    for (var f : stored.document(i).getFields()) {
                        b.append(f.name()).append('=');
                        if (f.stringValue() != null) b.append(f.stringValue());
                        else if (f.binaryValue() != null) b.append(HexFormat.of().formatHex(f.binaryValue().bytes, f.binaryValue().offset, f.binaryValue().offset + f.binaryValue().length));
                        else if (f.numericValue() != null) b.append(f.numericValue());
                        b.append('\u0001');
                    }
                    docs.put(ids == null ? String.format("%09d", i) : ids[i], b.toString());
                }
                docs.forEach((k, v) -> { put(d, k); put(d, v); });
            }));
            var infos = FieldInfos.getMergedFieldInfos(reader);
            for (var info : infos) {
                String field = info.name;
                var terms = MultiTerms.getTerms(reader, field);
                if (terms != null) lines.put("field " + field + " postings", digest(d -> postings(d, terms)));
                if (info.hasNorms()) lines.put("field " + field + " norms", digest(d -> {
                    var norms = MultiDocValues.getNormValues(reader, field);
                    var entries = new ArrayList<String>();
                    if (norms != null) for (int doc = norms.nextDoc(); doc != DocIdSetIterator.NO_MORE_DOCS; doc = norms.nextDoc()) {
                        entries.add(name(doc) + "=" + norms.longValue());
                    }
                    if (ids != null) Collections.sort(entries);
                    for (var e : entries) put(d, e);
                }));
                if (info.getDocValuesType() != DocValuesType.NONE) lines.put("field " + field + " docvalues", digest(d -> {
                    var entries = new ArrayList<String>();
                    docValues(entries, reader, field, info.getDocValuesType());
                    if (ids != null) Collections.sort(entries);
                    for (var e : entries) put(d, e);
                }));
                if (info.getPointDimensionCount() > 0) lines.put("field " + field + " points", "not compared");
                if (info.getVectorDimension() > 0) lines.put("field " + field + " vectors", "not compared");
            }
            lines.forEach((k, v) -> System.out.println(k + "\t" + v));
        }
    }

    private static void postings(MessageDigest d, Terms terms) throws Exception {
        TermsEnum it = terms.iterator();
        PostingsEnum postings = null;
        for (BytesRef term = it.next(); term != null; term = it.next()) {
            put(d, term);
            put(d, it.docFreq() + "/" + it.totalTermFreq());
            postings = it.postings(postings, PostingsEnum.ALL);
            var entries = new ArrayList<String>();
            for (int doc = postings.nextDoc(); doc != DocIdSetIterator.NO_MORE_DOCS; doc = postings.nextDoc()) {
                int freq = postings.freq();
                var b = new StringBuilder(name(doc)).append(':').append(freq);
                if (terms.hasPositions()) for (int i = 0; i < freq; i++) {
                    int pos = postings.nextPosition();
                    b.append(';').append(pos).append(',').append(postings.startOffset()).append(',').append(postings.endOffset());
                    var payload = postings.getPayload();
                    if (payload != null) b.append(',').append(HexFormat.of().formatHex(payload.bytes, payload.offset, payload.offset + payload.length));
                }
                entries.add(b.toString());
            }
            if (ids != null) Collections.sort(entries);
            for (var e : entries) put(d, e);
        }
    }

    private static void docValues(List<String> out, IndexReader reader, String field, DocValuesType type) throws Exception {
        switch (type) {
            case NUMERIC -> { var v = MultiDocValues.getNumericValues(reader, field); if (v != null) for (int doc = v.nextDoc(); doc != DocIdSetIterator.NO_MORE_DOCS; doc = v.nextDoc()) out.add(name(doc) + "=" + v.longValue()); }
            case BINARY -> { var v = MultiDocValues.getBinaryValues(reader, field); if (v != null) for (int doc = v.nextDoc(); doc != DocIdSetIterator.NO_MORE_DOCS; doc = v.nextDoc()) out.add(name(doc) + "=" + v.binaryValue().utf8ToString()); }
            case SORTED -> { var v = MultiDocValues.getSortedValues(reader, field); if (v != null) for (int doc = v.nextDoc(); doc != DocIdSetIterator.NO_MORE_DOCS; doc = v.nextDoc()) out.add(name(doc) + "=" + v.lookupOrd(v.ordValue()).utf8ToString()); }
            case SORTED_NUMERIC -> { var v = MultiDocValues.getSortedNumericValues(reader, field); if (v != null) for (int doc = v.nextDoc(); doc != DocIdSetIterator.NO_MORE_DOCS; doc = v.nextDoc()) { var b = new StringBuilder(name(doc)); for (int i = 0; i < v.docValueCount(); i++) b.append('=').append(v.nextValue()); out.add(b.toString()); } }
            case SORTED_SET -> { var v = MultiDocValues.getSortedSetValues(reader, field); if (v != null) for (int doc = v.nextDoc(); doc != DocIdSetIterator.NO_MORE_DOCS; doc = v.nextDoc()) { var b = new StringBuilder(name(doc)); for (int i = 0; i < v.docValueCount(); i++) b.append('=').append(v.lookupOrd(v.nextOrd()).utf8ToString()); out.add(b.toString()); } }
            default -> out.add("unknown " + type);
        }
    }

    private static String name(int doc) { return ids == null ? Integer.toString(doc) : ids[doc]; }

    interface Body { void run(MessageDigest d) throws Exception; }

    private static String digest(Body body) throws Exception {
        var d = MessageDigest.getInstance("SHA-256");
        body.run(d);
        return HexFormat.of().formatHex(d.digest()).substring(0, 16);
    }

    private static void put(MessageDigest d, String s) { put(d, new BytesRef(s)); }

    private static void put(MessageDigest d, BytesRef b) {
        d.update(Integer.toString(b.length).getBytes(StandardCharsets.UTF_8));
        d.update((byte) ':');
        d.update(b.bytes, b.offset, b.length);
    }
}
