package com.luciadmcp.knowledge.ingest.guides;

import static org.junit.jupiter.api.Assertions.*;

import com.luciadmcp.knowledge.domain.CatalogRecord;
import com.luciadmcp.knowledge.domain.ReferenceResolution;
import com.luciadmcp.knowledge.domain.RelationshipType;
import com.luciadmcp.knowledge.domain.StoredCatalogRecord;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class GuideLinkerTest {
    private static final String SDK = "2024.0";

    private static StoredCatalogRecord type(String id, String fqn, String path) {
        return new StoredCatalogRecord(id, new CatalogRecord(SDK, fqn, "TYPE", fqn, fqn.substring(fqn.lastIndexOf('.') + 1), path, "class-description"));
    }

    private static StoredCatalogRecord member(String id, String fqn, String kind, String member, String path, String anchor) {
        return new StoredCatalogRecord(id, new CatalogRecord(SDK, fqn + "#" + member, kind, fqn, member, path, anchor));
    }

    private static final List<StoredCatalogRecord> CATALOG = List.of(
            type("t-model", "com.luciad.model.ILcdModel", "com/luciad/model/ILcdModel.html"),
            type("t-builder", "com.luciad.view.lightspeed.layer.shape.TLspShapeLayerBuilder", "com/luciad/view/lightspeed/layer/shape/TLspShapeLayerBuilder.html"),
            type("t-view", "com.luciad.view.gxy.ILcdGXYView", "com/luciad/view/gxy/ILcdGXYView.html"),
            member("m-scale", "com.luciad.view.gxy.ILcdGXYView", "METHOD", "getScale()", "com/luciad/view/gxy/ILcdGXYView.html", "getScale()"),
            type("t-dec", "com.luciad.model.TLcdCompositeModelDecoder", "com/luciad/model/TLcdCompositeModelDecoder.html"),
            member("m-ctor", "com.luciad.model.TLcdCompositeModelDecoder", "CONSTRUCTOR", "TLcdCompositeModelDecoder(Iterable)",
                    "com/luciad/model/TLcdCompositeModelDecoder.html", "<init>(java.lang.Iterable)"),
            type("t-dup1", "com.luciad.a.TLcdDuplicate", "com/luciad/a/TLcdDuplicate.html"),
            type("t-dup2", "com.luciad.b.TLcdDuplicate", "com/luciad/b/TLcdDuplicate.html"));

    private static Map<String, GuideLinker.Link> link(String html) {
        var sections = new GuideExtractor().extract(SDK, "articles/x.html", html.getBytes(StandardCharsets.UTF_8)).sections();
        assertEquals(1, sections.size());
        return new GuideLinker(CATALOG, SDK).link(sections.getFirst()).stream()
                .collect(Collectors.toMap(l -> l.resolution().originalToken() + "|" + l.resolution().originalLocator(), Function.identity()));
    }

    private static String a(String href, String text) { return "<a href=\"../../reference/LuciadLightspeed/" + href + "\"><code>" + text + "</code></a>"; }

    @Test void javadocLinksResolveExactlyToTypeOrMemberAndUnknownPagesStayUnresolved() {
        var links = link("<html><body><h1>T</h1><p>" + a("com/luciad/model/ILcdModel.html", "ILcdModel") + " "
                + a("com/luciad/view/gxy/ILcdGXYView.html#getScale--", "getScale") + " "
                + a("com/luciad/model/TLcdCompositeModelDecoder.html#TLcdCompositeModelDecoder-java.lang.Iterable-", "ctor") + " "
                + a("com/luciad/view/gxy/ILcdGXYView.html#noSuchMember--", "missing member") + " "
                + a("com/luciad/nothing/TLcdGone.html", "TLcdGone") + "</p></body></html>");
        var model = links.get("ILcdModel|../../reference/LuciadLightspeed/com/luciad/model/ILcdModel.html");
        assertEquals(ReferenceResolution.Status.EXACT, model.resolution().status());
        assertEquals(RelationshipType.SEE_ALSO, model.resolution().relationshipType());
        assertEquals(ReferenceResolution.Kind.LOCAL_LOCATOR, model.resolution().kind());
        assertEquals(Optional.of("com.luciad.model.ILcdModel"), model.targetKey());
        assertEquals("link ../../reference/LuciadLightspeed/com/luciad/model/ILcdModel.html", model.evidence());
        assertEquals("articles/x.html", model.resolution().sourcePath());
        assertEquals("", model.resolution().sourceAnchor());

        var scale = links.get("getScale|../../reference/LuciadLightspeed/com/luciad/view/gxy/ILcdGXYView.html#getScale--");
        assertEquals(List.of("m-scale"), scale.resolution().candidateIds());
        assertEquals(ReferenceResolution.Kind.MEMBER_LOCATOR, scale.resolution().kind());
        var ctor = links.values().stream().filter(l -> l.resolution().originalToken().equals("ctor")).findFirst().orElseThrow();
        assertEquals("m-ctor", ctor.resolution().selectedTargetId());
        var missingMember = links.values().stream().filter(l -> l.resolution().originalToken().equals("missing member")).findFirst().orElseThrow();
        assertEquals("t-view", missingMember.resolution().selectedTargetId());

        var gone = links.get("TLcdGone|../../reference/LuciadLightspeed/com/luciad/nothing/TLcdGone.html");
        assertEquals(ReferenceResolution.Status.UNRESOLVED, gone.resolution().status());
        assertEquals(ReferenceResolution.Reason.MISSING_LOCATOR, gone.resolution().reason());
        assertEquals(Optional.empty(), gone.targetKey());
        assertEquals(5, links.size(), "link text is not searched again for names: " + links.keySet());
    }

    @Test void simpleNamesResolveOnlyWhenOneCatalogTypeHasThem() {
        var links = link("<html><body><h1>T</h1><p>TLspShapeLayerBuilder, TLcdDuplicate, TLcdMissing, com.luciad.model.ILcdModel and com.luciad.model.TLcdNope.</p>"
                + "<pre>TLspShapeLayerBuilder.newBuilder()</pre></body></html>");
        var builder = links.get("TLspShapeLayerBuilder|");
        assertEquals(ReferenceResolution.Status.EXACT, builder.resolution().status());
        assertEquals(ReferenceResolution.Kind.SIMPLE_NAME, builder.resolution().kind());
        assertEquals("name TLspShapeLayerBuilder", builder.evidence());
        var duplicate = links.get("TLcdDuplicate|");
        assertEquals(ReferenceResolution.Status.AMBIGUOUS, duplicate.resolution().status());
        assertEquals(List.of("t-dup1", "t-dup2"), duplicate.resolution().candidateIds());
        assertEquals(Optional.empty(), duplicate.targetKey());
        assertEquals(ReferenceResolution.Status.UNRESOLVED, links.get("TLcdMissing|").resolution().status());
        assertEquals(ReferenceResolution.Reason.MISSING_NAME, links.get("TLcdMissing|").resolution().reason());
        assertEquals("t-model", links.get("com.luciad.model.ILcdModel|").resolution().selectedTargetId());
        assertEquals(ReferenceResolution.Kind.QUALIFIED_NAME, links.get("com.luciad.model.ILcdModel|").resolution().kind());
        assertEquals(ReferenceResolution.Status.UNRESOLVED, links.get("com.luciad.model.TLcdNope|").resolution().status());
        assertEquals(5, links.size(), "one verdict per distinct name: " + links.keySet());
    }

    @Test void legacyCatalogConstructorAnchorsResolveToTheConstructor() {
        // A JDK 8 Javadoc catalog stores constructor anchors as TypeName-params-, like the guides link to.
        var catalog = List.of(
                type("t-legacy", "com.luciad.model.TLcdLegacy", "com/luciad/model/TLcdLegacy.html"),
                member("m-legacy-ctor", "com.luciad.model.TLcdLegacy", "CONSTRUCTOR", "TLcdLegacy(Iterable)",
                        "com/luciad/model/TLcdLegacy.html", "TLcdLegacy-java.lang.Iterable-"),
                type("t-inner", "com.luciad.model.TLcdOuter.Inner", "com/luciad/model/TLcdOuter.Inner.html"),
                member("m-inner-ctor", "com.luciad.model.TLcdOuter.Inner", "CONSTRUCTOR", "Inner()",
                        "com/luciad/model/TLcdOuter.Inner.html", "Inner--"));
        var sections = new GuideExtractor().extract(SDK, "articles/x.html", ("<html><body><h1>T</h1><p>"
                + a("com/luciad/model/TLcdLegacy.html#TLcdLegacy-java.lang.Iterable-", "legacy") + " "
                + a("com/luciad/model/TLcdOuter.Inner.html#Inner--", "inner") + "</p></body></html>").getBytes(StandardCharsets.UTF_8)).sections();
        var links = new GuideLinker(catalog, SDK).link(sections.getFirst()).stream()
                .collect(Collectors.toMap(l -> l.resolution().originalToken(), Function.identity()));
        assertEquals("m-legacy-ctor", links.get("legacy").resolution().selectedTargetId());
        assertEquals(ReferenceResolution.Kind.MEMBER_LOCATOR, links.get("legacy").resolution().kind());
        assertEquals("m-inner-ctor", links.get("inner").resolution().selectedTargetId());
    }

    @Test void anchorsNormalizeAcrossLegacyAndModernForms() {
        assertEquals("getScale()", GuideLinker.normalizeAnchor("getScale--", "ILcdGXYView"));
        assertEquals("setZoom(double)", GuideLinker.normalizeAnchor("setZoom-double-", "X"));
        assertEquals("parameter(String,T)", GuideLinker.normalizeAnchor("parameter-java.lang.String-T-", "X"));
        assertEquals("<init>(Iterable)", GuideLinker.normalizeAnchor("TLcdX-java.lang.Iterable-", "TLcdX"));
        assertEquals("<init>(ILcdModelDecoder[])", GuideLinker.normalizeAnchor("<init>(com.luciad.model.ILcdModelDecoder...)", ""));
        assertEquals("interacts3D(ILcdBounds)", GuideLinker.normalizeAnchor("interacts3D(com.luciad.shape.ILcdBounds)", ""));
        assertEquals("foo(int[],List)", GuideLinker.normalizeAnchor("foo-int:A-java.util.List-", "X"));
        assertEquals("APP6ACodedType", GuideLinker.normalizeAnchor("APP6ACodedType", "X"));
    }
}
