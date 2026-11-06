package com.luciadmcp.knowledge.ingest.examples;

import com.luciadmcp.knowledge.domain.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** The reusable offline preparation operation. CLI and future workflow coordinator share this seam. */
public final class ContextPreparationService {
    public static final long MAX_SOURCE_BYTES=256L*1024*1024;
    @FunctionalInterface public interface BundleWriter {
        ContextStore write(PreparationContext context,Map<String,byte[]> blobs);
    }
    public ContextStore prepare(Path samples,String sdk,SampleContextExtractor.Layout layout,BundleWriter writer) {
        try {
            Path root=samples.toRealPath();
            var files=SourceAdmission.enumerateContained(samples);var sources=new TreeMap<String,byte[]>();long total=0;
            for(Path file:files) {
                String path=SourceAdmission.relative(root,file);
                if(!(path.endsWith(".java") || path.equals("index.xml") || path.endsWith(".bat") || path.endsWith(".sh") || path.equals("readme.txt") || LucyConfigurationResolver.admitted(path)))continue;
                if(sources.size()>=PreparationContext.MAX_UNITS)throw PreparationContext.invalid("UNIT_LIMIT");
                byte[] bytes=SourceAdmission.read(file);total+=bytes.length;
                if(total>MAX_SOURCE_BYTES)throw PreparationContext.invalid("SOURCE_BYTES_LIMIT");sources.put(path,bytes);
            }
            var context=new SampleContextExtractor().extract(sdk,sources,layout).context();
            var blobs=new TreeMap<String,byte[]>();for(byte[] bytes:sources.values())blobs.put(ContentHashes.sourceHash(bytes),bytes);
            return writer.write(context,Collections.unmodifiableMap(blobs));
        }catch(IOException e) { throw new UncheckedIOException("PREPARATION_SOURCE_UNAVAILABLE",e); }
    }
}
