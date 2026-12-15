package com.luciadmcp.knowledge.mcp;

import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.retrieval.InheritedMembers;
import java.lang.reflect.*;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Facts about types and members that {@code check_symbols} adds under read-tools/4, read from the stored Javadoc
 * of the pinned build: modifiers from the signature, the JDK classes a type extends or implements (Javadoc links them
 * to the JDK documentation), the abstract methods a subclass must implement, and sample files by class name.
 *
 * <p>Members inherited from a JDK class are not in the catalog. They are looked up by reflection on the Java runtime
 * that serves the request, which is evidence about the JDK API, not about the SDK build.
 */
final class TypeFacts {
    /** Most members examined when listing the methods to implement. */
    static final int MAX_MEMBERS = 1000;
    /** Most methods returned in a {@code toImplement} list. */
    static final int MAX_TO_IMPLEMENT = 50;
    private static final Set<String> MODIFIERS = Set.of("public", "protected", "private", "static", "final", "abstract",
            "default", "synchronized", "native", "sealed", "non-sealed", "strictfp", "transient", "volatile");
    private static final Pattern JDK_DOC = Pattern.compile("https?://docs\\.oracle\\.com/.*?/api/(.+)\\.html(?:#.*)?");
    private static final Set<String> OBJECT_METHODS = Set.of("equals(Object)", "hashCode()", "toString()");

    private final DocumentationSource content;
    private final SymbolSource symbols;
    private final RelationshipStore relations;
    private final Runnable charge;

    TypeFacts(DocumentationSource content, SymbolSource symbols, RelationshipStore relations, Runnable charge) {
        this.content = content;
        this.symbols = symbols;
        this.relations = relations;
        this.charge = charge;
    }

    // --- Stored Javadoc --------------------------------------------------------------------------------------

    /** Blocks of the record's first stored section; empty when nothing is stored. */
    List<DocumentationPayload.Block> blocks(String recordId) {
        charge.run();
        var page = content.sectionPage(recordId, 0, 1);
        if (page.isEmpty() || page.get().sections().isEmpty()) return List.of();
        return page.get().sections().getFirst().blocks();
    }

    static String signature(List<DocumentationPayload.Block> blocks) {
        for (var b : blocks) if (b.label().equals("signature") && !b.text().isBlank()) return b.text().strip().replaceAll("\\s+", " ");
        return null;
    }

    static boolean isInterface(String typeSignature) {
        return typeSignature != null && declaration(typeSignature).matches("(?s).*\\binterface\\b.*");
    }

    /** An abstract class or an interface; annotation types are neither, nobody implements their elements. */
    static boolean isAbstractType(String typeSignature) {
        if (typeSignature == null || declaration(typeSignature).contains("@interface")) return false;
        return isInterface(typeSignature) || modifiers(typeSignature).contains("abstract");
    }

    /** The part of a type signature before its extends/implements/permits clauses. */
    private static String declaration(String signature) {
        return signature.split("\\b(?:extends|implements|permits)\\b", 2)[0];
    }

    /** Leading Java modifiers of a signature, as written; annotations are skipped. */
    static List<String> modifiers(String signature) {
        var out = new ArrayList<String>();
        if (signature == null) return out;
        for (String token : signature.strip().split("\\s+")) {
            if (token.startsWith("@")) continue;
            if (!MODIFIERS.contains(token)) break;
            out.add(token);
        }
        return out;
    }

    /**
     * Modifiers of a member, with the ones Java implies for interface members: methods without a body are
     * {@code public abstract}, fields {@code public static final}.
     */
    static List<String> memberModifiers(String signature, String kind, boolean inInterface) {
        var mods = new ArrayList<>(modifiers(signature));
        if (!inInterface) return mods;
        if (kind.equals("METHOD")) {
            if (!mods.contains("private") && !mods.contains("public")) mods.addFirst("public");
            if (!mods.contains("default") && !mods.contains("static") && !mods.contains("private") && !mods.contains("abstract")) mods.add("abstract");
        } else if (kind.equals("FIELD")) {
            for (String m : List.of("public", "static", "final")) if (!mods.contains(m)) mods.add(m);
        }
        return mods;
    }

    /**
     * The exception types a method or constructor declares in its {@code throws} clause, in order: the qualified name when a
     * {@code THROWS_TYPE} edge resolves the type, otherwise as written (a type variable such as {@code E} stays {@code E}).
     * Javadoc {@code @throws} tags outside the clause are not listed.
     */
    List<String> throwsOf(StoredCatalogRecord record) {
        var written = throwsClause(signature(blocks(record.recordId())));
        if (written.isEmpty()) return written;
        var resolved = new ArrayList<String>();
        try {
            charge.run();
            for (var n : relations.neighbors(record.recordId(), Set.of(RelationshipType.THROWS_TYPE), 1000).items())
                if (n.outgoing()) symbols.byRecordId(n.recordId()).ifPresent(t -> resolved.add(t.record().canonicalKey()));
        } catch (UnsupportedOperationException e) { return written; }
        var out = new ArrayList<String>();
        for (String name : written) {
            var matches = resolved.stream().filter(key -> key.equals(name) || key.endsWith("." + name)).toList();
            out.add(matches.size() == 1 ? matches.getFirst() : name);
        }
        return out;
    }

    /** The names after {@code throws} in a member signature, as written, without generic arguments' commas splitting them. */
    static List<String> throwsClause(String signature) {
        if (signature == null) return List.of();
        int open = signature.indexOf('('), depth = 0, close = -1;
        if (open < 0) return List.of();
        for (int i = open; i < signature.length(); i++) {
            char c = signature.charAt(i);
            if (c == '(') depth++;
            else if (c == ')' && --depth == 0) { close = i; break; }
        }
        if (close < 0) return List.of();
        var m = Pattern.compile("\\bthrows\\s+(.*)$").matcher(signature.substring(close + 1));
        if (!m.find()) return List.of();
        var out = new ArrayList<String>();
        var current = new StringBuilder();
        depth = 0;
        for (char c : m.group(1).toCharArray()) {
            if (c == '<') depth++;
            else if (c == '>') depth--;
            if (c == ',' && depth == 0) { out.add(current.toString().strip());current.setLength(0); }
            else current.append(c);
        }
        out.add(current.toString().strip());
        return out.stream().map(n -> n.replaceAll("<.*>", "").strip()).filter(n -> !n.isEmpty()).toList();
    }

    /** Modifiers of a catalog record, from its stored signature and its owner's; empty when nothing is stored. */
    List<String> modifiersOf(StoredCatalogRecord record) { return modifiersOf(record, null); }

    /** @param interfaceMembers receives the record's ID when it is a member of an interface */
    List<String> modifiersOf(StoredCatalogRecord record, java.util.Set<String> interfaceMembers) {
        var sig = signature(blocks(record.recordId()));
        if (sig == null) return List.of();
        if (record.record().kind().equals("TYPE")) return modifiers(sig);
        var owner = symbols.canonical(record.record().typeFqn());
        boolean inInterface = owner.isPresent() && isInterface(signature(blocks(owner.get().recordId())));
        if (inInterface && interfaceMembers != null) interfaceMembers.add(record.recordId());
        return memberModifiers(sig, record.record().kind(), inInterface);
    }

    /** Qualified names of the JDK types each SDK type in {@code typeIds} names in its header, in order, then Object. */
    List<String> jdkSupertypes(List<String> typeIds) {
        var out = new LinkedHashSet<String>();
        for (String id : typeIds)
            for (var b : blocks(id)) {
                String label = b.label();
                if (!label.equals("signature") && !label.equals("all implemented interfaces") && !label.equals("all superinterfaces")) continue;
                for (var link : b.links()) {
                    var m = JDK_DOC.matcher(link.originalTarget());
                    if (m.matches()) out.add(jdkName(m.group(1)));
                }
            }
        out.remove("java.lang.Object");
        out.add("java.lang.Object");
        return List.copyOf(out);
    }

    /** {@code java.desktop/javax/swing/AbstractAction} to {@code javax.swing.AbstractAction}. */
    static String jdkName(String path) {
        var parts = new ArrayList<>(List.of(path.split("/")));
        if (parts.size() > 1 && parts.getFirst().contains(".")) parts.removeFirst();
        return String.join(".", parts);
    }

    // --- JDK members -----------------------------------------------------------------------------------------

    /** A JDK member: its declaring class, key {@code Class#name(SimpleParams)} and modifiers. */
    record JdkMember(String declaringType, String key, List<String> modifiers) {
        String member() { return key.substring(key.indexOf('#') + 1); }
    }

    /**
     * Public and protected methods and fields named like {@code member} that the classes inherit, nearest first, one
     * per signature. With a parameter list only overloads with those parameter types (simple or qualified names)
     * match; without one every overload matches.
     */
    static List<JdkMember> jdkMembers(List<String> classes, String member) {
        int open = member.indexOf('(');
        String name = open < 0 ? member : member.substring(0, open);
        List<String> params = open < 0 || !member.endsWith(")") ? null : parameters(member.substring(open + 1, member.length() - 1));
        var found = new LinkedHashMap<String, JdkMember>();
        for (String c : classes) {
            Class<?> start = load(c);
            if (start == null) continue;
            var queue = new ArrayDeque<Class<?>>(List.of(start));
            var seen = new HashSet<Class<?>>();
            while (!queue.isEmpty()) {
                Class<?> type = queue.poll();
                if (!seen.add(type)) continue;
                for (Method m : type.getDeclaredMethods()) {
                    if (m.isSynthetic() || m.isBridge() || !m.getName().equals(name) || !visible(m.getModifiers())) continue;
                    var types = Arrays.stream(m.getParameterTypes()).map(TypeFacts::simple).toList();
                    if (params != null && !sameParameters(params, types)) continue;
                    String sig = name + "(" + String.join(",", types) + ")";
                    found.putIfAbsent(sig, new JdkMember(type.getName().replace('$', '.'), type.getName().replace('$', '.') + "#" + sig, mods(m.getModifiers(), type.isInterface() && !m.isDefault() && !Modifier.isStatic(m.getModifiers()))));
                }
                if (open < 0)
                    for (Field f : type.getDeclaredFields())
                        if (!f.isSynthetic() && f.getName().equals(name) && visible(f.getModifiers()))
                            found.putIfAbsent(name, new JdkMember(type.getName().replace('$', '.'), type.getName().replace('$', '.') + "#" + name, mods(f.getModifiers(), false)));
                if (type.getSuperclass() != null) queue.add(type.getSuperclass());
                queue.addAll(List.of(type.getInterfaces()));
            }
        }
        return List.copyOf(found.values());
    }

    private static boolean visible(int modifiers) { return Modifier.isPublic(modifiers) || Modifier.isProtected(modifiers); }

    private static List<String> mods(int modifiers, boolean implicitAbstract) {
        var out = new ArrayList<>(List.of(Modifier.toString(modifiers & (Modifier.methodModifiers() | Modifier.fieldModifiers())).split(" ")));
        out.removeIf(String::isBlank);
        if (implicitAbstract && !out.contains("abstract")) out.add("abstract");
        return out;
    }

    private static String simple(Class<?> type) {
        String n = type.getCanonicalName() == null ? type.getName() : type.getCanonicalName();
        int lt = n.indexOf('<');
        if (lt >= 0) n = n.substring(0, lt);
        String dims = "";
        while (n.endsWith("[]")) { dims += "[]"; n = n.substring(0, n.length() - 2); }
        return n.substring(n.lastIndexOf('.') + 1) + dims;
    }

    /** Parameter types as simple names, generics erased and varargs as arrays. */
    static List<String> parameters(String text) {
        var out = new ArrayList<String>();
        var clean = new StringBuilder();
        int depth = 0;
        for (char ch : text.toCharArray()) {
            if (ch == '<') depth++;
            else if (ch == '>') depth--;
            else if (depth == 0 && !Character.isWhitespace(ch)) clean.append(ch);
        }
        if (clean.isEmpty()) return out;
        for (String p : clean.toString().replace("...", "[]").split(",")) {
            String dims = "";
            while (p.endsWith("[]")) { dims += "[]"; p = p.substring(0, p.length() - 2); }
            out.add(p.substring(p.lastIndexOf('.') + 1).replace('$', '.') + dims);
        }
        return out;
    }

    private static boolean sameParameters(List<String> query, List<String> declared) {
        if (query.size() != declared.size()) return false;
        for (int i = 0; i < query.size(); i++) {
            String q = query.get(i), d = declared.get(i);
            if (!(q.equals(d) || d.endsWith("." + q) || q.endsWith("." + d))) return false;
        }
        return true;
    }

    /** A JDK class or interface; nested names may be written with dots. Never initialized. */
    static Class<?> load(String name) {
        if (!name.startsWith("java.") && !name.startsWith("javax.") && !name.startsWith("jdk.") && !name.startsWith("org.w3c.") && !name.startsWith("org.xml.")) return null;
        String n = name;
        while (true) {
            try { return Class.forName(n, false, ClassLoader.getPlatformClassLoader()); }
            catch (ClassNotFoundException | LinkageError e) {
                int dot = n.lastIndexOf('.');
                if (dot < 0) return null;
                n = n.substring(0, dot) + "$" + n.substring(dot + 1);
            }
        }
    }

    // --- Methods to implement --------------------------------------------------------------------------------

    /** Abstract methods a concrete subclass of the type must implement; {@code complete} is false when capped. */
    record ToImplement(List<String> methods, boolean complete) {}

    /**
     * For an abstract class or interface: every abstract method of it and its SDK supertypes that no class in the
     * lineage implements and no interface gives a default for, as the declaring canonical key, nearest first. JDK
     * supertypes are not included. Null for a concrete type.
     */
    ToImplement toImplement(StoredCatalogRecord type) {
        if (!isAbstractType(signature(blocks(type.recordId())))) return null;
        var lineage = new InheritedMembers(symbols, relations).lineage(type.recordId());
        // Signature -> position in the lineage of its nearest declaration (0 = the type itself).
        var concrete = new HashMap<String, Integer>();
        for (String m : OBJECT_METHODS) concrete.put(m, Integer.MAX_VALUE);
        record Abstract(String key, int depth, boolean isPublic) {}
        var abstracts = new LinkedHashMap<String, Abstract>();
        int examined = 0;
        boolean complete = true;
        for (int depth = 0; depth < lineage.size(); depth++) {
            String id = lineage.get(depth);
            var owner = symbols.byRecordId(id);
            if (owner.isEmpty()) continue;
            boolean inInterface = isInterface(signature(blocks(id)));
            // Constants can outnumber methods (ILcdGL); read every member and count only methods.
            var members = symbols.members(owner.get().record().canonicalKey(), 10000);
            if (members.isEmpty()) { complete = false; continue; }
            for (var m : members.get()) {
                if (!m.record().kind().equals("METHOD")) continue;
                if (++examined > MAX_MEMBERS) { complete = false; break; }
                String key = m.record().canonicalKey(), sig = key.substring(key.indexOf('#') + 1);
                var mods = memberModifiers(signature(blocks(m.recordId())), "METHOD", inInterface);
                if (mods.contains("static") || mods.contains("private")) continue;
                if (mods.contains("abstract")) abstracts.putIfAbsent(sig, new Abstract(key, depth, mods.contains("public")));
                else concrete.putIfAbsent(sig, depth);
            }
            if (examined > MAX_MEMBERS) break;
        }
        // A JDK superclass can implement an SDK interface method, such as JPanel's addPropertyChangeListener, but
        // only with the same or wider access: Object's protected clone() does not implement a public clone().
        var jdk = abstracts.isEmpty() ? List.<String>of() : jdkSupertypes(lineage);
        var out = new ArrayList<String>();
        for (var e : abstracts.entrySet()) {
            var a = e.getValue();
            if (implemented(e.getKey(), a.depth(), concrete)) continue;
            if (TypeFacts.jdkMembers(jdk, e.getKey()).stream().anyMatch(j -> !j.modifiers().contains("abstract")
                    && (j.modifiers().contains("public") || !a.isPublic()))) continue;
            if (out.size() == MAX_TO_IMPLEMENT) { complete = false; break; }
            out.add(a.key());
        }
        return new ToImplement(List.copyOf(out), complete);
    }

    private static final Pattern TYPE_VARIABLE = Pattern.compile("[A-Z][A-Z0-9]?(?:\\[\\])*");

    /**
     * Whether a concrete method implements {@code sig}, declared at lineage position {@code depth}: the same name and
     * parameters, or, for a generic method ({@code accept(T)}), a method in a nearer subtype whose other parameters
     * match ({@code accept(Level)}). An overload in the same type never counts.
     */
    static boolean implemented(String sig, int depth, Map<String, Integer> concrete) {
        if (concrete.containsKey(sig)) return true;
        int open = sig.indexOf('(');
        if (open < 0) return false;
        String name = sig.substring(0, open);
        var params = parameters(sig.substring(open + 1, sig.length() - 1));
        if (params.stream().noneMatch(p -> TYPE_VARIABLE.matcher(p).matches())) return false;
        for (var c : concrete.entrySet()) {
            if (c.getValue() >= depth) continue;
            String other = c.getKey();
            int o = other.indexOf('(');
            if (o < 0 || !other.substring(0, o).equals(name)) continue;
            var cp = parameters(other.substring(o + 1, other.length() - 1));
            if (cp.size() != params.size()) continue;
            boolean all = true;
            for (int i = 0; i < cp.size() && all; i++)
                all = params.get(i).equals(cp.get(i)) || TYPE_VARIABLE.matcher(params.get(i)).matches();
            if (all) return true;
        }
        return false;
    }

    // --- Members, near names and usage rules (Work Item 5.10) ------------------------------------------------

    /** Most member records read per type; larger types report their list as truncated. */
    static final int MAX_READ = 10000;
    /** Most member records ranked for near names across a type and its supertypes. */
    static final int MAX_NEAR_EXAMINED = 20000;

    /** The declared members of a type, at most {@link MemberFacts#MAX_MEMBERS}; {@code truncated} when it has more. */
    record Members(List<MemberFacts.Member> members, boolean truncated) {}

    Members members(StoredCatalogRecord type) {
        charge.run();
        var rows = symbols.members(type.record().canonicalKey(), MAX_READ);
        if (rows.isEmpty()) return new Members(List.of(), true);
        var all = MemberFacts.declared(rows.get());
        boolean truncated = all.size() > MemberFacts.MAX_MEMBERS || rows.get().size() == MAX_READ;
        return new Members(List.copyOf(all.subList(0, Math.min(all.size(), MemberFacts.MAX_MEMBERS))), truncated);
    }

    /**
     * Members of the type and its SDK supertypes whose names are closest to {@code member}, nearest declaration
     * first for equal names, at most {@link MemberFacts#MAX_NEAR}. Constructors are not suggested.
     */
    List<StoredCatalogRecord> nearNames(StoredCatalogRecord type, String member) {
        var lineage = new InheritedMembers(symbols, relations).lineage(type.recordId());
        var candidates = new ArrayList<StoredCatalogRecord>();
        for (String id : lineage) {
            charge.run();
            var owner = symbols.byRecordId(id);
            if (owner.isEmpty()) continue;
            var rows = symbols.members(owner.get().record().canonicalKey(), MAX_READ);
            if (rows.isEmpty()) continue;
            for (var r : rows.get()) {
                String kind = r.record().kind();
                if (kind.equals("METHOD") || kind.equals("FIELD") || kind.equals("ENUM_CONSTANT")) candidates.add(r);
            }
            if (candidates.size() >= MAX_NEAR_EXAMINED) break;
        }
        return MemberFacts.nearest(member, candidates, r -> MemberFacts.memberPart(r.record().canonicalKey()), MemberFacts.MAX_NEAR);
    }

    /** The type and its SDK supertypes: superclasses nearest first, then interfaces level by level. */
    List<String> lineage(String typeRecordId) {
        charge.run();
        return new InheritedMembers(symbols, relations).lineage(typeRecordId);
    }

    /** Rule sentences of one record's stored Javadoc. */
    List<MemberFacts.Rule> rulesOf(String recordId) {
        return MemberFacts.rules(blocks(recordId));
    }

    // --- Samples ---------------------------------------------------------------------------------------------

    /** Example records of the sample file for a class name such as {@code ControllerFactory} or {@code samples.x.ControllerFactory}. */
    List<String> sampleClass(String name) {
        String n = name.strip();
        int open = n.indexOf('(');
        if (open >= 0 || n.contains("#") || n.isEmpty()) return List.of();
        String simple = n.substring(n.lastIndexOf('.') + 1);
        if (simple.isEmpty() || !Character.isUpperCase(simple.charAt(0))) return List.of();
        charge.run();
        String path = n.contains(".") ? n.replace('.', '/') + ".java" : simple + ".java";
        var ids = content.exampleRecordsInFile(path, 3);
        if (ids.isEmpty() && n.contains(".")) ids = content.exampleRecordsInFile(simple + ".java", 3);
        return ids;
    }

    /** The relative path of an example record's source file, when stored. */
    String samplePath(String recordId) {
        charge.run();
        return content.knowledgeRecord(recordId).map(r -> r.locator().relativePath()).orElse(null);
    }
}
