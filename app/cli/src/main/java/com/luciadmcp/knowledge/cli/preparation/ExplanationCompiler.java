package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.catalog.sqlite.SqliteDocumentationStore;
import com.luciadmcp.knowledge.catalog.sqlite.SqliteRelationshipStore;
import com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource;
import com.luciadmcp.knowledge.cli.pipeline.BuildContext;
import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.domain.DocumentationPayload.Block;
import com.luciadmcp.knowledge.domain.DocumentationPayload.BlockKind;
import com.luciadmcp.knowledge.domain.DocumentationPayload.Link;
import com.luciadmcp.knowledge.domain.DocumentationPayload.Section;
import com.luciadmcp.knowledge.domain.KnowledgeRecord.RecordType;
import com.luciadmcp.knowledge.domain.PreparationContext.Evidence;
import com.luciadmcp.knowledge.domain.SourceLocator.LineRange;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

/** Projects the approved grounded output into canonical records and exact relationship edges. */
public final class ExplanationCompiler {
    private static final Pattern EXAMPLE_LINE = Pattern.compile("^L([0-9]+) .+");
    private record Edge(RelationshipType type, String target, String evidence) {}
    private record Compiled(KnowledgeRecord record, DocumentationPayload payload, Set<Edge> edges) {}
    private record Cited(Section section, List<KnowledgeRecord> examples) {}

    public static void stage(BuildContext build) throws IOException {
        var batch = build.analysis().orElseThrow();
        List<Compiled> compiled;
        // Complete the plan against one pinned read snapshot, then release it before the
        // writers open SQLite transactions on the same build file.
        try (var source = new SqliteSymbolSource(build.catalogDbPath(), BuildValidator.Operation.CLI)) {
            compiled = compile(batch, source, false);
        }
        try (var documents = SqliteDocumentationStore.batchedWriter(build.catalogDbPath())) {
            for (var item : compiled)
                if (documents.putAtomically(item.record(), item.payload()) == DocumentationStore.WriteStatus.IDENTITY_CLASH)
                    throw invalid("EXPLANATION_IDENTITY_CLASH");
        }
        try (var graph = SqliteRelationshipStore.batchedWriter(build.catalogDbPath())) {
            for (var item : compiled)
                for (var edge : item.edges())
                    if (graph.putRecordLink(build.sdkVersion(), item.record().id(), edge.type(), edge.target(), edge.evidence())
                            .status() == RelationshipStore.PutStatus.IDENTITY_CLASH)
                        throw invalid("EXPLANATION_EDGE_CLASH");
        }
        batch.retain(build.stagingDir().resolve(ApprovedAnalysis.DIRECTORY));
    }

    /** Run on publication, CLI validation and every serving load, using retained evidence only. */
    public static void verify(Path retained, boolean required, SqliteSymbolSource source, boolean allowLegacySampleCardLabels) {
        var ids = source.explanationIds();
        if (!required) {
            if (!ids.isEmpty() || java.nio.file.Files.exists(retained)) throw invalid("UNDECLARED_EXPLANATIONS");
            return;
        }
        var batch = ApprovedAnalysis.retained(retained, source.binding().sdkVersion());
        var expected = compile(batch, source, false);
        if (!ids.equals(expected.stream().map(item -> item.record().id()).sorted().toList()))
            throw invalid("EXPLANATION_BATCH_MISMATCH");
        if (!contentMatches(expected, source)) {
            if (!allowLegacySampleCardLabels) throw invalid("EXPLANATION_CONTENT_MISMATCH");
            // Admit the prior, sealed rendering of the same approved batch for rollback.
            // Require a complete match, including its original citation labels.
            expected = compile(batch, source, true);
            if (!contentMatches(expected, source)) throw invalid("EXPLANATION_CONTENT_MISMATCH");
        }
        for (var item : expected) {
            String id = item.record().id();
            var edges = new HashSet<Edge>();
            for (var link : source.contentLinks(id))
                edges.add(new Edge(link.type(), link.target(), link.evidence()));
            if (!edges.equals(item.edges())) throw invalid("EXPLANATION_EDGES_MISMATCH");
        }
    }

    private static boolean contentMatches(List<Compiled> expected, SqliteSymbolSource source) {
        return expected.stream().allMatch(item -> {
            String id = item.record().id();
            return source.knowledgeRecord(id).equals(Optional.of(item.record()))
                    && source.sectionPage(id, 0, 1).map(page -> page.documentContentHash().equals(item.payload().contentHash())).orElse(false);
        });
    }

    private static List<Compiled> compile(ApprovedAnalysis batch, SqliteSymbolSource source, boolean legacySampleCardLabels) {
        var output = batch.output();
        var store = batch.context();
        var grades = new GroundingCheckService().grade(store, output, source);
        var guideIndex = new GroundingCheckService.GuideIndex(store, legacySampleCardLabels);
        var citations = new HashMap<Evidence, Cited>();
        var units = new HashMap<String, PreparationContext.Unit>();
        store.context().units().forEach(unit -> units.put(unit.id(), unit));
        var sdk = source.binding().sdkVersion();
        var ideas = new HashMap<String, IdeaGroups.Idea>();
        batch.groups().ifPresent(groups -> groups.ideas().forEach(idea -> ideas.put(idea.claim(), idea)));
        var claimIds = output.claims().stream().map(AnalysisPackage.Claim::id).collect(java.util.stream.Collectors.toSet());
        if (!claimIds.containsAll(ideas.keySet())) throw invalid("IDEA_GROUP_UNKNOWN_CLAIM");
        var structure = new HashMap<String, Set<Edge>>();
        batch.groups().ifPresent(groups -> {
            if (!claimIds.containsAll(groups.namedClaims())) throw invalid("IDEA_TOPIC_UNKNOWN_CLAIM");
            java.util.function.Function<String, String> record = claim -> KnowledgeRecord.explanationId(sdk, output.digest(), claim);
            java.util.function.BiConsumer<String, Edge> add = (claim, edge) -> structure.computeIfAbsent(claim, c -> new LinkedHashSet<>()).add(edge);
            for (var topic : groups.topics())
                for (var child : topic.children()) add.accept(topic.claim(), new Edge(RelationshipType.IDEA_NARROWER, record.apply(child), "topic"));
            for (var relation : groups.relations()) {
                // The relation claim's own record leads to both ends, so finding the relation finds what it connects.
                add.accept(relation.from(), new Edge(RelationshipType.IDEA_RELATED, record.apply(relation.to()), relation.evidence()));
                add.accept(relation.claim(), new Edge(RelationshipType.IDEA_RELATED, record.apply(relation.from()), relation.kind() + " from"));
                add.accept(relation.claim(), new Edge(RelationshipType.IDEA_RELATED, record.apply(relation.to()), relation.kind() + " to"));
            }
        });
        var compiled = new ArrayList<Compiled>();
        for (int i = 0; i < output.claims().size(); i++) {
            var claim = output.claims().get(i);
            var grade = grades.claims().get(i);
            if (!claim.id().equals(grade.id()) || !"GROUNDED".equals(grade.verdict()))
                throw invalid("UNGROUNDED_EXPLANATION");
            var refs = new LinkedHashSet<>(claim.evidence());
            claim.apiMentions().forEach(mention -> refs.addAll(mention.evidence()));
            for (var association : output.associations())
                if (association.fromClaim().equals(claim.id())) {
                    if (association.evidence().stream().noneMatch(ref -> ref.sourceId().equals(association.targetSourceId()))
                            && refs.stream().noneMatch(ref -> ref.sourceId().equals(association.targetSourceId())))
                        throw invalid("UNCITED_ASSOCIATION_TARGET");
                    refs.addAll(association.evidence());
                }
            if (refs.size() >= DocumentationPayload.MAX_SECTIONS) throw invalid("EXPLANATION_CITATION_LIMIT");
            for (var ref : refs)
                citations.computeIfAbsent(ref, evidence -> cite(store, guideIndex, evidence, units.get(evidence.sourceId()), source));
            var first = citations.get(claim.evidence().getFirst()).section();
            var blocks = new ArrayList<Block>();
            blocks.add(new Block(BlockKind.PARAGRAPH, "explanation", claim.explanation(),
                    claim.evidence().stream().map(ref -> citationLink(sdk, citations.get(ref).section())).toList()));
            var edges = new LinkedHashSet<Edge>();
            for (int m = 0; m < claim.apiMentions().size(); m++) {
                var mention = claim.apiMentions().get(m);
                var result = grade.mentions().get(m);
                var links = new ArrayList<Link>();
                for (var ref : mention.evidence()) links.add(citationLink(sdk, citations.get(ref).section()));
                if ("EXACT".equals(result.status())) {
                    var target = source.canonical(result.recordKey()).orElseThrow();
                    links.add(new Link(result.recordKey(), target.recordId(), sdk,
                            source.knowledgeRecord(target.recordId()).orElseThrow().locator()));
                    for (var ref : mention.evidence())
                        edges.add(new Edge(RelationshipType.EXPLAINS_API, result.recordKey(),
                                citations.get(ref).section().id() + " " + mention.token()));
                }
                String status = result.status() + (result.candidates() == null ? "" : " (" + result.candidates() + ")");
                blocks.add(new Block(BlockKind.NOTE, "API mention " + status, mention.token(), links));
            }
            for (var ref : refs) addSampleLinks(ref, citations.get(ref), source, edges);
            edges.addAll(structure.getOrDefault(claim.id(), Set.of()));
            var idea = ideas.get(claim.id());
            if (idea != null) {
                for (var member : idea.members()) edges.add(new Edge(RelationshipType.IDEA_MEMBER, member.record(), idea.evidence(member)));
                for (var picture : idea.pictures()) edges.add(new Edge(RelationshipType.IDEA_PICTURE, picture.record(), idea.evidence(picture)));
            }
            var sections = new ArrayList<Section>();
            sections.add(new Section("explanation", claim.concept(), first.locator(), blocks, first.citation()));
            refs.forEach(ref -> sections.add(citations.get(ref).section()));
            String id = KnowledgeRecord.explanationId(sdk, output.digest(), claim.id());
            var record = new KnowledgeRecord(id, sdk, RecordType.EXPLANATION, KnowledgeRecord.KnowledgeKind.DERIVED_EXPLANATION,
                    Optional.empty(), first.locator(), batch.governance(),
                    new KnowledgeRecord.Applicability("LuciadLightspeed", List.of(sdk), List.of()));
            var payload = new DocumentationPayload(id, output.digest(), sections,
                    ContentHashes.contentHash(DocumentationPayload.canonicalFields(sections)));
            compiled.add(new Compiled(record, payload, edges));
        }
        return List.copyOf(compiled);
    }

    private static Cited cite(ContextSnapshotStore store, GroundingCheckService.GuideIndex guides, Evidence ref,
            PreparationContext.Unit unit, SqliteSymbolSource source) {
        if (unit == null || unit.kind() == PreparationContext.Kind.METADATA) throw invalid("SOURCE_NOT_STAGED");
        boolean java = unit.kind() == PreparationContext.Kind.JAVA;
        var type = java ? RecordType.EXAMPLE : RecordType.GUIDE;
        var records = source.evidenceRecords(unit.path(), ref.sourceHash(), type);
        // Preparation sees the SDK samples root. Publication ingests the Java source root beneath it.
        if (records.isEmpty() && java && unit.path().startsWith("src/"))
            records = source.evidenceRecords(unit.path().substring(4), ref.sourceHash(), type);
        if (records.isEmpty()) throw invalid("STALE_OR_MISSING_STAGED_EVIDENCE");
        var range = new LineRange(ref.first(), ref.last());
        var intersecting = records.stream().filter(r -> r.locator().lines().map(lines -> overlaps(range, lines)).orElse(!java)).toList();
        if (intersecting.isEmpty()) throw invalid("EVIDENCE_RANGE_NOT_STAGED");
        var located = GroundingCheckService.describe(unit, ref, true, guides);
        var staged = intersecting.getFirst().locator();
        var original = staged.original();
        if (located.locator() != null) {
            var o = original.orElseThrow(() -> invalid("MISSING_CONVERSION_PROVENANCE"));
            original = Optional.of(new SourceLocator.OriginalDocument(o.sourceKind(), o.relativePath(), o.sourceSha256(),
                    o.converter(), o.worker(), o.models(), o.notesBaseline(), o.notesBaselineSha256(),
                    new LineRange(located.locator().first(), located.locator().last())));
        }
        var locator = new SourceLocator(SourceLocator.Kind.SOURCE, staged.relativePath(),
                Optional.empty(), "", Optional.of(range), Optional.ofNullable(located.section()), original);
        var citation = new DocumentationPayload.Citation(unit.id(), unit.sourceHash(),
                located.notes() == null ? "not-applicable" : located.notes());
        String id = ContentHashes.digest("explanation-citation/1", List.of(unit.id(), ref.sourceHash(),
                Integer.toString(ref.first()), Integer.toString(ref.last())));
        String excerpt = store.content(ref, Math.min(PreparationContext.MAX_READ_BYTES, 64 * 1024));
        var section = new Section(id, locator.relativePath(), locator,
                List.of(new Block(java ? BlockKind.CODE : BlockKind.PARAGRAPH, "source excerpt", excerpt, List.of())), Optional.of(citation));
        return new Cited(section, java ? intersecting : List.of());
    }

    private static void addSampleLinks(Evidence ref, Cited cited, SqliteSymbolSource source, Set<Edge> edges) {
        if (cited.examples().isEmpty()) return;
        var containing = cited.examples().stream().filter(record -> {
            var range = record.locator().lines().orElseThrow();
            return range.first() <= ref.first() && range.last() >= ref.last();
        }).min(Comparator.comparingInt(record -> {
            var range = record.locator().lines().orElseThrow();
            return range.last() - range.first();
        })).orElseThrow(() -> invalid("SAMPLE_RANGE_NOT_RETAINED"));
        String citationId = cited.section().id();
        edges.add(new Edge(RelationshipType.CITES_SAMPLE, containing.id(), citationId));
        for (var example : cited.examples()) {
            for (var link : source.contentLinks(example.id())) {
                if (!RelationshipStore.EXAMPLE_TYPES.contains(link.type())) continue;
                var matcher = EXAMPLE_LINE.matcher(link.evidence());
                if (!matcher.matches()) throw invalid("SAMPLE_EDGE_WITHOUT_LINE");
                int line = Integer.parseInt(matcher.group(1));
                if (line >= ref.first() && line <= ref.last())
                    edges.add(new Edge(RelationshipType.EXPLAINS_API, link.target(),
                            citationId + " " + link.type() + " " + link.evidence()));
            }
        }
    }

    private static Link citationLink(String sdk, Section section) {
        return new Link(section.title(), section.id(), sdk, section.locator());
    }
    private static boolean overlaps(LineRange a, LineRange b) { return a.first() <= b.last() && b.first() <= a.last(); }
    private static IllegalStateException invalid(String reason) { return new IllegalStateException("BUILD_INVALID: " + reason); }
}
