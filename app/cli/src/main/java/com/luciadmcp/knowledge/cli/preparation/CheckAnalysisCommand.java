package com.luciadmcp.knowledge.cli.preparation;

import java.io.PrintStream;
import java.nio.file.Path;
import java.util.*;

/** Argument adapter for the reusable, offline grounding check. Withheld or incomplete claims still exit 0. */
public final class CheckAnalysisCommand {
    private static final Set<String> OPTIONS=Set.of("--context","--analysis","--catalog");
    public void run(String[] args,PrintStream out) {
        var options=new HashMap<String,String>();
        for(int i=0;i<args.length;i+=2) {
            if(!OPTIONS.contains(args[i]) || i+1==args.length || options.putIfAbsent(args[i],args[i+1])!=null)
                throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_OPTIONS,"INVALID_CHECK_OPTIONS");
        }
        if(!options.keySet().equals(OPTIONS))throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_OPTIONS,"MISSING_CHECK_OPTIONS");
        try {
            Path report=new GroundingCheckService().check(Path.of(options.get("--context")),Path.of(options.get("--analysis")),Path.of(options.get("--catalog")));
            out.println(report);
            var summary=GroundingCheckService.readReport(report).summary();
            out.println("claims="+summary.claims()+" grounded="+summary.grounded()+" withheld="+summary.withheld()+" incomplete="+summary.incomplete()
                    +" mentions="+summary.mentionsByStatus());
        } catch(java.nio.file.InvalidPathException e) {
            throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_OPTIONS,"INVALID_CHECK_PATH");
        } catch(java.io.IOException e) {
            throw new GroundingCheckService.Failure(GroundingCheckService.Code.IO_FAILURE,"CHECK_IO_FAILED");
        }
    }
}
