package com.luciadmcp.knowledge.cli.preparation;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;

/** Argument adapter for per-unit analysis coverage; prints one line per unit then the counts, or the JSON ledger. */
public final class AnalysisStatusCommand {
    private static final Set<String> REQUIRED=Set.of("--context","--candidates","--recipe","--provider","--model");
    public void run(String[] args,PrintStream out) {
        var options=new HashMap<String,String>();
        for(int i=0;i<args.length;i+=2) {
            if(!(REQUIRED.contains(args[i]) || args[i].equals("--format")) || i+1==args.length || options.putIfAbsent(args[i],args[i+1])!=null)
                throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_OPTIONS,"INVALID_STATUS_OPTIONS");
        }
        String format=options.getOrDefault("--format","text");
        if(!options.keySet().containsAll(REQUIRED) || !Set.of("text","json").contains(format))
            throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_OPTIONS,"MISSING_STATUS_OPTIONS");
        AnalysisLedger.Ledger ledger;
        try {
            ledger=new AnalysisLedger().status(Path.of(options.get("--context")),Path.of(options.get("--candidates")),
                    Path.of(options.get("--recipe")),options.get("--provider"),options.get("--model"));
        } catch(java.nio.file.InvalidPathException e) {
            throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_OPTIONS,"INVALID_STATUS_PATH");
        }
        if(format.equals("json")) { out.println(new String(ContextSnapshotStore.bytes(ledger),StandardCharsets.UTF_8));return; }
        for(var e:ledger.units())
            out.println(e.status()+" "+e.kind()+" "+e.unit()+" "+e.label()+(e.packageDigest()==null?"":" "+e.packageDigest())
                    +(e.reasons().isEmpty()?"":" "+String.join(",",e.reasons())));
        out.println("covered="+ledger.counts().get("COVERED")+" stale="+ledger.counts().get("STALE")+" missing="+ledger.counts().get("MISSING")
                +" unchecked="+ledger.unchecked());
    }
}
