package com.luciadmcp.knowledge.cli.preparation;

import java.io.PrintStream;
import java.nio.file.Path;
import java.util.*;

/** Argument adapter for the reusable, offline acceptance operation. */
public final class AcceptAnalysisCommand {
    private static final Set<String> OPTIONS=Set.of("--context","--draft","--sources","--provider","--model","--recipe","--out");
    public void run(String[] args,PrintStream out) {
        var options=new HashMap<String,String>();
        for(int i=0;i<args.length;i+=2) {
            if(!OPTIONS.contains(args[i]) || i+1==args.length || options.putIfAbsent(args[i],args[i+1])!=null)
                throw new AnalysisAcceptanceService.Failure(AnalysisAcceptanceService.Code.INVALID_OPTIONS,"INVALID_ACCEPT_OPTIONS");
        }
        if(!options.keySet().equals(OPTIONS))
            throw new AnalysisAcceptanceService.Failure(AnalysisAcceptanceService.Code.INVALID_OPTIONS,"MISSING_ACCEPT_OPTIONS");
        try {
            out.println(new AnalysisAcceptanceService().accept(Path.of(options.get("--context")),Path.of(options.get("--draft")),
                    Path.of(options.get("--sources")),options.get("--provider"),options.get("--model"),
                    Path.of(options.get("--recipe")),Path.of(options.get("--out"))));
        } catch(java.nio.file.InvalidPathException e) {
            throw new AnalysisAcceptanceService.Failure(AnalysisAcceptanceService.Code.INVALID_OPTIONS,"INVALID_ACCEPT_PATH");
        }
    }
}
