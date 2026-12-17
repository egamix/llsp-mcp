package com.luciadmcp.knowledge.retrieval;

import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.embeddings.onnx.EmbeddingText;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Read-only application service. Counts and continuations describe one bounded candidate window. */
public final class CitedRetrieval {
    public enum Failure { INDEX_UNAVAILABLE, SOURCE_MISMATCH, BUILD_MISMATCH, INVALID_CONTINUATION,
        INVALID_CONTENT, CANDIDATE_LIMIT, WORK_LIMIT, TIME_LIMIT, PAYLOAD_LIMIT, CAPABILITY_UNAVAILABLE }
    public static final class RetrievalException extends RuntimeException {
        private final Failure failure;
        public RetrievalException(Failure failure,String message) { super(message); this.failure=failure; }
        public Failure failure() { return failure; }
    }
    public record Limits(int candidates,int work,int timeoutMillis,int pageSize,int responseBytes) {
        public static final Limits DEFAULT=new Limits(1000,5000,1000,10,1_048_576);
        public Limits {
            if(candidates<1 || candidates>10000 || work<1 || work>50000 || timeoutMillis<1 || timeoutMillis>5000
                    || pageSize<1 || pageSize>50 || responseBytes<4096 || responseBytes>1_048_576)
                throw new IllegalArgumentException("INVALID_REQUEST: retrieval limits");
        }
    }
    /** HYBRID fuses keyword and vector candidates; it needs a build with usable vectors. */
    public enum Mode { LEXICAL, HYBRID }
    public record Request(String text,Map<String,String> filters,Optional<String> sourceSdk,
            Optional<String> buildId,Optional<String> targetSdk,Limits limits,String continuation,Mode mode) {
        public Request(String text,Map<String,String> filters,Optional<String> sourceSdk,
                Optional<String> buildId,Optional<String> targetSdk,Limits limits,String continuation) {
            this(text,filters,sourceSdk,buildId,targetSdk,limits,continuation,Mode.LEXICAL);
        }
        public Request(String text) { this(text,Map.of(),Optional.empty(),Optional.empty(),Optional.empty(),Limits.DEFAULT,""); }
        public Request {
            Objects.requireNonNull(text); if(!text.isEmpty())ExactSymbolQuery.text(text);
            filters=Map.copyOf(filters); if(!LexicalIndex.FILTER_FIELDS.containsAll(filters.keySet()))throw new IllegalArgumentException("unsupported filter");
            filters.values().forEach(ExactSymbolQuery::text);
            Objects.requireNonNull(sourceSdk);Objects.requireNonNull(buildId);Objects.requireNonNull(targetSdk);
            sourceSdk.ifPresent(ExactSymbolQuery::text);buildId.ifPresent(ExactSymbolQuery::text);targetSdk.ifPresent(ExactSymbolQuery::text);
            Objects.requireNonNull(limits);Objects.requireNonNull(continuation);Objects.requireNonNull(mode);
            if(continuation.length()>4096)throw new RetrievalException(Failure.INVALID_CONTINUATION,"cursor too large");
        }
    }
    /** Which candidate lists contained the record. */
    public enum Matched { LEXICAL, VECTOR, LEXICAL_AND_VECTOR }
    public record Item(KnowledgeRecord record,SymbolSourceBinding source,String sectionId,SourceLocator locator,Optional<DocumentationPayload.Citation> citation,
            String label,String snippet,List<LexicalIndex.Span> highlights,float score,boolean exactIdentity,
            boolean snippetTruncated,Matched matched,Optional<String> summary) {
        public Item { highlights=List.copyOf(highlights);Objects.requireNonNull(summary); }
    }
    public enum CountRelation { EXACT, LOWER_BOUND, UNKNOWN }
    public enum Outcome { MATCHES, NO_MATCH, FILTERED_CONTENT, INSUFFICIENT_EVIDENCE }
    public record Page(SymbolSourceBinding source,Optional<String> targetSdk,List<Item> items,
            ExactSymbolResult.Proof symbolProof,Outcome outcome,long matchedCount,CountRelation countRelation,
            int workCharged,int candidatesExamined,boolean truncated,String reason,String continuation) {
        public Page { items=List.copyOf(items); }
    }
    private final DocumentationSource content;
    private final SymbolSource symbols;
    private final LexicalIndex index;
    private final LexicalIndex.Binding binding;
    private final byte[] key;
    private final Optional<Vectors> vectors;
    private final Optional<Reranker> reranker;
    /** Longest scoring batch seen by any request; estimates the first batch of the next one. */
    private final java.util.concurrent.atomic.AtomicLong slowestBatch=new java.util.concurrent.atomic.AtomicLong();
    /** Reciprocal rank fusion constants: standard defaults, not tuned on any evaluation. */
    static final int FUSION_WINDOW=100, FUSION_OFFSET=60;
    /** Reranking: candidates scored after fusion, pairs per scoring call, and snippet characters that locate a passage. */
    static final int RERANK_WINDOW=30, RERANK_BATCH=16, RERANK_SNIPPET=80;
    /** Also reranked: the top {@code RERANK_LIST} non-exact hits of the keyword list and of the vector list; at most {@code RERANK_MAX} candidates. */
    static final int RERANK_LIST=10, RERANK_MAX=50;
    /** Reranking leaves the last 1/RERANK_RESERVE of the request's time limit to page assembly. */
    static final int RERANK_RESERVE=5;
    private static final System.Logger LOG=System.getLogger(CitedRetrieval.class.getName());
    private static final EmbeddingPassage.Preparation PASSAGES=new EmbeddingText();
    /** Query embedder and vector index of one embedding space. */
    public record Vectors(Embedder embedder,VectorIndex index,EmbeddingFingerprint fingerprint) {
        public Vectors { Objects.requireNonNull(embedder);Objects.requireNonNull(index);Objects.requireNonNull(fingerprint); }
    }
    public CitedRetrieval(DocumentationSource content,SymbolSource symbols,LexicalIndex index,byte[] signingKey) {
        this(content,symbols,index,Optional.empty(),signingKey);
    }
    public CitedRetrieval(DocumentationSource content,SymbolSource symbols,LexicalIndex index,Optional<Vectors> vectors,byte[] signingKey) {
        this(content,symbols,index,vectors,Optional.empty(),signingKey);
    }
    /** @param reranker rescores the top fused hits of {@link Mode#HYBRID} searches; empty leaves the fused order */
    public CitedRetrieval(DocumentationSource content,SymbolSource symbols,LexicalIndex index,Optional<Vectors> vectors,Optional<Reranker> reranker,byte[] signingKey) {
        this.reranker=Objects.requireNonNull(reranker);
        this.content=Objects.requireNonNull(content);this.symbols=Objects.requireNonNull(symbols);
        if(index==null)throw error(Failure.INDEX_UNAVAILABLE,"lexical index required");this.index=index;
        if(signingKey==null || signingKey.length<32)throw new IllegalArgumentException("32-byte signing key required");
        key=signingKey.clone();binding=LexicalIndex.Binding.of(content);this.vectors=Objects.requireNonNull(vectors);validateBinding();
    }
    /** Whether {@link Mode#HYBRID} can be served. */
    public boolean hybrid() { return vectors.isPresent(); }
    private void validateBinding() {
        if(!binding.source().equals(symbols.binding()) || !binding.equals(index.binding()))
            throw error(Failure.SOURCE_MISMATCH,"catalog/index source, build, runtime or recipe differs");
        vectors.ifPresent(v->{
            if(!v.embedder().model().equals(v.fingerprint().model()) || !v.index().binding().equals(VectorIndex.Binding.of(content,v.fingerprint())))
                throw error(Failure.SOURCE_MISMATCH,"query embedding settings differ from the indexed vectors");
        });
    }
    public Page search(Request request) {
        Objects.requireNonNull(request);validateBinding();
        if(request.mode()==Mode.HYBRID && vectors.isEmpty())throw error(Failure.CAPABILITY_UNAVAILABLE,"vector search unavailable");
        var source=binding.source();
        if(request.sourceSdk().filter(s->!s.equals(source.sdkVersion())).isPresent()
                || request.filters().containsKey("sourceSdk") && !request.filters().get("sourceSdk").equals(source.sdkVersion()))
            throw error(Failure.SOURCE_MISMATCH,"unknown source SDK in pinned source");
        if(request.buildId().filter(s->!s.equals(source.buildId())).isPresent())throw error(Failure.BUILD_MISMATCH,"unavailable pinned build");
        String digest=digest(request);int offset=request.continuation().isEmpty()?0:decode(request.continuation(),digest,request.limits().candidates());
        Budget budget=new Budget(request.limits());
        ExactSymbolResult.Proof proof=ExactSymbolResult.Proof.UNKNOWN_IN_SCOPE;Set<String> priority=Set.of();int exactCandidates=0;
        if(!request.text().isEmpty()) {
            // Reserve work for lexical discovery and authoritative enrichment. Incomplete aliases never prove identity.
            int exactWork=Math.max(1,Math.min(1000,budget.remaining()/4));budget.charge(exactWork);
            var exact=new ExactSymbolResolver(timedSymbols(budget)).resolve(new ExactSymbolQuery(request.text(),true,1,
                    Math.min(50,request.limits().candidates()),exactWork,Optional.of(source.sdkVersion()),Optional.of(source.buildId()),request.targetSdk()));
            budget.refund(exactWork-exact.workCharged());proof=exact.proof();
            if(proof!=ExactSymbolResult.Proof.EXACT)exactCandidates=exact.candidatesMatched();
            if(proof==ExactSymbolResult.Proof.EXACT)priority=Set.of(checked(exact.matches().getFirst(),budget));
            else if(request.text().strip().chars().anyMatch(Character::isWhitespace))priority=named(request,budget);
        }
        int windowLimit=request.limits().candidates()-exactCandidates;
        if(windowLimit<1)return new Page(source,request.targetSdk(),List.of(),proof,Outcome.INSUFFICIENT_EVIDENCE,0,CountRelation.UNKNOWN,
                budget.used,exactCandidates,true,"CANDIDATE_LIMIT","");
        if(offset>=windowLimit)throw error(Failure.INVALID_CONTINUATION,"cursor beyond admitted candidate window");
        var filters=new HashMap<>(request.filters());
        if(filters.containsKey("approval") && !filters.get("approval").equals("APPROVED")
                || "CANDIDATE_LEARNING".equals(filters.get("knowledgeKind")))
            return new Page(source,request.targetSdk(),List.of(),proof,Outcome.FILTERED_CONTENT,0,CountRelation.EXACT,budget.used,0,false,"GOVERNANCE_FILTER","");
        filters.put("approval","APPROVED");
        budget.check();
        boolean hybrid=request.mode()==Mode.HYBRID && !request.text().isEmpty();
        List<VectorIndex.Hit> near=List.of();boolean nearExhausted=true;
        if(hybrid) {
            budget.charge(Math.min(FUSION_WINDOW,budget.remaining()/4));
            var v=vectors.orElseThrow();
            var found=v.index().search(new VectorIndex.Query(v.embedder().embed(request.text(),Embedder.Role.QUERY),FUSION_WINDOW,filters));
            if(!found.binding().equals(v.index().binding()) || found.hits().size()>FUSION_WINDOW)throw error(Failure.INVALID_CONTENT,"invalid vector response");
            near=found.hits();nearExhausted=found.exhausted();budget.check();
        }
        int lexicalWork=Math.max(1,budget.remaining()-Math.min(request.limits().pageSize()*2,budget.remaining()/2));
        budget.charge(lexicalWork);
        int lexicalPage=hybrid?FUSION_WINDOW:request.limits().pageSize();
        var lexical=index.search(new LexicalIndex.Query(request.text(),lexicalPage,windowLimit,
                lexicalWork,budget.millis(),filters,request.targetSdk(),hybrid?0:offset,priority));
        if(lexical.workCharged()<0 || lexical.workCharged()>lexicalWork || !lexical.binding().equals(binding)
                || lexical.hits().size()>lexicalPage)throw error(Failure.INVALID_CONTENT,"invalid lexical response");
        budget.refund(lexicalWork-lexical.workCharged());
        var fused=hybrid?fuse(lexical.hits(),near,priority):lexical.hits().stream().map(h->new Candidate(h,Matched.LEXICAL)).toList();
        boolean reranked=true;
        if(hybrid && reranker.isPresent()) { var r=rerank(request.text(),fused,lexical.hits(),near,priority,budget);fused=r.order();reranked=r.complete(); }
        int known=fused.size();boolean cut=hybrid && known>windowLimit;
        if(cut)fused=fused.subList(0,windowLimit);
        // Only a timed-out scan is unrepeatable; a work-limited one is ranked over the whole match set. A stopped or failed
        // rerank is unrepeatable too: another page may be ordered differently.
        boolean repeatable=!lexical.reason().equals("TIME_LIMIT") && reranked;
        var page=hybrid?fused.subList(Math.min(offset,fused.size()),Math.min(offset+request.limits().pageSize(),fused.size())):fused;
        var items=new ArrayList<Item>();var seen=new HashSet<String>();int consumed=0,filtered=0;String reason=hybrid?"COMPLETE":lexical.reason();
        for(var candidate:page) {
            var hit=candidate.hit();
            if(!seen.add(hit.recordId()))throw error(Failure.INVALID_CONTENT,"duplicate candidate ID");
            try {
                budget.charge(1);var record=content.knowledgeRecord(hit.recordId()).orElseThrow(()->error(Failure.INVALID_CONTENT,"missing knowledge record"));
                if(!record.id().equals(hit.recordId()) || !record.sdkVersion().equals(source.sdkVersion()))throw error(Failure.INVALID_CONTENT,"foreign knowledge record");
                if(!eligible(record)) { filtered++;consumed++;continue; }
                Item item=verify(record,hit,priority.contains(hit.recordId()),candidate.matched(),budget);
                budget.payload(item);items.add(item);consumed++;
            } catch(RetrievalException exhausted) {
                if(exhausted.failure()!=Failure.WORK_LIMIT && exhausted.failure()!=Failure.TIME_LIMIT && exhausted.failure()!=Failure.PAYLOAD_LIMIT)throw exhausted;
                if(items.isEmpty())throw exhausted;reason=exhausted.failure().name();break;
            }
        }
        budget.check();int next=offset+consumed;
        if(hybrid) {
            boolean all=lexical.countRelation()==LexicalIndex.CountRelation.EXACT && lexical.matchedCount()<=lexical.hits().size() && nearExhausted && !cut;
            boolean remaining=next<fused.size();
            if(remaining && reason.equals("COMPLETE"))reason="PAGE_LIMIT";else if(!remaining && !all)reason=cut || repeatable?"CANDIDATE_WINDOW_EXHAUSTED":"TIME_LIMIT";
            return new Page(source,request.targetSdk(),items,proof,!items.isEmpty()?Outcome.MATCHES:filtered>0 || !filters.equals(Map.of("approval","APPROVED"))?Outcome.FILTERED_CONTENT:
                    proof==ExactSymbolResult.Proof.INCOMPLETE_EVIDENCE || !all?Outcome.INSUFFICIENT_EVIDENCE:Outcome.NO_MATCH,known,
                    filtered>0?CountRelation.UNKNOWN:all?CountRelation.EXACT:CountRelation.LOWER_BOUND,budget.used,exactCandidates+fused.size(),
                    remaining || !all || filtered>0,reason,remaining && repeatable && consumed>0 && next<windowLimit?encode(digest,next):"");
        }
        boolean more=next<windowLimit && (next<lexical.matchedCount() || consumed<lexical.hits().size());
        // A bounded/partial ranking cannot be safely replayed as a stable continuation.
        boolean stable=lexical.countRelation()==LexicalIndex.CountRelation.EXACT;
        String cursor=more && stable && consumed>0?encode(digest,next):"";
        boolean truncated=lexical.truncated() || consumed<lexical.hits().size() || filtered>0;
        if(next>=windowLimit && lexical.matchedCount()>next)reason="CANDIDATE_WINDOW_EXHAUSTED";
        var relation=filtered>0?CountRelation.UNKNOWN:stable?CountRelation.EXACT:CountRelation.LOWER_BOUND;
        var outcome=!items.isEmpty()?Outcome.MATCHES:filtered>0 || !filters.equals(Map.of("approval","APPROVED"))?Outcome.FILTERED_CONTENT:
                proof==ExactSymbolResult.Proof.INCOMPLETE_EVIDENCE || !stable?Outcome.INSUFFICIENT_EVIDENCE:Outcome.NO_MATCH;
        return new Page(source,request.targetSdk(),items,proof,outcome,lexical.matchedCount(),relation,budget.used,exactCandidates+(int)Math.min(windowLimit,Math.min(lexical.matchedCount(),offset+request.limits().pageSize())),truncated,reason,cursor);
    }
    /** The record of an exact match, after checking that its saved content belongs to the resolved symbol. */
    private String checked(ExactSymbolResult.Match match,Budget budget) {
        budget.charge(1);
        var record=content.knowledgeRecord(match.recordId()).orElseThrow(()->error(Failure.INVALID_CONTENT,"exact symbol has no saved content"));
        if(!record.id().equals(match.recordId()) || !record.sdkVersion().equals(symbols.binding().sdkVersion())
                || !record.symbol().equals(Optional.of(match.symbol())) || !sameLocation(record.locator(),match.locator()))
            throw error(Failure.INVALID_CONTENT,"exact identity/content association differs");
        return match.recordId();
    }
    /** Names looked up in a query, and names whose record goes first. */
    static final int NAMED_LOOKUPS=8, NAMED_MAX=3;
    /** Work for one name lookup, at most. */
    static final int NAMED_WORK=200;
    /**
     * A Java name in prose: optional package, a type with nested names, fields or methods after dots, and an optional
     * {@code #member(args)}. {@link #names} keeps only names that look like code.
     */
    private static final java.util.regex.Pattern NAME=java.util.regex.Pattern.compile(
            "(?<![\\w.#$])(?:[a-z][a-z0-9_]*\\.)*[A-Z][\\w$]*(?:\\.[A-Za-z_][\\w$]*)*(?:#[\\w<>$]+(?:\\([^()]*\\))?)?");
    /**
     * The code names in a query, in order, each with its shorter forms: the name, then without {@code #member}, then
     * without trailing names after the type ({@code ILcyActiveSettable.SMALL_ICON}, then {@code ILcyActiveSettable}).
     * A name looks like code when it has a package, a {@code #member}, or a capital after a lower-case letter or
     * digit ({@code TLcdLockUtil}, {@code ILspView}); plain words such as {@code Lucy} or {@code Lightspeed} are not names.
     */
    static List<List<String>> names(String query) {
        var out=new ArrayList<List<String>>();var seen=new HashSet<String>();var m=NAME.matcher(query);
        while(m.find()) {
            String name=m.group();
            boolean code=name.contains("#") || Character.isLowerCase(name.charAt(0)) || name.matches(".*[a-z0-9][A-Z].*");
            if(!code || !seen.add(name))continue;
            var forms=new ArrayList<String>();forms.add(name);
            String shorter=name.contains("#")?name.substring(0,name.indexOf('#')):name;
            while(true) {
                if(!shorter.equals(forms.getLast()))forms.add(shorter);
                int dot=shorter.lastIndexOf('.');
                if(dot<1)break;
                String before=shorter.substring(0,dot);String owner=before.substring(before.lastIndexOf('.')+1);
                if(owner.isEmpty() || !Character.isUpperCase(owner.charAt(0)))break;
                shorter=before;
            }
            out.add(forms);
        }
        return out;
    }
    /**
     * Records of the code names a query mentions, such as {@code ALcyLspFormat} in "a Lucy format with ALcyLspFormat":
     * each name is looked up as {@code resolve_symbol} would, and the first of its forms that is exact counts. At most
     * {@link #NAMED_LOOKUPS} lookups and {@link #NAMED_MAX} records; an ambiguous or unknown name counts for nothing.
     */
    private Set<String> named(Request request,Budget budget) {
        var found=new LinkedHashSet<String>();int lookups=0;
        names: for(var forms:names(request.text())) {
            for(String form:forms) {
                if(found.size()>=NAMED_MAX || lookups>=NAMED_LOOKUPS)break names;
                int work=Math.min(NAMED_WORK,budget.remaining()/16);
                if(work<1)break names;
                lookups++;budget.charge(work);
                var exact=new ExactSymbolResolver(timedSymbols(budget)).resolve(new ExactSymbolQuery(form,true,1,
                        Math.min(50,request.limits().candidates()),work,Optional.of(symbols.binding().sdkVersion()),Optional.of(symbols.binding().buildId()),request.targetSdk()));
                budget.refund(work-exact.workCharged());
                if(exact.proof()==ExactSymbolResult.Proof.EXACT) { found.add(checked(exact.matches().getFirst(),budget));continue names; }
            }
        }
        return Set.copyOf(found);
    }
    private record Candidate(LexicalIndex.Hit hit,Matched matched) { }
    /** Reciprocal rank fusion, one entry per record. A verified exact symbol stays first; ties order by record ID. */
    private static List<Candidate> fuse(List<LexicalIndex.Hit> keyword,List<VectorIndex.Hit> near,Set<String> priority) {
        var scores=new HashMap<String,Double>();var found=new LinkedHashMap<String,Candidate>();int rank=0;
        for(var hit:keyword) { scores.put(hit.recordId(),1d/(FUSION_OFFSET+ ++rank));if(found.put(hit.recordId(),new Candidate(hit,Matched.LEXICAL))!=null)throw error(Failure.INVALID_CONTENT,"duplicate lexical ID"); }
        rank=0;var seen=new HashSet<String>();
        for(var hit:near) {
            if(!seen.add(hit.recordId()))throw error(Failure.INVALID_CONTENT,"duplicate vector ID");
            scores.merge(hit.recordId(),1d/(FUSION_OFFSET+ ++rank),Double::sum);
            var both=found.get(hit.recordId());
            // The keyword excerpt shows the query terms, so it is kept when both lists found the record.
            found.put(hit.recordId(),both!=null?new Candidate(both.hit(),Matched.LEXICAL_AND_VECTOR)
                    :new Candidate(new LexicalIndex.Hit(hit.recordId(),hit.score(),hit.sectionId(),hit.label(),hit.excerpt(),List.of()),Matched.VECTOR));
        }
        return found.values().stream().sorted(Comparator.comparing((Candidate c)->!priority.contains(c.hit().recordId()))
                .thenComparing(c->-scores.get(c.hit().recordId())).thenComparing(c->c.hit().recordId()))
            .map(c->new Candidate(new LexicalIndex.Hit(c.hit().recordId(),scores.get(c.hit().recordId()).floatValue(),c.hit().sectionId(),c.hit().label(),c.hit().excerpt(),c.hit().highlights()),c.matched())).toList();
    }
    /**
     * Reorders the head of the fused list with the reranker. Candidates are the first {@link #RERANK_WINDOW} non-exact
     * fused hits, then every non-exact record in the first {@link #RERANK_LIST} non-exact hits of the keyword list or of
     * the vector list that is not already among them (taken out of its fused place, in fused order, at most
     * {@link #RERANK_MAX} candidates in all; one without a passage is not added). The order rule is reciprocal rank
     * fusion of the candidate's rank and the model's rank, ties by fused rank; a top-30 candidate's rank is its fused
     * rank, an added one's rank is its best rank in the keyword or vector list. Reranked candidates take the first places
     * after the exact hits, the rest of the fused order follows; window candidates without a passage keep their places.
     * The reranker has no time limit of its own: it stops before a batch that would end within the last
     * {@link #RERANK_RESERVE} of the request's time limit, which is left for page assembly; the first batch is
     * estimated by the slowest batch of earlier requests. The top 30 are scored first. A stop before all of them are
     * scored, and any scoring failure, keep the fused order; a stop after that orders the scored candidates and puts
     * added candidates not yet scored back in their fused places. A stop reports the rerank incomplete; the reranker
     * never fails a search.
     */
    private record Reranked(List<Candidate> order,boolean complete) { }
    private Reranked rerank(String query,List<Candidate> fused,List<LexicalIndex.Hit> keyword,List<VectorIndex.Hit> near,Set<String> priority,Budget budget) {
        int start=0;
        while(start<fused.size() && priority.contains(fused.get(start).hit().recordId()))start++;
        var window=fused.subList(start,Math.min(fused.size(),start+RERANK_WINDOW));
        int w=window.size();
        long stopAt=budget.deadline-budget.limits.timeoutMillis()*1_000_000L/RERANK_RESERVE;
        try {
            // Best rank of each non-exact record in the head of the keyword list or the vector list.
            var listRank=new HashMap<String,Integer>();int r=0;
            for(var hit:keyword) { if(priority.contains(hit.recordId()))continue;if(++r>RERANK_LIST)break;listRank.merge(hit.recordId(),r,Math::min); }
            r=0;
            for(var hit:near) { if(priority.contains(hit.recordId()))continue;if(++r>RERANK_LIST)break;listRank.merge(hit.recordId(),r,Math::min); }
            var candidates=new ArrayList<Candidate>(window);var rank=new ArrayList<Integer>();var fusedPos=new ArrayList<Integer>();
            for(int i=0;i<w;i++) { rank.add(i+1);fusedPos.add(start+i); }
            var texts=new ArrayList<String>();var owners=new ArrayList<Integer>();
            for(int i=0;i<w;i++) {
                if(System.nanoTime()>=stopAt)return stopped(fused,"while reading passages");
                for(String text:passages(window.get(i).hit())) { texts.add(text);owners.add(i); }
            }
            int windowTexts=texts.size();boolean cutShort=false;
            var lastText=new HashMap<Integer,Integer>();
            for(int p=start+w;p<fused.size() && candidates.size()<RERANK_MAX;p++) {
                var candidate=fused.get(p);var wanted=listRank.get(candidate.hit().recordId());
                if(wanted==null)continue;
                if(System.nanoTime()>=stopAt) { cutShort=true;break; }
                var found=passages(candidate.hit());
                if(found.isEmpty())continue;
                int k=candidates.size();candidates.add(candidate);rank.add(wanted);fusedPos.add(p);
                for(String text:found) { texts.add(text);owners.add(k); }
                lastText.put(k,texts.size()-1);
            }
            var best=new HashMap<Integer,Float>();long longest=slowestBatch.get();int scoredTexts=0;boolean stoppedEarly=cutShort;
            for(int from=0;from<texts.size();from+=RERANK_BATCH) {
                // The longest batch so far, or the latest batch of an earlier request, estimates the next one.
                long started=System.nanoTime();
                if(started+longest>=stopAt) {
                    // Halve the shared estimate so one slow spell cannot switch reranking off for good.
                    if(from==0)slowestBatch.updateAndGet(v->v/2);
                    if(from<windowTexts)return stopped(fused,"before batch "+(from/RERANK_BATCH+1)+" of "+((texts.size()+RERANK_BATCH-1)/RERANK_BATCH));
                    LOG.log(System.Logger.Level.WARNING,"Reranking stopped before batch "+(from/RERANK_BATCH+1)+" of "+((texts.size()+RERANK_BATCH-1)/RERANK_BATCH)
                            +" to keep the request's time limit; the top "+RERANK_WINDOW+" were scored");
                    stoppedEarly=true;break;
                }
                var batch=texts.subList(from,Math.min(texts.size(),from+RERANK_BATCH));
                float[] scores=reranker.orElseThrow().score(query,batch);
                if(scores==null || scores.length!=batch.size())throw new IllegalStateException("reranker returned "+(scores==null?"no":scores.length)+" scores for "+batch.size()+" passages");
                for(int j=0;j<scores.length;j++) {
                    if(!Float.isFinite(scores[j]))throw new IllegalStateException("reranker returned a non-finite score");
                    best.merge(owners.get(from+j),scores[j],Math::max);
                }
                scoredTexts=from+scores.length;
                long took=System.nanoTime()-started;
                longest=Math.max(longest,took);slowestBatch.set(took);
            }
            // A batch that ran into the reserve leaves page assembly too little time for anything but the fused order.
            if(!stoppedEarly && System.nanoTime()>=stopAt)return stopped(fused,"after the last batch");
            if(best.isEmpty())return new Reranked(fused,!stoppedEarly);
            // An added candidate counts as scored only when all of its passages were.
            var scoredSet=new TreeSet<Integer>();int addedScored=0;
            for(int k:best.keySet()) {
                if(k>=w && lastText.get(k)>=scoredTexts)continue;
                scoredSet.add(k);if(k>=w)addedScored++;
            }
            var scored=new ArrayList<>(scoredSet);
            var byModel=new ArrayList<>(scored);byModel.sort(Comparator.comparing((Integer k)->-best.get(k)).thenComparing(k->fusedPos.get(k)));
            var fusion=new HashMap<Integer,Double>();
            for(int modelRank=0;modelRank<byModel.size();modelRank++) { int k=byModel.get(modelRank);fusion.put(k,1d/(FUSION_OFFSET+rank.get(k))+1d/(FUSION_OFFSET+modelRank+1)); }
            scored.sort(Comparator.comparing((Integer k)->-fusion.get(k)).thenComparing(k->fusedPos.get(k)));
            var block=new Candidate[w+addedScored];
            for(int i=0;i<w;i++)if(!scoredSet.contains(i))block[i]=window.get(i);
            var next=scored.iterator();
            for(int i=0;i<block.length;i++)if(block[i]==null)block[i]=candidates.get(next.next());
            var taken=new HashSet<Integer>();
            for(int k:scoredSet)if(k>=w)taken.add(fusedPos.get(k));
            var order=new ArrayList<Candidate>(fused.subList(0,start));order.addAll(Arrays.asList(block));
            for(int p=start+w;p<fused.size();p++)if(!taken.contains(p))order.add(fused.get(p));
            if(addedScored>0 || stoppedEarly)LOG.log(System.Logger.Level.DEBUG,"Reranked "+w+" top candidates and "+addedScored+" of "+(candidates.size()-w)+" added from the keyword and vector lists"+(stoppedEarly?" (stopped)":""));
            return new Reranked(order,!stoppedEarly);
        } catch(RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING,"Reranking failed; the fused order was kept: "+e);
            return new Reranked(fused,false);
        }
    }
    private static Reranked stopped(List<Candidate> fused,String where) {
        LOG.log(System.Logger.Level.WARNING,"Reranking stopped "+where+" to keep the request's time limit; the fused order was kept");
        return new Reranked(fused,false);
    }
    /**
     * The text the reranker scores for a hit: the passage of the hit's section, prepared as for the vectors, that holds
     * the start of the hit's excerpt; otherwise the first three passages of that section. Empty when it has none.
     */
    private List<String> passages(LexicalIndex.Hit hit) {
        var record=content.knowledgeRecord(hit.recordId());
        if(record.isEmpty())return List.of();
        DocumentationPayload.Section section=null;
        for(int offset=0;section==null && offset<DocumentationPayload.MAX_SECTIONS;offset+=16) {
            var sections=content.sections(hit.recordId(),offset,16);
            for(var s:sections)if(s.id().equals(hit.sectionId())) { section=s;break; }
            if(sections.size()<16)break;
        }
        if(section==null)return List.of();
        var prepared=PASSAGES.prepare(record.get(),List.of(section)).passages();
        String excerpt=hit.excerpt().strip();excerpt=excerpt.substring(0,Math.min(RERANK_SNIPPET,excerpt.length()));
        for(var passage:prepared)if(!excerpt.isEmpty() && passage.input().contains(excerpt))return List.of(passage.input());
        return prepared.stream().limit(3).map(EmbeddingPassage::input).toList();
    }
    private static boolean sameLocation(SourceLocator saved,SourceLocator resolved) {
        // Explanations describe source omissions; they are not location identity.
        return saved.kind()==resolved.kind() && saved.relativePath().equals(resolved.relativePath())
                && saved.anchor().equals(resolved.anchor()) && saved.lines().equals(resolved.lines())
                && saved.section().equals(resolved.section());
    }
    private SymbolSource timedSymbols(Budget budget) {
        return new SymbolSource() {
            public SymbolSourceBinding binding() { return symbols.binding(); }
            public Optional<StoredCatalogRecord> canonical(String key) { budget.check();var found=symbols.canonical(key);budget.check();return found; }
            public List<StoredCatalogRecord> after(String id,int limit) { budget.check();var rows=symbols.after(id,limit);budget.check();return rows; }
            public Optional<StoredCatalogRecord> byRecordId(String id) { budget.check();var found=symbols.byRecordId(id);budget.check();return found; }
            public Optional<List<StoredCatalogRecord>> bySimpleName(String name,int limit) { budget.check();var rows=symbols.bySimpleName(name,limit);budget.check();return rows; }
            public void close() {}
        };
    }
    private static boolean eligible(KnowledgeRecord record) {
        var g=record.governance();var a=record.applicability();
        return record.knowledgeKind()!=KnowledgeRecord.KnowledgeKind.CANDIDATE_LEARNING && g.approval()==KnowledgeRecord.Approval.APPROVED
                && !g.owner().isBlank() && !g.provenance().isBlank() && !g.approvalEvidence().isBlank()
                && (a.scope()==KnowledgeRecord.ApplicabilityScope.GENERAL || a.sdkVersions().contains(record.sdkVersion()));
    }
    private Item verify(KnowledgeRecord record,LexicalIndex.Hit hit,boolean exact,Matched matched,Budget budget) {
        if(record.locator().kind()!=SourceLocator.Kind.SOURCE)throw error(Failure.INVALID_CONTENT,"content citation requires source locator");
        if(hit.excerpt().isEmpty() || hit.excerpt().length()>512 || !Float.isFinite(hit.score()))throw error(Failure.INVALID_CONTENT,"invalid excerpt");
        Optional<String> summary=Optional.empty();
        for(int offset=0;offset<DocumentationPayload.MAX_SECTIONS;offset++) {
            budget.charge(1);var sections=content.sections(record.id(),offset,1);
            if(sections.isEmpty())break;
            if(sections.size()!=1)throw error(Failure.INVALID_CONTENT,"unbounded section response");
            var section=sections.getFirst();
            // The first section is always read before the cited one: one sentence from it says what the record is.
            if(offset==0)summary=RecordSummary.of(record,section);
            if(record.recordType()==KnowledgeRecord.RecordType.EXPLANATION ? section.citation().isEmpty() : !section.locator().equals(record.locator()))
                throw error(Failure.INVALID_CONTENT,"foreign section locator");
            if(!section.id().equals(hit.sectionId()))continue;
            String projection=null;
            if(hit.label().equals("title") && section.title().contains(hit.excerpt()))projection=section.title();
            for(var block:section.blocks())if(block.label().equals(hit.label())) {
                String text=DocumentationText.block(block);if(text.contains(hit.excerpt())) { projection=text;break; }
            }
            if(projection==null)throw error(Failure.INVALID_CONTENT,"excerpt is not from cited section");
            if(hit.highlights().size()>32 || hit.highlights().stream().anyMatch(s->s.end()>hit.excerpt().length()))throw error(Failure.INVALID_CONTENT,"invalid highlights");
            return new Item(record,binding.source(),section.id(),section.locator(),section.citation(),hit.label(),hit.excerpt(),hit.highlights(),hit.score(),exact,projection.length()>hit.excerpt().length(),matched,summary);
        }
        throw error(Failure.INVALID_CONTENT,"missing cited section");
    }
    /** Separate backend operation, sharing request budgets with primary retrieval; ordinary search never traverses. */
    public RelatedPage searchWithRelated(Request request,RelationshipStore relationships,String seedKey) {
        long started=System.nanoTime();
        if(relationships==null)throw error(Failure.CAPABILITY_UNAVAILABLE,"relationship capability unavailable");
        if(relationships.servingBinding().isEmpty())throw error(Failure.CAPABILITY_UNAVAILABLE,"validated relationship handle required");
        if(!relationships.servingBinding().orElseThrow().equals(binding.source()))throw error(Failure.SOURCE_MISMATCH,"foreign relationship handle");
        Page primary=search(request);
        int remaining=request.limits().work()-primary.workCharged();
        int candidates=request.limits().candidates()-primary.candidatesExamined();
        if(candidates<1)throw error(Failure.CANDIDATE_LIMIT,"no remaining relationship candidates");
        long nanos=request.limits().timeoutMillis()*1_000_000L-(System.nanoTime()-started);
        if(remaining<3)throw error(Failure.WORK_LIMIT,"no remaining relationship budget");
        if(nanos<=0)throw error(Failure.TIME_LIMIT,"no remaining relationship deadline");
        int bytes=request.limits().responseBytes()-primaryBytes(primary);
        if(bytes<65536)throw error(Failure.PAYLOAD_LIMIT,"no remaining relationship payload budget");
        var limits=new TraversalLimits(1,Math.min(candidates,Math.min(20,remaining/3)),Math.min(40,remaining/3),Math.min(20,candidates),Math.min(10,candidates),nanos,
                Math.min(100000,remaining/3),bytes);
        var related=relationships.traverse(new TraversalRequest(seedKey,TraversalRequest.Mode.DIRECT,TraversalRequest.Direction.OUT,Set.of(),limits,null));
        if(!related.buildId().equals(binding.source().buildId()) || !related.scope().sdkVersion().equals(binding.source().sdkVersion()))
            throw error(Failure.SOURCE_MISMATCH,"foreign relationship context");
        return new RelatedPage(primary,related);
    }
    public record RelatedPage(Page primary,TraversalResult related) {}
    private static int primaryBytes(Page page) { long size=4096;for(var item:page.items())size+=itemBytes(item);return (int)Math.min(1_048_576,size); }
    private static long itemBytes(Item item) {
        return 1024L+6L*(item.record().toString().getBytes(StandardCharsets.UTF_8).length+item.source().toString().getBytes(StandardCharsets.UTF_8).length
                +item.sectionId().getBytes(StandardCharsets.UTF_8).length+item.label().getBytes(StandardCharsets.UTF_8).length
                +item.snippet().getBytes(StandardCharsets.UTF_8).length)+item.highlights().size()*64L;
    }
    private static final class Budget {
        final Limits limits;final long deadline;int used;long bytes=4096;
        Budget(Limits limits) { this.limits=limits;deadline=System.nanoTime()+limits.timeoutMillis()*1_000_000L; }
        void check() { if(Thread.currentThread().isInterrupted() || System.nanoTime()>=deadline)throw error(Failure.TIME_LIMIT,"retrieval deadline"); }
        int remaining() { return limits.work()-used; }
        void charge(int n) { check();if(n<0 || n>remaining())throw error(Failure.WORK_LIMIT,"retrieval work limit");used+=n; }
        void refund(int n) { used-=n; }
        int millis() { check();return (int)Math.max(1,(deadline-System.nanoTime())/1_000_000L); }
        void payload(Item item) { check();long n=itemBytes(item);if(bytes+n>limits.responseBytes())throw error(Failure.PAYLOAD_LIMIT,"retrieval payload limit");bytes+=n; }
    }
    private String digest(Request request) {
        var values=new ArrayList<String>();values.add("search_knowledge/backend/2");values.add(binding.toString());
        values.add(ContractVersions.INTERFACE);values.add(ContractVersions.IDENTITY);values.add(Integer.toString(ContractVersions.SCHEMA));
        values.add(request.text());values.add(request.sourceSdk().orElse(""));values.add(request.buildId().orElse(""));values.add(request.targetSdk().orElse(""));values.add(request.limits().toString());
        if(request.mode()==Mode.HYBRID)vectors.ifPresent(v->{ values.add("hybrid/"+FUSION_WINDOW+"/"+FUSION_OFFSET);values.add(v.fingerprint().digest()); });
        if(request.mode()==Mode.HYBRID && !request.text().isEmpty() && vectors.isPresent())reranker.ifPresent(r->{ values.add("rerank/"+RERANK_WINDOW+"+"+RERANK_LIST+"+"+RERANK_LIST+"/"+FUSION_OFFSET);values.add(r.modelHash()); });
        new TreeMap<>(request.filters()).forEach((k,v)->{values.add(k);values.add(v);});
        return ContentHashes.digest("retrieval-cursor/1",values);
    }
    private String encode(String digest,int offset) { String payload="1:"+digest+":"+offset;return payload+"."+Base64.getUrlEncoder().withoutPadding().encodeToString(sign(payload)); }
    private int decode(String token,String digest,int candidates) {
        try {
            int dot=token.lastIndexOf('.');String payload=token.substring(0,dot);
            if(!MessageDigest.isEqual(sign(payload),Base64.getUrlDecoder().decode(token.substring(dot+1))) || !payload.startsWith("1:"+digest+":"))throw new IllegalArgumentException();
            int offset=Integer.parseInt(payload.substring(3+digest.length()));if(offset<1 || offset>=candidates)throw new IllegalArgumentException();return offset;
        } catch(IllegalArgumentException | IndexOutOfBoundsException e) { throw error(Failure.INVALID_CONTINUATION,"invalid, stale or rebound continuation"); }
    }
    private byte[] sign(String text) {
        try { var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(key,"HmacSHA256"));return mac.doFinal(text.getBytes(StandardCharsets.UTF_8)); }
        catch(java.security.GeneralSecurityException e) { throw new IllegalStateException(e); }
    }
    private static RetrievalException error(Failure failure,String message) { return new RetrievalException(failure,message); }
}
