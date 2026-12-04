package com.luciadmcp.knowledge.embeddings.onnx;

import com.luciadmcp.knowledge.domain.ContentHashes;
import java.util.ArrayList;
import java.util.List;

/**
 * Fixed texts embedded by two runtimes to prove their vectors interchangeable (AD-8). They cover both
 * roles, prose, code, symbols, non-ASCII text and full-length passages.
 */
public final class EmbeddingProbe {
    private static final List<String> SENTENCES = List.of(
            "The layer paints each domain object with the style returned by the styler.",
            "Set the label location relative to the anchor point and keep labels from overlapping.",
            "A model decoder reads the file and returns a model with a geodetic reference.",
            "Call invalidate on the view after the selection changes.",
            "Altitude values are expressed in metres above the ellipsoid, not above the geoid.",
            "Line-of-sight is computed from the observer height, the terrain and the maximum distance.",
            "Group nearby symbols into one cluster while the map scale is small.",
            "The controller edits a shape by moving one of its handles.",
            "Register a listener to receive an event for every track update.",
            "Cached tiles are reused until the data source reports a new version.",
            "Use a weak reference so that the panel can be garbage collected.",
            "The default colour map interpolates between the minimum and maximum attribute value.");
    private static final String CODE = """
            public final class TrackPainter implements Painter<Track> {
              @Override
              public void paint(Graphics aGraphics, Track aTrack, int aMode) {
                for (int i = 0; i < aTrack.getPointCount(); i++) {
                  Point p = aTrack.getPoint(i);
                  if (p.getZ() > fThreshold && (aMode & SELECTED) != 0) {
                    aGraphics.drawLine((int) p.getX(), (int) p.getY(), fWidth, fHeight);
                  }
                }
              }
            }
            """;

    /** Exact model inputs. */
    public static final List<String> INPUTS = inputs();
    /** Identifies the probe set. */
    public static final String DIGEST = ContentHashes.digest("embedding-probe/1", INPUTS);

    private EmbeddingProbe() { }

    private static List<String> inputs() {
        var inputs = new ArrayList<String>();
        for (String query : List.of("labelling data", "add text next to features on the map", "com.example.Painter#paint(int,java.lang.String)",
                "how do I load a GeoJSON file?", "line of sight between two points over terrain", "r\u00e9seau g\u00e9od\u00e9sique"))
            inputs.add(EmbeddingText.query(query));
        for (String sentence : SENTENCES) inputs.add(EmbeddingText.document("Guide > Section", sentence));
        inputs.add(EmbeddingText.document("", "Gr\u00f6\u00dfe \u2264 10 \u00b5m; \u5730\u56f3\u306b\u30e9\u30d9\u30eb\u3092\u8ffd\u52a0\u3059\u308b"));
        inputs.add(EmbeddingText.document("TrackPainter.paint(Graphics, Track, int)", CODE));
        inputs.add(EmbeddingText.document("TrackPainter", full(List.of(CODE))));
        // Full passages in different orders, the length the splitter produces.
        for (int start = 0; start < SENTENCES.size(); start += 3) {
            var order = new ArrayList<String>();
            for (int i = 0; i < SENTENCES.size(); i++) order.add(SENTENCES.get((start + i * 5) % SENTENCES.size()) + " ");
            inputs.add(EmbeddingText.document("Guide > Long section " + start, full(order)));
        }
        return List.copyOf(inputs);
    }

    private static String full(List<String> parts) {
        var text = new StringBuilder();
        for (int i = 0; text.length() < EmbeddingText.PASSAGE_CHARS; i++) text.append(parts.get(i % parts.size()));
        return text.substring(0, EmbeddingText.PASSAGE_CHARS);
    }

    /** Lowest cosine between matching unit vectors. */
    public static double minimumCosine(List<float[]> first, List<float[]> second) {
        if (first.size() != second.size() || first.isEmpty()) throw new IllegalArgumentException("matching probe vectors required");
        double lowest = 1;
        for (int i = 0; i < first.size(); i++) {
            float[] a = first.get(i), b = second.get(i);
            if (a.length != b.length) return -1;
            double dot = 0;
            for (int d = 0; d < a.length; d++) dot += (double) a[d] * b[d];
            if (Double.isNaN(dot)) return -1;
            lowest = Math.min(lowest, dot);
        }
        return lowest;
    }
}
