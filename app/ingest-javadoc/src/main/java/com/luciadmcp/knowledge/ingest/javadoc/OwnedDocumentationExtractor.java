package com.luciadmcp.knowledge.ingest.javadoc;

import org.jsoup.select.Evaluator;
import org.jsoup.select.QueryParser;
import com.luciadmcp.knowledge.domain.*;
import org.jsoup.nodes.*;
import java.util.*;

/** Offline, owner-scoped extraction. Unsupported DTO shapes retain HTML evidence and a partial issue. */
final class OwnedDocumentationExtractor {
    private static final Evaluator PROSE_BLOCK = QueryParser.parse(".block");
    private static final Evaluator MEMBER_OWNER = QueryParser.parse("section.detail,li.blockList,li.blockListLast");
    private static final Evaluator DETAIL_SECTION = QueryParser.parse("section.detail");
    private static final Evaluator FOREIGN = QueryParser.parse("section.detail, nav, .summary, .details, .member-summary, .memberSummary, .overviewSummary, .deprecated-label, .deprecatedLabel, .deprecation-comment, .deprecationComment, header, footer, script, style");
    private static final Evaluator BLOCK_LIST_ITEM = QueryParser.parse("li.blockList, li.blockListLast");
    private static final Evaluator HEADING = QueryParser.parse("h1,h2,h3,h4,h5,h6");
    private static final Evaluator DEPRECATION_BLOCK = QueryParser.parse(".deprecation-block,.deprecationBlock");
    private static final Evaluator DEPRECATED_LABEL = QueryParser.parse(".deprecated-label,.deprecatedLabel");
    private static final Evaluator DEPRECATION_COMMENT = QueryParser.parse(".deprecation-comment,.deprecationComment");
    private static final Evaluator RICH = QueryParser.parse("img,svg,iframe,video,audio,canvas,object,input,button,select,textarea,math");
    private static final Evaluator BUTTON = QueryParser.parse("button");
    private static final Evaluator IMG = QueryParser.parse("img");
    private static final Evaluator ROW = QueryParser.parse("tr,li,dd");
    private static final Evaluator LINKED_TERM = QueryParser.parse("dt a[href]");
    private static final Evaluator TAG_LABEL = QueryParser.parse("dt > .simpleTagLabel,dt > .paramLabel,dt > .returnLabel,dt > .throwsLabel,dt > .seeLabel");
    private static final Evaluator CODE = QueryParser.parse("code");
    private static final Evaluator TABLE_ROW = QueryParser.parse("tr");
    private static final Evaluator CAPTION = QueryParser.parse("caption");
    private static final Evaluator SPANNED = QueryParser.parse("[rowspan],[colspan],[scope=row],[scope=rowgroup],table table");
    private static final Evaluator RICH_CELL = QueryParser.parse("p,pre,ul,ol,dl,table,img,svg,br,input,button,select,textarea,math,video,audio,canvas,object,iframe");
    private static final Evaluator RICH_ITEM = QueryParser.parse("ul,ol,table,pre,br,img,svg,input,button,select,textarea,math,video,audio,canvas,object,iframe");
    private static final Evaluator LISTS = QueryParser.parse("ul,ol");
    private static final Evaluator LINK = QueryParser.parse("a[href]");
    private static final Evaluator SIGNATURE = QueryParser.parse(".type-signature,.typeSignature,.member-signature,.memberSignature");
    private static final Evaluator CODE_SIGNATURE = QueryParser.parse("pre:not(.block pre)");
    private final String path;
    private final List<String> issues;
    private final List<DocumentationPayload.Block> blocks=new ArrayList<>();
    private int visited;
    private long bytes;
    private boolean apiOwner=true;
    private Element signature;
    private Element generatedMemberHeading;
    private PictureRule pictures;
    private PictureTally tally;
    private OwnedDocumentationExtractor(String path,List<String> issues) { this.path=path;this.issues=issues; }
    private OwnedDocumentationExtractor(String path,List<String> issues,PictureFiles files,PictureTally tally) {
        this(path,issues);
        if(files!=PictureFiles.NONE) { this.pictures=new PictureRule(files,path);this.tally=tally; }
    }
    static List<DocumentationPayload.Block> extract(Element owner,String path,List<String> issues) { return extract(owner,path,issues,PictureFiles.NONE,new PictureTally()); }
    /** With picture files, each {@code <img>} in the owned content becomes a picture block when {@link PictureRule} keeps it. */
    static List<DocumentationPayload.Block> extract(Element owner,String path,List<String> issues,PictureFiles files,PictureTally tally) {
        if(owner==null)return List.of();
        var parser=new OwnedDocumentationExtractor(path,issues,files,tally);
        Element signature=JavadocFieldExtractor.firstOwned(owner,SIGNATURE);
        if(signature==null)signature=JavadocFieldExtractor.firstOwned(owner,CODE_SIGNATURE);
        if(signature!=null && signature.closest(PROSE_BLOCK)==null) {
            parser.signature=signature;
            if(owner.is(MEMBER_OWNER)) {
                for(Element child:owner.children()) {
                    if(child==signature || child.getAllElements().contains(signature))break;
                    if(parser.generatedMemberHeading==null && child.tagName().equals(owner.is(DETAIL_SECTION)?"h3":"h4"))parser.generatedMemberHeading=child;
                }
            }
            parser.add(new DocumentationPayload.Block(DocumentationPayload.BlockKind.CODE,"signature",signature.tagName().equals("pre")?signature.wholeText():signature.text(),parser.links(signature)));
        }
        parser.walk(owner,owner,"description",0);
        return List.copyOf(parser.blocks);
    }
    static List<DocumentationPayload.Block> narrative(Element owner,String path,List<String> issues) { return narrative(owner,path,issues,PictureFiles.NONE,new PictureTally()); }
    static List<DocumentationPayload.Block> narrative(Element owner,String path,List<String> issues,PictureFiles files,PictureTally tally) {
        var parser=new OwnedDocumentationExtractor(path,issues,files,tally);parser.apiOwner=false;parser.walk(owner,owner,"description",0);return List.copyOf(parser.blocks);
    }
    private void guard(int depth) {
        if(depth>32 || ++visited>65536)throw new IllegalArgumentException("PAYLOAD_TOO_LARGE: owned documentation "+path);
    }
    private void add(DocumentationPayload.Block block) {
        bytes+=block.text().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
        if(blocks.size()>=DocumentationPayload.MAX_BLOCKS || bytes>DocumentationPayload.MAX_BYTES)throw new IllegalArgumentException("PAYLOAD_TOO_LARGE: "+path);
        blocks.add(block);
    }
    private boolean foreign(Element el,Element owner) {
        return el!=owner && (el.is(FOREIGN) || el.is(BLOCK_LIST_ITEM) && el.children().stream().anyMatch(c->c.tagName().equals("h4")));
    }
    private void walk(Element el,Element owner,String label,int depth) {
        guard(depth);if(foreign(el,owner))return;
        if(el==signature)return;
        if(el!=owner && el.is(HEADING)) {
            boolean memberHeading=el==generatedMemberHeading;
            if(!memberHeading)unsupported(el,"authored heading "+el.tagName());
            return;
        }
        if(el!=owner && (el.is(DEPRECATION_BLOCK) || el.hasClass("block") && el.selectFirst(DEPRECATED_LABEL)!=null)) {
            Element value=el.clone();value.select(DEPRECATED_LABEL).remove();
            for(Element comment:value.select(DEPRECATION_COMMENT))comment.removeAttr("class");
            walk(value,value,"deprecated",depth+1);return;
        }
        if(el.tagName().equals("dl")) { notes(el,owner,depth);return; }
        if(el.tagName().equals("pre")) { add(new DocumentationPayload.Block(DocumentationPayload.BlockKind.CODE,label,el.wholeText(),links(el)));picturesIn(el);return; }
        if(el.tagName().equals("table")) { table(el,label,depth);return; }
        if((el.tagName().equals("ul") || el.tagName().equals("ol")) && !el.hasClass("blockList") && !el.hasClass("blockListLast") && !el.hasClass("member-list")) { list(el,label);return; }
        if(pictures!=null && el.tagName().equals("img")) { picture(el);return; }
        if(el.is(RICH)) { unsupported(el,"rich element "+el.tagName());return; }
        // Flush adjacent inline nodes as a paragraph, splitting at structural children in source order.
        Element inline=new Element("span");
        for(Node node:el.childNodes()) {
            guard(depth+1);
            if(node instanceof Element child && (child.isBlock() || child.is(RICH) || child.selectFirst(RICH)!=null)) {
                flush(inline,label);walk(child,owner,label,depth+1);
            } else if(node instanceof Element child && (foreign(child,owner))) {
                flush(inline,label);
            } else inline.appendChild(node.clone());
        }
        flush(inline,label);
    }
    /** A kept picture becomes a picture block (text: its alt text); an icon is dropped; a missing file keeps its HTML as evidence. */
    private void picture(Element img) {
        var resolved=decide(img);
        if(resolved.verdict()==PictureRule.Verdict.UNRESOLVED)unsupported(img,"picture not found "+img.attr("src"));
    }
    /**
     * Pictures inside content kept only as HTML evidence (a table with picture cells, a list, an author definition
     * list) or as code: each kept one follows as a picture block. Its text is the alt text, else the text of its
     * table row, list item or definition. A missing file is already in the evidence.
     */
    private void picturesIn(Element el) {
        if(pictures==null || el.is(BUTTON))return;
        for(Element img:el.select(IMG))decide(img);
    }
    private PictureRule.Resolved decide(Element img) {
        var resolved=pictures.resolve(img.attr("src"),img.attr("alt"));
        tally.decided(resolved.verdict());
        resolved.picture().ifPresent(p->{
            Element row=img.closest(ROW);
            add(DocumentationPayload.Block.picture(PictureRule.LABEL,pictures.text(p.alt().isEmpty() && row!=null?row.text().strip():p.alt(),p),p));
        });
        return resolved;
    }
    private void flush(Element inline,String label) {
        String text=inline.text();
        if(!text.isBlank())add(new DocumentationPayload.Block(noteLabel(label)?DocumentationPayload.BlockKind.NOTE:DocumentationPayload.BlockKind.PARAGRAPH,label,text,links(inline)));
        inline.empty();
    }
    private static boolean noteLabel(String label) { return Set.of("API Note","Implementation Note","Implementation Requirements","deprecated").contains(label); }
    private boolean generatedNotes(Element dl) {
        if(dl.selectFirst(LINKED_TERM)!=null)return false;
        boolean hasDefinition=false;
        for(Element child:dl.children()) {
            if(child.tagName().equals("dt")) { if(!hasDefinition && child!=dl.children().first())return false;hasDefinition=false; }
            else if(child.tagName().equals("dd")) { if(child==dl.children().first())return false;hasDefinition=true; }
            else return false;
        }
        if(!hasDefinition)return false;
        if(dl.hasClass("notes"))return true;
        // Legacy API notes have known tag labels; narrative prose requires the doclet's label markup.
        if(!apiOwner && dl.selectFirst(TAG_LABEL) == null)return false;
        var labels=dl.children().stream().filter(el->el.tagName().equals("dt")).toList();
        return !labels.isEmpty() && labels.stream().allMatch(el->Set.of("parameters","type parameters","returns","throws","exceptions","since","author","version","serial","serial data","serial field","see also","overrides","specified by","api note","implementation note","implementation requirements").contains(el.text().replaceFirst(":\\s*$","").trim().toLowerCase(Locale.ROOT)));
    }
    private void notes(Element dl,Element owner,int depth) {
        // An author definition list is richer than our DTO; retain explicit evidence.
        if(dl.closest(PROSE_BLOCK)!=null || !generatedNotes(dl)) { unsupported(dl,"definition list");return; }
        String label=null;
        for(Element child:dl.children()) {
            if(child.tagName().equals("dt"))label=child.text().replaceFirst(":\\s*$","").trim();
            else if(child.tagName().equals("dd") && label!=null) {
                String normalized=label.toLowerCase(Locale.ROOT);
                String stored=switch(normalized) { case "api note"->"API Note";case "implementation note"->"Implementation Note";case "implementation requirements"->"Implementation Requirements";default->normalized; };
                Element value=child.clone();List<DocumentationPayload.Link> prefixLinks=List.of();
                if(Set.of("parameters","type parameters","throws","exceptions").contains(normalized)) {
                    Element name=value.selectFirst(CODE);
                    if(name==null) { unsupported(child,"unnamed "+label);continue; }
                    stored=(normalized.equals("parameters")?"parameter ":normalized.equals("type parameters")?"type parameter ":"throws ")+name.text();
                    prefixLinks=links(name);name.remove();
                    if(!value.childNodes().isEmpty() && value.childNode(0) instanceof TextNode text)text.text(text.getWholeText().replaceFirst("^\\s*-\\s*",""));
                }
                int before=blocks.size();walk(value,value,stored,depth+1);
                if(!prefixLinks.isEmpty() && blocks.size()>before) {
                    var first=blocks.get(before);var all=new ArrayList<>(prefixLinks);all.addAll(first.links());
                    blocks.set(before,new DocumentationPayload.Block(first.kind(),first.label(),first.text(),all,first.table(),first.items(),first.ordered(),first.picture()));
                }
                if(before==blocks.size())add(new DocumentationPayload.Block(noteLabel(stored)?DocumentationPayload.BlockKind.NOTE:DocumentationPayload.BlockKind.PARAGRAPH,stored,"",prefixLinks));
            } else if(!child.tagName().equals("dt"))unsupported(child,"ambiguous note ownership");
        }
    }
    private void table(Element el,String label,int depth) {
        // Admit every descendant before selector/text traversal, including inline-only cells.
        Node node=el;int relativeDepth=0;
        while(true) {
            guard(depth+relativeDepth);
            if(node.firstChild()!=null) { node=node.firstChild();relativeDepth++;continue; }
            while(node!=el && node.nextSibling()==null) { node=node.parent();relativeDepth--; }
            if(node==el)break;
            node=node.nextSibling();
        }
        var rows=el.select(TABLE_ROW);
        boolean unsupported=el.selectFirst(CAPTION)!=null || rows.isEmpty() || !el.select(SPANNED).isEmpty();
        List<String> headers=new ArrayList<>();List<List<String>> values=new ArrayList<>();
        for(int i=0;i<rows.size();i++) {
            guard(depth+1);
            var cells=rows.get(i).children();List<String> row=new ArrayList<>();
            if(cells.isEmpty())unsupported=true;
            for(Element cell:cells) {
                guard(depth+2);
                if(!cell.tagName().equals(i==0?"th":"td") || !cell.select(RICH_CELL).isEmpty())unsupported=true;
                row.add(cell.text());
            }
            if(i==0)headers=row;else { if(row.size()!=headers.size())unsupported=true;values.add(row); }
        }
        if(unsupported) { unsupported(el,"table spans, row headers, ragged rows or rich cells");return; }
        add(new DocumentationPayload.Block(DocumentationPayload.BlockKind.TABLE,label,"",links(el),Optional.of(new DocumentationPayload.Table(headers,values)),List.of(),false));
    }
    private void list(Element el,String label) {
        try {
            var items=items(el,el.tagName(),0);
            add(new DocumentationPayload.Block(DocumentationPayload.BlockKind.LIST,label,"",links(el),Optional.empty(),items,el.tagName().equals("ol")));
        } catch(UnsupportedOperationException e) { unsupported(el,e.getMessage()); }
    }
    private List<DocumentationPayload.ListItem> items(Element list,String order,int depth) {
        guard(depth);if(!list.tagName().equals(order) || list.hasAttr("start") || list.hasAttr("reversed") || list.hasAttr("type"))throw new UnsupportedOperationException("mixed-order or attributed nested list");
        var result=new ArrayList<DocumentationPayload.ListItem>();
        for(Element li:list.children()) {
            guard(depth+1);if(!li.tagName().equals("li") || li.hasAttr("value"))throw new UnsupportedOperationException("rich list child");
            Element prose=li.clone();var children=new ArrayList<DocumentationPayload.ListItem>();boolean nested=false;
            for(Element child:li.children()) {
                if(child.tagName().equals("ul")||child.tagName().equals("ol")) { if(nested)throw new UnsupportedOperationException("multiple nested lists");nested=true;children.addAll(items(child,order,depth+1)); }
                else if(nested || child.isBlock() || !child.select(RICH_ITEM).isEmpty())throw new UnsupportedOperationException("rich list item or text after nested list");
            }
            for(Node child:li.childNodes())if(nested && child instanceof TextNode text && !text.isBlank() && child.siblingIndex()>li.children().stream().filter(c->c.is(LISTS)).findFirst().orElseThrow().siblingIndex())throw new UnsupportedOperationException("text after nested list");
            prose.select(LISTS).remove();result.add(new DocumentationPayload.ListItem(prose.text(),children));
        }
        return List.copyOf(result);
    }
    private void unsupported(Element el,String reason) {
        issues.add(path+": PARTIAL_UNSUPPORTED: "+reason+" at "+el.tagName()+(el.id().isEmpty()?"":"#"+el.id()));
        add(new DocumentationPayload.Block(DocumentationPayload.BlockKind.CODE,"unsupported HTML",el.outerHtml(),links(el)));
        if(!el.is(IMG))picturesIn(el);
    }
    private List<DocumentationPayload.Link> links(Element el) {
        var result=new ArrayList<DocumentationPayload.Link>();
        for(Element a:el.select(LINK)) {
            guard(0);String href=a.attr("href");var ref=JavadocFieldExtractor.makeRef(a.text(),href,path);SourceLocator locator;
            try {
                locator=switch(ref.locatorKind()) {
                    case LOCAL -> new SourceLocator(SourceLocator.Kind.SOURCE,ref.relativePath(),Optional.ofNullable(ref.anchor().isEmpty()?null:ref.anchor()),"");
                    case EXTERNAL -> new SourceLocator(SourceLocator.Kind.EXTERNAL,href,Optional.empty(),"external href; not fetched");
                    case ROOT_ESCAPE -> new SourceLocator(SourceLocator.Kind.ABSENT,"",Optional.empty(),"href escapes source root");
                    case NONE -> new SourceLocator(SourceLocator.Kind.ABSENT,"",Optional.empty(),"empty href");
                };
            } catch(IllegalArgumentException e) { locator=new SourceLocator(SourceLocator.Kind.ABSENT,"",Optional.empty(),"unsupported local href"); }
            result.add(new DocumentationPayload.Link(a.text(),href,"",locator));
        }
        return List.copyOf(result);
    }
}
