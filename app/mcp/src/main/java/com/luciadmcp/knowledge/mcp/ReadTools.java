package com.luciadmcp.knowledge.mcp;

import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.retrieval.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import static com.luciadmcp.knowledge.mcp.Wire.map;

/** Shared transport/CLI application boundary. Owns envelopes, finite budgets and authenticated cursors. */
public final class ReadTools {
    public static final List<String> NAMES=List.of("search_knowledge","resolve_symbol","get_record","get_relationships","check_symbols","index_status");
    private final DocumentationSource content;
    private final SymbolSource symbols;
    private final CitedRetrieval search;
    private final RelationshipStore relationships;
    private final Status status;
    private final byte[] key;
    private final boolean complete;
    private final String coverageReason;
    /** What index_status reports about the served build; null when the caller has no published bundle. */
    public record Status(String state,IndexManifest manifest,com.fasterxml.jackson.databind.JsonNode report,String vectorFallback) {
        public Status(String state,IndexManifest manifest,com.fasterxml.jackson.databind.JsonNode report) { this(state,manifest,report,null); }
    }
    public ReadTools(DocumentationSource content,SymbolSource symbols,LexicalIndex index,byte[] key,boolean complete,String coverageReason) {
        this(content,symbols,index,null,null,key,complete,coverageReason);
    }
    public ReadTools(DocumentationSource content,SymbolSource symbols,LexicalIndex index,RelationshipStore relationships,Status status,
            byte[] key,boolean complete,String coverageReason) {
        this(content,symbols,index,relationships,status,Optional.empty(),key,complete,coverageReason);
    }
    public ReadTools(DocumentationSource content,SymbolSource symbols,LexicalIndex index,RelationshipStore relationships,Status status,
            Optional<CitedRetrieval.Vectors> vectors,byte[] key,boolean complete,String coverageReason) {
        this(content,symbols,index,relationships,status,vectors,Optional.empty(),key,complete,coverageReason);
    }
    /** @param reranker rescores the top hybrid hits; it changes their order only, never the response shape */
    public ReadTools(DocumentationSource content,SymbolSource symbols,LexicalIndex index,RelationshipStore relationships,Status status,
            Optional<CitedRetrieval.Vectors> vectors,Optional<Reranker> reranker,byte[] key,boolean complete,String coverageReason) {
        this.content=content;this.symbols=symbols;this.key=key.clone();this.complete=complete;this.coverageReason=coverageReason;
        this.relationships=relationships;this.status=status;
        this.search=new CitedRetrieval(content,symbols,index,vectors,reranker,key);
    }
    /** The contract versions this server answers, newest first; listed in the error for any other value. */
    static final List<String> VERSIONS=List.of(ContractVersions.COMPACT_INTERFACE,ContractVersions.INTERFACE,ContractVersions.CONTEXTUAL_INTERFACE,ContractVersions.LEGACY_INTERFACE);
    /** 32,768 bytes: under the size at which a client writes a tool result to a file instead of showing it (36.5 KB seen). */
    static final int COMPACT_RESPONSE_BYTES=32768;
    public Map<String,Object> call(String name,Map<String,Object> request) {
        var input=request==null?new LinkedHashMap<String,Object>():request;
        // A request without a version, or with null, is served as read-tools/5; an unknown version is refused.
        if(input.get("contractVersion")==null) { input=new LinkedHashMap<>(input);input.put("contractVersion",ContractVersions.COMPACT_INTERFACE); }
        else if(input.get("contractVersion") instanceof String v && !VERSIONS.contains(v)) {
            return error(name,input,"INVALID_REQUEST","contractVersion: "+RequestErrors.quote(v)+" is not supported. Supported: "+String.join(", ",VERSIONS)+". Leaving it out means "+ContractVersions.COMPACT_INTERFACE+".");
        }
        if(!compactVersion(input))return respond(name,input,null);
        // read-tools/5: short record IDs in, the same response with repeated and default values left out.
        var full=new LinkedHashMap<String,Object>(input);
        // A build is named by its first 16 characters after "b-", as responses give it, or in full.
        if(full.get("buildId") instanceof String build && SHORT_BUILD.matcher(build).matches()) {
            String active=content.binding().buildId();
            if(active!=null && CompactResponse.shortBuild(active).equals(build))full.put("buildId",active);
        }
        if(full.get("recordIds") instanceof List<?> ids)full.put("recordIds",ids.stream().map(v->v instanceof String s?fullId(s):v).toList());
        if(full.get("seed") instanceof String seed)full.put("seed",fullId(seed));
        var interfaceMembers=new HashSet<String>();
        return CompactResponse.of(respond(name,full,interfaceMembers),memo(this::shortId),
            new CompactResponse.Context(complete?null:coverageReason,interfaceMembers));
    }
    private static final java.util.regex.Pattern SHORT_BUILD=java.util.regex.Pattern.compile("b-[0-9a-f]{"+CompactResponse.SHORT_ID+"}");
    private static java.util.function.UnaryOperator<String> memo(java.util.function.UnaryOperator<String> f) {
        var seen=new HashMap<String,String>();return id->seen.computeIfAbsent(id,f);
    }
    private static final java.util.regex.Pattern SHORT_ID=java.util.regex.Pattern.compile("[0-9a-f]{"+CompactResponse.SHORT_ID+"}");
    /** The 16-character form when no other record of the build starts with it, otherwise the full ID. */
    private String shortId(String id) {
        String prefix=id.substring(0,CompactResponse.SHORT_ID);
        try {
            var ids=content.documentationIdsAfter(prefix,2);
            return !ids.isEmpty() && ids.getFirst().equals(id) && (ids.size()<2 || !ids.get(1).startsWith(prefix))?prefix:id;
        } catch(RuntimeException e) { return id; }
    }
    /** The record ID a short form stands for; anything else unchanged (an unknown or shared prefix is then not found). */
    private String fullId(String value) {
        if(!SHORT_ID.matcher(value).matches())return value;
        try {
            var ids=content.documentationIdsAfter(value,2);
            return !ids.isEmpty() && ids.getFirst().startsWith(value) && (ids.size()<2 || !ids.get(1).startsWith(value))?ids.getFirst():value;
        } catch(RuntimeException e) { return value; }
    }
    /** @param interfaceMembers receives the IDs of interface members whose modifiers a check_symbols verdict gives; null when not wanted */
    private Map<String,Object> respond(String name,Map<String,Object> input,Set<String> interfaceMembers) {
        Map<String,Object> result;boolean bound=false;
        try {
            if(!NAMES.contains(name))throw new RequestErrors.Refusal("No tool named "+RequestErrors.quote(name)+". Tools: "+String.join(", ",NAMES)+".");
            Wire.validate(name+".request",input);
            int requestBytes=Wire.bytes(input).length;
            if(requestBytes>8388608)throw new RequestErrors.Refusal("The request is "+RequestErrors.number(requestBytes)+" bytes; at most 8,388,608 are allowed.");
            var q=Wire.JSON.valueToTree(input);
            for(String field:List.of("query","symbol","seed","sourceSdkVersion","targetSdkVersion","buildId"))
                if(q.hasNonNull(field) && !q.path(field).asText().isEmpty())
                    try { ExactSymbolQuery.text(q.path(field).asText()); }
                    catch(IllegalArgumentException e) { throw new RequestErrors.Refusal(field+": must be plain text of at most 2,048 bytes, with no control characters or broken Unicode."); }
            var binding=content.binding();
            if(q.hasNonNull("sourceSdkVersion") && !q.path("sourceSdkVersion").asText().equals(binding.sdkVersion()))return error(name,input,"UNKNOWN_SDK",unknownSdk(input,binding.sdkVersion()));
            if(q.hasNonNull("buildId") && !q.path("buildId").asText().equals(binding.buildId()))return error(name,input,"BUILD_UNAVAILABLE",unknownBuild(input,binding.buildId()));
            bound=true;
            int page=q.path("pageSize").asInt(10),work=q.path("limits").path("work").asInt(5000),candidates=q.path("limits").path("candidates").asInt(1000);
            // read-tools/5 sizes get_record by the bytes the client receives, and by default keeps each result under what a client
            // shows in place of writing it to a file.
            boolean compactSizing=name.equals("get_record") && compactVersion(input),defaultBytes=!q.path("limits").hasNonNull("responseBytes");
            int millis=q.path("limits").path("executionMillis").asInt(defaultExecutionMillis(name)),bytes=q.path("limits").path("responseBytes").asInt(compactSizing?COMPACT_RESPONSE_BYTES:1048576);
            Budget budget=new Budget(work,millis);
            budget.compact=compactSizing;budget.defaultBytes=defaultBytes;budget.shorten=memo(this::shortId);budget.interfaceMembers=interfaceMembers;
            if(name.equals("get_record")) {
                if(strings(input,"recordIds").size()>candidates)return admittedError(name,input,"WORK_LIMIT",true,
                    "recordIds: "+count(strings(input,"recordIds").size(),"ID")+", at most "+RequestErrors.number(candidates)+" (limits.candidates) per call.");
                // Admit only when fetch's reservation leaves at least 8 KiB for content; fetch repeats this once records are known.
                // Under the default read-tools/5 budget fetch instead answers the records that fit and continues the rest.
                if(measure(budget,reservation(input,strings(input,"recordIds"),work,ReadTools::placeholder))>bytes-8192 && !(compactSizing && defaultBytes))
                    return admittedError(name,input,"PAYLOAD_TOO_LARGE",true,tooLarge(name,bytes));
            }
            result=switch(name) {
                case "search_knowledge" -> search(input,page,work,candidates,millis,bytes,budget);
                case "resolve_symbol" -> resolve(input,page,candidates,budget);
                case "get_record" -> fetch(input,page,bytes,budget);
                case "get_relationships" -> relationships(input,page,candidates,bytes,budget);
                case "check_symbols" -> check(input,candidates,budget);
                case "index_status" -> status(input);
                default -> throw new IllegalStateException();
            };
            // Includes SDK result wrapper and JSON-RPC framing allowance, using actual serialized bytes.
            if(name.equals("get_record")?measure(budget,result)>bytes:wrappedBytes(result)>bytes) {
                if(name.equals("get_record")) {
                    var records=(List<Map<String,Object>>)((Map<?,?>)result.get("data")).get("records");
                    for(int i=records.size()-1;i>=0 && measure(budget,result)>bytes;i--)
                        records.set(i,verdict((String)records.get(i).get("inputRecordId"),"PAYLOAD_TOO_LARGE","Serialized response budget"));
                    result.put("truncated",true);result.put("continuation",null);
                } else result=admittedError(name,input,"PAYLOAD_TOO_LARGE",true,tooLarge(name,bytes));
            }
            try { Wire.validate(name+".response",result); }
            catch(IllegalArgumentException e) { throw new RequestErrors.Refusal("The server built an answer that does not match its own schema; the request could not be answered."); }
            return result;
        } catch(CitedRetrieval.RetrievalException e) {
            String code=switch(e.failure()) {
                case SOURCE_MISMATCH -> "UNKNOWN_SDK";case BUILD_MISMATCH,INDEX_UNAVAILABLE -> "BUILD_UNAVAILABLE";
                case INVALID_CONTINUATION -> "INVALID_CONTINUATION";case WORK_LIMIT,CANDIDATE_LIMIT -> "WORK_LIMIT";
                case TIME_LIMIT -> "DEADLINE";case PAYLOAD_LIMIT -> "PAYLOAD_TOO_LARGE";default -> "INCOMPATIBLE_BUILD";
            };
            return admittedError(name,input,code,bound,retrievalMessage(e.failure(),name,input));
        } catch(Limit e) { return admittedError(name,input,e.code,bound,e.message!=null?e.message:limitMessage(e.code,name,input)); }
        catch(RequestErrors.Refusal e) { return admittedError(name,input,"INVALID_REQUEST",bound,e.getMessage()); }
        catch(IllegalArgumentException e) { return admittedError(name,input,"INVALID_REQUEST",bound,"The request is not valid."); }
        catch(SymbolSourceException e) { return admittedError(name,input,e.code().name().equals("BUILD_INVALID")?"INCOMPATIBLE_BUILD":"BUILD_UNAVAILABLE",bound,null); }
        catch(RuntimeException e) { return admittedError(name,input,"INTERNAL_ERROR",bound,null); }
    }
    private static String count(int n,String noun) { return RequestErrors.number(n)+" "+noun+(n==1?"":"s"); }
    private String unknownSdk(Map<String,Object> q,String served) {
        return "sourceSdkVersion "+RequestErrors.quote(text(q,"sourceSdkVersion",""))+" is not served. This server serves "+served+".";
    }
    private String unknownBuild(Map<String,Object> q,String active) {
        String shown=compactVersion(q)?CompactResponse.shortBuild(active):active;
        return "buildId "+RequestErrors.quote(text(q,"buildId",""))+" is not the active build. The active build is "+shown+".";
    }
    private static String tooLarge(String name,int bytes) {
        return "The response would be over "+RequestErrors.number(bytes)+" bytes (limits.responseBytes). "
            +(name.equals("get_record")?"Ask for fewer records or sectionIds, or send a higher limits.responseBytes.":"Ask for a smaller pageSize, or send a higher limits.responseBytes.");
    }
    private static int limit(Map<String,Object> q,String field,int fallback) {
        return q.get("limits") instanceof Map<?,?> l && l.get(field) instanceof Integer i?i:fallback;
    }
    /** What a limit stopped, its value, and what helps. */
    private String limitMessage(String code,String name,Map<String,Object> q) {
        return switch(code) {
            case "WORK_LIMIT" -> "limits.work: the work limit of "+RequestErrors.number(limit(q,"work",5000))+" was reached. A narrower request or a higher limits.work helps.";
            case "DEADLINE" -> "limits.executionMillis: the time limit of "+RequestErrors.number(limit(q,"executionMillis",defaultExecutionMillis(name)))+" ms was reached. A narrower request or a higher limits.executionMillis helps.";
            case "PAYLOAD_TOO_LARGE" -> tooLarge(name,limit(q,"responseBytes",name.equals("get_record") && compactVersion(q)?COMPACT_RESPONSE_BYTES:1048576));
            case "INVALID_CONTINUATION" -> continuation(q);
            case "CANCELLED" -> "The request was cancelled.";
            case "BUILD_UNAVAILABLE" -> "This build cannot answer this request: a part of it is not available.";
            default -> "The request was refused.";
        };
    }
    static final String INVALID_CONTINUATION_MESSAGE="This continuation does not belong to this request or build. Send the request again without it.";
    private static String continuation(Map<String,Object> q) {
        return q.get("continuation") instanceof String c && !c.isEmpty()?"continuation: "+RequestErrors.quote(c)+" does not belong to this request or build. Send the request again without it.":INVALID_CONTINUATION_MESSAGE;
    }
    private String retrievalMessage(CitedRetrieval.Failure failure,String name,Map<String,Object> q) {
        return switch(failure) {
            case SOURCE_MISMATCH -> q.get("sourceSdkVersion") instanceof String?unknownSdk(q,content.binding().sdkVersion()):"The catalog and the search index of this build do not match.";
            case BUILD_MISMATCH -> q.get("buildId") instanceof String?unknownBuild(q,content.binding().buildId()):"The requested build is not the active build.";
            case INDEX_UNAVAILABLE -> "The search index of this build is not available.";
            case INVALID_CONTINUATION -> continuation(q);
            case CANDIDATE_LIMIT -> "limits.candidates: the candidate limit of "+RequestErrors.number(limit(q,"candidates",1000))+" was reached. A narrower request or a higher limits.candidates helps.";
            case WORK_LIMIT -> limitMessage("WORK_LIMIT",name,q);
            case TIME_LIMIT -> limitMessage("DEADLINE",name,q);
            case PAYLOAD_LIMIT -> limitMessage("PAYLOAD_TOO_LARGE",name,q);
            default -> "This build cannot answer this request.";
        };
    }
    private static boolean contextualVersion(Map<String,Object> request) {
        return currentVersion(request) || request!=null && ContractVersions.CONTEXTUAL_INTERFACE.equals(request.get("contractVersion"));
    }
    /** read-tools/5 behaves as read-tools/4; only the response is compacted. */
    private static boolean currentVersion(Map<String,Object> request) {
        return request!=null && (ContractVersions.INTERFACE.equals(request.get("contractVersion")) || compactVersion(request));
    }
    private static boolean compactVersion(Map<String,Object> request) {
        return request!=null && ContractVersions.COMPACT_INTERFACE.equals(request.get("contractVersion"));
    }
    private static String toolVersion(Map<String,Object> request) {
        return contextualVersion(request) ? (String)request.get("contractVersion") : ContractVersions.LEGACY_INTERFACE;
    }
    static int defaultExecutionMillis(String name) { return name.equals("search_knowledge") || name.equals("check_symbols")?5000:1000; }
    public static int wrappedBytes(Map<String,Object> result) {
        return Wire.bytes(map("jsonrpc","2.0","id","f".repeat(8192),"result",
            map("content",List.of(map("type","text","text",new String(Wire.bytes(result),StandardCharsets.UTF_8))),"structuredContent",result,"isError",result.get("error")!=null))).length;
    }
    /** The size a response is held to: what the client receives under read-tools/5 (get_record), the wrapped read-tools/4 size otherwise. */
    private long measure(Budget budget,Map<String,Object> result) {
        return budget.compact?Wire.bytes(CompactResponse.of(result,budget.shorten,new CompactResponse.Context(complete?null:coverageReason,Set.of()))).length:wrappedBytes(result);
    }
    /** What one entry of {@code data.records} adds to {@link #measure}. */
    private long size(Budget budget,Map<String,Object> entry) {
        if(!budget.compact)return elementBytes(entry);
        var mini=map("tool","get_record","sdkVersion",content.binding().sdkVersion(),"buildId",content.binding().buildId(),"data",map("records",List.of(entry)));
        var records=(List<?>)((Map<?,?>)CompactResponse.of(mini,budget.shorten).get("data")).get("records");
        return Wire.bytes(records.getFirst()).length+1L;
    }
    private Map<String,Object> search(Map<String,Object> q,int page,int work,int candidates,int millis,int bytes,Budget budget) {
        var kinds=strings(q,"kinds");var filters=new HashMap<String,String>();
        opt(q,"sourceKind").ifPresent(v->filters.put("sourceKind",v));
        if(!kinds.isEmpty())filters.put("knowledgeKind",String.join(",",new TreeSet<>(kinds)));
        else if(!contextualVersion(q))filters.put("knowledgeKind","AUTHORITATIVE_FACT");
        // Earlier contract versions keep keyword-only search; the schema rejects HYBRID there.
        String mode=text(q,"mode",currentVersion(q) && search.hybrid()?"HYBRID":"LEXICAL");
        boolean hybrid=mode.equals("HYBRID");
        if(hybrid && !search.hybrid())throw new RequestErrors.Refusal("mode: \"HYBRID\" needs vector search, which this build does not have. Use \"LEXICAL\" or leave mode out.");
        boolean links=currentVersion(q) && relationships!=null;
        // Keyword search may use all the work it is given, so set some aside. A small limit goes to the search alone.
        int searchWork=links && work>=4*LINKED_WORK?work-LINKED_WORK:work;
        var p=search.search(new CitedRetrieval.Request(text(q,"query",""),filters,opt(q,"sourceSdkVersion"),opt(q,"buildId"),opt(q,"targetSdkVersion"),
            new CitedRetrieval.Limits(candidates,searchWork,millis,page,bytes-8192),text(q,"continuation",""),
            hybrid?CitedRetrieval.Mode.HYBRID:CitedRetrieval.Mode.LEXICAL));
        var items=new ArrayList<Map<String,Object>>();
        for(var i:p.items()) {
            var hit=itemWithCitations(i.record(),i.exactIdentity()?"EXACT":"NOT_APPLICABLE",i.exactIdentity()?"COORDINATE":mode.equals("BROWSE")?"BROWSE":i.matched().name(),i.snippet(),
                List.of(citation(i.record().id(),i.sectionId(),i.locator(),i.citation())));
            // Search hits only: one sentence from the record's own first section; read-tools/5 sends it instead of the snippet.
            i.summary().ifPresent(v->hit.put("summary",v));
            items.add(hit);
        }
        budget.used=p.workCharged();
        if(links)for(int i=0;i<Math.min(LINKED_HITS,items.size());i++)link(items.get(i),Set.copyOf(kinds),budget);
        var r=envelope("search_knowledge",q,p.symbolProof().name(),map("hits",items));
        finish(r,p.matchedCount(),p.countRelation().name(),budget.used,p.candidatesExamined(),p.truncated(),p.continuation(),items.isEmpty()?p.outcome().name():null,
            items.stream().map(i->(String)i.get("matchedBy")).distinct().toList());
        // Links are context: they give way before any hit does.
        for(int i=Math.min(LINKED_HITS,items.size())-1;i>=0 && wrappedBytes(r)>bytes;i--)if(items.get(i).containsKey("linked")) {
            items.get(i).put("linked",List.of());items.get(i).put("linkedTruncated",true);
        }
        return r;
    }
    static final int LINKED_HITS=5,LINKED_PER_HIT=6,LINKED_EXAMINED=4*LINKED_PER_HIT,LINKED_EDGES=10000,LINKED_TITLE_CAP=160;
    /** One lookup per hit, then at most two reads per linked record. */
    static final int LINKED_WORK=LINKED_HITS*(1+2*LINKED_EXAMINED);
    /** Adds the records one stored edge away from a hit. Best effort after a finished search: an exhausted budget leaves them out. */
    private void link(Map<String,Object> hit,Set<String> kinds,Budget budget) {
        var linked=new ArrayList<Map<String,Object>>();boolean truncated=false;int examined=0;
        try {
            budget.charge();
            if(relationships.servingBinding().filter(symbols.binding()::equals).isEmpty())throw new IllegalStateException("foreign relationship handle");
            var found=relationships.neighbors((String)hit.get("recordId"),LinkedRecords.TYPES,LINKED_EDGES);truncated=!found.complete();
            var neighbors=new ArrayList<>(found.items());
            neighbors.addAll(applicationCards((String)hit.get("recordId"),hit,budget));
            for(var n:LinkedRecords.ranked(neighbors)) {
                if(linked.size()==LINKED_PER_HIT || examined++==LINKED_EXAMINED) { truncated=true;break; }
                budget.charge();var record=content.knowledgeRecord(n.recordId()).orElseThrow(()->new IllegalStateException("MISSING_CONTENT"));
                if(!served(record) || !kinds.isEmpty() && !kinds.contains(record.knowledgeKind().name()))continue;
                budget.charge();var l=record.locator();
                linked.add(map("recordId",record.id(),"recordType",record.recordType().name(),"sourceKind",record.sourceKind().orElse(null),
                    "relation",n.type().name(),"direction",n.outgoing()?"OUT":"IN","title",cap(describe(record).signature(),LINKED_TITLE_CAP),
                    "citation",map("relativePath",l.relativePath(),"anchor",l.anchor().orElse(null),"lines",l.lines().map(v->map("first",v.first(),"last",v.last())).orElse(null),"section",l.section().orElse(null))));
            }
        }catch(Limit e) { if(e.code.equals("CANCELLED"))throw e;truncated=true; }
        hit.put("linked",linked);hit.put("linkedTruncated",truncated);
    }
    /**
     * The sample cards whose application holds the file of an example hit, as incoming {@code APPLICATION_FILE} neighbors.
     * A method-level record has none of its own: the file-level record is the one of the top-level type, named by the path.
     */
    private List<RelationshipStore.Neighbor> applicationCards(String recordId,Map<String,Object> hit,Budget budget) {
        if(!"EXAMPLE".equals(hit.get("recordType")))return List.of();
        budget.charge();var example=content.knowledgeRecord(recordId);
        if(example.isEmpty() || !example.get().locator().relativePath().endsWith(".java"))return List.of();
        String path=example.get().locator().relativePath();
        String fileRecord=KnowledgeRecord.exampleId(example.get().sdkVersion(),path,path.replaceFirst("\\.java$","").replace('/','.'),"");
        if(fileRecord.equals(recordId))return List.of();
        budget.charge();
        return relationships.neighbors(fileRecord,Set.of(RelationshipType.APPLICATION_FILE),LINKED_EDGES).items().stream().filter(n->!n.outgoing()).toList();
    }
    private static boolean served(KnowledgeRecord r) {
        return r.governance().approval()==KnowledgeRecord.Approval.APPROVED && r.knowledgeKind()!=KnowledgeRecord.KnowledgeKind.CANDIDATE_LEARNING;
    }
    private Map<String,Object> resolve(Map<String,Object> q,int page,int candidates,Budget budget) {
        int offset=offset(q,"resolve",candidates);
        // read-tools/4 also accepts constructors as Owner#<init>(...) or new Owner(...).
        String symbol=currentVersion(q)?ConstructorForm.of(text(q,"symbol","")):text(q,"symbol","");
        var p=new ExactSymbolResolver(timed(budget)).resolve(new ExactSymbolQuery(symbol,!Boolean.FALSE.equals(q.get("includeAliases")),page,candidates,budget.max,
            opt(q,"sourceSdkVersion"),opt(q,"buildId"),opt(q,"targetSdkVersion")),offset);
        budget.used=p.workCharged();budget.check();
        boolean inherited=false;
        if(p.proof()==ExactSymbolResult.Proof.UNKNOWN_IN_SCOPE && offset==0 && currentVersion(q) && relationships!=null
                && !Boolean.FALSE.equals(q.get("includeAliases"))) {
            var found=new InheritedMembers(timed(budget),relationships).resolve(new ExactSymbolQuery(symbol,true,page,candidates,Math.max(1,budget.max-budget.used),
                opt(q,"sourceSdkVersion"),opt(q,"buildId"),opt(q,"targetSdkVersion")));
            budget.check();
            if(found.isPresent()) { budget.used+=found.get().work(); p=found.get().result(); inherited=true; }
        }
        if(currentVersion(q))p=single(p);
        var matches=new ArrayList<Map<String,Object>>();
        for(var m:p.matches()) {
            budget.charge();var record=content.knowledgeRecord(m.recordId()).orElseThrow(()->new IllegalStateException("MISSING_CONTENT"));
            matches.add(item(record,p.proof().name(),inherited?"INHERITED":m.matchedBy().equals("canonical")?"COORDINATE":"ALIAS",null,null));
        }
        int next=offset+matches.size();boolean more=next<p.candidatesMatched();
        // Inherited matches come from another query, so they are not paged.
        String cursor=more && !inherited && !matches.isEmpty()?cursor(q,"resolve",next):"";
        var r=envelope("resolve_symbol",q,p.proof().name(),map("matches",matches));
        finish(r,p.candidatesMatched(),p.complete()?"EXACT":"LOWER_BOUND",budget.used,p.candidatesMatched(),more||!p.complete(),cursor,matches.isEmpty()?p.proof().name():null,
            matches.stream().map(i->(String)i.get("matchedBy")).distinct().toList());return r;
    }
    private Map<String,Object> fetch(Map<String,Object> q,int page,int bytes,Budget budget) {
        var ids=strings(q,"recordIds");var selected=strings(q,"sectionIds");var offsets=sectionOffsets(q,ids);
        var records=new ArrayList<Map<String,Object>>();var continuing=new ArrayList<Map<String,Object>>();boolean truncated=false,contentBefore=false;
        // Admission uses the same measure as the final check in respond: the response is sized as if every record
        // not yet fetched were the larger of its longest verdict and its empty, continuing FOUND entry, and every cursor
        // its longest form. So the final check never fires, and a later record can always page instead of being dropped.
        var known=new HashMap<String,Optional<KnowledgeRecord>>();var limited=new HashMap<String,String>();
        for(String id:ids)try { budget.charge();known.put(id,content.knowledgeRecord(id).filter(r -> contextualVersion(q) || r.recordType()!=KnowledgeRecord.RecordType.EXPLANATION)); }catch(Limit e) { limited.put(id,e.code); }
        String cursorPlaceholder=longestCursor(q,ids);
        var slots=new HashMap<String,Map<String,Object>>();
        for(String id:ids) {
            var slot=placeholder(id);var r=known.getOrDefault(id,Optional.empty());
            if(r.isPresent() && r.get().governance().approval()==KnowledgeRecord.Approval.APPROVED && r.get().knowledgeKind()!=KnowledgeRecord.KnowledgeKind.CANDIDATE_LEARNING) {
                // A finished record is answered without a cursor.
                var empty=found(id,r.get(),"0".repeat(64),List.of(),offsets.get(id)==-1?null:cursorPlaceholder);if(size(budget,empty)>size(budget,slot))slot=empty;
            }
            slots.put(id,slot);
        }
        var answered=new ArrayList<String>(ids);var deferred=new HashSet<String>();
        var base=reservation(q,answered,budget.max,slots::get,ids);
        long used=measure(budget,base);
        if(used>bytes-8192) {
            // Not enough room for content. A request that set its own limit is refused; under the default budget the records that
            // fit are answered and the rest wait for the continuation; every requested ID keeps its place.
            if(!(budget.compact && budget.defaultBytes))throw new Limit("PAYLOAD_TOO_LARGE");
            // Every requested ID keeps its place; a finished record is its FOUND entry without sections.
            var open=new ArrayList<String>();for(String id:ids)if(offsets.get(id)!=-1)open.add(id);
            int fit=open.size();
            for(;fit>=1;fit--) {
                var trial=new HashMap<String,Map<String,Object>>(slots);
                for(int i=fit;i<open.size();i++)trial.put(open.get(i),waiting(open.get(i)));
                if(measure(budget,reservation(q,ids,budget.max,trial::get,ids))<=bytes-8192) { slots.putAll(trial);break; }
            }
            if(fit<1)throw new Limit("PAYLOAD_TOO_LARGE");
            deferred.addAll(open.subList(fit,open.size()));
            used=measure(budget,reservation(q,ids,budget.max,slots::get,ids));
        }
        for(String id:answered) {
            used-=size(budget,slots.get(id));int before=records.size();
            try {
                if(deferred.contains(id)) { records.add(slots.get(id));truncated=true;continue; }
                if(limited.containsKey(id))throw new Limit(limited.get(id));
                var maybe=known.get(id);
                if(maybe.isEmpty()) { records.add(verdict(id,"NOT_FOUND","No saved record in this source"));offsets.put(id,-1);continue; }
                var record=maybe.get();
                if(record.governance().approval()!=KnowledgeRecord.Approval.APPROVED || record.knowledgeKind()==KnowledgeRecord.KnowledgeKind.CANDIDATE_LEARNING) {
                    records.add(verdict(id,"INAPPLICABLE","Governance excludes this record"));offsets.put(id,-1);continue;
                }
                var sections=new ArrayList<DocumentationPayload.Section>();var starts=new ArrayList<Integer>();String hash=null;
                int start=offsets.get(id),index=Math.max(start,0)&SECTION_INDEX,line=Math.max(start,0)>>>8,next=start;
                boolean done=start==-1,more=false,first=start==0,withContent=Boolean.TRUE.equals(q.get("includeContent"));
                if(done) { budget.charge();hash=content.sectionPage(id,0,1).orElseThrow().documentContentHash(); }
                else {
                    var chosen=selected.isEmpty()?null:chosenSections(id,selected,budget);
                    // Estimate per section (each array element is additive in both serialized copies), then confirm exactly below.
                    // Under read-tools/5 a section's cost is the growth of the compacted entry.
                    long current=size(budget,found(id,record,"0".repeat(64),List.of(),cursorPlaceholder));
                    long estimate=used+current;
                    do {
                        budget.charge();var p=content.sectionPage(id,index,1).orElseThrow();hash=p.documentContentHash();
                        var whole=p.sections().getFirst();int here=index,resumed=line;index++;
                        more=p.continuation().isPresent();
                        if(chosen==null || chosen.contains(whole.id())) {
                            var section=whole;
                            if(!withContent)section=new DocumentationPayload.Section(whole.id(),whole.title(),whole.locator(),List.of(),whole.citation());
                            else if(resumed>0) { var all=new SectionPieces(whole);section=all.from(Math.min(resumed,all.size())); }
                            long cost=sectionCost(budget,id,record,sections,section,cursorPlaceholder,current);
                            boolean admitted=estimate+cost<=bytes;
                            // The first section of the first record with content may be larger than the whole response: send it in pieces.
                            if(!admitted && budget.compact && withContent && sections.isEmpty() && !contentBefore) {
                                var all=new SectionPieces(whole);
                                if(all.size()<=SectionPieces.MAX_ATOMS) {
                                    int from=Math.min(resumed,all.size()),lo=0,hi=all.size()-from;
                                    // The most lines that fit: size grows with each line.
                                    while(lo<hi) {
                                        int mid=(lo+hi+1)>>>1;
                                        if(estimate+sectionCost(budget,id,record,sections,all.piece(from,from+mid),cursorPlaceholder,current)<=bytes)lo=mid;else hi=mid-1;
                                    }
                                    if(lo>0 && from+lo<all.size()) {
                                        sections.add(all.piece(from,from+lo));starts.add(position(here,resumed));next=position(here,from+lo);more=true;break;
                                    }
                                    if(lo>0) { section=all.piece(from,all.size());cost=sectionCost(budget,id,record,sections,section,cursorPlaceholder,current);admitted=true; }
                                }
                            }
                            if(!admitted) { next=position(here,resumed);more=true;break; }
                            sections.add(section);starts.add(position(here,resumed));estimate+=cost;current+=cost;
                        }
                        next=position(index,0);line=0;
                    } while(more && sections.size()<page);
                }
                var found=found(id,record,hash,sections,more?cursorPlaceholder:null);
                while(!sections.isEmpty() && used+size(budget,found)>bytes) {
                    sections.removeLast();next=starts.removeLast();more=true;found=found(id,record,hash,sections,cursorPlaceholder);
                }
                // With no section admitted, a record pages from where it stands only when earlier records took the room;
                // when it is the first to carry content, its next section cannot fit in a response for this request's record IDs.
                boolean oversized=sections.isEmpty() && more && !contentBefore;
                if(oversized || used+size(budget,found)>bytes) {
                    records.add(verdict(id,"PAYLOAD_TOO_LARGE",oversized?"One section exceeds response budget":"Response budget taken by earlier records"));
                    offsets.put(id,-1);truncated=true;continue;
                }
                // read-tools/4: a type's first page lists its declared members, in the room the sections left.
                if(first && currentVersion(q)) { withMembers(found,record,used,bytes,budget);withApplication(found,record,used,bytes,budget); }
                offsets.put(id,more?next:-1);
                var specimen=envelope("get_record",q,"NOT_APPLICABLE",map("records",List.of(found)));
                try { Wire.validate("get_record.response",specimen); }
                catch(IllegalArgumentException incompatible) { records.add(verdict(id,"INAPPLICABLE","Stored content is not representable under the current wire schema"));offsets.put(id,-1);truncated=true;continue; }
                records.add(found);contentBefore|=!sections.isEmpty();
                if(more) { continuing.add(found);truncated=true; }
            } catch(Limit e) { records.add(verdict(id,"INAPPLICABLE",e.code));truncated=true; }
            finally { if(records.size()>before)used+=size(budget,records.getLast()); }
        }
        String next=offsets.values().stream().anyMatch(v->v>=0)?sectionCursor(q,offsets):"";
        for(var found:continuing)found.put("sectionContinuation",nullIfEmpty(next));
        var r=envelope("get_record",q,"NOT_APPLICABLE",map("records",records));
        finish(r,records.size(),"EXACT",budget.used,ids.size(),truncated,next,null,List.of());return r;
    }
    /** What the compacted entry grows by when {@code section} joins the sections already in it. */
    private long sectionCost(Budget budget,String id,KnowledgeRecord record,List<DocumentationPayload.Section> sections,DocumentationPayload.Section section,String cursor,long current) {
        if(!budget.compact)return elementBytes(section(section));
        var with=new ArrayList<>(sections);with.add(section);
        return size(budget,found(id,record,"0".repeat(64),with,cursor))-current;
    }
    /** A record the response had no room for: it is answered by the continuation. */
    private static Map<String,Object> waiting(String id) { return verdict(id,"PAYLOAD_TOO_LARGE","Response budget taken by earlier records"); }
    static final int SECTION_INDEX=255;
    private static int position(int index,int line) { return index|(line<<8); }
    private static final java.util.regex.Pattern SHORT_SECTION=java.util.regex.Pattern.compile("[0-9a-f]{16}");
    /**
     * The sections of a record that {@code sectionIds} select: an exact match on a named or full ID first; a 16-hex value
     * otherwise selects the one section whose ID starts with it. No match, or two or more, selects nothing.
     */
    private Set<String> chosenSections(String recordId,List<String> selected,Budget budget) {
        if(selected.stream().noneMatch(v->SHORT_SECTION.matcher(v).matches()))return Set.copyOf(selected);
        var all=new ArrayList<String>();
        for(int offset=0;offset<DocumentationPayload.MAX_SECTIONS;offset+=16) {
            budget.charge();var batch=content.sections(recordId,offset,16);
            for(var section:batch)all.add(section.id());
            if(batch.size()<16)break;
        }
        var chosen=new HashSet<String>();
        for(String value:selected) {
            if(all.contains(value)) { chosen.add(value);continue; }
            if(!SHORT_SECTION.matcher(value).matches())continue;
            var matches=all.stream().filter(id->id.startsWith(value)).toList();
            if(matches.size()==1)chosen.add(matches.getFirst());
        }
        return chosen;
    }
    private Map<String,Object> found(String id,KnowledgeRecord record,String hash,List<DocumentationPayload.Section> sections,String continuation) {
        var citations=sections.stream().map(section -> citation(id,section.id(),section.locator(),section.citation())).toList();
        if (record.recordType()!=KnowledgeRecord.RecordType.EXPLANATION || citations.isEmpty())
            citations=List.of(citation(id,sections.isEmpty()?null:sections.getFirst().id(),record.locator(),Optional.empty()));
        return map("inputRecordId",id,"status","FOUND","record",itemWithCitations(record,"NOT_APPLICABLE","NONE",null,citations),
            "documentContentHash",hash,"pageContentHash",ContentHashes.contentHash(DocumentationPayload.canonicalFields(sections)),
            "sections",sections.stream().map(ReadTools::section).toList(),"sectionContinuation",continuation);
    }
    /**
     * Adds {@code members} and {@code membersTruncated} to a FOUND type record. Best effort: the list is halved until
     * the record fits the response budget, marked truncated when the request budget runs out, and left out when even
     * an empty list does not fit. Other records are unchanged.
     */
    private void withMembers(Map<String,Object> found,KnowledgeRecord record,long used,int bytes,Budget budget) {
        if(record.recordType()!=KnowledgeRecord.RecordType.API)return;
        var src=timed(budget);
        var type=src.byRecordId(record.id());
        if(type.isEmpty() || !type.get().record().kind().equals("TYPE"))return;
        TypeFacts.Members listed;
        try { listed=new TypeFacts(content,src,relationships,budget::charge).members(type.get()); }
        catch(Limit e) { if(e.code.equals("CANCELLED"))throw e;listed=new TypeFacts.Members(List.of(),true); }
        var members=listed.members();boolean truncated=listed.truncated();
        while(true) {
            found.put("members",members.stream().map(m->map("kind",m.kind(),"signature",m.signature(),"recordId",m.recordId())).toList());
            found.put("membersTruncated",truncated);
            if(used+size(budget,found)<=bytes)return;
            if(members.isEmpty()) { found.remove("members");found.remove("membersTruncated");return; }
            members=members.subList(0,members.size()/2);truncated=true;
        }
    }
    /** Longest summary of an application file in the outline. */
    static final int APPLICATION_SUMMARY=120;
    /**
     * Adds {@code application} to a sample card's FOUND record: its files, each with role and a one-sentence summary, in
     * path order, and the folders of the shared helper files it uses with their file counts. Read from the card's
     * {@code APPLICATION_FILE} edges and the files' stored records. Best effort, as {@link #withMembers}: summaries go
     * first when the response is too large, then the whole field. Other records are unchanged.
     */
    private void withApplication(Map<String,Object> found,KnowledgeRecord record,long used,int bytes,Budget budget) {
        if(record.recordType()!=KnowledgeRecord.RecordType.GUIDE || relationships==null)return;
        var files=new TreeMap<String,Map<String,Object>>();var folders=new TreeMap<String,Integer>();
        try {
            budget.charge();
            if(relationships.servingBinding().filter(symbols.binding()::equals).isEmpty())return;
            var edges=relationships.neighbors(record.id(),Set.of(RelationshipType.APPLICATION_FILE),LINKED_EDGES);
            for(var n:edges.items()) {
                if(!n.outgoing())continue;
                String evidence=n.evidence();
                if(evidence.startsWith(SHARED_FOLDER+" ")) {
                    String[] parts=evidence.split(" ",3);
                    if(parts.length==3)folders.put(parts[2],Integer.parseInt(parts[1]));
                    continue;
                }
                files.put(n.path()+" "+n.recordId(),map("path",n.path(),"recordId",n.recordId(),"role",evidence.substring(0,Math.max(0,evidence.indexOf(' ')))));
            }
            if(files.isEmpty())return;
            for(var file:files.values()) {
                budget.charge();var example=content.knowledgeRecord((String)file.get("recordId"));
                if(example.isEmpty())continue;
                budget.charge();var first=content.sections(example.get().id(),0,1);
                if(!first.isEmpty())RecordSummary.of(example.get(),first.getFirst()).ifPresent(s->file.put("summary",RecordSummary.cut(s,APPLICATION_SUMMARY)));
            }
        }catch(Limit e) { if(e.code.equals("CANCELLED"))throw e; }
        if(files.isEmpty())return;
        var outline=map("files",new ArrayList<>(files.values()),"sharedFolders",folders.entrySet().stream().map(e->map("folder",e.getKey(),"files",e.getValue())).toList());
        found.put("application",outline);
        if(used+size(budget,found)<=bytes)return;
        files.values().forEach(f->f.remove("summary"));
        if(used+size(budget,found)>bytes)found.remove("application");
    }
    /** Evidence prefix of an {@code APPLICATION_FILE} link that records a shared folder (written at ingest). */
    static final String SHARED_FOLDER="SHARED_FOLDER";
    /** The response fetch sizes against before reading anything: every record as its largest verdict, every cursor at its longest. */
    private Map<String,Object> reservation(Map<String,Object> q,List<String> ids,int work,java.util.function.Function<String,Map<String,Object>> slot) { return reservation(q,ids,work,slot,ids); }
    /** @param asked every record ID of the request: the cursor holds a position for each, whichever are answered */
    private Map<String,Object> reservation(Map<String,Object> q,List<String> ids,int work,java.util.function.Function<String,Map<String,Object>> slot,List<String> asked) {
        var base=envelope("get_record",q,"NOT_APPLICABLE",map("records",ids.stream().map(slot).toList()));
        finish(base,ids.size(),"EXACT",work,ids.size(),true,longestCursor(q,asked),null,List.of());return base;
    }
    private String longestCursor(Map<String,Object> q,List<String> ids) {
        var longest=new LinkedHashMap<String,Integer>();for(String id:ids)longest.put(id,position(SECTION_INDEX,SectionPieces.MAX_ATOMS));return sectionCursor(q,longest);
    }
    /** The largest verdict a record not yet fetched can end as; sizes the rest of the response before it is fetched. */
    private static Map<String,Object> placeholder(String id) { return verdict(id,"PAYLOAD_TOO_LARGE","Stored content is not representable under the current wire schema"); }
    /**
     * What one array element adds to {@link #wrappedBytes}: its JSON in structuredContent plus the same JSON escaped
     * inside the text copy, each with a separating comma. Compact JSON makes this additive, so swapping one element
     * for another changes the wrapped size by exactly the difference.
     */
    static long elementBytes(Object element) {
        byte[] raw=Wire.bytes(element);
        return raw.length+1L+Wire.bytes(new String(raw,StandardCharsets.UTF_8)).length-2+1;
    }
    private SymbolSource timed(Budget budget) {
        return new SymbolSource() {
            public SymbolSourceBinding binding() { return symbols.binding(); }
            public Optional<StoredCatalogRecord> canonical(String key) { budget.check();return symbols.canonical(key); }
            public List<StoredCatalogRecord> after(String id,int limit) { budget.check();return symbols.after(id,limit); }
            public Optional<StoredCatalogRecord> byRecordId(String id) { budget.check();return symbols.byRecordId(id); }
            public Optional<List<StoredCatalogRecord>> bySimpleName(String name,int limit) { budget.check();return symbols.bySimpleName(name,limit); }
            public Optional<List<StoredCatalogRecord>> members(String key,int limit) { budget.check();return symbols.members(key,limit); }
            public void close() {}
        };
    }
    /** Seed may be a canonical key, a catalog record id, or anything resolve_symbol accepts; only an exact seed traverses. */
    private Map<String,Object> relationships(Map<String,Object> q,int page,int candidates,int bytes,Budget budget) {
        String seed=text(q,"seed","");
        String family=text(q,"family","SDK");
        boolean contextual=family.equals("CONTEXTUAL");
        if(family.equals("KNOWLEDGE_DEPENDENCY")) {
            var r=envelope("get_relationships",q,"NOT_APPLICABLE",map("nodes",List.of(),"nodeSummaries",List.of(),"edges",List.of()));
            finish(r,0,"EXACT",0,0,false,"","NOT_APPLICABLE",List.of());return trace(r,seed);
        }
        if(relationships==null || relationships.servingBinding().isEmpty() || !relationships.servingBinding().get().equals(symbols.binding()))throw new Limit("BUILD_UNAVAILABLE","The relationship graph of this build is not available.");
        budget.charge();
        // Example (Story 3.2) and guide (Story 3.5) records are graph nodes keyed by their record id.
        String key=content.knowledgeRecord(seed).filter(r -> contentNode(r) && (contextual || r.recordType()!=KnowledgeRecord.RecordType.EXPLANATION)).map(KnowledgeRecord::id)
            .or(()->symbols.canonical(seed).or(()->symbols.byRecordId(seed)).map(s->s.record().canonicalKey())).orElse(null);
        String matched="COORDINATE";
        if(key==null) {
            var p=new ExactSymbolResolver(timed(budget)).resolve(new ExactSymbolQuery(seed,true,10,candidates,Math.max(1,budget.max-budget.used),
                opt(q,"sourceSdkVersion"),opt(q,"buildId"),opt(q,"targetSdkVersion")));
            budget.used+=p.workCharged();budget.check();
            if(p.proof()==ExactSymbolResult.Proof.EXACT && p.matches().size()==1)
                key=symbols.byRecordId(p.matches().getFirst().recordId()).map(s->s.record().canonicalKey()).orElse(null);
            matched="ALIAS";
            if(key==null) {
                var r=envelope("get_relationships",q,p.proof().name(),map("nodes",List.of(),"nodeSummaries",List.of(),"edges",List.of()));
                finish(r,0,"EXACT",budget.used,p.candidatesMatched(),false,"",p.proof()==ExactSymbolResult.Proof.AMBIGUOUS?"NO_MATCH":p.proof().name(),List.of());return trace(r,seed);
            }
        }
        var types=new HashSet<RelationshipType>();for(String t:strings(q,"types"))types.add(RelationshipType.valueOf(t));
        var mode=TraversalRequest.Mode.valueOf(text(q,"mode","DIRECT"));
        long nanos=Math.min(5_000_000_000L,Math.max(1,budget.deadline-System.nanoTime()));
        var limits=new TraversalLimits(mode==TraversalRequest.Mode.DIRECT?1:q.get("depth") instanceof Integer d?d:3,
            q.get("visitedNodes") instanceof Integer v?v:1000,q.get("adjacencyRows") instanceof Integer a?a:5000,
            q.get("resultItems") instanceof Integer i?i:1000,page,nanos,TraversalLimits.DEFAULT.sqlSteps(),Math.min(TraversalLimits.MAX_RESPONSE_BYTES,Math.max(65536,bytes-16384)));
        var t=relationships.traverse(new TraversalRequest(key,mode,TraversalRequest.Direction.valueOf(text(q,"direction","OUT")),types,limits,text(q,"continuation",""),contextual));
        switch(t.status()) {
            case INVALID_CONTINUATION -> throw new Limit("INVALID_CONTINUATION");
            case EXECUTION_LIMIT -> throw new Limit("DEADLINE");
            default -> { }
        }
        var nodes=new ArrayList<String>();var edges=new ArrayList<Map<String,Object>>();
        for(var item:t.items()) {
            if(item.nodeKey()!=null) { if(nodes.size()<50)nodes.add(item.nodeKey()); continue; }
            var e=item.edge().edge();
            if(edges.size()<50)edges.add(map("edgeId",item.edge().edgeId(),"sourceId",e.sourceSymbol(),"targetId",e.targetSymbol(),"type",e.type().name(),
                "family",family,"proof","EXACT","originalToken",e.targetSymbol(),"candidates",List.of(),"reason",""));
        }
        // Summaries are best effort after a finished traversal: once the budget runs out, the rest carry only their key.
        var summaries=new ArrayList<Map<String,Object>>();boolean partial=false;
        for(String node:nodes) {
            if(!partial)try { summaries.add(nodeSummary(node,budget));continue; }catch(Limit e) { partial=true; }
            summaries.add(map("key",node,"recordId",null,"recordType",null,"kind",null,"signature",null,"summary",null,"locator",null));
        }
        boolean more=!t.continuation().isEmpty() || t.cutoff()!=TraversalResult.Cutoff.NONE;
        var r=envelope("get_relationships",q,"EXACT",map("nodes",nodes,"nodeSummaries",summaries,"edges",edges));
        finish(r,edges.size(),more?"LOWER_BOUND":"EXACT",budget.used+t.scannedRows(),t.visitedNodes(),more,t.continuation(),
            edges.isEmpty()?"NO_MATCH":null,List.of(matched));
        ((Map<String,Object>)r.get("trace")).put("workCharged",Math.min(50000,budget.used+t.scannedRows()));
        ((Map<String,Object>)r.get("trace")).put("candidatesExamined",Math.min(10000,t.visitedNodes()));
        if(partial)r.put("truncated",true);
        return trace(r,key);
    }
    static final int SUMMARY_SIGNATURE_CAP=512,SUMMARY_TEXT_CAP=300;
    /**
     * What a reached node is, from the pinned build's stored records only: catalog row (record ID, kind), knowledge record
     * (type, citation locator) and the first stored section (signature/description, or example title/summary). Absent
     * storage yields nulls, never a guess. Each store lookup charges one unit of request work.
     */
    private Map<String,Object> nodeSummary(String key,Budget budget) {
        String recordId=null,kind=null;
        budget.charge();var catalog=symbols.canonical(key);
        if(catalog.isPresent()) { recordId=catalog.get().recordId();kind=catalog.get().record().kind(); }
        budget.charge();var record=content.knowledgeRecord(recordId==null?key:recordId);
        if(recordId==null)record=record.filter(ReadTools::contentNode);
        if(recordId==null && record.isPresent())recordId=record.get().id();
        var about=new Description(null,null);
        if(record.isPresent() && served(record.get())) { budget.charge();about=describe(record.get()); }
        boolean example=record.isPresent() && contentNode(record.get());
        return map("key",key,"recordId",recordId,"recordType",record.map(r->r.recordType().name()).orElse(null),"sourceKind",record.flatMap(KnowledgeRecord::sourceKind).orElse(null),"kind",example?null:kind,
            "signature",about.signature(),"summary",about.summary(),"locator",record.map(r->locator(r.locator())).orElse(null));
    }
    private record Description(String signature,String summary) { }
    /** What a served record is, from its first stored section. */
    private Description describe(KnowledgeRecord record) {
        var page=content.sectionPage(record.id(),0,1);
        if(page.isEmpty() || page.get().sections().isEmpty())return new Description(null,null);
        var section=page.get().sections().getFirst();
        String title=section.title(),prose=switch(record.recordType()) { case EXAMPLE -> "summary";case EXPLANATION -> "explanation";
            // Guide sections: the section title, then the first sentence of its first prose paragraph.
            case GUIDE -> "text";default -> "description"; };
        if(record.recordType()==KnowledgeRecord.RecordType.EXAMPLE) { if(title.startsWith("Example "))title=title.substring("Example ".length()); }
        else if(prose.equals("description"))title=block(section,"signature");
        return new Description(cap(title,SUMMARY_SIGNATURE_CAP),cap(firstSentence(block(section,prose)),SUMMARY_TEXT_CAP));
    }
    /** Example and guide records have no catalog symbol; as graph nodes they are keyed by record id. */
    private static boolean contentNode(KnowledgeRecord r) {
        return r.recordType()==KnowledgeRecord.RecordType.EXAMPLE || r.recordType()==KnowledgeRecord.RecordType.GUIDE
                || r.recordType()==KnowledgeRecord.RecordType.EXPLANATION;
    }
    /** Text of the first nonblank block with this label, whitespace collapsed; null when absent. */
    private static String block(DocumentationPayload.Section section,String label) {
        for(var b:section.blocks())if(b.label().equals(label) && !b.text().isBlank())return b.text().strip().replaceAll("\\s+"," ");
        return null;
    }
    /** Javadoc's own rule: the first sentence ends at the first period followed by whitespace or the end of the text. */
    static String firstSentence(String text) {
        if(text==null)return null;
        for(int i=0;i<text.length();i++)if(text.charAt(i)=='.' && (i+1==text.length() || Character.isWhitespace(text.charAt(i+1))))return text.substring(0,i+1);
        return text;
    }
    static String cap(String text,int codePoints) {
        if(text==null || text.isEmpty())return null;
        if(text.codePointCount(0,text.length())<=codePoints)return text;
        return text.substring(0,text.offsetByCodePoints(0,codePoints-1)).stripTrailing()+"…";
    }
    private static String signature(ExactSymbolResult.Match m) {
        var c=m.symbol();String owner=c.owner().substring(c.owner().lastIndexOf('.')+1);
        return owner+"#"+c.member()+"("+String.join(",",c.parameterTypes().stream().map(t->t.substring(t.lastIndexOf('.')+1)).toList())+")";
    }
    private static Map<String,Object> trace(Map<String,Object> r,String normalized) {
        ((Map<String,Object>)r.get("trace")).put("normalizedQuery",normalized.length()>2048?normalized.substring(0,2048):normalized);return r;
    }
    /** read-tools/4: a method named without parameters that has exactly one overload is exact. */
    private static ExactSymbolResult single(ExactSymbolResult p) {
        if(p.proof()!=ExactSymbolResult.Proof.INCOMPLETE_EVIDENCE || !p.complete() || p.candidatesMatched()!=1 || p.matches().size()!=1)return p;
        return new ExactSymbolResult(p.source(),p.targetSdkVersion(),ExactSymbolResult.Proof.EXACT,p.matches(),1,p.workCharged(),true,false,"Exact within this source");
    }
    /** JDK members the type named in {@code symbol} inherits; empty when it names no SDK type or member. */
    private List<TypeFacts.JdkMember> jdkMembers(TypeFacts facts,String symbol,boolean anyParameters,Budget budget) {
        var type=memberOwner(symbol,budget);
        if(type.isEmpty())return List.of();
        String member=InheritedMembers.split(symbol)[1],name=MemberFacts.name(member);
        var lineage=new InheritedMembers(timed(budget),relationships).lineage(type.get().recordId());
        return TypeFacts.jdkMembers(facts.jdkSupertypes(lineage),anyParameters?name:member);
    }
    /**
     * The SDK type that owns the member {@code symbol} names, when the owner resolves to exactly one type and the
     * member is not a constructor; empty otherwise.
     */
    private Optional<StoredCatalogRecord> memberOwner(String symbol,Budget budget) {
        var parts=InheritedMembers.split(symbol);
        if(parts==null)return Optional.empty();
        var src=timed(budget);
        var owner=new ExactSymbolResolver(src).resolve(new ExactSymbolQuery(parts[0],true,10,100,Math.max(1,budget.max-budget.used),Optional.empty(),Optional.empty(),Optional.empty()));
        budget.used+=owner.workCharged();budget.check();
        if(owner.proof()!=ExactSymbolResult.Proof.EXACT || owner.matches().size()!=1)return Optional.empty();
        var type=src.byRecordId(owner.matches().getFirst().recordId());
        if(type.isEmpty() || !type.get().record().kind().equals("TYPE"))return Optional.empty();
        String name=MemberFacts.name(parts[1]);
        if(name.equals("<init>") || name.equals(type.get().record().simpleName()))return Optional.empty();
        return type;
    }
    /** read-tools/4: for an unknown member of a known type, the closest member names of it and its supertypes. */
    private String nearNames(TypeFacts reader,String symbol,Budget budget,List<String> ids) {
        var type=memberOwner(symbol,budget);
        if(type.isEmpty())return null;
        var near=reader.nearNames(type.get(),InheritedMembers.split(symbol)[1]);
        if(near.isEmpty())return null;
        ids.addAll(near.stream().map(StoredCatalogRecord::recordId).toList());
        return "No symbol with this name in source "+symbols.binding().sdkVersion()+"; near names: "+String.join(", ",near.stream().map(r->{
            String key=r.record().canonicalKey(),owner=key.substring(0,key.indexOf('#'));
            return owner.substring(owner.lastIndexOf('.')+1)+"#"+MemberFacts.memberPart(key);
        }).toList());
    }
    /** The symbol without its parameter list: {@code Owner#name}. */
    private static String byName(String symbol) {
        int open=symbol.indexOf('(');return open<0?symbol:symbol.substring(0,open);
    }
    /** SDK overloads of the named method, declared or inherited; empty when the name is unknown. */
    private List<ExactSymbolResult.Match> overloadMatches(String symbol,Budget budget) {
        var src=timed(budget);var name=byName(symbol);
        var q=new ExactSymbolQuery(name,true,50,1000,Math.max(1,budget.max-budget.used),Optional.empty(),Optional.empty(),Optional.empty());
        var p=new ExactSymbolResolver(src).resolve(q);budget.used+=p.workCharged();budget.check();
        if(p.proof()==ExactSymbolResult.Proof.UNKNOWN_IN_SCOPE) {
            var found=new InheritedMembers(src,relationships).resolve(q);
            if(found.isEmpty())return List.of();
            budget.used+=found.get().work();p=found.get().result();
        }
        return p.matches();
    }
    private List<String> overloadIds(String symbol,Budget budget) {
        return overloadMatches(symbol,budget).stream().map(ExactSymbolResult.Match::recordId).limit(50).toList();
    }
    /** For a method that exists but not with the given parameter types: which overloads it has. */
    private String overloads(TypeFacts facts,String symbol,Budget budget) {
        var sdk=overloadMatches(symbol,budget);
        if(!sdk.isEmpty())return "No overload with these parameter types; it has "+String.join(", ",sdk.stream().limit(5).map(ReadTools::signature).toList())
            +(sdk.size()>5?", …":"");
        var jdk=jdkMembers(facts,symbol,true,budget);
        if(!jdk.isEmpty())return "No overload with these parameter types; the JDK declares "+String.join(", ",jdk.stream().limit(5).map(TypeFacts.JdkMember::key).toList())
            +(jdk.size()>5?", …":"");
        return null;
    }
    /** One resolve per input under a shared budget; inputs beyond the budget report INCOMPLETE_EVIDENCE rather than failing the batch. */
    private Map<String,Object> check(Map<String,Object> q,int candidates,Budget budget) {
        boolean withCandidates=!Boolean.FALSE.equals(q.get("includeCandidates")),truncated=false;
        var verdicts=new ArrayList<Map<String,Object>>();var proofs=new HashSet<String>();
        var facts=new ArrayList<Map.Entry<Map<String,Object>,String>>();
        for(String s:strings(q,"symbols")) {
            int remaining=budget.max-budget.used;
            if(remaining<1 || System.nanoTime()>budget.deadline) {
                verdicts.add(map("input",s,"proof","INCOMPLETE_EVIDENCE","selectedRecordId",null,"candidateRecordIds",List.of(),"reason","Request work or time budget exhausted before this symbol"));
                proofs.add("INCOMPLETE_EVIDENCE");truncated=true;continue;
            }
            ExactSymbolResult p;
            String lookup=currentVersion(q)?ConstructorForm.of(s):s;
            try {
                p=new ExactSymbolResolver(timed(budget)).resolve(new ExactSymbolQuery(lookup,true,50,Math.min(candidates,10000),remaining,
                    opt(q,"sourceSdkVersion"),opt(q,"buildId"),opt(q,"targetSdkVersion")));
                budget.check();
            } catch(Limit e) {
                verdicts.add(map("input",s,"proof","INCOMPLETE_EVIDENCE","selectedRecordId",null,"candidateRecordIds",List.of(),"reason","Request deadline reached while checking this symbol"));
                proofs.add("INCOMPLETE_EVIDENCE");truncated=true;continue;
            }
            budget.used+=p.workCharged();
            InheritedMembers.Found inherited=null;
            if(p.proof()==ExactSymbolResult.Proof.UNKNOWN_IN_SCOPE && currentVersion(q) && relationships!=null) {
                try {
                    inherited=new InheritedMembers(timed(budget),relationships).resolve(new ExactSymbolQuery(lookup,true,50,Math.min(candidates,10000),Math.max(1,budget.max-budget.used),
                        opt(q,"sourceSdkVersion"),opt(q,"buildId"),opt(q,"targetSdkVersion"))).orElse(null);
                    budget.check();
                } catch(Limit e) { inherited=null; }
                if(inherited!=null) { budget.used+=inherited.work(); p=inherited.result(); }
            }
            boolean current=currentVersion(q);
            if(current)p=single(p);
            var ids=p.matches().stream().map(ExactSymbolResult.Match::recordId).limit(50).toList();
            boolean exact=p.proof()==ExactSymbolResult.Proof.EXACT && ids.size()==1;
            String proof=p.proof().name(),qualified=exact && current?symbols.byRecordId(ids.getFirst()).map(r->r.record().canonicalKey()).orElse(null):null;
            String declaring=inherited==null?null:inherited.declaringType(),advice=null;
            List<String> candidateIds=ids,modifiers=null,toImplement=null;
            if(current && relationships!=null) {
                var reader=new TypeFacts(content,timed(budget),relationships,budget::charge);
                try {
                    if(p.proof()==ExactSymbolResult.Proof.UNKNOWN_IN_SCOPE) {
                        // Members a type inherits from a JDK class are not in the catalog; the Java runtime has them.
                        var jdk=jdkMembers(reader,lookup,false,budget);
                        if(jdk.size()==1) {
                            proof="EXACT";qualified=jdk.getFirst().key();declaring=jdk.getFirst().declaringType();modifiers=jdk.getFirst().modifiers();
                            advice="Exact match in the Java runtime: "+InheritedMembers.split(lookup)[0]+" inherits "+qualified+" from a JDK class";
                        } else if(jdk.size()>1) {
                            proof="AMBIGUOUS";advice=jdk.size()+" JDK overloads match: "+String.join(", ",jdk.stream().limit(3).map(TypeFacts.JdkMember::key).toList())+"; write the one you mean";
                        } else if(lookup.contains("(")) {
                            advice=overloads(reader,lookup,budget);
                            if(advice!=null)candidateIds=overloadIds(lookup,budget);
                        } else {
                            var samples=reader.sampleClass(lookup);
                            if(!samples.isEmpty()) {
                                candidateIds=samples;
                                advice="Not in the SDK jars: "+lookup.strip()+" is sample code ("+reader.samplePath(samples.getFirst())+"). Copy it into your project or write your own";
                            }
                        }
                        // Near names come last: JDK, overload and sample advice keep priority. The verdict stays unknown.
                        if(advice==null && proof.equals("UNKNOWN_IN_SCOPE")) {
                            var near=new ArrayList<String>();
                            advice=nearNames(reader,lookup,budget,near);
                            if(advice!=null)candidateIds=near;
                        }
                    }
                } catch(Limit e) { truncated=true; }
            }
            boolean selected=exact && proof.equals("EXACT");
            String reason=advice!=null?advice:switch(p.proof()) {
                case EXACT -> "Exact match in source "+symbols.binding().sdkVersion()+(qualified==null?""
                    :inherited!=null?": "+inherited.ownerType()+" inherits "+qualified
                    :qualified.contains("#")?": "+qualified:": import "+qualified);
                case AMBIGUOUS -> p.candidatesMatched()+" candidates match: "+String.join(", ",p.matches().stream().limit(3).map(ReadTools::signature).toList())
                    +(p.candidatesMatched()>3?", …":"")+"; write the one you mean";
                case UNKNOWN_IN_SCOPE -> "No symbol with this name in source "+symbols.binding().sdkVersion();
                case INCOMPLETE_EVIDENCE -> p.complete() && !ids.isEmpty() && !lookup.strip().endsWith(")")
                    ?"Method name without parameter list; write the overload, e.g. "+String.join(" or ",p.matches().stream().limit(3).map(ReadTools::signature).toList())
                    :p.reason()==null || p.reason().isBlank()?"Evidence incomplete within request budget":p.reason();
            };
            var verdict=map("input",s,"proof",proof,"selectedRecordId",selected?ids.getFirst():null,
                "candidateRecordIds",proof.equals("EXACT") || !withCandidates?List.of():candidateIds.stream().limit(50).toList(),"reason",reason.length()>2048?reason.substring(0,2048):reason);
            if(current) {
                verdict.put("qualifiedName",proof.equals("EXACT")?qualified:null);
                verdict.put("inheritedFrom",proof.equals("EXACT")?declaring:null);
                verdict.put("modifiers",proof.equals("EXACT")?modifiers:null);
                verdict.put("toImplement",proof.equals("EXACT")?toImplement:null);
                verdict.put("usageRules",null);
                verdict.put("usageRulesTruncated",null);
                // The file the exact name is cited from: the page of its top-level type, also for members and nested types.
                if(selected)content.knowledgeRecord(ids.getFirst()).map(r->r.locator().relativePath()).filter(v->!v.isBlank()).ifPresent(v->verdict.put("path",v));
                if(selected && relationships!=null)facts.add(Map.entry(verdict,ids.getFirst()));
            }
            verdicts.add(verdict);
            proofs.add(proof);truncated|=p.truncated();
        }
        // Modifiers and methods to implement come after every name is resolved, from the budget left, so they never
        // cost another name its verdict.
        if(!facts.isEmpty()) {
            var reader=new TypeFacts(content,timed(budget),relationships,budget::charge);
            for(int i=0;i<facts.size();i++) {
                var verdict=facts.get(i).getKey();
                try {
                    var record=symbols.byRecordId(facts.get(i).getValue()).orElseThrow();
                    verdict.put("modifiers",reader.modifiersOf(record,budget.interfaceMembers));
                    if(record.record().kind().equals("METHOD") || record.record().kind().equals("CONSTRUCTOR")) {
                        var thrown=reader.throwsOf(record);if(!thrown.isEmpty())verdict.put("throws",thrown);
                    }
                    if(record.record().kind().equals("TYPE")) {
                        var open=reader.toImplement(record);
                        verdict.put("toImplement",open==null?null:open.methods());
                        if(open!=null && !open.complete())verdict.put("reason",verdict.get("reason")+"; toImplement is partial");
                    }
                } catch(Limit e) {
                    for(int j=i;j<facts.size();j++)facts.get(j).getKey().put("reason",facts.get(j).getKey().get("reason")+"; modifiers and toImplement not computed within the request budget");
                    break;
                }
            }
            usageRules(facts,reader,budget);
        }
        String proof=proofs.equals(Set.of("EXACT"))?"EXACT":proofs.contains("INCOMPLETE_EVIDENCE")?"INCOMPLETE_EVIDENCE":proofs.contains("UNKNOWN_IN_SCOPE")?"UNKNOWN_IN_SCOPE":"AMBIGUOUS";
        var r=envelope("check_symbols",q,proof,map("verdicts",verdicts));
        finish(r,verdicts.size(),"EXACT",Math.min(50000,budget.used),verdicts.size(),truncated,"",null,List.of());
        return trace(r,String.join(", ",strings(q,"symbols")));
    }
    /**
     * read-tools/4: the Javadoc rule sentences of each exact name: its own documentation, then the class description
     * of the type the input names (when the member is inherited), of the declaring type and of the declaring type's
     * nearest SDK supertypes ({@link MemberFacts#MAX_RULE_TYPES} types at most), at most {@link MemberFacts#MAX_RULES}
     * per name, rules for callers before rules for implementers. A sentence already returned for an earlier name is not repeated; usageRulesTruncated says whether the
     * cap left rules out. Runs last, from the budget left; names it cannot reach keep null and say so.
     */
    private void usageRules(List<Map.Entry<Map<String,Object>,String>> facts,TypeFacts reader,Budget budget) {
        var seen=new HashSet<String>();var typeRules=new HashMap<String,List<MemberFacts.Rule>>();var lineages=new HashMap<String,List<String>>();
        for(int i=0;i<facts.size();i++) {
            var verdict=facts.get(i).getKey();
            try {
                var record=symbols.byRecordId(facts.get(i).getValue()).orElseThrow();
                var found=new ArrayList<Map.Entry<String,MemberFacts.Rule>>();
                for(var rule:reader.rulesOf(record.recordId()))found.add(Map.entry(record.recordId(),rule));
                var types=new LinkedHashSet<String>();
                if(verdict.get("inheritedFrom")!=null)memberOwner((String)verdict.get("input"),budget).ifPresent(t->types.add(t.recordId()));
                String declaring=record.record().kind().equals("TYPE")?record.recordId()
                    :symbols.canonical(record.record().typeFqn()).map(StoredCatalogRecord::recordId).orElse(null);
                if(declaring!=null)types.addAll(lineages.computeIfAbsent(declaring,reader::lineage));
                types.remove(record.recordId());
                int n=0;
                for(String id:types) {
                    if(n++==MemberFacts.MAX_RULE_TYPES)break;
                    for(var rule:typeRules.computeIfAbsent(id,reader::rulesOf))found.add(Map.entry(id,rule));
                }
                // Rules for callers first, then those for implementers; nearest source first within each.
                found.sort(Comparator.comparing(e->e.getValue().forImplementers()));
                var rules=new ArrayList<Map<String,Object>>();boolean cut=false;
                for(var e:found) {
                    var rule=e.getValue();
                    if(seen.contains(rule.text()))continue;
                    if(rules.size()==MemberFacts.MAX_RULES) { cut=true;break; }
                    seen.add(rule.text());rules.add(map("text",rule.text(),"recordId",e.getKey(),"forImplementers",rule.forImplementers()));
                }
                verdict.put("usageRules",rules);
                verdict.put("usageRulesTruncated",cut);
            } catch(Limit e) {
                for(int j=i;j<facts.size();j++)facts.get(j).getKey().put("reason",cap(facts.get(j).getKey().get("reason")+"; usageRules not computed within the request budget",2048));
                break;
            }
        }
    }
    private Map<String,Object> status(Map<String,Object> q) {
        var b=content.binding();
        if(status==null)throw new Limit("BUILD_UNAVAILABLE","The status of this build is not available.");
        var m=status.manifest();var report=status.report();
        Object pages=null,records=null,sections=null;
        if(!Boolean.FALSE.equals(q.get("includeCoverage")) && report!=null && report.path("coverage").path("availability").asText().equals("AVAILABLE")) {
            var c=report.path("coverage");
            pages=map("value",c.path("pages").path("complete").asLong()+c.path("pages").path("partial").asLong(),"relation","EXACT");
            records=map("value",c.path("records").path("persisted").asLong(),"relation","EXACT");
            sections=map("value",c.path("sections").path("persisted").asLong(),"relation","EXACT");
        }
        String ratification=report!=null && report.path("technicalRatification").asText().equals("APPROVED")?"APPROVED":"PENDING";
        var data=map("state",status.state(),"profile",m.profile(),"capabilities",m.capabilities(),"technicalRatification",ratification,
            "schemaVersion",ContractVersions.SCHEMA,"identityVersion",ContractVersions.IDENTITY,"runtimeFingerprint",m.runtimeDigest(),
            "recipeFingerprint",m.recipeDigest(),"capabilityFingerprint",m.capabilityFingerprint(),"sdkVersion",b.sdkVersion(),"buildId",b.buildId(),
            "compatible",true,"mode",currentVersion(q) && search.hybrid()?"HYBRID":"LEXICAL","coverage",map("pages",pages,"records",records,"sections",sections),"validationErrors",List.of());
        if(currentVersion(q))data.put("vectorSearch",search.hybrid()?map("state","ACTIVE","reason",null,"fingerprint",m.embedding().digest())
            :m.embedding()==null?map("state","NONE","reason",null,"fingerprint",null)
            :map("state","FALLBACK","reason",status.vectorFallback()==null?"NOT_LOADED":status.vectorFallback(),"fingerprint",m.embedding().digest()));
        var r=envelope("index_status",q,"NOT_APPLICABLE",data);
        finish(r,1,"EXACT",0,0,false,"",null,List.of());return r;
    }
    private Map<String,Integer> sectionOffsets(Map<String,Object> q,List<String> ids) {
        var offsets=new LinkedHashMap<String,Integer>();for(String id:ids)offsets.put(id,0);
        String token=text(q,"continuation","");if(token.isEmpty())return offsets;
        try {
            String[] p=new String(Base64.getUrlDecoder().decode(token),StandardCharsets.UTF_8).split(":");
            if(p.length!=3 || !p[0].equals(digest(q,"sections/2")) || !MessageDigest.isEqual(p[2].getBytes(StandardCharsets.UTF_8),sign(p[0]+":"+p[1]).getBytes(StandardCharsets.UTF_8)))throw new IllegalArgumentException();
            var values=Wire.JSON.readTree(Base64.getUrlDecoder().decode(p[1]));if(!values.isArray() || values.size()!=ids.size())throw new IllegalArgumentException();
            for(int i=0;i<ids.size();i++) { var value=values.get(i);if(!value.isInt() || value.intValue() < -1 || value.intValue()>=0 && value.intValue()>>>8>SectionPieces.MAX_ATOMS)throw new IllegalArgumentException();offsets.put(ids.get(i),value.intValue()); }
            return offsets;
        }catch(Exception e) { throw new Limit("INVALID_CONTINUATION"); }
    }
    private String sectionCursor(Map<String,Object> q,Map<String,Integer> offsets) {
        String values=Base64.getUrlEncoder().withoutPadding().encodeToString(Wire.bytes(offsets.values()));
        String payload=digest(q,"sections/2")+":"+values;
        return Base64.getUrlEncoder().withoutPadding().encodeToString((payload+":"+sign(payload)).getBytes(StandardCharsets.UTF_8));
    }
    private static Map<String,Object> verdict(String id,String status,String reason) { return map("inputRecordId",id,"status",status,"reason",reason); }
    private Map<String,Object> item(KnowledgeRecord r,String proof,String matched,String snippet,String section) {
        return itemWithCitations(r,proof,matched,snippet,List.of(citation(r.id(),section,r.locator(),Optional.empty())));
    }
    private Map<String,Object> itemWithCitations(KnowledgeRecord r,String proof,String matched,String snippet,List<Map<String,Object>> citations) {
        return map("recordId",r.id(),"recordType",r.recordType().name(),"sourceKind",r.sourceKind().orElse(null),"knowledgeKind",r.knowledgeKind().name(),"symbol",r.symbol().map(SymbolCoordinate::serialize).orElse(null),
            "proof",proof,"matchedBy",matched,"applicability",map("product",r.applicability().product(),"sdkVersions",r.applicability().sdkVersions(),"conditions",r.applicability().conditions(),"scope",r.applicability().scope().name()),
            "governance",map("approval",r.governance().approval().name(),"owner",r.governance().owner(),"provenance",r.governance().provenance(),"approvalEvidence",r.governance().approvalEvidence()),
            "citations",citations,"snippet",snippet);
    }
    private Map<String,Object> citation(String id,String section,SourceLocator locator,Optional<DocumentationPayload.Citation> evidence) {
        var result=map("recordId",id,"sdkVersion",content.binding().sdkVersion(),"buildId",content.binding().buildId(),
                "locator",locator(locator),"sectionId",section);
        evidence.ifPresent(c -> result.put("sourceEvidence",sourceEvidence(c)));
        return result;
    }
    private static Map<String,Object> sourceEvidence(DocumentationPayload.Citation evidence) {
        return map("sourceId",evidence.sourceId(),"sourceHash",evidence.sourceHash(),"notes",evidence.notes());
    }
    public static Map<String,Object> locator(SourceLocator l) { return map("kind",l.kind().name(),"relativePath",l.relativePath(),"anchor",l.anchor().orElse(null),"reason",l.reason(),
        "lines",l.lines().map(v->map("first",v.first(),"last",v.last())).orElse(null),"section",l.section().orElse(null),"original",l.original().map(o->map("sourceKind",o.sourceKind(),"relativePath",o.relativePath(),"sourceSha256",o.sourceSha256(),"converter",o.converter(),"worker",o.worker(),"models",o.models(),"notesBaseline",o.notesBaseline().orElse(null),"notesBaselineSha256",o.notesBaselineSha256().orElse(null),"range",map("first",o.range().first(),"last",o.range().last()))).orElse(null)); }
    public static Map<String,Object> section(DocumentationPayload.Section s) { var result=map("id",s.id(),"title",s.title(),"locator",locator(s.locator()),"blocks",s.blocks().stream().map(b->map(
        "kind",b.kind().name(),"label",b.label(),"text",b.text(),"links",b.links().stream().map(l->map("label",l.label(),"originalTarget",l.originalTarget(),"sdkVersion",l.sdkVersion(),"locator",locator(l.locator()))).toList(),
        "table",b.table().map(t->map("headers",t.headers(),"rows",t.rows())).orElse(null),"items",b.items().stream().map(ReadTools::listItem).toList(),"ordered",b.ordered(),
        "picture",b.picture().map(ReadTools::picture).orElse(null))).toList());
        s.citation().ifPresent(c -> result.put("sourceEvidence",sourceEvidence(c)));
        return result;
    }
    /** Story 3.13: the picture file, cited by its path under the source root and its file hash. */
    private static Map<String,Object> picture(DocumentationPayload.Picture p) {
        return map("relativePath",p.relativePath(),"sha256",p.sha256(),"mediaType",p.mediaType(),"width",p.width(),"height",p.height(),"alt",p.alt());
    }
    private static Map<String,Object> listItem(DocumentationPayload.ListItem i) { return map("text",i.text(),"children",i.children().stream().map(ReadTools::listItem).toList()); }
    private Map<String,Object> envelope(String name,Map<String,Object> q,String proof,Object data) {
        var b=content.binding();return map("contractVersion",toolVersion(q),"tool",name,"sdkVersion",b.sdkVersion(),"buildId",b.buildId(),"targetSdkVersion",q.get("targetSdkVersion"),
            "proof",proof,"data",data,"error",null,"counts",map("value",null,"relation","UNKNOWN"),"coverage",map("complete",complete,"reason",coverageReason),"emptyReason",null,
            "truncated",false,"continuation",null,"trace",map("normalizedQuery",text(q,"query",text(q,"symbol","")),"matchedBy",List.of(),"candidatesExamined",0,"workCharged",0,"capabilityFingerprint",b.capabilityFingerprint()),"versionNotices",List.of());
    }
    private void finish(Map<String,Object> r,long count,String relation,int work,int candidates,boolean truncated,String cursor,String empty,List<String> matched) {
        r.put("counts",map("value",relation.equals("UNKNOWN")?null:count,"relation",relation));r.put("truncated",truncated);r.put("continuation",nullIfEmpty(cursor));
        r.put("emptyReason",empty==null?null:Set.of("UNKNOWN_IN_SCOPE","INCOMPLETE_EVIDENCE","NOT_APPLICABLE").contains(empty)?empty:"NO_MATCH");
        var trace=(Map<String,Object>)r.get("trace");trace.put("workCharged",work);trace.put("candidatesExamined",candidates);trace.put("matchedBy",matched);
    }
    private Map<String,Object> admittedError(String name,Map<String,Object> q,String code,boolean bound,String message) {
        var result=error(name,q,code,message);
        if(bound) {
            var binding=content.binding();result.put("sdkVersion",binding.sdkVersion());result.put("buildId",binding.buildId());
            ((Map<String,Object>)result.get("trace")).put("capabilityFingerprint",binding.capabilityFingerprint());
        }
        return result;
    }
    public static Map<String,Object> error(String name,Map<String,Object> q,String code) { return error(name,q,code,null); }
    /** @param message what is wrong and what is allowed, in plain sentences; null gives the standard sentence for the code */
    public static Map<String,Object> error(String name,Map<String,Object> q,String code,String message) {
        var r=map("contractVersion",toolVersion(q),"tool",name,"sdkVersion",null,"buildId",null,"proof","NOT_APPLICABLE","data",null,
            "counts",map("value",null,"relation","UNKNOWN"),"truncated",false,"continuation",null,"targetSdkVersion",null,"versionNotices",List.of(),
            "trace",map("normalizedQuery","","matchedBy",List.of(),"candidatesExamined",0,"workCharged",0,"capabilityFingerprint",null));
        if(q!=null && q.get("targetSdkVersion") instanceof String s)try { ExactSymbolQuery.text(s);r.put("targetSdkVersion",s); }catch(IllegalArgumentException ignored) { }
        ((Map<String,Object>)r.get("trace")).put("capabilityFingerprint",null);
        r.put("coverage",map("complete",false,"reason","Request did not produce evidence"));r.put("emptyReason","NOT_APPLICABLE");
        r.put("error",map("code",code,"message",message!=null?message:standardMessage(code),"retryable",Set.of("BUILD_UNAVAILABLE","DEADLINE","WORK_LIMIT").contains(code)));return r;
    }
    private static String standardMessage(String code) {
        return switch(code) {
            case "INTERNAL_ERROR" -> "The server failed on this request.";
            case "WORK_LIMIT" -> "The server is busy with other requests. Send the request again shortly.";
            case "CANCELLED" -> "The request was cancelled.";
            case "INVALID_REQUEST" -> "The request is not valid.";
            case "INVALID_CONTINUATION" -> INVALID_CONTINUATION_MESSAGE;
            case "UNKNOWN_SDK" -> "The requested SDK version is not served by this server.";
            case "BUILD_UNAVAILABLE" -> "The requested build is not available on this server.";
            case "INCOMPATIBLE_BUILD" -> "The active build cannot answer this request.";
            case "PAYLOAD_TOO_LARGE" -> "The response would be over the byte limit. Ask for less, or send a higher limits.responseBytes.";
            case "DEADLINE" -> "The time limit was reached. A narrower request or a higher limits.executionMillis helps.";
            default -> "The request was refused.";
        };
    }
    private String digest(Map<String,Object> q,String purpose) {
        var sorted=new TreeMap<>(q);sorted.remove("continuation");
        return ContentHashes.digest("mcp-cursor/1",List.of(purpose,content.binding().sdkVersion(),content.binding().buildId(),new String(Wire.bytes(sorted),StandardCharsets.UTF_8)));
    }
    private String cursor(Map<String,Object> q,String purpose,int offset) {
        String payload=digest(q,purpose)+":"+offset;return Base64.getUrlEncoder().withoutPadding().encodeToString((payload+":"+sign(payload)).getBytes(StandardCharsets.UTF_8));
    }
    private int offset(Map<String,Object> q,String purpose,int max) {
        String token=text(q,"continuation","");if(token.isEmpty())return 0;
        try {
            String decoded=new String(Base64.getUrlDecoder().decode(token),StandardCharsets.UTF_8);String[] parts=decoded.split(":");
            if(parts.length!=3 || !parts[0].equals(digest(q,purpose)) || !MessageDigest.isEqual(parts[2].getBytes(StandardCharsets.UTF_8),sign(parts[0]+":"+parts[1]).getBytes(StandardCharsets.UTF_8)))throw new IllegalArgumentException();
            int value=Integer.parseInt(parts[1]);if(value<1 || value>=max)throw new IllegalArgumentException();return value;
        }catch(RuntimeException e) { throw new Limit("INVALID_CONTINUATION"); }
    }
    private String sign(String s) {
        try { var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(key,"HmacSHA256"));return HexFormat.of().formatHex(mac.doFinal(s.getBytes(StandardCharsets.UTF_8))); }
        catch(GeneralSecurityException e) { throw new IllegalStateException(e); }
    }
    private static Object nullIfEmpty(String s) { return s.isEmpty()?null:s; }
    private static String text(Map<String,Object> q,String key,String fallback) { return q.get(key) instanceof String s?s:fallback; }
    private static Optional<String> opt(Map<String,Object> q,String key) { return q.get(key) instanceof String s?Optional.of(s):Optional.empty(); }
    private static List<String> strings(Map<String,Object> q,String key) { return q.get(key) instanceof List<?> l?(List<String>)l:List.of(); }
    private static final class Limit extends RuntimeException { final String code,message;Limit(String code) { this(code,null); }Limit(String code,String message) { this.code=code;this.message=message; } }
    private static final class Budget {
        final int max;final long deadline;int used;
        /** get_record under read-tools/5: sizes are those of the compacted response; {@code defaultBytes}: the request set no limit. */
        boolean compact,defaultBytes;java.util.function.UnaryOperator<String> shorten;
        /** read-tools/5 check_symbols: records of interface members, whose usual modifiers the response leaves out. */
        Set<String> interfaceMembers;
        Budget(int max,int millis) { this.max=max;deadline=System.nanoTime()+millis*1_000_000L; }
        void check() { if(Thread.currentThread().isInterrupted())throw new Limit("CANCELLED");if(System.nanoTime()>deadline)throw new Limit("DEADLINE"); }
        void charge() { check();if(used>=max)throw new Limit("WORK_LIMIT");used++; }
    }
}
