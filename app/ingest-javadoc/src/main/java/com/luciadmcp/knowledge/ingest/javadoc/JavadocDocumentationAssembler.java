package com.luciadmcp.knowledge.ingest.javadoc;

import com.luciadmcp.knowledge.domain.*;
import java.util.*;

/** Deterministic semantic API content; rich owned HTML blocks are a later producer extension. */
public final class JavadocDocumentationAssembler {
    private JavadocDocumentationAssembler() {}
    public record Documented(KnowledgeRecord record, DocumentationPayload payload) {}

    public static Optional<String> anchor(JavadocCatalogSource.PageResult page, SymbolRecord symbol) {
        return symbol.memberIndex()<0?page.type().anchor():page.type().members().get(symbol.memberIndex()).anchor();
    }

    public static Documented assemble(CatalogRecord tuple,JavadocCatalogSource.PageResult page,SymbolRecord symbol) {
        String id=IdentityFields.recordId(tuple);
        var anchor=anchor(page,symbol);
        var locator=new SourceLocator(SourceLocator.Kind.SOURCE,page.relativePath(),anchor,
                symbol.memberIndex()>=0&&anchor.isEmpty()?"member anchor absent in source":"");
        var record=new KnowledgeRecord(id,tuple.sdkVersion(),KnowledgeRecord.RecordType.API,
                KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT,Optional.of(SymbolCoordinate.from(tuple)),locator,
                new KnowledgeRecord.Governance(KnowledgeRecord.Approval.APPROVED,"javadoc","local Javadoc source","source API documentation"),
                new KnowledgeRecord.Applicability("LuciadLightspeed",List.of(tuple.sdkVersion()),List.of()));
        List<DocumentationPayload.Block> blocks=new ArrayList<>();
        if(symbol.memberIndex()<0) {
            var type=page.type();if(type.documentationBlocks().stream().noneMatch(b->b.label().equals("signature")))add(blocks,"signature",type.signature());if(type.documentationBlocks().isEmpty())add(blocks,"description",type.description());else blocks.addAll(scoped(type.documentationBlocks(),tuple.sdkVersion()));
            if(type.documentationBlocks().isEmpty()) { for(var param:type.typeParameters())add(blocks,"type parameter "+param.name(),param.description());
            add(blocks,"since",type.since()); } deprecation(blocks,type.deprecation());
        } else {
            var member=page.type().members().get(symbol.memberIndex());
            if(member.documentationBlocks().stream().noneMatch(b->b.label().equals("signature")))add(blocks,"signature",member.signature());if(member.documentationBlocks().isEmpty())add(blocks,"description",member.description());else blocks.addAll(scoped(member.documentationBlocks(),tuple.sdkVersion()));
            if(member.documentationBlocks().isEmpty()) { for(var param:member.typeParameters())add(blocks,"type parameter "+param.name(),param.description());
            for(var param:member.params())add(blocks,"parameter "+param.name(),param.description());
            add(blocks,"returns",member.returns());for(var exception:member.throwsTypes())add(blocks,"throws "+exception.type(),exception.description());
            add(blocks,"since",member.since()); } deprecation(blocks,member.deprecation());
        }
        var sections=symbol.memberIndex()<0?typeSections(blocks,locator):List.of(new DocumentationPayload.Section("api","API documentation",locator,blocks));
        var payload=new DocumentationPayload(id,page.sourceHash().orElseThrow(()->new IllegalArgumentException("original source bytes unavailable")),sections,ContentHashes.contentHash(DocumentationPayload.canonicalFields(sections)));
        return new Documented(record,payload);
    }
    /** Relationship-list blocks moved out of {@code api}, in Javadoc page order: block label, section id, section title. */
    static final List<List<String>> RELATIONSHIP_LISTS=List.of(
            List.of("direct known subclasses","subclasses","Direct known subclasses"),
            List.of("all known subinterfaces","subinterfaces","All known subinterfaces"),
            List.of("all known implementing classes","implementing-classes","All known implementing classes"));
    static final int LIST_CHUNK=200;

    /**
     * A type record's sections: {@code api} first, then one section family per relationship list, chunked at
     * {@link #LIST_CHUNK} entries so a type with thousands of implementers stays fetchable section by section.
     * Every entry and link lands in exactly one section, in source order; a list whose links cannot be matched
     * to its entries stays whole in one unchunked section.
     */
    static List<DocumentationPayload.Section> typeSections(List<DocumentationPayload.Block> blocks,SourceLocator locator) {
        var labels=RELATIONSHIP_LISTS.stream().map(List::getFirst).toList();
        var sections=new ArrayList<DocumentationPayload.Section>();
        sections.add(new DocumentationPayload.Section("api","API documentation",locator,blocks.stream().filter(b->!labels.contains(b.label())).toList()));
        for(var list:RELATIONSHIP_LISTS) {
            var moved=blocks.stream().filter(b->b.label().equals(list.getFirst())).toList();
            if(moved.isEmpty())continue;
            String id=list.get(1),title=list.get(2);
            var chunks=moved.size()==1?chunks(moved.getFirst()):Optional.<List<DocumentationPayload.Block>>empty();
            if(chunks.isEmpty() || chunks.get().size()==1) { sections.add(new DocumentationPayload.Section(id,title,locator,moved));continue; }
            int total=entries(moved.getFirst().text()).size();
            for(int i=0;i<chunks.get().size();i++)
                sections.add(new DocumentationPayload.Section(i==0?id:id+"-"+(i+1),
                        String.format(Locale.ROOT,"%s (%,d–%,d of %,d)",title,i*LIST_CHUNK+1,Math.min(total,(i+1)*LIST_CHUNK),total),locator,List.of(chunks.get().get(i))));
        }
        return sections;
    }
    /** The block split into chunks of at most {@link #LIST_CHUNK} entries, or empty when its links cannot be matched to entries in order. */
    static Optional<List<DocumentationPayload.Block>> chunks(DocumentationPayload.Block block) {
        if(block.kind()!=DocumentationPayload.BlockKind.PARAGRAPH || block.table().isPresent() || !block.items().isEmpty())return Optional.empty();
        var entries=entries(block.text());
        int[] owner=new int[block.links().size()];int entry=0,from=0;
        for(int i=0;i<owner.length;i++) {
            String label=block.links().get(i).label();int at=-1;
            if(label.isEmpty())return Optional.empty();
            while(entry<entries.size() && (at=token(entries.get(entry),label,from))<0) { entry++;from=0; }
            if(at<0)return Optional.empty();
            owner[i]=entry;from=at+label.length();
        }
        var chunks=new ArrayList<DocumentationPayload.Block>();int link=0;
        for(int start=0;start<entries.size();start+=LIST_CHUNK) {
            int end=Math.min(entries.size(),start+LIST_CHUNK);var links=new ArrayList<DocumentationPayload.Link>();
            while(link<owner.length && owner[link]<end)links.add(block.links().get(link++));
            chunks.add(new DocumentationPayload.Block(block.kind(),block.label(),String.join(", ",entries.subList(start,end)),links));
        }
        return Optional.of(chunks);
    }
    /** Entries split on top-level {@code ", "}; commas inside {@code <...>} type arguments do not split. */
    static List<String> entries(String text) {
        var entries=new ArrayList<String>();int depth=0,start=0;
        for(int i=0;i<text.length();i++) {
            char c=text.charAt(i);
            if(c=='<')depth++;
            else if(c=='>' && depth>0)depth--;
            else if(c==',' && depth==0 && i+1<text.length() && text.charAt(i+1)==' ') { entries.add(text.substring(start,i));start=i+2;i++; }
        }
        entries.add(text.substring(start));return entries;
    }
    /** Index of {@code label} in {@code entry} at or after {@code from} as a whole name (not part of a longer name), or -1. */
    private static int token(String entry,String label,int from) {
        for(int at=entry.indexOf(label,from);at>=0;at=entry.indexOf(label,at+1)) {
            int end=at+label.length();
            if((at==0 || !nameChar(entry.charAt(at-1))) && (end==entry.length() || !nameChar(entry.charAt(end))))return at;
        }
        return -1;
    }
    private static boolean nameChar(char c) { return Character.isJavaIdentifierPart(c) || c=='.'; }
    static List<DocumentationPayload.Block> scoped(List<DocumentationPayload.Block> blocks,String sdk) {
        return blocks.stream().map(b->new DocumentationPayload.Block(b.kind(),b.label(),b.text(),b.links().stream().map(l->new DocumentationPayload.Link(l.label(),l.originalTarget(),sdk,l.locator())).toList(),b.table(),b.items(),b.ordered(),b.picture())).toList();
    }
    public static Documented assembleNarrative(String sdk,JavadocCatalogSource.NarrativePage page) {
        var kind=KnowledgeRecord.NarrativeKind.valueOf(page.kind().name());
        String id=KnowledgeRecord.narrativeId(sdk,page.relativePath(),kind.name());
        var locator=new SourceLocator(SourceLocator.Kind.SOURCE,page.relativePath(),page.anchor(),"");
        var record=new KnowledgeRecord(id,sdk,KnowledgeRecord.RecordType.NARRATIVE,KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT,Optional.empty(),locator,new KnowledgeRecord.Governance(KnowledgeRecord.Approval.APPROVED,"javadoc","local Javadoc source","source narrative documentation"),new KnowledgeRecord.Applicability("LuciadLightspeed",List.of(sdk),List.of()),Optional.of(kind));
        var sections=List.of(new DocumentationPayload.Section("narrative",kind==KnowledgeRecord.NarrativeKind.PACKAGE?"Package documentation":"Overview documentation",locator,scoped(page.blocks(),sdk)));
        return new Documented(record,new DocumentationPayload(id,page.sourceHash().orElseThrow(),sections,ContentHashes.contentHash(DocumentationPayload.canonicalFields(sections))));
    }
    private static void add(List<DocumentationPayload.Block> blocks,String label,String text) {
        if(!text.isEmpty() || label.startsWith("parameter ") || label.startsWith("type parameter ") || label.startsWith("throws "))blocks.add(new DocumentationPayload.Block(label.equals("signature")?DocumentationPayload.BlockKind.CODE:DocumentationPayload.BlockKind.PARAGRAPH,label,text,List.of()));
    }
    private static void deprecation(List<DocumentationPayload.Block> blocks,Deprecation deprecation) {
        if(deprecation.present() && blocks.stream().noneMatch(b->b.label().equals("deprecated")))blocks.add(new DocumentationPayload.Block(DocumentationPayload.BlockKind.NOTE,"deprecated",deprecation.comment(),List.of()));
    }
}
