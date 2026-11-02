package com.luciadmcp.knowledge.ingest.javadoc;

import com.luciadmcp.knowledge.domain.*;
import java.util.*;
import java.util.stream.*;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JavadocDocumentationAssemblerTest {
    static final String SDK="2024.0",PATH="com/x/IWidget.html";
    static final SourceLocator LOC=new SourceLocator(SourceLocator.Kind.SOURCE,PATH,Optional.of("IWidget"),"");

    static DocumentationPayload.Link link(String label) {
        return new DocumentationPayload.Link(label,"impl/"+label+".html",SDK,new SourceLocator(SourceLocator.Kind.SOURCE,"com/x/impl/"+label+".html",Optional.empty(),""));
    }
    static DocumentationPayload.Block para(String label,String text,List<DocumentationPayload.Link> links) {
        return new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH,label,text,links);
    }
    /** A fully linked list of {@code count} names, as the doclet renders it. */
    static DocumentationPayload.Block linked(String label,String prefix,int count) {
        var names=IntStream.rangeClosed(1,count).mapToObj(i->prefix+i).toList();
        return para(label,String.join(", ",names),names.stream().map(JavadocDocumentationAssemblerTest::link).toList());
    }
    static List<DocumentationPayload.Block> apiBlocks() {
        return List.of(new DocumentationPayload.Block(DocumentationPayload.BlockKind.CODE,"signature","public interface IWidget",List.of()),
                para("description","A widget.",List.of()),para("all implemented interfaces","ILcdCloneable",List.of(link("ILcdCloneable"))),para("since","2020.0",List.of()));
    }
    static List<DocumentationPayload.Block> with(DocumentationPayload.Block... lists) {
        var blocks=new ArrayList<>(apiBlocks());blocks.addAll(blocks.size()-1,List.of(lists));return blocks;
    }
    static List<String> ids(List<DocumentationPayload.Section> sections) { return sections.stream().map(DocumentationPayload.Section::id).toList(); }
    static List<DocumentationPayload.Block> blocks(List<DocumentationPayload.Section> sections,String prefix) {
        return sections.stream().filter(s->s.id().equals(prefix) || s.id().startsWith(prefix+"-")).flatMap(s->s.blocks().stream()).toList();
    }

    @Test void smallTypeMovesTheListIntoOneSectionAndKeepsApiFirst() {
        var list=linked("all known implementing classes","TLcdWidget",3);
        var sections=JavadocDocumentationAssembler.typeSections(with(list),LOC);
        assertEquals(List.of("api","implementing-classes"),ids(sections));
        assertEquals(apiBlocks(),sections.getFirst().blocks());
        assertEquals(List.of(list),sections.get(1).blocks());
        assertEquals("All known implementing classes",sections.get(1).title());
        assertTrue(sections.stream().allMatch(s->s.locator().equals(LOC)));
    }

    @Test void exactlyTwoHundredEntriesStayInOneSection() {
        var sections=JavadocDocumentationAssembler.typeSections(with(linked("all known implementing classes","T",200)),LOC);
        assertEquals(List.of("api","implementing-classes"),ids(sections));
    }

    @Test void hugeListIsChunkedAtTwoHundredWithRangeTitlesAndNothingLost() {
        var list=linked("all known implementing classes","TLcdWidget",1811);
        var sections=JavadocDocumentationAssembler.typeSections(with(list),LOC);
        var expected=new ArrayList<>(List.of("api","implementing-classes"));for(int i=2;i<=10;i++)expected.add("implementing-classes-"+i);
        assertEquals(expected,ids(sections));
        var chunks=sections.subList(1,sections.size());
        for(int i=0;i<chunks.size();i++) {
            var block=chunks.get(i).blocks().getFirst();
            assertEquals(1,chunks.get(i).blocks().size());
            assertEquals(i<9?200:11,JavadocDocumentationAssembler.entries(block.text()).size());
            assertEquals(JavadocDocumentationAssembler.entries(block.text()).size(),block.links().size());
            assertEquals("all known implementing classes",block.label());assertEquals(DocumentationPayload.BlockKind.PARAGRAPH,block.kind());
        }
        assertEquals("All known implementing classes (1–200 of 1,811)",chunks.getFirst().title());
        assertEquals("All known implementing classes (201–400 of 1,811)",chunks.get(1).title());
        assertEquals("All known implementing classes (1,801–1,811 of 1,811)",chunks.getLast().title());
        // Concatenating the chunks reproduces the original text and the original links, in order.
        assertEquals(list.text(),chunks.stream().map(s->s.blocks().getFirst().text()).collect(Collectors.joining(", ")));
        assertEquals(list.links(),chunks.stream().flatMap(s->s.blocks().getFirst().links().stream()).toList());
        // Each link sits with the entry it starts.
        for(var s:chunks) {
            var block=s.blocks().getFirst();var entries=JavadocDocumentationAssembler.entries(block.text());
            for(int i=0;i<entries.size();i++)assertEquals(entries.get(i),block.links().get(i).label());
        }
    }

    @Test void allThreeListsComeOutInPageOrderAfterApi() {
        var sections=JavadocDocumentationAssembler.typeSections(with(linked("all known implementing classes","Impl",450),
                linked("direct known subclasses","Sub",5),linked("all known subinterfaces","ISub",201)),LOC);
        assertEquals(List.of("api","subclasses","subinterfaces","subinterfaces-2","implementing-classes","implementing-classes-2","implementing-classes-3"),ids(sections));
        assertEquals("Direct known subclasses",sections.get(1).title());
        assertEquals("All known subinterfaces (201–201 of 201)",sections.get(3).title());
        assertEquals(apiBlocks(),sections.getFirst().blocks());
    }

    @Test void genericAndUnlinkedEntriesSplitOnTopLevelCommasAndKeepLinksWithTheirEntry() {
        assertEquals(List.of("ILfnProgressCallback<R>","ILfnReadCallback"),JavadocDocumentationAssembler.entries("ILfnProgressCallback<R>, ILfnReadCallback"));
        assertEquals(List.of("Map<K, V>","Plain"),JavadocDocumentationAssembler.entries("Map<K, V>, Plain"));
        var names=new ArrayList<String>();var links=new ArrayList<DocumentationPayload.Link>();
        for(int i=1;i<=250;i++) {
            if(i%7==0)names.add("Unlinked"+i);
            else if(i%5==0) { names.add("TGeneric"+i+"<R, S>");links.add(link("TGeneric"+i)); }
            else { names.add("T"+i);links.add(link("T"+i)); }
        }
        var list=para("all known implementing classes",String.join(", ",names),links);
        var sections=JavadocDocumentationAssembler.typeSections(with(list),LOC);
        assertEquals(List.of("api","implementing-classes","implementing-classes-2"),ids(sections));
        var first=sections.get(1).blocks().getFirst();var second=sections.get(2).blocks().getFirst();
        assertEquals(String.join(", ",names.subList(0,200)),first.text());assertEquals(String.join(", ",names.subList(200,250)),second.text());
        assertEquals(list.text(),first.text()+", "+second.text());
        var all=new ArrayList<>(first.links());all.addAll(second.links());assertEquals(links,all);
        for(var block:List.of(first,second)) {
            var entries=JavadocDocumentationAssembler.entries(block.text());
            for(var l:block.links())assertTrue(entries.stream().anyMatch(e->e.equals(l.label()) || e.startsWith(l.label()+"<")),l.label());
        }
    }

    @Test void unmatchableLinksKeepTheWholeListInOneUnchunkedSection() {
        var list=linked("all known implementing classes","T",250);
        var wrongOrder=new ArrayList<>(list.links());Collections.swap(wrongOrder,10,20);
        var unmatched=new ArrayList<>(list.links());unmatched.add(link("Elsewhere"));
        for(var links:List.of(wrongOrder,unmatched)) {
            var block=para(list.label(),list.text(),links);
            var sections=JavadocDocumentationAssembler.typeSections(with(block),LOC);
            assertEquals(List.of("api","implementing-classes"),ids(sections));
            assertEquals(List.of(block),sections.get(1).blocks());assertEquals("All known implementing classes",sections.get(1).title());
        }
        // A name inside a longer name does not count as a match.
        var partial=para("all known implementing classes",String.join(", ",IntStream.rangeClosed(1,250).mapToObj(i->"TLcd"+i+"Widget").toList()),
                IntStream.rangeClosed(1,250).mapToObj(i->link("TLcd"+i)).toList());
        assertEquals(List.of("api","implementing-classes"),ids(JavadocDocumentationAssembler.typeSections(with(partial),LOC)));
    }

    @Test void typeWithoutListsAndMemberRecordsKeepOneApiSection() {
        assertEquals(List.of("api"),ids(JavadocDocumentationAssembler.typeSections(apiBlocks(),LOC)));
        var member=new ExtractedMember(MemberKind.METHOD,"run","void run()","Runs.",List.of(),"",List.of(),"",Deprecation.NONE,null,null,null,null,List.of());
        var type=new ExtractedType(PATH,"","",Deprecation.NONE,List.of(member),null,List.of(),List.of(),List.of(),"public interface IWidget",List.of(),Optional.empty(),
                with(linked("all known implementing classes","T",450)));
        var page=new JavadocCatalogSource.PageResult(PATH,List.of(),List.of(),type,Optional.of("a".repeat(64)));
        var memberDoc=JavadocDocumentationAssembler.assemble(tuple("com.x.IWidget#run()","METHOD","run"),page,symbol("com.x.IWidget#run()",SymbolKind.METHOD,"run",0));
        assertEquals(List.of("api"),ids(memberDoc.payload().sections()));
        var typeDoc=JavadocDocumentationAssembler.assemble(tuple("com.x.IWidget","TYPE","IWidget"),page,symbol("com.x.IWidget",SymbolKind.TYPE,"IWidget",-1));
        assertEquals(List.of("api","implementing-classes","implementing-classes-2","implementing-classes-3"),ids(typeDoc.payload().sections()));
        assertEquals(typeDoc.record().locator(),typeDoc.payload().sections().getLast().locator());
    }

    @Test void extractorLabelsReachTheSplitFromModernJavadoc() {
        var names=IntStream.rangeClosed(1,205).mapToObj(i->"TLcdWidget"+i).toList();
        String impls=names.stream().map(n->"<code><a href='impl/"+n+".html' title='class in com.x.impl'>"+n+"</a></code>").collect(Collectors.joining(", "));
        String html="<body class='class-declaration-page'><h1 class='title'>Interface IWidget</h1><section class='class-description'>"
                +"<dl class='notes'><dt>All Known Subinterfaces:</dt><dd><code><a href='ISub.html'>ISub</a>&lt;R&gt;</code>, <code>IHidden</code></dd>"
                +"<dt>All Known Implementing Classes:</dt><dd>"+impls+"</dd></dl>"
                +"<div class='type-signature'>public interface IWidget</div><div class='block'>A widget.</div></section></body>";
        var type=new JavadocFieldExtractor().extract(Jsoup.parse(html),PATH).type();
        var sections=JavadocDocumentationAssembler.typeSections(JavadocDocumentationAssembler.scoped(type.documentationBlocks(),SDK),LOC);
        assertEquals(List.of("api","subinterfaces","implementing-classes","implementing-classes-2"),ids(sections));
        assertEquals("ISub<R>, IHidden",sections.get(1).blocks().getFirst().text());
        assertEquals(String.join(", ",names),blocks(sections,"implementing-classes").stream().map(DocumentationPayload.Block::text).collect(Collectors.joining(", ")));
        assertEquals(names,blocks(sections,"implementing-classes").stream().flatMap(b->b.links().stream()).map(DocumentationPayload.Link::label).toList());
        assertTrue(sections.getFirst().blocks().stream().noneMatch(b->b.label().startsWith("all known")));
    }

    static CatalogRecord tuple(String key,String kind,String name) { return new CatalogRecord(SDK,key,kind,"com.x.IWidget",name,PATH,""); }
    static SymbolRecord symbol(String key,SymbolKind kind,String name,int member) {
        return new SymbolRecord(key,kind,"com.x.IWidget",name,List.of(),new LookupVariants(name,"","",""),PATH,member);
    }
}
