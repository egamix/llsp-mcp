package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.domain.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/**
 * Per-unit analysis coverage (Story 3.9). Units are the bundle's applications (by application ID) and guide sections
 * (guide source ID, '#', section record ID; one per {@code GuideContextExtractor.sections()} entry). Coverage comes
 * only from a saved candidate whose grounding report names it: an application needs a GROUNDED {@code application:}
 * claim citing every member file, a guide section needs GROUNDED claims citing lines inside it. A covered unit is
 * COVERED when its fingerprint (members, the application's shared sources and every source the covering claims cite)
 * is unchanged in this bundle and the candidate used the current recipe bytes and provider/model labels; STALE when
 * only mismatching coverage exists; MISSING otherwise. Candidates without a matching report are counted as unchecked.
 */
public final class AnalysisLedger {
    public static final String VERSION="analysis-status/1";
    public enum Status { COVERED, STALE, MISSING }
    public enum StaleReason { SOURCES_CHANGED, RECIPE_CHANGED, PROVIDER_CHANGED, MODEL_CHANGED }

    /**
     * One unit. {@code sourceIds} is the reanalysis selection: members, shared sources and the sources cited by the
     * coverage it was judged against, restricted to sources of this bundle so it passes {@code accept-analysis}.
     */
    public record Entry(String unit,String kind,String label,Integer first,Integer last,String status,String packageDigest,
            List<String> reasons,List<String> sourceIds) {
        public Entry { reasons=List.copyOf(reasons);sourceIds=List.copyOf(sourceIds); }
    }
    public record Ledger(String version,String contextDigest,String recipeDigest,String provider,String model,
            Map<String,Integer> counts,int unchecked,List<Entry> units,
            @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_EMPTY) List<ClaimEntry> claims) {
        public Ledger { counts=Collections.unmodifiableMap(new LinkedHashMap<>(counts));units=List.copyOf(units);claims=claims==null?List.of():List.copyOf(claims); }
        public Ledger(String version,String contextDigest,String recipeDigest,String provider,String model,Map<String,Integer> counts,int unchecked,List<Entry> units) {
            this(version,contextDigest,recipeDigest,provider,model,counts,unchecked,units,List.of());
        }
        Ledger withClaims(List<ClaimEntry> entries) { return new Ledger(version,contextDigest,recipeDigest,provider,model,counts,unchecked,units,entries); }
    }

    /** Why an idea, topic or relation claim is stale (Story 3.14). */
    public enum ClaimReason { SOURCES_CHANGED, SOURCES_GONE, BELOW_STALE, END_STALE }
    /** {@code kind} is IDEA, TOPIC or RELATION; {@code status} COVERED or STALE. */
    public record ClaimEntry(String claim,String kind,String status,List<String> reasons) {
        public ClaimEntry { reasons=List.copyOf(reasons); }
    }

    /**
     * Story 3.14: the status of every claim the idea groups name. A claim is stale when a source it cites is gone or
     * has other bytes in this context; a topic when anything under it is stale; a relation when either end is.
     */
    static List<ClaimEntry> claims(PreparationContext context,AnalysisPackage analysis,IdeaGroups groups) {
        var hashes=new HashMap<String,String>();context.units().forEach(u->hashes.put(u.id(),u.sourceHash()));
        var byId=new HashMap<String,AnalysisPackage.Claim>();analysis.claims().forEach(c->byId.put(c.id(),c));
        if(!byId.keySet().containsAll(groups.namedClaims()) || !groups.ideas().stream().allMatch(i->byId.containsKey(i.claim())))
            throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_INPUT,"GROUPS_NOT_IN_ANALYSIS");
        var own=new HashMap<String,EnumSet<ClaimReason>>();
        for(var claim:analysis.claims()) {
            var reasons=EnumSet.noneOf(ClaimReason.class);
            var refs=new ArrayList<>(claim.evidence());claim.apiMentions().forEach(m->refs.addAll(m.evidence()));
            for(var ref:refs) {
                String now=hashes.get(ref.sourceId());
                if(now==null)reasons.add(ClaimReason.SOURCES_GONE);else if(!now.equals(ref.sourceHash()))reasons.add(ClaimReason.SOURCES_CHANGED);
            }
            own.put(claim.id(),reasons);
        }
        var children=new HashMap<String,List<String>>();groups.topics().forEach(t->children.put(t.claim(),t.children()));
        var memo=new HashMap<String,EnumSet<ClaimReason>>();
        var entries=new ArrayList<ClaimEntry>();
        var named=new LinkedHashMap<String,String>();
        groups.ideas().forEach(i->named.put(i.claim(),"IDEA"));
        groups.topics().forEach(t->{ named.put(t.claim(),"TOPIC");t.children().forEach(c->named.putIfAbsent(c,"IDEA")); });
        groups.relations().forEach(r->{ named.put(r.claim(),"RELATION");named.putIfAbsent(r.from(),"IDEA");named.putIfAbsent(r.to(),"IDEA"); });
        var ends=new HashMap<String,IdeaGroups.Relation>();groups.relations().forEach(r->ends.put(r.claim(),r));
        for(var e:named.entrySet()) {
            var reasons=EnumSet.copyOf(stale(e.getKey(),own,children,memo));
            var relation=ends.get(e.getKey());
            if(relation!=null && (!stale(relation.from(),own,children,memo).isEmpty() || !stale(relation.to(),own,children,memo).isEmpty()))reasons.add(ClaimReason.END_STALE);
            entries.add(new ClaimEntry(e.getKey(),e.getValue(),reasons.isEmpty()?Status.COVERED.name():Status.STALE.name(),reasons.stream().map(Enum::name).toList()));
        }
        return entries;
    }

    /** A claim's own reasons, plus BELOW_STALE when a topic has a stale claim under it. Topics form no cycle. */
    private static EnumSet<ClaimReason> stale(String claim,Map<String,EnumSet<ClaimReason>> own,Map<String,List<String>> children,Map<String,EnumSet<ClaimReason>> memo) {
        var known=memo.get(claim);
        if(known!=null)return known;
        var reasons=EnumSet.copyOf(own.get(claim));
        for(var child:children.getOrDefault(claim,List.of()))if(!stale(child,own,children,memo).isEmpty())reasons.add(ClaimReason.BELOW_STALE);
        memo.put(claim,reasons);
        return reasons;
    }

    public Ledger status(Path contextDirectory,Path candidates,Path recipeFile,String provider,String model) {
        return status(contextDirectory,candidates,recipeFile,provider,model,null,null);
    }

    /** With an analysis package and its idea groups, the ledger also lists the status of every claim they name. */
    public Ledger status(Path contextDirectory,Path candidates,Path recipeFile,String provider,String model,Path analysisFile,Path groupsFile) {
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
            var ledger=status(store,dir,ContentHashes.sourceHash(recipe),provider,model);
            if(analysisFile==null)return ledger;
            AnalysisPackage analysis;IdeaGroups groups;
            try {
                analysis=ContextSnapshotStore.read(AnalysisAcceptanceService.unlinked(analysisFile),AnalysisPackage.class,PreparationContext.MAX_BYTES);
                groups=IdeaGroups.read(AnalysisAcceptanceService.unlinked(groupsFile));
            } catch(IllegalArgumentException e) { throw new GroundingCheckService.Failure(GroundingCheckService.Code.INVALID_INPUT,"INVALID_GROUPS"); }
            return ledger.withClaims(claims(store.context(),analysis,groups));
        } catch(GroundingCheckService.Failure failure) { throw failure; }
        catch(IOException|java.io.UncheckedIOException e) { throw new GroundingCheckService.Failure(GroundingCheckService.Code.IO_FAILURE,"STATUS_IO_FAILED"); }
    }

    Ledger status(ContextStore store,Path dir,String recipeDigest,String provider,String model) throws IOException {
        var context=store.context();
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
                for(var unit:report.units())if(unit.covered())coverage.computeIfAbsent(unit.unit(),k->new ArrayList<>()).add(new Coverage(analysis,unit));
            }
        }
        var present=new HashSet<String>();context.units().forEach(u->present.add(u.id()));
        var entries=new ArrayList<Entry>();var counts=new LinkedHashMap<String,Integer>();
        for(var s:Status.values())counts.put(s.name(),0);
        for(var unit:GroundingCheckService.units(store)) {
            Entry best=null;
            for(var c:coverage.getOrDefault(unit.unit(),List.of()).stream().sorted(Comparator.comparing(c->c.analysis().digest())).toList()) {
                var reasons=new ArrayList<String>();
                // The recorded fingerprint is recomputed with this bundle's members, shared sources and hashes.
                String current=GroundingCheckService.sourcesDigest(context,unit,c.unit().citedSourceIds());
                if(!current.equals(c.unit().sourcesDigest()))reasons.add(StaleReason.SOURCES_CHANGED.name());
                if(!c.analysis().recipeDigest().equals(recipeDigest))reasons.add(StaleReason.RECIPE_CHANGED.name());
                if(!c.analysis().provider().name().equals(provider))reasons.add(StaleReason.PROVIDER_CHANGED.name());
                if(!c.analysis().provider().model().equals(model))reasons.add(StaleReason.MODEL_CHANGED.name());
                var entry=entry(unit,reasons.isEmpty()?Status.COVERED:Status.STALE,c.analysis().digest(),reasons,
                        selection(unit,c.unit().citedSourceIds(),present));
                if(reasons.isEmpty()) { best=entry;break; }
                if(best==null)best=entry;
            }
            if(best==null)best=entry(unit,Status.MISSING,null,List.of(),selection(unit,List.of(),present));
            counts.merge(best.status(),1,Integer::sum);entries.add(best);
        }
        return new Ledger(VERSION,context.digest(),recipeDigest,provider,model,counts,unchecked,entries);
    }
    private static Entry entry(GroundingCheckService.UnitDefinition unit,Status status,String digest,List<String> reasons,List<String> sources) {
        return new Entry(unit.unit(),unit.kind().name(),unit.label(),unit.first(),unit.last(),status.name(),digest,reasons,sources);
    }
    /** Members, shared sources and previously cited sources that still exist in this bundle, in ID order. */
    private static List<String> selection(GroundingCheckService.UnitDefinition unit,List<String> cited,Set<String> present) {
        var out=new TreeSet<String>(unit.members());out.addAll(unit.shared());out.addAll(cited);out.retainAll(present);
        return List.copyOf(out);
    }
    private record Coverage(AnalysisPackage analysis,GroundingCheckService.UnitCoverage unit) {}
}
