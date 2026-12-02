package com.luciadmcp.knowledge.ingest.examples;

import com.luciadmcp.knowledge.domain.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import static com.luciadmcp.knowledge.domain.PreparationContext.*;

/** Syntax-only grouping; imports retain evidence links and never coalesce application roots. */
public final class SampleContextExtractor {
    public static final String INDEX_PROFILE="luciad-configuration-reachability/4", OVERRIDE_PROFILE="explicit-roots/1", UNKNOWN_PROFILE="unassigned/1";
    private static final int MAX_GROUPING_EDGES=100_000, MAX_GROUPING_WORK=1_000_000;
    public record Layout(String version,List<String> roots,List<String> shared) {
        public Layout {
            if(!"sample-layout/1".equals(version))throw invalid("UNSUPPORTED_LAYOUT_VERSION");
            roots=roots.stream().sorted().distinct().toList();shared=shared.stream().sorted().distinct().toList();
            for(String p:roots)PreparationContext.path(p);for(String p:shared)PreparationContext.path(p);
            if(roots.size()+shared.size()>MAX_UNITS)throw invalid("UNIT_LIMIT");
            for(String a:roots)for(String b:shared)if(under(a,b)||under(b,a))throw invalid("OVERLAPPING_SHARED_ROOT");
        }
        public String digest() { var f=new ArrayList<String>();append(f,"roots",roots);append(f,"shared",shared);return ContentHashes.digest(version,f); }
    }
    public record Extraction(PreparationContext context) {}
    public Extraction extract(String sdk,Map<String,byte[]> sources,Layout override) {
        LucyConfigurationResolver.validate(sources);
        var parser=new JavaExampleExtractor();var parsed=new TreeMap<String,JavaExampleExtractor.Result>();var issues=new ArrayList<String>();
        var hints=new TreeMap<String,List<String>>();
        // Match only the inspected launch-index format. No XML parser, external entities, or remote resolution.
        if(sources.containsKey("index.xml")) {
            String xml=new String(sources.get("index.xml"),StandardCharsets.UTF_8);
            var matcher=Pattern.compile("<sample\\s+main=\"([A-Za-z_$][\\w$]*(?:\\.[A-Za-z_$][\\w$]*)+)\"\\s*/>").matcher(xml);
            while(matcher.find()) {
                String main=matcher.group(1), path="src/"+main.replace('.','/')+".java";
                if(sources.containsKey(path))hints.computeIfAbsent(path.substring(0,path.lastIndexOf('/')),k->new ArrayList<>()).add(main);
                else issues.add("MISSING_ENTRY_SOURCE: "+main);
            }
        }
        for(var entry:sources.entrySet())if(entry.getKey().endsWith(".java")) {
            // Existing sample ingest is rooted at samples/src. Only the recognized launch-index
            // layout establishes the enclosing root; preserve its canonical example associations.
            String recordPath=!hints.isEmpty()&&entry.getKey().startsWith("src/")?entry.getKey().substring(4):entry.getKey();
            var result=parser.extract(sdk,recordPath,entry.getValue());parsed.put(entry.getKey(),result);issues.addAll(result.issues());
        }
        String profile; Layout layout;
        if(override!=null) { layout=override;profile=OVERRIDE_PROFILE; }
        else if(!hints.isEmpty()) {
            profile=INDEX_PROFILE;
            layout=new Layout("sample-layout/1",new ArrayList<>(hints.keySet()),List.of());
        } else { layout=new Layout("sample-layout/1",List.of(),List.of());profile=UNKNOWN_PROFILE;issues.add("UNRECOGNIZED_LAYOUT: explicit roots/shared overrides required"); }
        for(String root:layout.roots())if(sources.keySet().stream().noneMatch(p->under(p,root)))issues.add("EMPTY_APPLICATION_ROOT: "+root);
        var memberships=new HashMap<String,Membership>();var applications=new HashMap<String,String>();var eligible=new TreeSet<String>();
        for(String path:sources.keySet()) {
            String root=layout.roots().stream().filter(r->under(path,r)).max(Comparator.comparingInt(String::length)).orElse("");
            Membership membership=INDEX_PROFILE.equals(profile)?Membership.UNASSIGNED:
                    layout.shared().stream().anyMatch(r->under(path,r))?Membership.SHARED:root.isEmpty()?Membership.UNASSIGNED:Membership.APPLICATION;
            var p=parsed.get(path);
            boolean valid=p!=null;
            if(p!=null && !p.packageName().isEmpty() && !matchesPackagePath(path,p.packageName())) {
                valid=false;membership=Membership.UNASSIGNED;issues.add("PACKAGE_PATH_MISMATCH: "+path);
            }
            if(p!=null && !p.issues().isEmpty()) { valid=false;membership=Membership.UNASSIGNED;issues.add("PARTIAL_JAVA: "+path); }
            if(valid)eligible.add(path);
            memberships.put(path,membership);applications.put(path,membership==Membership.APPLICATION?applicationId(sdk,root):"");
        }
        var grouping=INDEX_PROFILE.equals(profile)?group(sdk,sources,parsed,eligible,hints,memberships,applications,issues):new Grouping(Map.of(),Map.of(),0);
        var dependencies=grouping.dependencies();
        var sharedPackages=new HashMap<String,List<String>>();
        if(INDEX_PROFILE.equals(profile))for(String path:eligible)if(memberships.get(path)==Membership.SHARED)
            sharedPackages.computeIfAbsent(parsed.get(path).packageName(),k->new ArrayList<>()).add(path);
        for(String path:parsed.keySet())if(memberships.get(path)==Membership.UNASSIGNED)issues.add("UNASSIGNED_SOURCE: "+path);
        var units=new ArrayList<Unit>();
        int sharedLinks=0, groupingWork=grouping.work();
        for(var entry:new TreeMap<>(sources).entrySet()) {
            String path=entry.getKey();byte[] bytes=entry.getValue();var p=parsed.get(path);
            var shared=new TreeSet<String>();
            var applicationReach=grouping.launchReachability().get(path);
            if(INDEX_PROFILE.equals(profile) && dependencies.containsKey(path)) {
                for(String target:dependencies.get(path)) {
                    if(++groupingWork>MAX_GROUPING_WORK)throw invalid("GROUPING_WORK_LIMIT");
                    if(memberships.get(target)==Membership.SHARED)shared.add(sourceId(sdk,target));
                }
                // Same-package use is implicit in Java; retain these structural hints as well.
                for(String target:sharedPackages.getOrDefault(p==null?"":p.packageName(),List.of())) {
                    if(++groupingWork>MAX_GROUPING_WORK)throw invalid("GROUPING_WORK_LIMIT");
                    if(!target.equals(path))shared.add(sourceId(sdk,target));
                }
            } else if(!INDEX_PROFILE.equals(profile) && p!=null)for(String imp:p.imports())for(var candidate:parsed.entrySet())if(memberships.get(candidate.getKey())==Membership.SHARED) {
                String name=candidate.getKey().substring(candidate.getKey().lastIndexOf('/')+1).replaceFirst("\\.java$","");
                String fqn=candidate.getValue().packageName()+"."+name;
                if(imp.equals(fqn)||imp.equals(candidate.getValue().packageName()+".*"))shared.add(sourceId(sdk,candidate.getKey()));
            }
            if(INDEX_PROFILE.equals(profile)) {
                sharedLinks+=shared.size();if(sharedLinks>MAX_GROUPING_EDGES)throw invalid("GROUPING_EDGE_LIMIT");
            }
            if(applicationReach!=null) {
                // The structural edge limit still applies above. The expanded selection also consumes traversal and snapshot budget.
                shared.clear();
                for(String target:applicationReach) {
                    if(++groupingWork>MAX_GROUPING_WORK)throw invalid("GROUPING_WORK_LIMIT");
                    if(!path.equals(target) && memberships.get(target)==Membership.SHARED)shared.add(sourceId(sdk,target));
                }
            }
            List<String> entries=hints.entrySet().stream().filter(h->under(path,h.getKey())).flatMap(h->h.getValue().stream()).sorted().toList();
            units.add(new Unit(sourceId(sdk,path),path,ContentHashes.sourceHash(bytes),bytes.length,
                    new String(bytes,StandardCharsets.UTF_8).split("\\r?\\n",-1).length,p==null?Kind.METADATA:Kind.JAVA,
                    p==null?"":p.packageName(),p==null?List.of():p.imports(),p==null?List.of():p.examples().stream().map(e->e.record().id()).toList(),
                    memberships.get(path),applications.get(path),new ArrayList<>(shared),entries,Descriptor.file()));
        }
        return new Extraction(PreparationContext.create(sdk,profile,layout.digest(),
                ContentHashes.digest("context-recipe/1",List.of("java-parser/21",INDEX_PROFILE.equals(profile)?INDEX_PROFILE:"launch-index/1","no-exact-proof")),units,issues));
    }
    private record Grouping(Map<String,Set<String>> dependencies,Map<String,Set<String>> launchReachability,int work) {}
    private static Grouping group(String sdk,Map<String,byte[]> sources,Map<String,JavaExampleExtractor.Result> parsed,Set<String> eligible,
            Map<String,List<String>> hints,Map<String,Membership> memberships,Map<String,String> applications,List<String> issues) {
        var types=new TreeMap<String,List<String>>();
        for(String path:eligible)types.computeIfAbsent(typeName(path,parsed.get(path).packageName()),k->new ArrayList<>()).add(path);
        for(var type:types.entrySet())if(type.getValue().size()>1) {
            eligible.removeAll(type.getValue());issues.add("AMBIGUOUS_SAMPLE_TYPE: "+type.getKey());
        }
        var packages=new TreeMap<String,List<String>>();var singleTypes=new HashMap<String,String>();var declarations=new HashMap<String,Set<String>>();
        for(String path:eligible) {
            String pkg=parsed.get(path).packageName();packages.computeIfAbsent(pkg,k->new ArrayList<>()).add(path);
            var ids=new HashSet<String>();parsed.get(path).examples().forEach(e->ids.add(e.record().id()));declarations.put(path,ids);
            if(declared(sdk,path,typeName(path,pkg),declarations))singleTypes.put(typeName(path,pkg),path);
        }
        var classPackages=new HashSet<String>();
        for(String path:eligible)if(declared(sdk,path,parsed.get(path).packageName()+".Class",declarations))classPackages.add(parsed.get(path).packageName());
        var reflection=new ReflectiveSampleReferences();
        var syntax=new HashMap<String,ReflectiveSampleReferences.Inspection>();
        var reflectedTypes=new HashMap<String,String>();var ambiguousBinary=new HashSet<String>();int referenceWork=0;
        for(String path:eligible) {
            var inspection=reflection.inspect(sources.get(path),classPackages);syntax.put(path,inspection);
            for(var type:inspection.types()) {
                if(++referenceWork>MAX_GROUPING_WORK)throw invalid("GROUPING_WORK_LIMIT");
                if(!declared(sdk,path,type.canonicalName(),declarations)||ambiguousBinary.contains(type.binaryName()))continue;
                if(reflectedTypes.putIfAbsent(type.binaryName(),path)!=null) {
                    reflectedTypes.remove(type.binaryName());ambiguousBinary.add(type.binaryName());
                }
            }
        }
        var configurationTypes=new TreeMap<String,String>();var ambiguousConfigurationTypes=new HashSet<String>();
        for(String path:eligible)for(var type:syntax.get(path).types())if(declared(sdk,path,type.canonicalName(),declarations)) {
            if(configurationTypes.putIfAbsent(type.canonicalName(),path)!=null)ambiguousConfigurationTypes.add(type.canonicalName());
        }
        ambiguousConfigurationTypes.forEach(configurationTypes::remove);
        var configurationSyntax=new TreeMap<String,SampleJavaConfigurationReferences.Inspection>();
        var sourceParents=new TreeMap<String,Set<String>>();var configurationParser=new SampleJavaConfigurationReferences();
        for(String path:eligible) {
            var inspection=configurationParser.inspect(sources.get(path));configurationSyntax.put(path,inspection);sourceParents.putAll(inspection.parents());
        }
        var frontends=new HashSet<>(SampleJavaConfigurationReferences.FRONTENDS);boolean added;
        do {
            added=false;
            for(var parent:sourceParents.entrySet()) {
                if(++referenceWork>MAX_GROUPING_WORK)throw invalid("GROUPING_WORK_LIMIT");
                if(!frontends.contains(parent.getKey()) && parent.getValue().stream().anyMatch(frontends::contains))added|=frontends.add(parent.getKey());
            }
        } while(added);
        for(String path:eligible)configurationSyntax.put(path,configurationParser.inspect(sources.get(path),frontends));
        var dependencies=new TreeMap<String,Set<String>>();int edges=0;
        for(String path:eligible) {
            var targets=new TreeSet<String>();
            for(String imp:parsed.get(path).imports())if(imp.startsWith("samples.")) {
                String name=imp.endsWith(".*")?imp.substring(0,imp.length()-2):imp;
                if(imp.endsWith(".*") && packages.containsKey(name))targets.addAll(packages.get(name));
                else {
                    // Importing Outer.Inner or Outer.* reaches the retained Outer.java evidence.
                    String owner=name;while(!singleTypes.containsKey(owner) && owner.contains("."))owner=owner.substring(0,owner.lastIndexOf('.'));
                    if(singleTypes.containsKey(owner) && declared(sdk,singleTypes.get(owner),name,declarations))targets.add(singleTypes.get(owner));
                    else issues.add("UNRESOLVED_SAMPLE_IMPORT: "+path+" -> "+imp);
                }
            }
            for(var ref:syntax.get(path).references()) {
                if(++referenceWork>MAX_GROUPING_WORK)throw invalid("GROUPING_WORK_LIMIT");
                String target=ref.problem().isEmpty()?reflectedTypes.get(ref.target()):null;
                if(target!=null)targets.add(target);
                else issues.add("UNRESOLVED_SAMPLE_REFLECTION: "+path+":"+ref.line()+" "+(!ref.problem().isEmpty()?ref.problem():
                        ambiguousBinary.contains(ref.target())?"AMBIGUOUS_BINARY_NAME "+ref.target():ref.target()));
                if(issues.size()>MAX_UNITS)throw invalid("UNIT_LIMIT");
            }
            for(String name:configurationSyntax.get(path).types()) {
                if(++referenceWork>MAX_GROUPING_WORK)throw invalid("GROUPING_WORK_LIMIT");
                String target=configurationTypes.get(name);if(target!=null)targets.add(target);
            }
            targets.remove(path);edges+=targets.size();if(edges>MAX_GROUPING_EDGES)throw invalid("GROUPING_EDGE_LIMIT");
            dependencies.put(path,targets);
        }
        var firstOwner=new HashMap<String,String>();var shared=new HashSet<String>();int work=referenceWork;
        var launchReachability=new HashMap<String,Set<String>>();
        for(var application:hints.entrySet()) {
            String id=applicationId(sdk,application.getKey());var seen=new HashSet<String>();var expandedPackages=new HashSet<String>();
            var queue=new ArrayDeque<String>();
            for(String main:application.getValue()) {
                String seed="src/"+main.replace('.','/')+".java";
                if(eligible.contains(seed) && declared(sdk,seed,main,declarations)) { if(seen.add(seed))queue.add(seed); }
                else issues.add("UNUSABLE_ENTRY_SOURCE: "+main);
            }
            String anchor=seen.stream().min(String::compareTo).orElse(null);
            var defaults=new TreeMap<String,Set<String>>();
            for(String seed:new TreeSet<>(seen))for(var resource:configurationSyntax.get(seed).resources())
                defaults.computeIfAbsent(resource.role(),k->new TreeSet<>()).add(resource.name());
            var handledResources=new HashSet<SampleJavaConfigurationReferences.Resource>();
            while(!queue.isEmpty()) {
                String path=queue.remove();String previous=firstOwner.putIfAbsent(path,id);
                if(previous!=null && !previous.equals(id))shared.add(path);
                String pkg=parsed.get(path).packageName();
                if(expandedPackages.add(pkg))for(String peer:packages.get(pkg)) {
                    if(++work>MAX_GROUPING_WORK)throw invalid("GROUPING_WORK_LIMIT");
                    if(seen.add(peer))queue.add(peer);
                }
                for(String dependency:dependencies.get(path)) {
                    if(++work>MAX_GROUPING_WORK)throw invalid("GROUPING_WORK_LIMIT");
                    if(seen.add(dependency))queue.add(dependency);
                }
                for(var problem:configurationSyntax.get(path).problems())issues.add("UNRESOLVED_CONFIGURATION_REFERENCE: "+path+":"+problem.line()+" "+problem.reason());
                var roots=new ArrayList<SampleJavaConfigurationReferences.Resource>();
                for(var resource:configurationSyntax.get(path).resources()) {
                    var chosen=defaults.get(resource.role());
                    if(chosen!=null && (!chosen.contains(resource.name()) || chosen.size()!=1)) {
                        if(chosen.size()!=1)issues.add("AMBIGUOUS_CONFIGURATION_DEFAULT: "+id+" "+path+":"+resource.line());
                        continue;
                    }
                    if(handledResources.add(resource)) {
                        roots.add(resource);issues.add("CONFIGURATION_DEFAULT: "+id+" "+path+":"+resource.line()+" -> "+resource.name());
                    }
                }
                if(!roots.isEmpty()) {
                    var resolved=new LucyConfigurationResolver(sources,sourceParents).resolve(roots);issues.addAll(resolved.issues());
                    work+=resolved.work();if(work>MAX_GROUPING_WORK)throw invalid("GROUPING_WORK_LIMIT");
                    for(String metadata:resolved.resources()) {
                        if(++work>MAX_GROUPING_WORK)throw invalid("GROUPING_WORK_LIMIT");
                        String old=firstOwner.putIfAbsent(metadata,id);if(old!=null&&!old.equals(id))shared.add(metadata);
                        seen.add(metadata);
                    }
                    for(var reference:resolved.classes())if(reference.name().startsWith("samples.")) {
                        if(++work>MAX_GROUPING_WORK)throw invalid("GROUPING_WORK_LIMIT");
                        String target=configurationTypes.get(reference.name());
                        if(target!=null) {
                            issues.add("CONFIGURATION_SOURCE: "+id+" "+reference.path()+":"+reference.line()+" -> "+target);
                            if(seen.add(target))queue.add(target);
                        } else issues.add("UNRESOLVED_CONFIGURATION_TYPE: "+reference.path()+":"+reference.line()+" -> "+reference.name());
                    }
                    if(issues.size()>MAX_UNITS)throw invalid("UNIT_LIMIT");
                }
            }
            // Only the exact launch anchor carries app-specific reachability. Different roots can resolve
            // different configurations even when they visit the same frontend.
            if(anchor!=null)launchReachability.put(anchor,seen);
        }
        for(String path:sources.keySet())if(firstOwner.containsKey(path)) {
            memberships.put(path,shared.contains(path)?Membership.SHARED:Membership.APPLICATION);
            applications.put(path,shared.contains(path)?"":firstOwner.get(path));
        }
        return new Grouping(dependencies,launchReachability,work);
    }
    private static boolean declared(String sdk,String path,String type,Map<String,Set<String>> declarations) {
        String recordPath=path.startsWith("src/")?path.substring(4):path;
        return declarations.getOrDefault(path,Set.of()).contains(KnowledgeRecord.exampleId(sdk,recordPath,type,""));
    }
    private static String typeName(String path,String pkg) {
        String name=path.substring(path.lastIndexOf('/')+1,path.length()-5);return pkg.isEmpty()?name:pkg+"."+name;
    }
    private static boolean under(String path,String root) { return path.equals(root)||path.startsWith(root+"/"); }
    private static boolean matchesPackagePath(String path,String packageName) {
        String directory=path.contains("/")?path.substring(0,path.lastIndexOf('/')):"";
        String packagePath=packageName.replace('.','/');
        return directory.equals(packagePath)||directory.endsWith("/"+packagePath);
    }
}
