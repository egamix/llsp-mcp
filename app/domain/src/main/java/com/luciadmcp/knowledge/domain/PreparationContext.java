package com.luciadmcp.knowledge.domain;

import java.util.*;

/** Offline preparation identity. Deliberately independent of active build/tool contracts. */
public record PreparationContext(String version, String sdkVersion, String profile, String layoutDigest,
        String recipeDigest, String inputDigest, String digest, List<Unit> units, List<String> issues) {
    public static final String VERSION = "context/1";
    public static final int MAX_BYTES = 16 * 1024 * 1024, MAX_UNITS = 10_000, MAX_READ_BYTES = 1024 * 1024;
    public enum Kind { JAVA, GUIDE, METADATA }
    public enum Membership { APPLICATION, SHARED, UNASSIGNED }
    public record Descriptor(List<String> hierarchy, Integer page, Integer slide, String section, boolean notes) {
        public Descriptor {
            hierarchy = strings(hierarchy); text(section);
            if (page != null && page < 1 || slide != null && slide < 1) throw invalid("INVALID_LOCATOR");
        }
        public static Descriptor file() { return new Descriptor(List.of(), null, null, "", false); }
    }
    public record Unit(String id, String path, String sourceHash, int bytes, int lines, Kind kind,
            String packageName, List<String> imports, List<String> recordIds, Membership membership,
            String application, List<String> sharedSourceIds, List<String> entryHints, Descriptor descriptor) {
        public Unit {
            text(id); PreparationContext.path(path); hash(sourceHash); text(packageName); text(application);
            Objects.requireNonNull(kind); Objects.requireNonNull(membership); Objects.requireNonNull(descriptor);
            imports = strings(imports); recordIds = strings(recordIds);
            sharedSourceIds = strings(sharedSourceIds); entryHints = strings(entryHints);
            if (bytes < 0 || bytes > SourceAdmission.MAX_FILE_BYTES || lines < 1
                    || (membership == Membership.APPLICATION) != !application.isEmpty()) throw invalid("INVALID_UNIT");
        }
        public List<String> fields() {
            var f = new ArrayList<>(List.of(id,path,sourceHash,""+bytes,""+lines,kind.name(),packageName,
                    membership.name(),application));
            append(f,"imports",imports); append(f,"records",recordIds); append(f,"shared",sharedSourceIds);
            append(f,"entries",entryHints); append(f,"hierarchy",descriptor.hierarchy());
            f.addAll(List.of(""+descriptor.page(),""+descriptor.slide(),descriptor.section(),""+descriptor.notes())); return f;
        }
    }
    public record Evidence(String sourceId, String sourceHash, int first, int last, Descriptor descriptor) {
        public Evidence { text(sourceId); hash(sourceHash); Objects.requireNonNull(descriptor);
            if(first<1 || last<first)throw invalid("INVALID_RANGE"); }
    }
    public PreparationContext {
        if(!VERSION.equals(version)) throw invalid("UNSUPPORTED_CONTEXT_VERSION");
        if(sdkVersion == null || !sdkVersion.matches("[A-Za-z0-9][A-Za-z0-9._+-]{0,127}"))throw invalid("INVALID_SDK");
        text(profile); hash(layoutDigest); hash(recipeDigest); hash(inputDigest); hash(digest);
        units=List.copyOf(units); issues=strings(issues);
        if(units.size()>MAX_UNITS)throw invalid("UNIT_LIMIT");
        var ids=new HashSet<String>(); var paths=new HashSet<String>();
        String previous="";
        for(var u:units) {
            if(!ids.add(u.id()) || !paths.add(u.path()) || u.id().compareTo(previous)<=0
                    || !u.id().equals(sourceId(sdkVersion,u.path())))throw invalid("INVALID_SOURCE_ID");
            previous=u.id();
        }
        for(var u:units)for(String shared:u.sharedSourceIds())
            if(units.stream().noneMatch(target->target.id().equals(shared)&&target.membership()==Membership.SHARED))throw invalid("FOREIGN_SHARED_EVIDENCE");
        if(!inputDigest.equals(inputDigest(units)) || !digest.equals(contextDigest(sdkVersion,profile,layoutDigest,recipeDigest,inputDigest,units,issues)))
            throw invalid("CONTEXT_DIGEST_MISMATCH");
    }
    public static PreparationContext create(String sdk,String profile,String layout,String recipe,List<Unit> units,List<String> issues) {
        units=units.stream().sorted(Comparator.comparing(Unit::id)).toList(); issues=issues.stream().sorted().distinct().toList();
        String input=inputDigest(units);
        return new PreparationContext(VERSION,sdk,profile,layout,recipe,input,contextDigest(sdk,profile,layout,recipe,input,units,issues),units,issues);
    }
    public Unit evidence(Evidence e) {
        var u=units.stream().filter(x->x.id().equals(e.sourceId())).findFirst().orElseThrow(()->invalid("FOREIGN_EVIDENCE"));
        if(!u.sourceHash().equals(e.sourceHash()))throw invalid("STALE_EVIDENCE");
        if(e.last()>u.lines())throw invalid("INVALID_RANGE");
        if(!e.descriptor().equals(u.descriptor()))throw invalid("INVALID_LOCATOR");
        return u;
    }
    public static String sourceId(String sdk,String path) { return "s-"+ContentHashes.digest("context-source/1",List.of(sdk,path)); }
    public static String applicationId(String sdk,String root) { return "a-"+ContentHashes.digest("context-application/1",List.of(sdk,root)); }
    private static String inputDigest(List<Unit> units) {
        var f=new ArrayList<String>(); for(var u:units)f.addAll(List.of(u.id(),u.path(),u.sourceHash(),""+u.bytes()));
        return ContentHashes.digest("context-input/1",f);
    }
    private static String contextDigest(String sdk,String profile,String layout,String recipe,String input,List<Unit> units,List<String> issues) {
        var f=new ArrayList<>(List.of(sdk,profile,layout,recipe,input,""+units.size()));
        for(var u:units)append(f,"unit",u.fields()); append(f,"issues",issues);
        return ContentHashes.digest(VERSION,f);
    }
    public static void append(List<String> out,String label,List<String> values) { out.add(label);out.add(""+values.size());out.addAll(values); }
    public static List<String> strings(List<String> values) {
        if(values.size()>MAX_UNITS)throw invalid("UNIT_LIMIT");var copy=List.copyOf(values);for(String value:copy)text(value);return copy;
    }
    public static void hash(String value) { if(value==null || !value.matches("[0-9a-f]{64}"))throw invalid("INVALID_HASH"); }
    public static void text(String value) { if(value==null || value.length()>4096)throw invalid("INVALID_TEXT"); }
    public static void path(String value) {
        text(value); if(value.isEmpty() || value.startsWith("/") || value.contains("\\") || value.contains(":")
                || Arrays.stream(value.split("/",-1)).anyMatch(p->p.isEmpty() || p.equals("..") || p.equals(".")))throw invalid("INVALID_PATH");
    }
    public static IllegalArgumentException invalid(String code) { return new IllegalArgumentException(code); }
}
