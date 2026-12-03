package com.luciadmcp.knowledge.cli.preparation;

import com.luciadmcp.knowledge.cli.BundleRepository;
import com.luciadmcp.knowledge.config.ApplicationConfig;
import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.ingest.examples.SampleContextExtractor;
import com.luciadmcp.knowledge.ingest.guides.GuideContextExtractor;
import com.luciadmcp.knowledge.ingest.guides.GuideExtractor;
import com.luciadmcp.knowledge.ingest.guides.GuideSection;
import com.luciadmcp.knowledge.retrieval.ExactSymbolResolver;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Offline grading of a saved analysis candidate against its frozen bundle and a published catalog (Story 3.9).
 * API mentions resolve only through {@link ExactSymbolResolver} plus a type-name fallback equivalent to the guide
 * linker; the model never selects a record. The result is a separate {@code grounding-report/1} sidecar keyed by
 * the package digest: the ratified package, its digest and the bundle stay unchanged. No provider is called.
 */
public final class GroundingCheckService {
    public static final String VERSION="grounding-report/1";
    public static final String UNIT_SOURCES_DOMAIN="analysis-unit-sources/2";
    public static final String REPORT_SUFFIX=".grounding.json";
    private static final int MAX_SHARED_TRAVERSAL=1_000_000;

    public enum Code { INVALID_OPTIONS, INVALID_INPUT, STALE_CONTEXT, WRONG_CATALOG, CATALOG_UNAVAILABLE, SOURCE_ESCAPE, IO_FAILURE }
    public enum Verdict { GROUNDED, WITHHELD, INCOMPLETE }
    public enum MentionStatus { EXACT, AMBIGUOUS, UNRESOLVED, INCOMPLETE, UNSUPPORTED }
    /** Claim kind, read from the instructed {@code kind:} prefix of the concept; anything else is OTHER. */
    public enum Kind { APPLICATION, CONCEPT, COMPONENT, INTERACTION, PROCEDURE, PREREQUISITE, CAVEAT, UNCERTAINTY, OTHER }
    /** Withholding reasons first, then the incompleteness reason. */
    public enum Reason { INVENTED_LOCATION, UNSUPPORTED_MENTION, MIXED_APPLICATIONS, MISATTRIBUTED_APPLICATION, ONE_SIDED_LINK, USAGE_WITHOUT_MENTION }
    private static final Set<Reason> WITHHOLDING=EnumSet.range(Reason.INVENTED_LOCATION,Reason.ONE_SIDED_LINK);
    private static final Set<Kind> USAGE=EnumSet.of(Kind.CONCEPT,Kind.COMPONENT,Kind.INTERACTION);
    private static final Set<Kind> SINGLE_APPLICATION=EnumSet.of(Kind.APPLICATION,Kind.COMPONENT,Kind.INTERACTION);

    /** Bounded typed reasons only; local paths and parser payloads never reach the command line. */
    public static final class Failure extends IllegalArgumentException {
        private final Code code;
        public Failure(Code code,String reason) {
            super(code.name()+":"+(reason!=null && reason.matches("[A-Z_]{1,64}")?reason:"REJECTED"));this.code=code;
        }
        public Code code() { return code; }
    }

    public record Locator(String unit,int first,int last) {}
    public record EvidenceResult(String sourceId,String path,String kind,String membership,String application,int first,int last,
            boolean verified,String section,Locator locator,String notes) {}
    public record MentionResult(String token,String status,String recordKey,Integer candidates) {}
    public record ClaimResult(String id,String kind,String concept,String verdict,List<String> reasons,
            List<EvidenceResult> evidence,List<MentionResult> mentions) {
        public ClaimResult { reasons=List.copyOf(reasons);evidence=List.copyOf(evidence);mentions=List.copyOf(mentions); }
    }
    /**
     * An analysis unit cited by claims: an application (by application ID) or a guide section (guide source ID, '#',
     * section record ID). {@code claims} are the GROUNDED claims citing it; {@code covered} follows the coverage rule.
     * The fingerprint frames the unit's members, the application's shared sources and every source those claims cite.
     */
    public record UnitCoverage(String unit,String kind,String label,Integer first,Integer last,boolean covered,List<String> claims,
            List<String> memberSourceIds,List<String> sharedSourceIds,List<String> citedSourceIds,String sourcesDigest) {
        public UnitCoverage {
            claims=List.copyOf(claims);memberSourceIds=List.copyOf(memberSourceIds);sharedSourceIds=List.copyOf(sharedSourceIds);
            citedSourceIds=List.copyOf(citedSourceIds);PreparationContext.hash(sourcesDigest);
        }
    }
    public enum UnitKind { APPLICATION, GUIDE_SECTION }
    /**
     * A unit of the current bundle. Shared-only applications use their indexed launch sources for coverage.
     * Guide sections retain their line range (null when unlocated).
     */
    public record UnitDefinition(String unit,UnitKind kind,String label,Integer first,Integer last,List<String> members,List<String> shared,
            List<String> launchSources) {
        public UnitDefinition { members=List.copyOf(members);shared=List.copyOf(shared);launchSources=List.copyOf(launchSources); }
        boolean located() { return first!=null && last!=null; }
        List<String> coverageSources() { return members.isEmpty()?launchSources:members; }
    }
    public record Summary(int claims,int grounded,int withheld,int incomplete,Map<String,Integer> mentionsByStatus,Map<String,Integer> claimsByKind) {}
    public record Report(String version,String packageDigest,String contextDigest,String catalogBuildId,String catalogSdkVersion,
            String recipeDigest,String provider,String model,List<ClaimResult> claims,List<UnitCoverage> units,Summary summary) {
        public Report {
            if(!VERSION.equals(version))throw PreparationContext.invalid("UNSUPPORTED_REPORT_VERSION");
            PreparationContext.hash(packageDigest);PreparationContext.hash(contextDigest);PreparationContext.hash(recipeDigest);
            claims=List.copyOf(claims);units=List.copyOf(units);Objects.requireNonNull(summary);
        }
    }

    /** Opens the bundle, the saved candidate and the published catalog, grades, then saves the sidecar atomically. */
    public Path check(Path contextDirectory,Path analysisFile,Path catalog) {
        try {
            Path contextPath=AnalysisAcceptanceService.unlinked(contextDirectory),file=AnalysisAcceptanceService.unlinked(analysisFile);
            if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))throw new Failure(Code.INVALID_INPUT,"INVALID_INPUT_FILE");
            ContextSnapshotStore store;
            try { store=ContextSnapshotStore.open(contextPath); }catch(IllegalArgumentException|java.io.UncheckedIOException e) { throw new Failure(Code.INVALID_INPUT,"INVALID_CONTEXT"); }
            AnalysisPackage analysis;
            try { analysis=ContextSnapshotStore.read(file,AnalysisPackage.class,PreparationContext.MAX_BYTES); }
            catch(IllegalArgumentException e) { throw new Failure(Code.INVALID_INPUT,e.getMessage()); }
            if(!file.getFileName().toString().equals(analysis.digest()+".json"))throw new Failure(Code.INVALID_INPUT,"PACKAGE_NAME_MISMATCH");
            if(!analysis.contextDigest().equals(store.context().digest()))throw new Failure(Code.STALE_CONTEXT,"STALE_CONTEXT");
            Report report;
            try(var handle=admit(catalog)) { report=grade(store,analysis,handle.symbols()); }
            return write(file.getParent(),report);
        } catch(Failure failure) { throw failure; }
        catch(IOException|java.io.UncheckedIOException e) { throw new Failure(Code.IO_FAILURE,"CHECK_IO_FAILED"); }
    }

    /** A published build directory, or an index root whose {@code active.json} names one; admitted read-only. */
    static BundleRepository.Handle admit(Path catalog) throws IOException {
        Path root=AnalysisAcceptanceService.unlinked(catalog),build=root;
        try {
            if(Files.isRegularFile(root.resolve("active.json"),LinkOption.NOFOLLOW_LINKS)) {
                var pointer=ContextSnapshotStore.read(root.resolve("active.json"),Pointer.class,16384);
                build=root.resolve(pointer.sdkVersion()).resolve(pointer.buildId());
            }
            var config=new ApplicationConfig(build.getParent().getParent(),"catalog",1,true);
            return new BundleRepository(config).admit(build,BuildValidator.Operation.CLI);
        } catch(RuntimeException e) { throw new Failure(Code.CATALOG_UNAVAILABLE,"CATALOG_UNAVAILABLE"); }
    }
    private record Pointer(int pointerVersion,String source,String sdkVersion,String buildId) {}

    public Report grade(ContextStore store,AnalysisPackage analysis,SymbolSource catalog) {
        var context=store.context();
        if(!analysis.contextDigest().equals(context.digest()))throw new Failure(Code.STALE_CONTEXT,"STALE_CONTEXT");
        if(!catalog.binding().sdkVersion().equals(context.sdkVersion()))throw new Failure(Code.WRONG_CATALOG,"SDK_MISMATCH");
        var units=new HashMap<String,PreparationContext.Unit>();context.units().forEach(u->units.put(u.id(),u));
        var guides=new GuideIndex(store);var resolver=new MentionResolver(catalog);
        var definitions=units(store,guides);
        var sharedLaunches=new HashMap<String,UnitDefinition>();
        for(var unit:definitions)if(unit.members().isEmpty())for(String source:unit.launchSources())sharedLaunches.put(source,unit);
        var claims=new ArrayList<ClaimResult>();var graded=new ArrayList<Graded>();
        for(var claim:analysis.claims()) {
            Kind kind=kind(claim.concept());var reasons=EnumSet.noneOf(Reason.class);
            var evidence=new ArrayList<EvidenceResult>();var kinds=EnumSet.noneOf(PreparationContext.Kind.class);var applications=new TreeSet<String>();
            for(var ref:claim.evidence()) {
                boolean verified=read(store,ref)!=null;if(!verified)reasons.add(Reason.INVENTED_LOCATION);
                var unit=units.get(ref.sourceId());
                if(unit!=null) {
                    kinds.add(unit.kind());
                    // Every application member counts, Java or retained metadata (launch scripts, configuration).
                    if(unit.membership()==PreparationContext.Membership.APPLICATION)applications.add(unit.application());
                }
                evidence.add(describe(unit,ref,verified,guides));
            }
            var targets=EnumSet.noneOf(PreparationContext.Kind.class);boolean usesApi=false;
            for(var association:analysis.associations()) {
                if(!association.fromClaim().equals(claim.id()))continue;
                for(var ref:association.evidence())if(read(store,ref)==null)reasons.add(Reason.INVENTED_LOCATION);
                var target=units.get(association.targetSourceId());
                if(target==null) { reasons.add(Reason.INVENTED_LOCATION);continue; }
                targets.add(target.kind());usesApi|=association.type()==AnalysisPackage.AssociationType.USES_API_CANDIDATE;
                // Grouping comes from the bundle: an association may restate it, never reassign it.
                if(association.type()==AnalysisPackage.AssociationType.APPLICATION_MEMBER && (target.membership()!=PreparationContext.Membership.APPLICATION
                        || !applications.isEmpty() && !applications.contains(target.application())))reasons.add(Reason.MISATTRIBUTED_APPLICATION);
                if(association.type()==AnalysisPackage.AssociationType.SHARED_IMPORT && target.membership()!=PreparationContext.Membership.SHARED)
                    reasons.add(Reason.MISATTRIBUTED_APPLICATION);
            }
            if(kind==Kind.APPLICATION && applications.isEmpty()) {
                var evidenceIds=new HashSet<String>();claim.evidence().forEach(ref->evidenceIds.add(ref.sourceId()));
                for(String source:evidenceIds) {
                    var launch=sharedLaunches.get(source);
                    if(launch!=null && evidenceIds.containsAll(launch.launchSources()))applications.add(launch.unit());
                }
            }
            if(SINGLE_APPLICATION.contains(kind) && applications.size()>1)reasons.add(Reason.MIXED_APPLICATIONS);
            var linked=EnumSet.copyOf(kinds);linked.addAll(targets);
            if(linked.contains(PreparationContext.Kind.GUIDE) && linked.contains(PreparationContext.Kind.JAVA)
                    && !(kinds.contains(PreparationContext.Kind.GUIDE) && kinds.contains(PreparationContext.Kind.JAVA)))reasons.add(Reason.ONE_SIDED_LINK);
            var mentions=new ArrayList<MentionResult>();
            for(var mention:claim.apiMentions()) {
                var texts=new ArrayList<String>();boolean located=true;
                for(var ref:mention.evidence()) { String text=read(store,ref);if(text==null)located=false;else texts.add(text); }
                if(!located)reasons.add(Reason.INVENTED_LOCATION);
                if(!located || !occurs(mention.token(),texts)) {
                    reasons.add(Reason.UNSUPPORTED_MENTION);mentions.add(new MentionResult(mention.token(),MentionStatus.UNSUPPORTED.name(),null,null));
                } else mentions.add(resolver.resolve(mention.token()));
            }
            boolean usage=usesApi || USAGE.contains(kind) || kind==Kind.OTHER && kinds.contains(PreparationContext.Kind.JAVA);
            if(usage && claim.apiMentions().isEmpty())reasons.add(Reason.USAGE_WITHOUT_MENTION);
            Verdict verdict=reasons.stream().anyMatch(WITHHOLDING::contains)?Verdict.WITHHELD:reasons.isEmpty()?Verdict.GROUNDED:Verdict.INCOMPLETE;
            claims.add(new ClaimResult(claim.id(),kind.name(),claim.concept(),verdict.name(),reasons.stream().map(Enum::name).toList(),evidence,mentions));
            var cited=new TreeSet<String>();
            claim.evidence().forEach(r->cited.add(r.sourceId()));
            claim.apiMentions().forEach(m->m.evidence().forEach(r->cited.add(r.sourceId())));
            for(var association:analysis.associations())if(association.fromClaim().equals(claim.id())) {
                cited.add(association.targetSourceId());association.evidence().forEach(r->cited.add(r.sourceId()));
            }
            cited.retainAll(units.keySet());
            graded.add(new Graded(claim,kind,verdict==Verdict.GROUNDED,cited,applications));
        }
        return new Report(VERSION,analysis.digest(),context.digest(),catalog.binding().buildId(),catalog.binding().sdkVersion(),analysis.recipeDigest(),
                analysis.provider().name(),analysis.provider().model(),claims,coverage(context,definitions,graded),summary(claims));
    }
    private record Graded(AnalysisPackage.Claim claim,Kind kind,boolean grounded,Set<String> cited,Set<String> applications) {}

    /**
     * Units the claims cite. An application is covered only by a GROUNDED application claim whose evidence cites every
     * member file (or the indexed launch sources for a shared-only application). A guide section is covered when GROUNDED claims
     * cite lines inside it.
     */
    private static List<UnitCoverage> coverage(PreparationContext context,List<UnitDefinition> definitions,List<Graded> graded) {
        var out=new ArrayList<UnitCoverage>();
        for(var unit:definitions) {
            var citing=graded.stream().filter(g->cites(unit,g.claim())).toList();
            if(citing.isEmpty())continue;
            var grounded=citing.stream().filter(Graded::grounded).toList();
            boolean covered=unit.kind()==UnitKind.GUIDE_SECTION?!grounded.isEmpty():grounded.stream().anyMatch(g->g.kind()==Kind.APPLICATION
                    && g.applications().contains(unit.unit())
                    && g.claim().evidence().stream().map(PreparationContext.Evidence::sourceId).toList().containsAll(unit.coverageSources()));
            var cited=new TreeSet<String>();grounded.forEach(g->cited.addAll(g.cited()));
            out.add(new UnitCoverage(unit.unit(),unit.kind().name(),unit.label(),unit.first(),unit.last(),covered,
                    grounded.stream().map(g->g.claim().id()).toList(),unit.members(),unit.shared(),List.copyOf(cited),
                     sourcesDigest(context,unit,cited)));
        }
        return out;
    }
    /** Applications are cited by claim evidence on a coverage source; guide sections by evidence overlapping their lines. */
    private static boolean cites(UnitDefinition unit,AnalysisPackage.Claim claim) {
        for(var ref:claim.evidence()) {
            if(unit.kind()==UnitKind.APPLICATION) { if(unit.coverageSources().contains(ref.sourceId()))return true; }
            else if(unit.located() && unit.members().getFirst().equals(ref.sourceId()) && ref.first()<=unit.last() && ref.last()>=unit.first())return true;
        }
        return false;
    }

    private static Summary summary(List<ClaimResult> claims) {
        var mentions=new LinkedHashMap<String,Integer>();for(var s:MentionStatus.values())mentions.put(s.name(),0);
        var kinds=new LinkedHashMap<String,Integer>();for(var k:Kind.values())kinds.put(k.name(),0);
        int grounded=0,withheld=0,incomplete=0;
        for(var c:claims) {
            switch(Verdict.valueOf(c.verdict())) { case GROUNDED->grounded++;case WITHHELD->withheld++;case INCOMPLETE->incomplete++; }
            kinds.merge(c.kind(),1,Integer::sum);for(var m:c.mentions())mentions.merge(m.status(),1,Integer::sum);
        }
        return new Summary(claims.size(),grounded,withheld,incomplete,mentions,kinds);
    }

    /**
     * Every application and guide section of the bundle: applications in application-ID order, then sections in unit-ID order.
     */
    public static List<UnitDefinition> units(ContextStore store) { return units(store,new GuideIndex(store)); }
    private static List<UnitDefinition> units(ContextStore store,GuideIndex guides) {
        var context=store.context();
        var members=new TreeMap<String,List<PreparationContext.Unit>>();
        var byId=new HashMap<String,PreparationContext.Unit>();
        var launches=new HashMap<String,SortedMap<String,PreparationContext.Unit>>();
        String sampleProfile=context.profile().split("\\+",2)[0];
        boolean indexed=!sampleProfile.equals(SampleContextExtractor.OVERRIDE_PROFILE);
        boolean flattened=sampleProfile.equals(SampleContextExtractor.INDEX_PROFILE);
        var issues=new HashSet<>(context.issues());
        for(var u:context.units()) {
            byId.put(u.id(),u);
            if(u.membership()==PreparationContext.Membership.APPLICATION)
                members.computeIfAbsent(u.application(),k->new ArrayList<>()).add(u);
            if(!indexed || u.kind()!=PreparationContext.Kind.JAVA
                    || u.membership()==PreparationContext.Membership.UNASSIGNED)continue;
            for(String entry:u.entryHints())if(u.path().equals("src/"+entry.replace('.','/')+".java")
                    && !issues.contains("UNUSABLE_ENTRY_SOURCE: "+entry)) {
                String id=PreparationContext.applicationId(context.sdkVersion(),u.path().substring(0,u.path().lastIndexOf('/')));
                launches.computeIfAbsent(id,k->new TreeMap<>()).put(entry,u);
                members.computeIfAbsent(id,k->new ArrayList<>());
            }
        }
        var out=new ArrayList<UnitDefinition>();
        var legacyClosures=new HashMap<Set<String>,Set<String>>();
        int work=0;
        for(var e:members.entrySet()) {
            var sources=e.getValue();var entries=launches.get(e.getKey());
            var shared=new TreeSet<String>();
            if(flattened && entries!=null) {
                var anchor=entries.get(entries.firstKey());
                shared.addAll(anchor.sharedSourceIds());
                if(anchor.membership()==PreparationContext.Membership.SHARED)shared.add(anchor.id());
            } else {
                var direct=new HashSet<String>();
                sources.forEach(source->direct.addAll(source.sharedSourceIds()));
                if(entries!=null)for(var launch:entries.values()) {
                    if(launch.membership()==PreparationContext.Membership.SHARED)direct.add(launch.id());
                    direct.addAll(launch.sharedSourceIds());
                }
                var cached=legacyClosures.get(direct);
                if(!indexed)shared.addAll(direct);
                else if(cached!=null)shared.addAll(cached);
                else {
                    shared.addAll(direct);
                    var queue=new ArrayDeque<>(direct);
                    while(!queue.isEmpty())for(String dependency:byId.get(queue.remove()).sharedSourceIds()) {
                        if(++work>MAX_SHARED_TRAVERSAL)throw new Failure(Code.INVALID_INPUT,"GROUPING_WORK_LIMIT");
                        if(shared.add(dependency))queue.add(dependency);
                    }
                    legacyClosures.put(direct,shared);
                }
            }
            String entry=entries==null?sources.stream().flatMap(u->u.entryHints().stream()).min(String::compareTo).orElse(null):entries.firstKey();
            var launchIds=entries==null?List.<String>of():entries.values().stream().map(PreparationContext.Unit::id).sorted().toList();
            out.add(new UnitDefinition(e.getKey(),UnitKind.APPLICATION,entry!=null?entry:commonDirectory(sources),null,null,
                    sources.stream().map(PreparationContext.Unit::id).sorted().toList(),List.copyOf(shared),launchIds));
        }
        var sections=new ArrayList<UnitDefinition>();
        for(var u:context.units()) {
            if(u.kind()!=PreparationContext.Kind.GUIDE)continue;
            for(var s:guides.all(u))sections.add(new UnitDefinition(u.id()+"#"+s.recordId(),UnitKind.GUIDE_SECTION,u.path()+" :: "+s.title(),
                    s.first()>0?s.first():null,s.first()>0?s.last():null,List.of(u.id()),List.of(),List.of()));
        }
        sections.sort(Comparator.comparing(UnitDefinition::unit));out.addAll(sections);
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
    /**
     * Fingerprint of a unit against a context: domain {@code analysis-unit-sources/2}, then the labelled arrays
     * {@code members}, {@code shared} and {@code cited}, each a decimal count and sorted (source ID, source hash) pairs;
     * a source absent from the context frames the hash {@code absent}. Shared-only applications append a
     * {@code launches} array to distinguish changes to required launch evidence from changes to source bytes.
     */
    static String sourcesDigest(PreparationContext context,UnitDefinition unit,Collection<String> cited) {
        var hashes=new HashMap<String,String>();context.units().forEach(u->hashes.put(u.id(),u.sourceHash()));
        var fields=new ArrayList<String>();
        var parts=new LinkedHashMap<String,Collection<String>>();
        parts.put("members",unit.members());parts.put("shared",unit.shared());parts.put("cited",cited);
        if(unit.members().isEmpty())parts.put("launches",unit.launchSources());
        for(var part:parts.entrySet()) {
            var ids=new TreeSet<>(part.getValue());fields.add(part.getKey());fields.add(""+ids.size());
            for(String id:ids) { fields.add(id);fields.add(hashes.getOrDefault(id,"absent")); }
        }
        return ContentHashes.digest(UNIT_SOURCES_DOMAIN,fields);
    }

    static Kind kind(String concept) {
        int colon=concept.indexOf(':');
        if(colon<1)return Kind.OTHER;
        String prefix=concept.substring(0,colon).strip().toUpperCase(Locale.ROOT);
        for(var k:Kind.values())if(k.name().equals(prefix))return k;
        return Kind.OTHER;
    }

    /** Cited text, or null when the location is not real retained evidence or cites only blank lines. */
    private static String read(ContextStore store,PreparationContext.Evidence ref) {
        try { String text=store.content(ref,PreparationContext.MAX_READ_BYTES);return text.isBlank()?null:text; }
        catch(RuntimeException invented) { return null; }
    }

    private static final String IDENTIFIER="[\\p{javaJavaIdentifierStart}][\\p{javaJavaIdentifierPart}]*";
    /** The identifier a mention must show in its cited lines: its last name segment, constructors by their type. */
    static String evidenceName(String token) {
        String t=token.strip();if(t.startsWith("new "))t=t.substring(4).strip();
        int open=t.indexOf('(');if(open>=0)t=t.substring(0,open);
        if(t.endsWith("#<init>") || t.endsWith(".<init>"))t=t.substring(0,t.length()-7);
        t=erase(t);if(t==null)return null;
        t=t.replace('$','.');
        while(t.endsWith("[]"))t=t.substring(0,t.length()-2);
        int cut=Math.max(t.lastIndexOf('#'),t.lastIndexOf('.'));String name=t.substring(cut+1);
        return name.matches(IDENTIFIER)?name:null;
    }
    /**
     * The owner type a member mention names, by simple name: the part before {@code #}, or before the last {@code .}
     * when that segment is a type name (starts upper case). Null for type mentions, packages and constructors.
     */
    static String ownerName(String token) {
        String t=token.strip();if(t.startsWith("new "))return null;
        int open=t.indexOf('(');if(open>=0)t=t.substring(0,open);
        t=erase(t);if(t==null)return null;
        t=t.replace('$','.');
        int hash=t.indexOf('#');String owner;
        if(hash>=0) { if(t.substring(hash+1).equals("<init>"))return null;owner=t.substring(0,hash); }
        else { int dot=t.lastIndexOf('.');if(dot<0)return null;owner=t.substring(0,dot); }
        String simple=owner.substring(owner.lastIndexOf('.')+1);
        if(!simple.matches(IDENTIFIER) || hash<0 && !Character.isUpperCase(simple.charAt(0)))return null;
        return simple;
    }
    /** The mention's name, and the owner it names (if any), must each occur as a whole word in its cited lines. */
    private static boolean occurs(String token,List<String> texts) {
        String name=evidenceName(token);if(name==null)return false;
        String owner=ownerName(token);
        return word(name,texts) && (owner==null || owner.equals(name) || word(owner,texts));
    }
    private static boolean word(String name,List<String> texts) {
        var word=Pattern.compile("(?<![\\p{javaJavaIdentifierPart}])"+Pattern.quote(name)+"(?![\\p{javaJavaIdentifierPart}])");
        return texts.stream().anyMatch(t->word.matcher(t).find());
    }
    /** Generic arguments erased and whitespace removed; null when angle brackets do not balance. */
    private static String erase(String value) {
        var out=new StringBuilder();int depth=0;
        for(char c:value.toCharArray()) {
            if(c=='<')depth++;
            else if(c=='>') { if(--depth<0)return null; }
            else if(depth==0 && !Character.isWhitespace(c))out.append(c);
        }
        return depth==0?out.toString():null;
    }

    static EvidenceResult describe(PreparationContext.Unit unit,PreparationContext.Evidence ref,boolean verified,GuideIndex guides) {
        if(unit==null)return new EvidenceResult(ref.sourceId(),null,null,null,null,ref.first(),ref.last(),false,null,null,null);
        String application=unit.application().isEmpty()?null:unit.application();
        if(unit.kind()!=PreparationContext.Kind.GUIDE || !verified)
            return new EvidenceResult(unit.id(),unit.path(),unit.kind().name(),unit.membership().name(),application,ref.first(),ref.last(),verified,null,null,null);
        var context=guides.context(unit,ref.first(),ref.last());
        return new EvidenceResult(unit.id(),unit.path(),unit.kind().name(),unit.membership().name(),application,ref.first(),ref.last(),true,
                context.section(),context.locator(),context.notes());
    }

    /** Section, page/slide and notes context of cited guide lines, from the retained bytes only. */
    static final class GuideIndex {
        private record Context(String section,Locator locator,String notes) {}
        private record Line(int page,String unit,boolean notes) {}
        /** One extracted section; {@code first}/{@code last} are 0 when its lines cannot be located in the retained bytes. */
        record Section(int first,int last,String title,String recordId) {}
        private static final Pattern MARKER=Pattern.compile("^<!--\\s*(page|slide)\\s*:\\s*(\\d{1,9})\\s*-->$");
        private static final Pattern NOTES_OPEN=Pattern.compile("^<!--\\s*notes\\s*-->$"),NOTES_CLOSE=Pattern.compile("^<!--\\s*/notes\\s*-->$");
        private final ContextStore store;
        private final boolean legacySampleCardLabels;
        private final Map<String,List<Line>> lines=new HashMap<>();
        private final Map<String,List<Section>> sections=new HashMap<>();
        GuideIndex(ContextStore store) { this(store,false); }
        GuideIndex(ContextStore store,boolean legacySampleCardLabels) {
            this.store=store;
            this.legacySampleCardLabels=legacySampleCardLabels;
        }

        Context context(PreparationContext.Unit unit,int first,int last) {
            var perLine=lines.computeIfAbsent(unit.id(),id->scan(unit));
            var located=all(unit).stream().filter(s->s.first()>0);
            String section;
            if (usesSampleCardRanges(unit)) {
                var enclosing=located.filter(s->s.first()<=first && s.last()>=last).limit(2).toList();
                section=enclosing.size()==1?enclosing.getFirst().title():null;
            } else {
                section=located.filter(s->s.first()<=last && s.last()>=first).map(Section::title).findFirst().orElse(null);
            }
            int low=0,high=0;String kind=null;int cited=0,inNotes=0;
            for(int i=first;i<=last && i<=perLine.size();i++) {
                var line=perLine.get(i-1);
                if(line==null)continue;
                cited++;if(line.notes())inNotes++;
                if(line.page()>0) { kind=line.unit();low=low==0?line.page():Math.min(low,line.page());high=Math.max(high,line.page()); }
            }
            String notes=unit.path().endsWith(".md")?(inNotes==0?"none":inNotes==cited?"only":"some"):null;
            return new Context(section,kind==null?null:new Locator(kind,low,high),notes);
        }
        /** Every section of the guide: located ones in their original order, then any whose lines were not found. */
        List<Section> all(PreparationContext.Unit unit) { return sections.computeIfAbsent(unit.id(),id->sections(unit)); }
        private boolean usesSampleCardRanges(PreparationContext.Unit unit) {
            return !legacySampleCardLabels && GuideExtractor.SAMPLE_PAGE_PATH.equals(unit.path());
        }
        private String text(PreparationContext.Unit unit) {
            return store.content(new PreparationContext.Evidence(unit.id(),unit.sourceHash(),1,unit.lines(),unit.descriptor()),PreparationContext.MAX_READ_BYTES);
        }
        /** Per line: current page/slide and whether the line is inside a notes block; null for blank/marker lines. */
        private List<Line> scan(PreparationContext.Unit unit) {
            var out=new ArrayList<Line>();
            if(!unit.path().endsWith(".md")) { for(int i=0;i<unit.lines();i++)out.add(new Line(0,null,false));return out; }
            int page=0;String kind=null;boolean notes=false;
            for(String raw:text(unit).split("\n",-1)) {
                String line=raw.strip();var marker=MARKER.matcher(line);
                if(marker.matches()) { kind=marker.group(1);page=Integer.parseInt(marker.group(2));notes=false;out.add(null);continue; }
                if(NOTES_OPEN.matcher(line).matches()) { notes=true;out.add(null);continue; }
                if(NOTES_CLOSE.matcher(line).matches()) { notes=false;out.add(null);continue; }
                out.add(line.isEmpty()?null:new Line(page,kind,notes));
            }
            return out;
        }
        /** Markdown and official sample cards carry exact line ranges; other HTML uses heading anchors. */
        private List<Section> sections(PreparationContext.Unit unit) {
            GuideSection.Result result;
            try { result=new GuideContextExtractor().sections(store,unit.id(),PreparationContext.MAX_READ_BYTES); }
            catch(RuntimeException e) { return List.of(); }
            var out=new ArrayList<Section>();
            if(unit.path().endsWith(".md") || usesSampleCardRanges(unit)) {
                var unlocated=new ArrayList<Section>();
                for(var s:result.sections()) {
                    var range=s.record().locator().lines();String title=s.payload().sections().getFirst().title();
                    if(range.isPresent())out.add(new Section(range.get().first(),range.get().last(),title,s.record().id()));
                    else unlocated.add(new Section(0,0,title,s.record().id()));
                }
                out.addAll(unlocated);
                return out;
            }
            String[] raw=text(unit).split("\n",-1);var starts=new ArrayList<Integer>();var titles=new ArrayList<String>();var ids=new ArrayList<String>();
            String preamble=null,preambleId=null;var unlocated=new ArrayList<Section>();
            for(var s:result.sections()) {
                String title=s.payload().sections().getFirst().title();var anchor=s.record().locator().anchor();
                if(anchor.isEmpty()) {
                    if(preamble==null) { preamble=title;preambleId=s.record().id(); } else unlocated.add(new Section(0,0,title,s.record().id()));
                    continue;
                }
                var id=Pattern.compile("\\bid\\s*=\\s*[\"']"+Pattern.quote(anchor.get())+"[\"']");int found=-1;
                for(int i=0;i<raw.length && found<0;i++)if(id.matcher(raw[i]).find())found=i+1;
                if(found<0) { unlocated.add(new Section(0,0,title,s.record().id()));continue; }
                starts.add(found);titles.add(title);ids.add(s.record().id());
            }
            var order=new ArrayList<Integer>();for(int i=0;i<starts.size();i++)order.add(i);
            order.sort(Comparator.comparingInt(starts::get));
            if(preamble!=null) {
                if(order.isEmpty() || starts.get(order.getFirst())>1)
                    out.add(new Section(1,order.isEmpty()?raw.length:starts.get(order.getFirst())-1,preamble,preambleId));
                else unlocated.add(new Section(0,0,preamble,preambleId));
            }
            for(int k=0;k<order.size();k++) {
                int start=starts.get(order.get(k)),end=k+1<order.size()?starts.get(order.get(k+1))-1:raw.length;
                out.add(new Section(start,Math.max(start,end),titles.get(order.get(k)),ids.get(order.get(k))));
            }
            out.addAll(unlocated);
            return out;
        }
    }

    /** Deterministic catalog path only: the exact resolver, then a guide-linker-equivalent name fallback. */
    static final class MentionResolver {
        private final SymbolSource source;private final ExactSymbolResolver resolver;
        MentionResolver(SymbolSource source) { this.source=source;this.resolver=new ExactSymbolResolver(source); }
        MentionResult resolve(String token) {
            String t=token.strip();boolean created=t.startsWith("new ");if(created)t=t.substring(4).strip();
            t=constructor(t,created);
            ExactSymbolResult result;
            try { result=resolver.resolve(new ExactSymbolQuery(t)); }
            catch(IllegalArgumentException invalid) { return new MentionResult(token,MentionStatus.UNRESOLVED.name(),null,null); }
            return switch(result.proof()) {
                case EXACT -> new MentionResult(token,MentionStatus.EXACT.name(),key(result.matches().getFirst().recordId()),null);
                case AMBIGUOUS -> new MentionResult(token,MentionStatus.AMBIGUOUS.name(),null,result.candidatesMatched());
                case INCOMPLETE_EVIDENCE -> new MentionResult(token,MentionStatus.INCOMPLETE.name(),null,result.candidatesMatched());
                case UNKNOWN_IN_SCOPE -> fallback(token,t);
            };
        }
        /**
         * Constructors in the catalog's stored form {@code Owner#Owner(args)}: {@code new Owner(args)},
         * {@code Owner#<init>(args)} and {@code Owner.<init>(args)} are rewritten; anything else is returned unchanged.
         */
        static String constructor(String t,boolean created) {
            String owner,rest;int init=t.indexOf("#<init>");if(init<0)init=t.lastIndexOf(".<init>");
            if(init>=0) { owner=t.substring(0,init);rest=t.substring(init+7); }
            else if(created && t.indexOf('(')>0) { owner=t.substring(0,t.indexOf('('));rest=t.substring(t.indexOf('(')); }
            else return t;
            String erased=erase(owner);if(erased==null || erased.isEmpty())return t;
            String simple=erased.substring(Math.max(erased.lastIndexOf('.'),erased.lastIndexOf('$'))+1);
            return erased+"#"+simple+rest.strip();
        }
        private String key(String recordId) { return source.byRecordId(recordId).map(r->r.record().canonicalKey()).orElse(recordId); }
        /**
         * Qualified type names by FQN and bare type names by simple name, as the guide linker does; a bare name that
         * only matches members lacks its owner: several candidates are AMBIGUOUS, a single one INCOMPLETE.
         */
        private MentionResult fallback(String token,String t) {
            String q=erase(t);if(q==null || q.contains("(") || q.contains("#"))return unresolved(token);
            q=q.replace('$','.');
            int dot=q.lastIndexOf('.');String name=q.substring(dot+1);
            if(!name.matches(IDENTIFIER))return unresolved(token);
            List<StoredCatalogRecord> named;
            try { named=source.bySimpleName(name,10000).orElse(List.of()); }catch(RuntimeException e) { return unresolved(token); }
            String fqn=q;
            var types=named.stream().filter(r->"TYPE".equals(r.record().kind()) && (dot<0 || r.record().typeFqn().replace('$','.').equals(fqn)))
                    .map(StoredCatalogRecord::recordId).distinct().sorted().toList();
            if(types.size()==1)return new MentionResult(token,MentionStatus.EXACT.name(),key(types.getFirst()),null);
            if(types.size()>1)return new MentionResult(token,MentionStatus.AMBIGUOUS.name(),null,types.size());
            if(dot>=0)return unresolved(token);
            long members=named.stream().filter(r->!"TYPE".equals(r.record().kind())).count();
            if(members>1)return new MentionResult(token,MentionStatus.AMBIGUOUS.name(),null,(int)members);
            if(members==1)return new MentionResult(token,MentionStatus.INCOMPLETE.name(),null,1);
            return unresolved(token);
        }
        private static MentionResult unresolved(String token) { return new MentionResult(token,MentionStatus.UNRESOLVED.name(),null,null); }
    }

    /** The sidecar sits beside its package; it is derived data, so a regrade atomically replaces it. */
    static Path write(Path directory,Report report) throws IOException {
        byte[] value=ContextSnapshotStore.bytes(report);
        if(value.length>PreparationContext.MAX_BYTES)throw new Failure(Code.INVALID_INPUT,"REPORT_TOO_LARGE");
        Path target=directory.resolve(report.packageDigest()+REPORT_SUFFIX);
        if(Files.isSymbolicLink(target))throw new Failure(Code.SOURCE_ESCAPE,"LINKED_PATH");
        Path stage=Files.createTempFile(directory,".grounding-",".json");
        try { Files.write(stage,value);Files.move(stage,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);return target; }
        finally { Files.deleteIfExists(stage); }
    }

    public static Report readReport(Path file) throws IOException { return ContextSnapshotStore.read(file,Report.class,PreparationContext.MAX_BYTES); }
}
