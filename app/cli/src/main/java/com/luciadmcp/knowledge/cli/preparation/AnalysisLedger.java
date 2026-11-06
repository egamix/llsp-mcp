package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.domain.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/**
 * Per-unit analysis coverage (Story 3.9). Units are the bundle's applications (by application ID) and guide files
 * (by source ID). A unit is COVERED when a saved candidate in the candidate directory has a grounding report with
 * at least one GROUNDED claim citing it, its member sources are unchanged, and that candidate used the current
 * recipe bytes and provider/model labels. A unit only covered under other sources, recipe or labels is STALE; every
 * other unit is MISSING. Candidates without a grounding report are counted as unchecked and cover nothing.
 */
public final class AnalysisLedger {
    public static final String VERSION="analysis-status/1";
    public enum Status { COVERED, STALE, MISSING }
    public enum StaleReason { SOURCES_CHANGED, RECIPE_CHANGED, PROVIDER_CHANGED, MODEL_CHANGED }

    public record Unit(String id,String kind,String label,List<String> sourceIds,String sourcesDigest) {
        public Unit { sourceIds=List.copyOf(sourceIds); }
    }
    public record Entry(String unit,String kind,String label,String status,String packageDigest,List<String> reasons,List<String> sourceIds) {
        public Entry { reasons=List.copyOf(reasons);sourceIds=List.copyOf(sourceIds); }
    }
    public record Ledger(String version,String contextDigest,String recipeDigest,String provider,String model,
            Map<String,Integer> counts,int unchecked,List<Entry> units) {
        public Ledger { counts=Collections.unmodifiableMap(new LinkedHashMap<>(counts));units=List.copyOf(units); }
    }

    /** Applications (APPLICATION membership grouped by application ID) and guide files, in ID order. */
    public static List<Unit> units(PreparationContext context) {
        var members=new TreeMap<String,List<PreparationContext.Unit>>();
        for(var u:context.units()) { String id=GroundingCheckService.unitId(u);if(id!=null)members.computeIfAbsent(id,k->new ArrayList<>()).add(u); }
        var out=new ArrayList<Unit>();
        for(var e:members.entrySet()) {
            var sources=e.getValue();boolean guide=sources.getFirst().kind()==PreparationContext.Kind.GUIDE;
            // Applications are labelled by their launch entry when the bundle records one, else by their common folder.
            String entry=sources.stream().flatMap(u->u.entryHints().stream()).sorted().findFirst().orElse(null);
            out.add(new Unit(e.getKey(),guide?"GUIDE":"APPLICATION",guide?sources.getFirst().path():entry!=null?entry:commonDirectory(sources),
                    sources.stream().map(PreparationContext.Unit::id).toList(),GroundingCheckService.sourcesDigest(context,e.getKey())));
        }
        return out;
    }
    private static String commonDirectory(List<PreparationContext.Unit> sources) {
        String common=null;
        for(var u:sources) {
            String dir=u.path().contains("/")?u.path().substring(0,u.path().lastIndexOf('/')):"";
            if(common==null)common=dir;
            while(!(dir.equals(common) || dir.startsWith(common+"/")) && !common.isEmpty())
                common=common.contains("/")?common.substring(0,common.lastIndexOf('/')):"";
        }
        return common==null || common.isEmpty()?".":common;
    }

    public Ledger status(Path contextDirectory,Path candidates,Path recipeFile,String provider,String model) {
        try {
            PreparationContext.text(provider);PreparationContext.text(model);
            if(provider.isBlank() || model.isBlank())throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_INPUT,"INVALID_PROVIDER");
            ContextSnapshotStore store;
            try { store=ContextSnapshotStore.open(AnalysisAcceptanceService.unlinked(contextDirectory)); }
            catch(IllegalArgumentException|java.io.UncheckedIOException e) { throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_INPUT,"INVALID_CONTEXT"); }
            Path dir=AnalysisAcceptanceService.unlinked(candidates),recipePath=AnalysisAcceptanceService.unlinked(recipeFile);
            if(!Files.isRegularFile(recipePath,LinkOption.NOFOLLOW_LINKS))throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_INPUT,"INVALID_RECIPE");
            byte[] recipe;
            try(var in=Files.newInputStream(recipePath)) {
                recipe=in.readNBytes(AnalysisAcceptanceService.MAX_RECIPE_BYTES+1);
                if(recipe.length>AnalysisAcceptanceService.MAX_RECIPE_BYTES)throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_INPUT,"RECIPE_TOO_LARGE");
            }
            return status(store.context(),dir,ContentHashes.sourceHash(recipe),provider,model);
        } catch(GroundingCheckService.Failure failure) { throw failure; }
        catch(IOException|java.io.UncheckedIOException e) { throw new GroundingCheckService.Failure(GroundingCheckService.Code.IO_FAILURE,"STATUS_IO_FAILED"); }
    }

    Ledger status(PreparationContext context,Path dir,String recipeDigest,String provider,String model) throws IOException {
        var coverage=new HashMap<String,List<Coverage>>();int unchecked=0;
        if(Files.isDirectory(dir,LinkOption.NOFOLLOW_LINKS)) {
            List<Path> files;
            try(var list=Files.list(dir)) { files=list.sorted().toList(); }
            if(files.size()>2*PreparationContext.MAX_UNITS)throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_INPUT,"CANDIDATE_LIMIT");
            for(Path file:files) {
                String name=file.getFileName().toString();
                if(!name.matches("[0-9a-f]{64}\\.json") || !Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))continue;
                AnalysisPackage analysis;
                try { analysis=ContextSnapshotStore.read(file,AnalysisPackage.class,PreparationContext.MAX_BYTES); }
                catch(IllegalArgumentException invalid) { unchecked++;continue; }
                Path reportFile=dir.resolve(analysis.digest()+GroundingCheckService.REPORT_SUFFIX);
                GroundingCheckService.Report report=null;
                if(name.equals(analysis.digest()+".json") && Files.isRegularFile(reportFile,LinkOption.NOFOLLOW_LINKS)) {
                    try { report=GroundingCheckService.readReport(reportFile); }catch(IllegalArgumentException invalid) { report=null; }
                }
                // A report only counts for the exact package it names; package identity, not the report, supplies labels.
                if(report==null || !report.packageDigest().equals(analysis.digest()) || !report.contextDigest().equals(analysis.contextDigest())) { unchecked++;continue; }
                for(var unit:report.units())if(unit.grounded()>0)
                    coverage.computeIfAbsent(unit.unit(),k->new ArrayList<>()).add(new Coverage(analysis,unit.sourcesDigest()));
            }
        }
        var entries=new ArrayList<Entry>();var counts=new LinkedHashMap<String,Integer>();
        for(var s:Status.values())counts.put(s.name(),0);
        for(var unit:units(context)) {
            Entry best=null;
            for(var c:coverage.getOrDefault(unit.id(),List.of()).stream().sorted(Comparator.comparing(c->c.analysis().digest())).toList()) {
                var reasons=new ArrayList<String>();
                if(!c.sourcesDigest().equals(unit.sourcesDigest()))reasons.add(StaleReason.SOURCES_CHANGED.name());
                if(!c.analysis().recipeDigest().equals(recipeDigest))reasons.add(StaleReason.RECIPE_CHANGED.name());
                if(!c.analysis().provider().name().equals(provider))reasons.add(StaleReason.PROVIDER_CHANGED.name());
                if(!c.analysis().provider().model().equals(model))reasons.add(StaleReason.MODEL_CHANGED.name());
                var entry=new Entry(unit.id(),unit.kind(),unit.label(),(reasons.isEmpty()?Status.COVERED:Status.STALE).name(),c.analysis().digest(),reasons,unit.sourceIds());
                if(reasons.isEmpty()) { best=entry;break; }
                if(best==null)best=entry;
            }
            if(best==null)best=new Entry(unit.id(),unit.kind(),unit.label(),Status.MISSING.name(),null,List.of(),unit.sourceIds());
            counts.merge(best.status(),1,Integer::sum);entries.add(best);
        }
        return new Ledger(VERSION,context.digest(),recipeDigest,provider,model,counts,unchecked,entries);
    }
    private record Coverage(AnalysisPackage analysis,String sourcesDigest) {}
}
