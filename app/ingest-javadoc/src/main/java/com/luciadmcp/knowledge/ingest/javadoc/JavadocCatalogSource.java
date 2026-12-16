package com.luciadmcp.knowledge.ingest.javadoc;

import org.jsoup.select.Evaluator;
import org.jsoup.select.QueryParser;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The pass-one catalog entry point for {@code ingest.javadoc} (Story 2.4): discover and classify a
 * Javadoc tree (2.1), extract each type page's fields (2.2), and mint canonical-symbol records (2.3),
 * returning only {@code ingest.javadoc}/{@code domain} types.
 *
 * <p>This facade exists so a jsoup-free caller (the {@code cli} CATALOG stage) can run the whole
 * discover&rarr;extract&rarr;mint chain without touching a JSoup type. Parsing stays entirely inside
 * this module (AD-1): {@link JavadocFieldExtractor}'s {@code Document} overload never crosses the
 * module boundary. Pure library — reads local bytes only, opens no socket (AD-9), writes nothing, and
 * makes no failure-policy decision (that is the caller's, per AD-1).
 */
public final class JavadocCatalogSource {
    private static final Evaluator IMG = QueryParser.parse("img");
    private static final Evaluator DESCRIPTION = QueryParser.parse("div.description");
    private static final Evaluator HEADER_BLOCK = QueryParser.parse("main > .header > .block, .contentContainer > .block");
    private static final Evaluator PACKAGE_DESCRIPTION = QueryParser.parse("section.package-description, .packageDescription, #package-description, [id='package.description']");
    private static final Evaluator OVERVIEW_DESCRIPTION = QueryParser.parse("section.overview-description, .overview-description, #overview-description, [id='overview.description'], .overviewDescription");

    private final JavadocDiscovery discovery = new JavadocDiscovery();
    private final CanonicalSymbolMinter minter = new CanonicalSymbolMinter();

    /**
     * Runs discovery, extraction, and minting over every member-bearing ({@link PageType#TYPE}) page
     * under {@code javadocRoot}, in the deterministic relative-path order discovery produces.
     *
     * @param javadocRoot the Javadoc tree root
     * @return per-page minted records plus issues, and the discovery-level warnings
     */
    public Result ingest(Path javadocRoot) { return ingest(javadocRoot, com.luciadmcp.knowledge.domain.PictureFiles.NONE); }

    /** As {@link #ingest(Path)}, keeping the pictures {@code pictureFiles} reads under the Javadoc root. */
    public Result ingest(Path javadocRoot, com.luciadmcp.knowledge.domain.PictureFiles pictureFiles) {
        DiscoveryResult discovered = discovery.classify(javadocRoot);
        var pictures = new com.luciadmcp.knowledge.domain.PictureTally();
        List<PageResult> pages = tallied(discovered.memberPages(), pictures,
                (page, tally) -> typePage(javadocRoot, page, pictureFiles, tally));
        List<NarrativePage> narratives = tallied(discovered.narrativePages(), pictures,
                (page, tally) -> narrative(javadocRoot, page, pictureFiles, tally));
        return new Result(discovered.warnings(), pages,narratives,discovered.pages(),pictures.counts());
    }

    /** Reads the pages in parallel, each with its own picture tally, and keeps their order. */
    private static <R> List<R> tallied(List<ClassifiedPage> pages, com.luciadmcp.knowledge.domain.PictureTally total,
            java.util.function.BiFunction<ClassifiedPage, com.luciadmcp.knowledge.domain.PictureTally, R> read) {
        record Read<R>(R result, com.luciadmcp.knowledge.domain.PictureTally pictures) {}
        List<Read<R>> reads = PageWorkers.map(pages, page -> {
            var tally = new com.luciadmcp.knowledge.domain.PictureTally();
            return new Read<>(read.apply(page, tally), tally);
        });
        for (Read<R> each : reads) total.add(each.pictures());
        return reads.stream().map(Read::result).toList();
    }

    private PageResult typePage(Path root, ClassifiedPage page, com.luciadmcp.knowledge.domain.PictureFiles pictureFiles,
            com.luciadmcp.knowledge.domain.PictureTally pictures) {
        String relativePath = page.relativePath();
        ExtractionResult extracted = new JavadocFieldExtractor(pictureFiles, pictures).extract(root.resolve(relativePath), relativePath);
        SymbolMintResult minted = minter.mint(extracted.type());

        List<String> issues = new ArrayList<>(extracted.issues());
        issues.addAll(minted.issues());
        return new PageResult(relativePath, minted.records(), issues, extracted.type(), extracted.sourceHash());
    }

    public record NarrativePage(String relativePath,PageType kind,List<com.luciadmcp.knowledge.domain.DocumentationPayload.Block> blocks,java.util.Optional<String> anchor,java.util.Optional<String> sourceHash,List<String> issues) {
        public NarrativePage { blocks=List.copyOf(blocks);issues=List.copyOf(issues); }
    }
    private NarrativePage narrative(Path root,ClassifiedPage page,com.luciadmcp.knowledge.domain.PictureFiles pictureFiles,com.luciadmcp.knowledge.domain.PictureTally pictures) {
        List<String> issues=new ArrayList<>();String path=page.relativePath();
        try {
            byte[] bytes=com.luciadmcp.knowledge.domain.SourceAdmission.read(root.resolve(path));
            var doc=org.jsoup.Jsoup.parse(new java.io.ByteArrayInputStream(bytes),null,"");
            if(pictureFiles!=com.luciadmcp.knowledge.domain.PictureFiles.NONE)pictures.found(doc.select(IMG).size());
            Evaluator selector=page.type()==PageType.PACKAGE?PACKAGE_DESCRIPTION:OVERVIEW_DESCRIPTION;
            var owners=doc.select(selector);
            var markers=new org.jsoup.select.Elements(owners.stream().filter(el->el.tagName().equals("a") && el.text().isBlank() && el.children().isEmpty()).toList());
            owners=new org.jsoup.select.Elements(owners.stream().filter(el->!markers.contains(el)).toList());
            // Legacy descriptions are wrapped separately from summary tables and navigation.
            if(owners.isEmpty())owners=doc.select(DESCRIPTION);
            // Doclet root overviews commonly use a single header block as the overview prose.
            if(owners.isEmpty() && page.type()==PageType.OVERVIEW)owners=doc.select(HEADER_BLOCK);
            var aliases=owners;
            owners=new org.jsoup.select.Elements(aliases.stream().filter(el->el.parents().stream().noneMatch(aliases::contains)).toList());
            if(owners.size()!=1) {
                issues.add(path+": PARTIAL_UNSUPPORTED: "+(owners.isEmpty()?"no known narrative ownership wrapper":"ambiguous narrative ownership wrappers"));
                return new NarrativePage(path,page.type(),List.of(),java.util.Optional.empty(),java.util.Optional.of(com.luciadmcp.knowledge.domain.ContentHashes.sourceHash(bytes)),issues);
            }
            var owner=owners.first();var blocks=OwnedDocumentationExtractor.narrative(owner,path,issues,pictureFiles,pictures);
            if(blocks.isEmpty())issues.add(path+": PARTIAL_UNSUPPORTED: empty narrative content");
            var anchor=JavadocFieldExtractor.actualAnchor(owner);
            if(anchor.isEmpty())for(var alias:aliases)if(alias==owner || alias.parents().contains(owner)) {
                anchor=JavadocFieldExtractor.actualAnchor(alias);if(anchor.isPresent())break;
            }
            if(anchor.isEmpty() && markers.contains(owner.previousElementSibling()))anchor=JavadocFieldExtractor.actualAnchor(owner.previousElementSibling());
            return new NarrativePage(path,page.type(),blocks,anchor,java.util.Optional.of(com.luciadmcp.knowledge.domain.ContentHashes.sourceHash(bytes)),issues);
        } catch(java.io.IOException | RuntimeException e) {
            issues.add(path+": narrative extraction failed: "+e.getMessage());
            return new NarrativePage(path,page.type(),List.of(),java.util.Optional.empty(),java.util.Optional.empty(),issues);
        }
    }

    /**
     * The minted records and non-fatal issues for one type page.
     *
     * <p>Story 2.5 additionally exposes the page's {@link ExtractedType}, so pass two (the {@code cli}
     * RELATIONSHIPS stage) can read the type's relationship-source references (superclass / interfaces /
     * see-also and each member's return/field type, overrides, specified-by, see-also) without touching
     * a JSoup type (AD-1). The minted {@link #records} supply the source-element canonical keys; the
     * {@code type}'s members line up with the member records by {@link SymbolRecord#memberIndex()}.
     *
     * @param relativePath the page's {@code /}-separated path relative to the Javadoc root
     * @param records      the minted canonical-symbol records (type first, then members)
     * @param issues       extraction + minting issues, each carrying the page's relative path (AD-4)
     * @param type         the extracted type, carrying the relationship-source references for pass two
     */
    public record PageResult(
            String relativePath, List<SymbolRecord> records, List<String> issues, ExtractedType type, java.util.Optional<String> sourceHash) {

        public PageResult {
            if (relativePath == null || relativePath.isBlank()) {
                throw new IllegalArgumentException("relativePath must not be blank");
            }
            records = records == null ? List.of() : List.copyOf(records);
            issues = issues == null ? List.of() : List.copyOf(issues);
        }
    }

    /**
     * The whole-tree pass-one result.
     *
     * @param discoveryWarnings non-fatal discovery/classification warnings (AD-4)
     * @param pages             per-type-page minted records and issues, in discovery order
     */
    public record Result(List<String> discoveryWarnings, List<PageResult> pages,List<NarrativePage> narratives,List<ClassifiedPage> inventory,
            com.luciadmcp.knowledge.domain.PictureTally.Counts pictures) {
        public Result(List<String> warnings,List<PageResult> pages,List<NarrativePage> narratives,List<ClassifiedPage> inventory) { this(warnings,pages,narratives,inventory,new com.luciadmcp.knowledge.domain.PictureTally().counts()); }
        public Result(List<String> warnings,List<PageResult> pages,List<NarrativePage> narratives) { this(warnings,pages,narratives,List.of()); }
        public Result(List<String> discoveryWarnings,List<PageResult> pages) { this(discoveryWarnings,pages,List.of(),List.of()); }

        public Result {
            inventory=List.copyOf(inventory);
            narratives=List.copyOf(narratives);
            discoveryWarnings = discoveryWarnings == null ? List.of() : List.copyOf(discoveryWarnings);
            pages = pages == null ? List.of() : List.copyOf(pages);
        }
    }
}
