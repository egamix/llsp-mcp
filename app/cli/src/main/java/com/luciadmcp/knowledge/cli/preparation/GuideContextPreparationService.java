package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.ingest.examples.ContextPreparationService;
import com.luciadmcp.knowledge.ingest.examples.SampleContextExtractor;
import com.luciadmcp.knowledge.ingest.guides.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Bounded offline guide retention for contextual analysis (Story 9.2/3.9). Allowlisted converted Markdown
 * decks and HTML articles become one UNASSIGNED {@code GUIDE} unit per file; extraction does not claim
 * contextual enrichment completion. With samples, both inputs share one bundle so a claim can cite both.
 */
public final class GuideContextPreparationService {
    /** Combined-bundle recipe component; guide-only and sample-only bundles keep their own recipes. */
    public static final String COMBINED_RECIPE_DOMAIN="context-recipe-combined/1";

    public ContextSnapshotStore prepare(Path guides,String sdk,Path output) {
        Path root=real(guides);var sources=read(root);
        var context=new GuideContextExtractor().extract(sdk,sources);
        return (ContextSnapshotStore)ContextSnapshotStore.writer(output,root).write(context,blobs(sources));
    }

    /** Samples keep their unchanged grouping; guide units are added beside them in the same bundle. */
    public ContextSnapshotStore prepare(Path samples,SampleContextExtractor.Layout layout,Path guides,String sdk,Path output) {
        Path root=real(guides);
        if(ContextSnapshotStore.canonical(output).startsWith(ContextSnapshotStore.canonical(root)))throw PreparationContext.invalid("OUTPUT_INSIDE_INPUT");
        var sources=read(root);var guideContext=new GuideContextExtractor().extract(sdk,sources);var guideBlobs=blobs(sources);
        var sampleWriter=ContextSnapshotStore.writer(output,samples);
        return (ContextSnapshotStore)new ContextPreparationService().prepare(samples,sdk,layout,(sampleContext,sampleBlobs)->{
            var paths=new HashSet<String>();sampleContext.units().forEach(u->paths.add(u.path()));
            for(var u:guideContext.units())if(!paths.add(u.path()))throw PreparationContext.invalid("GUIDE_PATH_COLLISION");
            var units=new ArrayList<>(sampleContext.units());units.addAll(guideContext.units());
            var issues=new ArrayList<>(sampleContext.issues());issues.addAll(guideContext.issues());
            var merged=PreparationContext.create(sdk,sampleContext.profile()+"+"+guideContext.profile(),sampleContext.layoutDigest(),
                    ContentHashes.digest(COMBINED_RECIPE_DOMAIN,List.of(sampleContext.recipeDigest(),guideContext.recipeDigest())),units,issues);
            var all=new TreeMap<String,byte[]>(sampleBlobs);all.putAll(guideBlobs);
            return sampleWriter.write(merged,all);
        });
    }

    private static Path real(Path guides) {
        try { return guides.toRealPath(); }catch(IOException e) { throw new UncheckedIOException("GUIDE_PREPARATION_UNAVAILABLE",e); }
    }

    private static TreeMap<String,byte[]> read(Path root) {
        try {
            var sources=new TreeMap<String,byte[]>();long total=0;
            var allowlist=GuideAllowlist.parse(SourceAdmission.read(root.resolve(GuideAllowlist.FILE)));
            for(Path file:SourceAdmission.enumerateContained(root)) {
                String path=SourceAdmission.relative(root,file);
                if(!(path.endsWith(".md") || path.endsWith(".html")) || !allowlist.matches(path))continue;
                if(sources.size()>=PreparationContext.MAX_UNITS)throw PreparationContext.invalid("UNIT_LIMIT");
                byte[] bytes=SourceAdmission.read(file);total+=bytes.length;
                if(total>ContextPreparationService.MAX_SOURCE_BYTES)throw PreparationContext.invalid("SOURCE_BYTES_LIMIT");sources.put(path,bytes);
            }
            return sources;
        }catch(IOException e) { throw new UncheckedIOException("GUIDE_PREPARATION_UNAVAILABLE",e); }
    }

    private static TreeMap<String,byte[]> blobs(Map<String,byte[]> sources) {
        var blobs=new TreeMap<String,byte[]>();
        sources.values().stream().filter(b->b.length<=PreparationContext.MAX_READ_BYTES).forEach(b->blobs.put(ContentHashes.sourceHash(b),b));
        return blobs;
    }
}
