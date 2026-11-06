package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.domain.ContextStore;
import com.luciadmcp.knowledge.domain.PreparationContext;
import com.luciadmcp.knowledge.ingest.examples.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Argument adapter only; orchestration belongs to ContextPreparationService and GuideContextPreparationService. */
public final class PrepareContextCommand {
    public void run(String[] args,PrintStream out) {
        var options=new HashMap<String,String>();
        for(int i=0;i<args.length;i+=2) {
            if(!Set.of("--samples","--guides","--out","--sdk-version","--layout").contains(args[i]) || i+1==args.length
                    || options.putIfAbsent(args[i],args[i+1])!=null)throw PreparationContext.invalid("INVALID_PREPARE_OPTIONS");
        }
        if(!options.keySet().containsAll(Set.of("--out","--sdk-version")) || !options.containsKey("--samples") && !options.containsKey("--guides")
                || options.containsKey("--layout") && !options.containsKey("--samples"))throw PreparationContext.invalid("MISSING_PREPARE_OPTIONS");
        Path output=Path.of(options.get("--out"));
        try {
            SampleContextExtractor.Layout layout=null;
            if(options.containsKey("--layout")) {
                Path file=Path.of(options.get("--layout"));
                if(ContextSnapshotStore.canonical(file).startsWith(ContextSnapshotStore.canonical(output)))throw PreparationContext.invalid("OUTPUT_CONTAINS_LAYOUT_INPUT");
                layout=ContextSnapshotStore.read(file,SampleContextExtractor.Layout.class,PreparationContext.MAX_BYTES);
            }
            String sdk=options.get("--sdk-version");ContextStore store;
            if(!options.containsKey("--guides")) {
                Path samples=Path.of(options.get("--samples"));
                store=new ContextPreparationService().prepare(samples,sdk,layout,ContextSnapshotStore.writer(output,samples));
            } else if(!options.containsKey("--samples"))store=new GuideContextPreparationService().prepare(Path.of(options.get("--guides")),sdk,output);
            else store=new GuideContextPreparationService().prepare(Path.of(options.get("--samples")),layout,Path.of(options.get("--guides")),sdk,output);
            out.println(ContextSnapshotStore.canonical(output).resolve(store.context().digest()));
        }catch(IOException e) { throw new UncheckedIOException("PREPARATION_FAILED",e); }
    }
}
