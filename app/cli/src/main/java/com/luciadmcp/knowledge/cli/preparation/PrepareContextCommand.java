package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.domain.PreparationContext;
import com.luciadmcp.knowledge.ingest.examples.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Argument adapter only; orchestration belongs to ContextPreparationService. */
public final class PrepareContextCommand {
    public void run(String[] args,PrintStream out) {
        var options=new HashMap<String,String>();
        for(int i=0;i<args.length;i+=2) {
            if(!Set.of("--samples","--out","--sdk-version","--layout").contains(args[i]) || i+1==args.length
                    || options.putIfAbsent(args[i],args[i+1])!=null)throw PreparationContext.invalid("INVALID_PREPARE_OPTIONS");
        }
        if(!options.keySet().containsAll(Set.of("--samples","--out","--sdk-version")))throw PreparationContext.invalid("MISSING_PREPARE_OPTIONS");
        Path samples=Path.of(options.get("--samples")),output=Path.of(options.get("--out"));
        try {
            SampleContextExtractor.Layout layout=null;
            if(options.containsKey("--layout")) {
                Path file=Path.of(options.get("--layout"));
                if(ContextSnapshotStore.canonical(file).startsWith(ContextSnapshotStore.canonical(output)))throw PreparationContext.invalid("OUTPUT_CONTAINS_LAYOUT_INPUT");
                layout=ContextSnapshotStore.read(file,SampleContextExtractor.Layout.class,PreparationContext.MAX_BYTES);
            }
            var store=new ContextPreparationService().prepare(samples,options.get("--sdk-version"),layout,ContextSnapshotStore.writer(output,samples));
            out.println(ContextSnapshotStore.canonical(output).resolve(store.context().digest()));
        }catch(IOException e) { throw new UncheckedIOException("PREPARATION_FAILED",e); }
    }
}
