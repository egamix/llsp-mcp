package com.luciadmcp.knowledge.retrieval;

import com.luciadmcp.knowledge.domain.*;
import java.util.*;
import static com.luciadmcp.knowledge.domain.ExactSymbolResult.Proof.*;
import static com.luciadmcp.knowledge.domain.SymbolSourceException.Code.*;

/** Canonical identity first; aliases can establish identity only after a complete bounded scan. */
public final class ExactSymbolResolver {
    private final SymbolSource source;
    public ExactSymbolResolver(SymbolSource source) { this.source=Objects.requireNonNull(source); }

    public ExactSymbolResult resolve(ExactSymbolQuery query) { return resolve(query,0); }
    /** Stable candidate paging; offset does not relax proof or work limits. */
    public ExactSymbolResult resolve(ExactSymbolQuery query,int offset) {
        if(offset<0 || offset>=query.candidateLimit())throw new IllegalArgumentException("INVALID_CONTINUATION");
        Objects.requireNonNull(query);
        var binding=source.binding();
        if(query.sourceSdkVersion().isPresent() && !query.sourceSdkVersion().get().equals(binding.sdkVersion()))
            throw new SymbolSourceException(UNKNOWN_SDK,"Requested source SDK is unavailable in this pinned source");
        if(query.buildId().isPresent() && !query.buildId().get().equals(binding.buildId()))
            throw new SymbolSourceException(BUILD_UNAVAILABLE,"Requested build is unavailable in this pinned source");
        String text=query.symbol().strip();
        var canonical=source.canonical(text);
        if(canonical.isPresent()) {
            var exact=match(canonical.get(),"canonical");
            return result(query,fits(List.of(),exact)?List.of(exact):List.of(),1,1,true,true);
        }
        if(!query.includeAliases())return result(query,List.of(),0,1,true,true);
        var matches=new ArrayList<ExactSymbolResult.Match>();
        int count=0,work=1;String cursor="";boolean complete=false,signature=true;
        // Every alias match has a simple name equal to the query's last name segment, so a by-name lookup
        // examines the same candidates as a full scan.
        String name=simpleNameOf(text);
        int limit=Math.min(10000,query.workLimit()-work);
        var named=name==null || limit<1?Optional.<List<StoredCatalogRecord>>empty():source.bySimpleName(name,limit);
        if(named.isPresent()) {
            for(var stored:named.get()) {
                work++;
                if(alias(text,stored.record())) {
                    count++;
                    var candidate=match(stored,"alias");
                    if(count>offset && matches.size()<query.pageSize() && fits(matches,candidate))matches.add(candidate);
                    signature &= !callable(stored.record()) || text.endsWith(")");
                    if(count>=query.candidateLimit())return result(query,matches,count,work,false,signature);
                }
            }
            return result(query,matches,count,work,named.get().size()<limit,signature);
        }
        scan: while(work<query.workLimit()) {
            int batch=Math.min(256,query.workLimit()-work);
            var records=source.after(cursor,batch);
            for(var stored:records) {
                cursor=stored.recordId();work++;
                if(alias(text,stored.record())) {
                    count++;
                    var candidate=match(stored,"alias");
                    if(count>offset && matches.size()<query.pageSize() && fits(matches,candidate))matches.add(candidate);
                    signature &= !callable(stored.record()) || text.endsWith(")");
                    // Candidate work must not grow with page size. Incomplete scans never prove uniqueness.
                    if(count>=query.candidateLimit())break scan;
                }
            }
            if(records.size()<batch) { complete=true;break; }
        }
        return result(query,matches,count,work,complete,signature);
    }
    private ExactSymbolResult result(ExactSymbolQuery q,List<ExactSymbolResult.Match> matches,int count,int work,boolean complete,boolean sufficient) {
        var proof=count>1?AMBIGUOUS:!complete || count==1&&(!sufficient || matches.isEmpty())?INCOMPLETE_EVIDENCE:count==1?EXACT:UNKNOWN_IN_SCOPE;
        String reason=proof==UNKNOWN_IN_SCOPE?"Unknown within this pinned source":proof==INCOMPLETE_EVIDENCE?"Insufficient signature or bounded work/payload exhausted":proof==AMBIGUOUS?"Competing source candidates":"Exact within this source";
        return new ExactSymbolResult(source.binding(),q.targetSdkVersion(),proof,matches,count,work,complete,!complete||count>matches.size(),reason);
    }
    private ExactSymbolResult.Match match(StoredCatalogRecord stored,String by) {
        var r=stored.record();
        var locator=new SourceLocator(SourceLocator.Kind.SOURCE,r.relativePath(),r.anchor().isEmpty()?Optional.empty():Optional.of(r.anchor()),"");
        return new ExactSymbolResult.Match(stored.recordId(),SymbolCoordinate.from(r),locator,source.binding(),by);
    }
    // Conservative JSON framing allowance; transport still enforces its final serialized cap.
    private static boolean fits(List<ExactSymbolResult.Match> existing,ExactSymbolResult.Match next) {
        long bytes=4096+encodedBytes(next);
        for(var match:existing)bytes+=encodedBytes(match);
        return bytes<=1_048_576;
    }
    private static long encodedBytes(ExactSymbolResult.Match match) {
        return 512L+6L*(match.recordId().getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                +match.symbol().serialize().getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                +match.locator().relativePath().getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                +match.locator().anchor().orElse("").getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                +match.source().sdkVersion().getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                +match.source().buildId().getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
    }
    private static boolean callable(CatalogRecord r) { return r.kind().equals("METHOD")||r.kind().equals("CONSTRUCTOR"); }
    private static boolean alias(String query,CatalogRecord r) {
        String key=normalize(r.canonicalKey()),q=aliasForm(query);
        if(q==null || key==null)return false;
        int hash=key.indexOf('#');
        String owner=hash<0?key:key.substring(0,hash);
        // Qualified owners stay qualified. A missing owner never searches unrelated members.
        var owners=ownerNames(owner,r.relativePath());
        if(hash<0)return r.kind().equals("TYPE") && owners.contains(q);
        String member=key.substring(hash+1);
        int open=member.indexOf('(');String name=r.simpleName();
        member=name+(open<0?"":member.substring(open));
        for(String ownerName:owners)for(String prefix:List.of(ownerName+"#",ownerName+".")) {
            if(q.equals(prefix+member))return true;
            if(callable(r) && q.equals(prefix+name))return true;
            if(q.startsWith(prefix+name+"(") && callable(r) && open>=0
                    && sameParameters(q.substring((prefix+name).length()),member.substring(name.length())))return true;
        }
        return false;
    }
    /** Query as written in Java source: generics erased, and '$' binary names read as nested-type dots. */
    private static String aliasForm(String query) {
        String q=normalize(query);
        return q==null?null:q.replace('$','.');
    }
    /**
     * Names a type can be written as: its qualified name, and every dotted suffix that starts at a type
     * boundary ({@code Builder}, {@code TLspIconStyle.Builder}). The package comes from the record's
     * Javadoc page path; when that does not prefix the name, only the last segment is a short name.
     */
    private static Set<String> ownerNames(String owner,String relativePath) {
        var names=new LinkedHashSet<String>();names.add(owner);
        int slash=relativePath.lastIndexOf('/');
        String pkg=slash<0?"":relativePath.substring(0,slash).replace('/','.');
        String local=!pkg.isEmpty() && owner.startsWith(pkg+".")?owner.substring(pkg.length()+1):owner.substring(owner.lastIndexOf('.')+1);
        for(String rest=local;;rest=rest.substring(rest.indexOf('.')+1)) {
            names.add(rest);
            if(rest.indexOf('.')<0)break;
        }
        return names;
    }
    /** Positional parameter match; a type may be more or less qualified, but only at a segment boundary. */
    private static boolean sameParameters(String query,String stored) {
        if(!query.startsWith("(") || !query.endsWith(")"))return false;
        String[] q=query.substring(1,query.length()-1).split(",",-1),s=stored.substring(1,stored.length()-1).split(",",-1);
        if(q.length!=s.length)return false;
        for(int i=0;i<q.length;i++)
            if(!(q[i].equals(s[i]) || qualifies(q[i],s[i]) || qualifies(s[i],q[i])))return false;
        return true;
    }
    private static final java.util.regex.Pattern QUALIFIER=java.util.regex.Pattern.compile("\\p{javaJavaIdentifierStart}\\p{javaJavaIdentifierPart}*(?:\\.\\p{javaJavaIdentifierStart}\\p{javaJavaIdentifierPart}*)*");
    /** {@code longer} is {@code shorter} with a well-formed qualifier in front, such as {@code a.b.X} for {@code X}. */
    private static boolean qualifies(String longer,String shorter) {
        int cut=longer.length()-shorter.length()-1;
        return !shorter.isEmpty() && cut>0 && longer.endsWith("."+shorter) && QUALIFIER.matcher(longer.substring(0,cut)).matches();
    }
    private static String simpleNameOf(String query) {
        String q=aliasForm(query);
        if(q==null)return null;
        int open=q.indexOf('(');if(open>=0)q=q.substring(0,open);
        int hash=q.lastIndexOf('#');String name=hash>=0?q.substring(hash+1):q.substring(q.lastIndexOf('.')+1);
        return name.isEmpty()?null:name;
    }
    /** Erase generic arguments and normalize Java varargs without changing case or owner scope. */
    private static String normalize(String value) {
        StringBuilder out=new StringBuilder();int depth=0;
        for(int i=0;i<value.length();i++) {
            char c=value.charAt(i);
            if(c=='<' && !value.startsWith("<init>",i)) { depth++;continue; }
            if(c=='>' && depth>0) { depth--;continue; }
            if(depth==0 && !Character.isWhitespace(c))out.append(c);
        }
        if(depth!=0)return null;
        return out.toString().replace("...","[]");
    }
}


