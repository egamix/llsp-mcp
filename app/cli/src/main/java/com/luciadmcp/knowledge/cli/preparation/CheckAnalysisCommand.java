package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.domain.AnalysisPackage;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;

/**
 * Argument adapter for the reusable, offline grounding check. Withheld or incomplete claims still exit 0.
 * With {@code --approve-if-grounded <file>} it also writes an approval in the name of {@link #MACHINE_OWNER}
 * when every claim is grounded, so search results show the batch as machine-checked rather than reviewed.
 */
public final class CheckAnalysisCommand {
    public static final String MACHINE_OWNER="grounding-check";
    private static final Set<String> OPTIONS=Set.of("--context","--analysis","--catalog");
    private static final String APPROVE="--approve-if-grounded";
    public void run(String[] args,PrintStream out) {
        var options=new HashMap<String,String>();
        for(int i=0;i<args.length;i+=2) {
            if(!OPTIONS.contains(args[i]) && !APPROVE.equals(args[i]) || i+1==args.length || options.putIfAbsent(args[i],args[i+1])!=null)
                throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_OPTIONS,"INVALID_CHECK_OPTIONS");
        }
        if(!options.keySet().containsAll(OPTIONS))throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_OPTIONS,"MISSING_CHECK_OPTIONS");
        try {
            Path report=new GroundingCheckService().check(Path.of(options.get("--context")),Path.of(options.get("--analysis")),Path.of(options.get("--catalog")));
            out.println(report);
            var summary=GroundingCheckService.readReport(report).summary();
            out.println("claims="+summary.claims()+" grounded="+summary.grounded()+" withheld="+summary.withheld()+" incomplete="+summary.incomplete()
                    +" mentions="+summary.mentionsByStatus());
            if(options.containsKey(APPROVE)) {
                String result=approve(Path.of(options.get("--context")),Path.of(options.get("--analysis")),GroundingCheckService.readReport(report),Path.of(options.get(APPROVE)));
                out.println(result);
                // A refusal fails the command, so a script that only checks the exit code does not go on to ingest.
                if(result.startsWith("not approved"))throw new GroundingCheckService.Failure(GroundingCheckService.Code.NOT_APPROVED,"NOT_APPROVED");
            }
        } catch(java.nio.file.InvalidPathException e) {
            throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_OPTIONS,"INVALID_CHECK_PATH");
        } catch(java.io.IOException e) {
            throw new GroundingCheckService.Failure(GroundingCheckService.Code.IO_FAILURE,"CHECK_IO_FAILED");
        }
    }

    /**
     * Writes a machine approval only for the package the report graded, only when it has claims and all are grounded,
     * and never over a different approval. Returns the line to print; a refusal leaves no file.
     */
    static String approve(Path context,Path analysisFile,GroundingCheckService.Report report,Path target) throws java.io.IOException {
        var summary=report.summary();
        if(summary.claims()==0)return "not approved: the batch has no claims";
        if(summary.grounded()!=summary.claims())return "not approved: not every claim is grounded";
        var analysis=ContextSnapshotStore.readAnalysis(analysisFile,ContextSnapshotStore.open(context));
        // The package is read again here; approve only the bytes that were graded.
        if(!analysis.digest().equals(report.packageDigest()))return "not approved: the analysis changed after it was checked";
        var approval=new AnalysisPackage.Approval("analysis-approval/1",MACHINE_OWNER,analysis.digest(),analysis.contextDigest(),analysis.evidenceDigest());
        approval.validateBinding(analysis);
        byte[] value=ContextSnapshotStore.bytes(approval);
        if(Files.exists(target,LinkOption.NOFOLLOW_LINKS)) {
            AnalysisPackage.Approval existing;
            try { existing=ContextSnapshotStore.read(target,AnalysisPackage.Approval.class,com.luciadmcp.knowledge.domain.PreparationContext.MAX_BYTES); }
            catch(IllegalArgumentException e) { return "not approved: "+target+" exists and is not an approval"; }
            if(existing.equals(approval))return "already approved as "+MACHINE_OWNER+": "+target;
            return "not approved: "+target+" already holds an approval by "+existing.owner();
        }
        Path parent=target.toAbsolutePath().getParent();Files.createDirectories(parent);
        Path stage=Files.createTempFile(parent,".approval-",".json");
        try { Files.write(stage,value);Files.move(stage,target,StandardCopyOption.ATOMIC_MOVE); }
        finally { Files.deleteIfExists(stage); }
        return "approved as "+MACHINE_OWNER+": "+target;
    }
}
