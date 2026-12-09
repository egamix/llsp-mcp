package com.luciadmcp.knowledge.ingest.guides;

import com.luciadmcp.knowledge.domain.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Retained Markdown/HTML guide evidence for contextual analysis. No provider or original-document access. */
public final class GuideContextExtractor {
    public PreparationContext extract(String sdk, Map<String,byte[]> sources) {
        var units=new ArrayList<PreparationContext.Unit>();var issues=new ArrayList<String>();boolean html=false;
        for(var entry:new TreeMap<>(sources).entrySet()) {
            String path=entry.getKey();byte[] bytes=entry.getValue();PreparationContext.path(path);
            if(!(path.endsWith(".md") || path.endsWith(".html")))throw PreparationContext.invalid("GUIDE_SOURCE_LIMIT");
            // A guide too large to cite in one read is left out and listed, so one page does not stop the bundle.
            if(bytes.length>PreparationContext.MAX_READ_BYTES) { issues.add("GUIDE_SOURCE_LIMIT: "+path+" ("+bytes.length+" bytes) not retained");continue; }
            html|=path.endsWith(".html");
            var result=new GuideExtractor().extract(sdk,path,bytes);
            issues.addAll(result.failures());issues.addAll(result.warnings());
            units.add(new PreparationContext.Unit(PreparationContext.sourceId(sdk,path),path,ContentHashes.sourceHash(bytes),bytes.length,
                    new String(bytes,StandardCharsets.UTF_8).split("\\r?\\n",-1).length,PreparationContext.Kind.GUIDE,"",List.of(),
                    result.sections().stream().map(s->s.record().id()).toList(),PreparationContext.Membership.UNASSIGNED,"",List.of(),List.of(),PreparationContext.Descriptor.file()));
        }
        // Markdown-only bundles keep their 9.2 recipe identity; HTML articles add their extractor component.
        var recipe=new ArrayList<>(List.of("markdown/2","source-extraction-only"));if(html)recipe.add(1,"html-article/1");
        return PreparationContext.create(sdk,"converted-guides/1",ContentHashes.digest("guide-layout/1",List.of()),
                ContentHashes.digest("guide-context-recipe/1",recipe),units,issues);
    }

    /** Section locators/provenance and NOTE blocks remain separate from context/1 file descriptors. */
    public GuideSection.Result sections(ContextStore store,String sourceId,int maxBytes) {
        var context=store.context();
        var unit=context.units().stream().filter(u->u.id().equals(sourceId) && u.kind()==PreparationContext.Kind.GUIDE)
                .findFirst().orElseThrow(()->PreparationContext.invalid("FOREIGN_EVIDENCE"));
        String markdown=store.content(new PreparationContext.Evidence(unit.id(),unit.sourceHash(),1,unit.lines(),unit.descriptor()),maxBytes);
        var parsed=new GuideExtractor().extract(context.sdkVersion(),unit.path(),markdown.getBytes(StandardCharsets.UTF_8));
        return new GuideSection.Result(parsed.sections().stream().map(s->new GuideSection(s.record(),
                new DocumentationPayload(s.record().id(),unit.sourceHash(),s.payload().sections(),s.payload().contentHash()),s.mentions())).toList(),parsed.failures(),parsed.warnings());
    }
}
