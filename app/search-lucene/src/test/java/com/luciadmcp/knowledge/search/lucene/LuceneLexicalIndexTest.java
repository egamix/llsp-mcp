package com.luciadmcp.knowledge.search.lucene;

import com.luciadmcp.knowledge.domain.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class LuceneLexicalIndexTest {
    @TempDir Path temp;
    private static class Source implements DocumentationSource {
        final SymbolSourceBinding binding=new SymbolSourceBinding("1","build", "a".repeat(64));
        final Map<String,KnowledgeRecord> records=new TreeMap<>();
        final Map<String,List<DocumentationPayload.Section>> content=new HashMap<>();
        boolean fail;
        void add(String id,String owner,String text) {
            var locator=new SourceLocator(SourceLocator.Kind.SOURCE,"p/"+id+".html",Optional.empty(),"");
            var symbol=owner.isEmpty()?Optional.<SymbolCoordinate>empty():Optional.of(new SymbolCoordinate("LuciadLightspeed","1","java","p",owner,"",List.of(),"TYPE"));
            records.put(id,new KnowledgeRecord(id,"1",owner.isEmpty()?KnowledgeRecord.RecordType.NARRATIVE:KnowledgeRecord.RecordType.API,
                    KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT,symbol,locator,
                    new KnowledgeRecord.Governance(KnowledgeRecord.Approval.APPROVED,"javadoc","local source","source documentation"),
                    new KnowledgeRecord.Applicability("LuciadLightspeed",List.of("1"),List.of()),owner.isEmpty()?Optional.of(KnowledgeRecord.NarrativeKind.PACKAGE):Optional.empty()));
            content.put(id,List.of(new DocumentationPayload.Section("api","Documentation",locator,List.of(new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH,"description",text,List.of())))));
        }
        public SymbolSourceBinding binding() { return binding; }
        public String runtimeFingerprint() { return "runtime"; }
        public List<String> documentationIdsAfter(String after,int limit) { return records.keySet().stream().filter(id->id.compareTo(after)>0).limit(limit).toList(); }
        public Optional<KnowledgeRecord> knowledgeRecord(String id) { return Optional.ofNullable(records.get(id)); }
        public List<DocumentationPayload.Section> sections(String id,int offset,int limit) {
            if(fail && id.equals("b"))throw new IllegalStateException("injected index generation failure");
            var list=content.get(id);return list.subList(Math.min(offset,list.size()),Math.min(offset+limit,list.size()));
        }
        public void close() { }
    }
    private static LexicalIndex.Query query(String text,int page,int candidates,int work,Map<String,String> filters) {
        return new LexicalIndex.Query(text,page,candidates,work,1000,filters,Optional.of("future-sdk"));
    }
    @Test void slicesBuiltOnSeveralThreadsKeepTheIdOrderAndTheFailures() throws Exception {
        var source=new Source();
        for(int i=0;i<5000;i++)source.add(String.format("r%05d",i),"p.Type"+i,"Text number "+i+" about terrain.");
        Path path=temp.resolve("sliced");LuceneLexicalIndex.build(path,source,ParentText.Source.NONE,()->source);
        try(var directory=org.apache.lucene.store.FSDirectory.open(path);var reader=org.apache.lucene.index.DirectoryReader.open(directory)) {
            var ids=new ArrayList<String>();
            for(var leaf:reader.leaves())for(int d=0;d<leaf.reader().maxDoc();d++)ids.add(leaf.reader().storedFields().document(d).get("id"));
            assertEquals(new ArrayList<>(source.records.keySet()),ids,"one document per record, in ID order");
        }
        try(var index=new LuceneLexicalIndex(path,LexicalIndex.Binding.of(source))) {
            assertEquals("r04321",index.search(new LexicalIndex.Query("p.Type4321")).hits().getFirst().recordId());
        }
        try(var slices=Files.list(temp)) { assertEquals(List.of(path),slices.toList(),"slice folders are removed"); }
        source.add("b","p.B","fails");source.fail=true;
        assertThrows(IllegalStateException.class,()->LuceneLexicalIndex.build(temp.resolve("failed"),source,ParentText.Source.NONE,()->source));
    }
    @Test void durableProseSymbolsHighlightsAndExplicitMetadataFilters() {
        var source=new Source();source.add("a","p.FastTerrainPainter","Renders elevation contours using a height grid.");source.add("b","","Package narrative describes rasterization.");
        Path path=temp.resolve("index");LuceneLexicalIndex.build(path,source);
        for(int reopen=0;reopen<2;reopen++)try(var index=new LuceneLexicalIndex(path,LexicalIndex.Binding.of(source))) {
            var prose=index.search(new LexicalIndex.Query("elevation"));assertEquals("a",prose.hits().getFirst().recordId());
            var hit=prose.hits().getFirst();assertEquals("api",hit.sectionId());assertEquals("description",hit.label());assertTrue(hit.excerpt().contains("elevation"));
            assertTrue(hit.highlights().stream().anyMatch(s->hit.excerpt().substring(s.start(),s.end()).equals("elevation")));
            for(String name:List.of("p.FastTerrainPainter","FastTer","terrain","paint"))assertEquals("a",index.search(new LexicalIndex.Query(name)).hits().getFirst().recordId(),name);
            assertEquals("b",index.search(new LexicalIndex.Query("rasterization")).hits().getFirst().recordId());
            assertEquals(1,index.search(query("",10,100,100,Map.of("recordType","NARRATIVE","knowledgeKind","AUTHORITATIVE_FACT","approval","APPROVED","product","LuciadLightspeed","applicableSdk","1"))).hits().size());
            assertTrue(index.search(query("elevation",10,100,100,Map.of("sourceSdk","2"))).hits().isEmpty());
            assertEquals(1,index.search(query("",10,100,100,Map.of("package","p","elementKind","TYPE","deprecated","false","owner","javadoc","provenance","local source","applicabilityScope","VERSION_SCOPED"))).hits().size());
            assertEquals(Optional.of("future-sdk"),index.search(query("elevation",10,100,100,Map.of())).targetSdkVersion());
        }
    }
    @Test void parentTextIsSearchableButNeverShown() {
        var source=new Source();
        source.add("base","p.CreateModel","Controls how a user clicks on the map to create objects.");
        source.add("sub","p.CreateSub","Extension of CreateModel which has a currentLayer property.");
        source.add("other","p.Other","Draws something unrelated.");
        ParentText.Source parents=ParentText.from(new DocumentationSource() {
            public SymbolSourceBinding binding() { return source.binding(); }
            public String runtimeFingerprint() { return "runtime"; }
            public List<String> documentationIdsAfter(String after,int limit) { return source.documentationIdsAfter(after,limit); }
            public Optional<KnowledgeRecord> knowledgeRecord(String id) { return source.knowledgeRecord(id); }
            public List<DocumentationPayload.Section> sections(String id,int offset,int limit) { return source.sections(id,offset,limit); }
            @Override public List<String> directSupertypeIds(String id) { return id.equals("sub")?List.of("base"):List.of(); }
            public void close() { }
        });
        Path with=temp.resolve("with"),without=temp.resolve("without");
        LuceneLexicalIndex.build(with,source,parents);LuceneLexicalIndex.build(without,source);
        try(var plain=new LuceneLexicalIndex(without,LexicalIndex.Binding.of(source));var added=new LuceneLexicalIndex(with,LexicalIndex.Binding.of(source))) {
            var query=new LexicalIndex.Query("user clicks map objects");
            assertFalse(plain.search(query).hits().stream().anyMatch(h->h.recordId().equals("sub")));
            var hit=added.search(query).hits().stream().filter(h->h.recordId().equals("sub")).findFirst().orElseThrow();
            assertEquals("description",hit.label());
            assertEquals("Extension of CreateModel which has a currentLayer property.",hit.excerpt(),"a hit that matched only the added text shows the type's own description");
            assertEquals(1,added.search(new LexicalIndex.Query("clicks")).hits().stream().filter(h->h.recordId().equals("sub")).count());
        }
    }
    @Test void tiesBrowseCandidateAndWorkLimitsAreDeterministicAndTruthful() {
        var source=new Source();for(String id:List.of("c","a","b"))source.add(id,"","identical lexeme");
        Path path=temp.resolve("index");LuceneLexicalIndex.build(path,source);
        try(var index=new LuceneLexicalIndex(path,LexicalIndex.Binding.of(source))) {
            for(String text:List.of("","lexeme")) {
                var page=index.search(query(text,10,100,100,Map.of()));assertEquals(List.of("a","b","c"),page.hits().stream().map(LexicalIndex.Hit::recordId).toList());assertEquals(3,page.matchedCount());assertEquals(LexicalIndex.CountRelation.EXACT,page.countRelation());
                var capped=index.search(query(text,10,1,100,Map.of()));assertEquals(1,capped.hits().size());assertTrue(capped.truncated());assertEquals(LexicalIndex.CountRelation.EXACT,capped.countRelation());assertEquals(3,capped.matchedCount());assertEquals(3,capped.workCharged());
                var work=index.search(query(text,10,100,1,Map.of()));assertEquals(1,work.workCharged());assertEquals(LexicalIndex.CountRelation.LOWER_BOUND,work.countRelation());
                var paged=index.search(query(text,1,100,100,Map.of()));assertTrue(paged.truncated());assertEquals(3,paged.matchedCount());
            }
        }
    }
    @Test void candidateRetentionLimitStillRanksLaterBetterMatchesWithinWorkBudget() {
        var source=new Source();
        for(int n=0;n<10;n++)source.add(String.format("%04d",n),"","needle "+"padding ".repeat(200));
        source.add("9999","","needle");Path path=temp.resolve("index");LuceneLexicalIndex.build(path,source);
        try(var index=new LuceneLexicalIndex(path,LexicalIndex.Binding.of(source))) {
            var page=index.search(query("needle",10,2,100,Map.of()));
            assertEquals(2,page.hits().size());assertEquals("9999",page.hits().getFirst().recordId());
            assertEquals(11,page.matchedCount());assertEquals(11,page.workCharged());
            assertEquals(LexicalIndex.CountRelation.EXACT,page.countRelation());assertTrue(page.truncated());assertEquals("CANDIDATE_LIMIT",page.reason());
            var bounded=index.search(query("needle",10,2,5,Map.of()));
            assertEquals(2,bounded.hits().size());assertEquals(5,bounded.matchedCount());assertEquals(5,bounded.workCharged());
            assertEquals(LexicalIndex.CountRelation.LOWER_BOUND,bounded.countRelation());assertTrue(bounded.truncated());assertEquals("WORK_LIMIT",bounded.reason());
        }
    }
    @Test void mismatchedBindingsMissingIndicesAndFailedGenerationFailClearly() {
        var source=new Source();source.add("a","","original prose");Path path=temp.resolve("index");
        assertThrows(IllegalStateException.class,()->new LuceneLexicalIndex(path,LexicalIndex.Binding.of(source)));assertFalse(Files.exists(path));
        LuceneLexicalIndex.build(path,source);var expected=LexicalIndex.Binding.of(source);
        var wrong=List.of(new LexicalIndex.Binding(new SymbolSourceBinding("2","build","a".repeat(64)),"runtime",LexicalIndex.RECIPE),
                new LexicalIndex.Binding(new SymbolSourceBinding("1","other","a".repeat(64)),"runtime",LexicalIndex.RECIPE),
                new LexicalIndex.Binding(new SymbolSourceBinding("1","build","b".repeat(64)),"runtime",LexicalIndex.RECIPE),
                new LexicalIndex.Binding(source.binding(),"other",LexicalIndex.RECIPE),new LexicalIndex.Binding(source.binding(),"runtime","other"));
        for(var binding:wrong)assertTrue(assertThrows(IllegalStateException.class,()->new LuceneLexicalIndex(path,binding)).getMessage().contains("INCOMPATIBLE"));
        source.add("b","","late record");source.fail=true;assertThrows(IllegalStateException.class,()->LuceneLexicalIndex.build(path,source));
        try(var index=new LuceneLexicalIndex(path,expected)) { assertEquals("a",index.search(new LexicalIndex.Query("original")).hits().getFirst().recordId()); }
        Path failed=temp.resolve("failed");assertThrows(IllegalStateException.class,()->LuceneLexicalIndex.build(failed,source));assertThrows(IllegalStateException.class,()->new LuceneLexicalIndex(failed,expected));
        source.fail=false;LuceneLexicalIndex.build(failed,source);try(var index=new LuceneLexicalIndex(failed,expected)) { assertEquals(2,index.search(new LexicalIndex.Query("")).hits().size()); }
    }
    @Test void boundedBatchesKeepOneRowAndPreserveLateSectionContext() {
        var source=new Source();for(int n=0;n<260;n++)source.add(String.format("%04d",n),"","shared content");
        var record=source.records.get("0000");var sections=new ArrayList<DocumentationPayload.Section>();
        for(int n=0;n<17;n++)sections.add(new DocumentationPayload.Section("section"+n,"Section "+n,record.locator(),List.of(
                new DocumentationPayload.Block(DocumentationPayload.BlockKind.NOTE,n==16?"Implementation Note":"description",n==16?"durabletail":"shared content",List.of()))));
        source.content.put("0000",sections);Path path=temp.resolve("index");LuceneLexicalIndex.build(path,source);
        try(var index=new LuceneLexicalIndex(path,LexicalIndex.Binding.of(source))) {
            assertEquals(260,index.search(new LexicalIndex.Query("")).matchedCount());
            var late=index.search(new LexicalIndex.Query("durabletail")).hits().getFirst();assertEquals("0000",late.recordId());assertEquals("section16",late.sectionId());assertEquals("Implementation Note",late.label());
        }
    }
    @Test void sinceVersionIsNotSearchTextOrExcerpt() {
        var source=new Source();source.add("a","","Paints shapes.");var r=source.records.get("a");
        source.content.put("a",List.of(new DocumentationPayload.Section("api","Title",r.locator(),List.of(
                new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH,"description","Paints shapes.",List.of()),
                new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH,"since","2020.0",List.of())))));
        Path path=temp.resolve("index");LuceneLexicalIndex.build(path,source);
        try(var index=new LuceneLexicalIndex(path,LexicalIndex.Binding.of(source))) {
            assertTrue(index.search(new LexicalIndex.Query("since")).hits().isEmpty());
            assertTrue(index.search(new LexicalIndex.Query("2020.0")).hits().isEmpty());
            var hit=index.search(new LexicalIndex.Query("paints since")).hits().getFirst();assertEquals("description",hit.label());
        }
    }
    @Test void excerptsAndResultPayloadAreBoundedWithoutTruncatingSectionIdentity() {
        var source=new Source();source.add("a","","start "+"x ".repeat(500)+"lateword ending");
        source.add("b","","payloadword");var r=source.records.get("b");source.content.put("b",List.of(new DocumentationPayload.Section("s".repeat(180000),"Title",r.locator(),List.of(new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH,"description","payloadword",List.of())))));
        Path path=temp.resolve("index");LuceneLexicalIndex.build(path,source);
        try(var index=new LuceneLexicalIndex(path,LexicalIndex.Binding.of(source))) {
            var excerpt=index.search(new LexicalIndex.Query("lateword")).hits().getFirst();assertTrue(excerpt.excerpt().length()<=512);assertTrue(excerpt.excerpt().contains("lateword"));
            var page=index.search(new LexicalIndex.Query("payloadword"));assertTrue(page.hits().isEmpty());assertTrue(page.truncated());assertEquals("PAYLOAD_LIMIT",page.reason());assertEquals(1,page.matchedCount());
        }
    }
    @Test void unicodeCaseMatchingKeepsOriginalExcerptAndHighlightOffsets() {
        var source=new Source();
        source.add("a","p.Needle","\u0130".repeat(100)+"NeEdLe"+"x".repeat(1000));
        source.add("b","p.Needle","\u0130".repeat(101)+"\uD83D\uDE00".repeat(100)+" NeEdLe "+"\uD83D\uDE00".repeat(1000));
        Path path=temp.resolve("index");LuceneLexicalIndex.build(path,source);
        try(var index=new LuceneLexicalIndex(path,LexicalIndex.Binding.of(source))) {
            var hits=index.search(new LexicalIndex.Query("needle")).hits();assertEquals(2,hits.size());
            for(var hit:hits) {
                String excerpt=hit.excerpt();assertTrue(excerpt.length()<=512);assertTrue(excerpt.contains("NeEdLe"));
                assertFalse(Character.isLowSurrogate(excerpt.charAt(0)));
                assertFalse(Character.isHighSurrogate(excerpt.charAt(excerpt.length()-1)));
                assertEquals(List.of(new LexicalIndex.Span(excerpt.indexOf("NeEdLe"),excerpt.indexOf("NeEdLe")+6)),hit.highlights());
                assertEquals("NeEdLe",excerpt.substring(hit.highlights().getFirst().start(),hit.highlights().getFirst().end()));
                String original=source.content.get(hit.recordId()).getFirst().blocks().getFirst().text();
                assertTrue(original.contains(excerpt));
            }
        }
    }
    @Test void boundedOffsetsAndExactPriorityShareOneStableCandidateWindow() {
        var source=new Source();for(int n=0;n<65;n++)source.add(String.format("%04d",n),"","same prose");
        Path path=temp.resolve("index");LuceneLexicalIndex.build(path,source);
        try(var index=new LuceneLexicalIndex(path,LexicalIndex.Binding.of(source))) {
            var ids=new ArrayList<String>();
            for(int offset=0;offset<65;offset+=10) {
                var page=index.search(new LexicalIndex.Query("prose",10,65,5000,5000,Map.of(),Optional.empty(),offset,Set.of("0064")));
                ids.addAll(page.hits().stream().map(LexicalIndex.Hit::recordId).toList());
            }
            assertEquals(65,ids.size());assertEquals(65,new HashSet<>(ids).size());assertEquals("0064",ids.getFirst());
            assertEquals(source.records.keySet().stream().filter(id->!id.equals("0064")).toList(),ids.subList(1,ids.size()));
            assertThrows(IllegalArgumentException.class,()->new LexicalIndex.Query("",10,65,5000,1000,Map.of(),Optional.empty(),65,Set.of()));
        }
    }
    @Test void queryUtf8LimitsAndImmutableInputs() {
        assertEquals(10,new LexicalIndex.Query("word").pageSize());assertEquals(1000,new LexicalIndex.Query("word").timeoutMillis());
        assertThrows(IllegalArgumentException.class,()->new LexicalIndex.Query("é".repeat(1025)));
        assertThrows(IllegalArgumentException.class,()->new LexicalIndex.Query("x",101,100,100,1000,Map.of(),Optional.empty()));
        assertThrows(IllegalArgumentException.class,()->new LexicalIndex.Query("x",10,100,100,5001,Map.of(),Optional.empty()));
        assertThrows(IllegalArgumentException.class,()->query("x",10,0,100,Map.of()));assertThrows(IllegalArgumentException.class,()->query("x",10,100,0,Map.of()));
        assertThrows(IllegalArgumentException.class,()->query("x",10,100,100,Map.of("quality","invented")));
        var filters=new HashMap<String,String>();filters.put("sourceSdk","1");var q=query("",10,100,100,filters);filters.clear();assertEquals("1",q.filters().get("sourceSdk"));
    }
    @Test void approvedExplanationsWithTopicCoverageRankInOrdinarySearch() {
        var source = new Source();
        source.add("api","p.LayerFactory","layer factory descriptor");
        source.add("summary","","layer factory descriptor " + "more detail about implementation choices ".repeat(12));
        source.add("weak-summary","","layer");
        source.add("ordinary","","layer");
        for (String id : List.of("summary","weak-summary")) {
            var record = source.records.get(id);
            source.records.put(id,new KnowledgeRecord(id,"1",KnowledgeRecord.RecordType.EXPLANATION,
                    KnowledgeRecord.KnowledgeKind.DERIVED_EXPLANATION,Optional.empty(),record.locator(),
                    record.governance(),record.applicability()));
            var section = source.content.get(id).getFirst();
            source.content.put(id,List.of(new DocumentationPayload.Section("explanation",section.title(),section.locator(),section.blocks())));
        }
        var folder = temp.resolve("summary-ranking");
        LuceneLexicalIndex.build(folder,source);
        try (var index = new LuceneLexicalIndex(folder,LexicalIndex.Binding.of(source))) {
            var hits = index.search(new LexicalIndex.Query("layer factory descriptor")).hits();
            assertEquals("summary",hits.getFirst().recordId());
            assertEquals(hits.stream().filter(hit -> hit.recordId().equals("ordinary")).findFirst().orElseThrow().score(),
                    hits.stream().filter(hit -> hit.recordId().equals("weak-summary")).findFirst().orElseThrow().score());
            var sources = index.search(query("layer factory descriptor",10,100,100,Map.of("knowledgeKind","AUTHORITATIVE_FACT")));
            assertEquals(List.of("api","ordinary"),sources.hits().stream().map(LexicalIndex.Hit::recordId).toList());
        }
    }

    @Test void topicCoverageIgnoresWordFormsAndFillerWordsButNotCommonWordsAlone() {
        var source = new Source();
        source.add("covering","","Layer tree nodes group child layers and keep their painting order above the grid.");
        source.add("common","","Painting layers in a view.");
        source.add("ordinary","","Painting layers in a view.");
        source.add("guide","","Grouped layers keep their order when you add a node.");
        for (String id : List.of("covering","common")) {
            var record = source.records.get(id);
            source.records.put(id,new KnowledgeRecord(id,"1",KnowledgeRecord.RecordType.EXPLANATION,
                    KnowledgeRecord.KnowledgeKind.DERIVED_EXPLANATION,Optional.empty(),record.locator(),
                    record.governance(),record.applicability()));
            var section = source.content.get(id).getFirst();
            source.content.put(id,List.of(new DocumentationPayload.Section("explanation",section.title(),section.locator(),section.blocks())));
        }
        var folder = temp.resolve("topic-forms");
        LuceneLexicalIndex.build(folder,source);
        try (var index = new LuceneLexicalIndex(folder,LexicalIndex.Binding.of(source))) {
            // Exact words alone match 3 of 7 ("keep", "layers", "order"); stemmed and without filler words, 4 of 4.
            var hits = index.search(new LexicalIndex.Query("how do I keep grouped layers in order")).hits();
            assertEquals("covering",hits.getFirst().recordId());
            // No explanation uses "zorder", so it cannot tell them apart and does not count against the match.
            assertEquals("covering",index.search(new LexicalIndex.Query("keep grouped layers in zorder")).hits().getFirst().recordId());
            // "layers" is in every explanation, so it does not cover the question on its own.
            var painting = index.search(new LexicalIndex.Query("painting layers below the grid")).hits();
            assertEquals(painting.stream().filter(hit -> hit.recordId().equals("ordinary")).findFirst().orElseThrow().score(),
                    painting.stream().filter(hit -> hit.recordId().equals("common")).findFirst().orElseThrow().score());
        }
    }
    @Test void topicBonusGrowsWithCoverageInsteadOfJumpingAtHalf() {
        assertEquals(0,LuceneLexicalIndex.topicBonusShare(0.3));
        assertEquals(0,LuceneLexicalIndex.topicBonusShare(0.4));
        assertEquals(0.5,LuceneLexicalIndex.topicBonusShare(0.45),1e-9);
        // Just under half the weight gets nearly all of the bonus, not none of it.
        assertTrue(LuceneLexicalIndex.topicBonusShare(0.499)>0.98);
        assertEquals(1,LuceneLexicalIndex.topicBonusShare(0.5));
        assertEquals(1,LuceneLexicalIndex.topicBonusShare(0.9));
    }
    @Test void informalGuideNotesAreSearchableBelowEquivalentSlideTextAndKindFiltersAreStrict() {
        var source=new Source();
        for(String id:List.of("a-note","z-slide")) {
            source.add(id,"","Placeholder");var old=source.records.get(id);
            var locator=new SourceLocator(SourceLocator.Kind.SOURCE,id+".md",Optional.empty(),"",Optional.of(new SourceLocator.LineRange(1,4)),Optional.of("Layer"),
                Optional.of(new SourceLocator.OriginalDocument("slide-deck","slides.pptx","a".repeat(64),"docling","worker",List.of("heron"),Optional.empty(),Optional.empty(),new SourceLocator.LineRange(1,1))));
            source.records.put(id,new KnowledgeRecord(id,"1",KnowledgeRecord.RecordType.GUIDE,old.knowledgeKind(),Optional.empty(),locator,old.governance(),old.applicability()));
            boolean note=id.equals("a-note");
            source.content.put(id,List.of(new DocumentationPayload.Section("guide","Layers",locator,List.of(new DocumentationPayload.Block(note?DocumentationPayload.BlockKind.NOTE:DocumentationPayload.BlockKind.PARAGRAPH,note?"notes":"text","terrain guidance",List.of())))));
        }
        // A single notes field must not gain a rarity advantage over a common prose term.
        for(int n=0;n<99;n++)source.add("prose-"+n,"","terrain guidance");
        source.add("api","p.Terrain","terrain guidance");Path path=temp.resolve("notes");LuceneLexicalIndex.build(path,source);
        try(var index=new LuceneLexicalIndex(path,LexicalIndex.Binding.of(source))) {
            var hits=index.search(query("terrain",10,100,100,Map.of("sourceKind","slide-deck"))).hits();
            assertEquals(List.of("z-slide","a-note"),hits.stream().map(LexicalIndex.Hit::recordId).toList());
            assertEquals("notes",hits.get(1).label());assertEquals("terrain guidance",hits.get(1).excerpt());
            assertTrue(hits.getFirst().score()>hits.get(1).score());
            assertTrue(index.search(query("",10,100,100,Map.of("sourceKind","pdf"))).hits().isEmpty());
            var priority=new LexicalIndex.Query("terrain",10,100,100,1000,Map.of(),Optional.empty(),0,Set.of("api"));
            assertEquals("api",index.search(priority).hits().getFirst().recordId());
        }
        assertThrows(IllegalArgumentException.class,()->query("",10,100,100,Map.of("sourceKind","ppt")));
    }

}
