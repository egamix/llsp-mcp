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
            if(!(REQUIRED.contains(args[i]) || Set.of("--format","--analysis","--groups").contains(args[i])) || i+1==args.length || options.putIfAbsent(args[i],args[i+1])!=null)
                throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_OPTIONS,"INVALID_STATUS_OPTIONS");
        }
        String format=options.getOrDefault("--format","text");
        if(!options.keySet().containsAll(REQUIRED) || !Set.of("text","json").contains(format)
                || options.containsKey("--analysis")!=options.containsKey("--groups"))
            throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_OPTIONS,"MISSING_STATUS_OPTIONS");
        AnalysisLedger.Ledger ledger;
        try {
            ledger=new AnalysisLedger().status(Path.of(options.get("--context")),Path.of(options.get("--candidates")),
                    Path.of(options.get("--recipe")),options.get("--provider"),options.get("--model"),
                    options.containsKey("--analysis")?Path.of(options.get("--analysis")):null,
                    options.containsKey("--groups")?Path.of(options.get("--groups")):null);
        } catch(java.nio.file.InvalidPathException e) {
            throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_OPTIONS,"INVALID_STATUS_PATH");
        }
        // Guide section titles are not ASCII-only; both formats are written as UTF-8 bytes, independent of the console code page.
        if(format.equals("json")) { write(out,new String(ContextSnapshotStore.bytes(ledger),StandardCharsets.UTF_8)+"\n");return; }
        var text=new StringBuilder();
        for(var e:ledger.units())
            text.append(e.status()+" "+e.kind()+" "+e.unit()+" "+e.label()+(e.first()==null?"":" lines "+e.first()+"-"+e.last())
                    +(e.packageDigest()==null?"":" "+e.packageDigest())+(e.reasons().isEmpty()?"":" "+String.join(",",e.reasons()))).append('\n');
        for(var c:ledger.claims())
            text.append(c.status()+" "+c.kind()+" "+c.claim()+(c.reasons().isEmpty()?"":" "+String.join(",",c.reasons()))).append('\n');
        text.append("covered="+ledger.counts().get("COVERED")+" stale="+ledger.counts().get("STALE")+" missing="+ledger.counts().get("MISSING")
                +" unchecked="+ledger.unchecked()).append('\n');
        write(out,text.toString());
    }
    private static void write(PrintStream out,String text) { out.write(text.getBytes(StandardCharsets.UTF_8),0,text.getBytes(StandardCharsets.UTF_8).length);out.flush(); }
}
