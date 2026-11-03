package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.ingest.examples.ContextPreparationService;
import com.luciadmcp.knowledge.ingest.guides.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Bounded offline handoff to 3.9; extraction does not claim contextual enrichment completion. */
public final class GuideContextPreparationService {
    public ContextSnapshotStore prepare(Path guides,String sdk,Path output) {
        try {
            Path root=guides.toRealPath();var sources=new TreeMap<String,byte[]>();long total=0;
            var allowlist=GuideAllowlist.parse(SourceAdmission.read(root.resolve(GuideAllowlist.FILE)));
            for(Path file:SourceAdmission.enumerateContained(root)) {
                String path=SourceAdmission.relative(root,file);
                if(!path.endsWith(".md") || !allowlist.matches(path))continue;
                if(sources.size()>=PreparationContext.MAX_UNITS)throw PreparationContext.invalid("UNIT_LIMIT");
                byte[] bytes=SourceAdmission.read(file);total+=bytes.length;
                if(total>ContextPreparationService.MAX_SOURCE_BYTES)throw PreparationContext.invalid("SOURCE_BYTES_LIMIT");sources.put(path,bytes);
            }
            var context=new GuideContextExtractor().extract(sdk,sources);
            var blobs=new TreeMap<String,byte[]>();sources.values().forEach(b->blobs.put(ContentHashes.sourceHash(b),b));
            return (ContextSnapshotStore)ContextSnapshotStore.writer(output,root).write(context,blobs);
        }catch(IOException e) { throw new UncheckedIOException("GUIDE_PREPARATION_UNAVAILABLE",e); }
    }
}
