package com.luciadmcp.knowledge.ingest.examples;

import com.luciadmcp.knowledge.domain.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import static com.luciadmcp.knowledge.domain.PreparationContext.*;

/** Syntax-only grouping; imports retain evidence links and never coalesce application roots. */
public final class SampleContextExtractor {
    public static final String INDEX_PROFILE="luciad-launch-index/1", OVERRIDE_PROFILE="explicit-roots/1", UNKNOWN_PROFILE="unassigned/1";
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
            // common is a verified installation convention only within this profile.
            layout=new Layout("sample-layout/1",new ArrayList<>(hints.keySet()),parsed.keySet().stream().anyMatch(p->under(p,"src/samples/common"))?List.of("src/samples/common"):List.of());
        } else { layout=new Layout("sample-layout/1",List.of(),List.of());profile=UNKNOWN_PROFILE;issues.add("UNRECOGNIZED_LAYOUT: explicit roots/shared overrides required"); }
        for(String root:layout.roots())if(sources.keySet().stream().noneMatch(p->under(p,root)))issues.add("EMPTY_APPLICATION_ROOT: "+root);
        var memberships=new HashMap<String,Membership>();var applications=new HashMap<String,String>();
        for(String path:sources.keySet()) {
            String root=layout.roots().stream().filter(r->under(path,r)).max(Comparator.comparingInt(String::length)).orElse("");
            Membership membership=layout.shared().stream().anyMatch(r->under(path,r))?Membership.SHARED:root.isEmpty()?Membership.UNASSIGNED:Membership.APPLICATION;
            var p=parsed.get(path);
            if(p!=null && !p.packageName().isEmpty() && !matchesPackagePath(path,p.packageName())) {
                membership=Membership.UNASSIGNED;issues.add("PACKAGE_PATH_MISMATCH: "+path);
            }
            if(p!=null && !p.issues().isEmpty()) { membership=Membership.UNASSIGNED;issues.add("PARTIAL_JAVA: "+path); }
            memberships.put(path,membership);applications.put(path,membership==Membership.APPLICATION?applicationId(sdk,root):"");
            if(p!=null && membership==Membership.UNASSIGNED)issues.add("UNASSIGNED_SOURCE: "+path);
        }
        var units=new ArrayList<Unit>();
        for(var entry:new TreeMap<>(sources).entrySet()) {
            String path=entry.getKey();byte[] bytes=entry.getValue();var p=parsed.get(path);
            var shared=new TreeSet<String>();
            if(p!=null)for(String imp:p.imports())for(var candidate:parsed.entrySet())if(memberships.get(candidate.getKey())==Membership.SHARED) {
                String name=candidate.getKey().substring(candidate.getKey().lastIndexOf('/')+1).replaceFirst("\\.java$","");
                String fqn=candidate.getValue().packageName()+"."+name;
                if(imp.equals(fqn)||imp.equals(candidate.getValue().packageName()+".*"))shared.add(sourceId(sdk,candidate.getKey()));
            }
            List<String> entries=hints.entrySet().stream().filter(h->under(path,h.getKey())).flatMap(h->h.getValue().stream()).sorted().toList();
            units.add(new Unit(sourceId(sdk,path),path,ContentHashes.sourceHash(bytes),bytes.length,
                    new String(bytes,StandardCharsets.UTF_8).split("\\r?\\n",-1).length,p==null?Kind.METADATA:Kind.JAVA,
                    p==null?"":p.packageName(),p==null?List.of():p.imports(),p==null?List.of():p.examples().stream().map(e->e.record().id()).toList(),
                    memberships.get(path),applications.get(path),new ArrayList<>(shared),entries,Descriptor.file()));
        }
        return new Extraction(PreparationContext.create(sdk,profile,layout.digest(),
                ContentHashes.digest("context-recipe/1",List.of("java-parser/21","launch-index/1","no-exact-proof")),units,issues));
    }
    private static boolean under(String path,String root) { return path.equals(root)||path.startsWith(root+"/"); }
    private static boolean matchesPackagePath(String path,String packageName) {
        String directory=path.contains("/")?path.substring(0,path.lastIndexOf('/')):"";
        String packagePath=packageName.replace('.','/');
        return directory.equals(packagePath)||directory.endsWith("/"+packagePath);
    }
}
