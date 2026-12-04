package com.luciadmcp.knowledge.search.lucene;

import com.luciadmcp.knowledge.domain.DocumentationPayload;
import com.luciadmcp.knowledge.domain.KnowledgeRecord;
import java.util.Locale;
import java.util.Map;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.SortedDocValuesField;
import org.apache.lucene.document.StringField;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.BooleanClause;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.TermQuery;
import org.apache.lucene.util.BytesRef;

/** Identity and filter fields shared by the keyword and vector indexes, so filters mean the same in both. */
final class RecordFields {
    private RecordFields() { }

    static void exact(Document d, String field, String value) { d.add(new StringField(field, value, Field.Store.NO)); }

    static void add(Document d, KnowledgeRecord r) {
        d.add(new StringField("id", r.id(), Field.Store.YES));
        d.add(new SortedDocValuesField("idOrder", new BytesRef(r.id())));
        exact(d, "sourceSdk", r.sdkVersion()); exact(d, "recordType", r.recordType().name()); exact(d, "knowledgeKind", r.knowledgeKind().name());
        var g = r.governance();
        exact(d, "approval", g.approval().name()); exact(d, "owner", g.owner()); exact(d, "provenance", g.provenance()); exact(d, "approvalEvidence", g.approvalEvidence());
        var a = r.applicability();
        exact(d, "product", a.product()); exact(d, "applicabilityScope", a.scope().name());
        a.sdkVersions().forEach(v -> exact(d, "applicableSdk", v)); a.conditions().forEach(v -> exact(d, "condition", v));
        r.sourceKind().ifPresent(v -> exact(d, "sourceKind", v));
        r.narrativeKind().ifPresent(v -> exact(d, "narrativeKind", v.name()));
        r.symbol().ifPresent(s -> { exact(d, "package", s.namespace()); exact(d, "elementKind", s.elementKind()); });
    }

    static boolean deprecated(DocumentationPayload.Block block) {
        return block.label().toLowerCase(Locale.ROOT).startsWith("deprecated");
    }

    static void filter(BooleanQuery.Builder query, Map<String, String> filters) {
        filters.forEach((key, value) -> {
            if (key.equals("knowledgeKind") && value.contains(",")) {
                var kinds = new BooleanQuery.Builder();
                for (String kind : value.split(",")) kinds.add(new TermQuery(new Term(key, kind)), BooleanClause.Occur.SHOULD);
                query.add(kinds.build(), BooleanClause.Occur.FILTER);
            } else query.add(new TermQuery(new Term(key, value)), BooleanClause.Occur.FILTER);
        });
    }
}
