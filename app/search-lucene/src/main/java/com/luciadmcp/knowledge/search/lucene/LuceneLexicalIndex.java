package com.luciadmcp.knowledge.search.lucene;

import com.luciadmcp.knowledge.domain.*;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.CharArraySet;
import org.apache.lucene.analysis.WordlistLoader;
import org.apache.lucene.analysis.en.EnglishAnalyzer;
import org.apache.lucene.analysis.miscellaneous.PerFieldAnalyzerWrapper;
import org.apache.lucene.analysis.snowball.SnowballFilter;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;
import org.apache.lucene.document.*;
import org.apache.lucene.index.*;
import org.apache.lucene.search.*;
import org.apache.lucene.search.similarities.BM25Similarity;
import org.apache.lucene.store.*;
import org.apache.lucene.util.BytesRef;
import org.apache.lucene.util.Version;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.util.*;
import static com.luciadmcp.knowledge.search.lucene.RecordFields.exact;

/** Persistent, source-bound derived BM25 projection. SQLite retains authoritative content. */
public final class LuceneLexicalIndex implements LexicalIndex {
    private final Directory directory;
    private final DirectoryReader reader;
    private final Binding binding;
    private final StandardAnalyzer analyzer = new StandardAnalyzer();
    private final Analyzer topicAnalyzer = topicAnalyzer();
    private static final int SECTION_BATCH=16, ID_BATCH=128, EXCERPT_CHARS=512;
    private static final float EXPLANATION_TOPIC_BONUS = 12f;
    /**
     * Share of the question's word weight at which an explanation starts to get the topic bonus, and at which it
     * gets all of it. The bonus grows in between, so a small change in word weights (other explanations added)
     * moves an explanation a little, not past a cliff.
     */
    private static final double TOPIC_SHARE_START=0.4, TOPIC_SHARE_FULL=0.5;
    /** Most explanations given a bonus in one query; the rest have the smallest shares. */
    private static final int TOPIC_MAX_BOOSTED=256;
    /** Explanation text only, stemmed and without common English words, for the topic coverage check. */
    private static final String TOPIC="topic";
    private static final CharArraySet TOPIC_STOPWORDS;
    static {
        try(var words=SnowballFilter.class.getResourceAsStream("english_stop.txt")) {
            TOPIC_STOPWORDS=CharArraySet.unmodifiableSet(WordlistLoader.getSnowballWordSet(
                    new java.io.InputStreamReader(Objects.requireNonNull(words),java.nio.charset.StandardCharsets.UTF_8)));
        } catch(IOException e) { throw new UncheckedIOException(e); }
    }
    private static Analyzer topicAnalyzer() { return new EnglishAnalyzer(TOPIC_STOPWORDS); }

    private static Map<String,String> metadata(Binding b) {
        return Map.of("sdk",b.source().sdkVersion(),"build",b.source().buildId(),
                "capabilities",b.source().capabilityFingerprint(),"runtime",b.runtimeFingerprint(),
                "recipe",b.recipe(),"lucene",Version.LATEST.toString(),"scoring","shared-prose-statistics/1;explanation-topic/2");
    }
    public LuceneLexicalIndex(Path path, Binding expected) {
        Directory opened=null;DirectoryReader admitted=null;
        try {
            if(!Files.isDirectory(path))throw new IllegalStateException("INDEX_UNAVAILABLE: lexical directory required");
            opened=FSDirectory.open(path);admitted=DirectoryReader.open(opened);
            if(!metadata(expected).equals(admitted.getIndexCommit().getUserData()))
                throw new IllegalStateException("INCOMPATIBLE_LEXICAL_INDEX: source/runtime/recipe mismatch; rebuild required");
            directory=opened;reader=admitted;binding=expected;
        } catch(IOException | RuntimeException failure) {
            try { if(admitted!=null)admitted.close(); }catch(IOException ignored) { }
            try { if(opened!=null)opened.close(); }catch(IOException ignored) { }
            throw new IllegalStateException("LEXICAL_INDEX_UNAVAILABLE: "+failure.getMessage(),failure);
        }
    }
    /** CREATE commits atomically; rollback leaves any prior committed generation intact. */
    public static void build(Path path, DocumentationSource source) { build(path,source,ParentText.Source.NONE); }
    /**
     * As {@link #build(Path,DocumentationSource)}; a type whose first sentence names a direct supertype also gets that
     * supertype's first sentence as search text that is not stored ({@link ParentText}).
     */
    public static void build(Path path, DocumentationSource source, ParentText.Source parents) { build(path,source,parents,()->source); }
    /**
     * As {@link #build(Path,DocumentationSource,ParentText.Source)}, reading each slice of records through its own
     * source from {@code readers} (closed after use when it is {@link AutoCloseable}), so the reads of the slices do not
     * wait on one connection.
     */
    public static void build(Path path, DocumentationSource source, ParentText.Source parents, java.util.function.Supplier<DocumentationSource> readers) {
        Objects.requireNonNull(source);Objects.requireNonNull(parents);Binding binding=Binding.of(source);
        var ids=new ArrayList<String>();
        String cursor="";
        while(true) {
            var batch=source.documentationIdsAfter(cursor,ID_BATCH);
            if(batch.size()>ID_BATCH)throw new IllegalStateException("SOURCE_BATCH_LIMIT");
            for(String id:batch) { if(id.compareTo(cursor)<=0)throw new IllegalStateException("SOURCE_CURSOR_ORDER");ids.add(id);cursor=id; }
            if(batch.size()<ID_BATCH)break;
        }
        // Consecutive slices of the ID order are built on their own threads, then joined in slice order, so the
        // documents keep the ID order of a one-thread build (AddOrder).
        int parts=Math.max(1,Math.min(WORKERS,ids.size()/MIN_PER_PART));
        var slices=new ArrayList<Path>();
        try {
            for(int i=0;i<parts;i++)slices.add(Files.createTempDirectory(path.toAbsolutePath().getParent(),path.getFileName()+".slice-"));
            var pool=java.util.concurrent.Executors.newFixedThreadPool(parts);
            try {
                var done=new ArrayList<java.util.concurrent.Future<?>>();
                for(int i=0;i<parts;i++) {
                    var slice=ids.subList(ids.size()*i/parts,ids.size()*(i+1)/parts);Path folder=slices.get(i);
                    done.add(pool.submit(() -> {
                        var reader=readers.get();
                        try { buildSlice(folder,slice,reader,parents,binding); }
                        finally { if(reader!=source && reader instanceof AutoCloseable c)c.close(); }
                        return null;
                    }));
                }
                for(var f:done) {
                    try { f.get(); }
                    catch(java.util.concurrent.ExecutionException e) {
                        if(e.getCause() instanceof RuntimeException r)throw r;
                        if(e.getCause() instanceof Error r)throw r;
                        throw new UncheckedIOException("LEXICAL_BUILD_FAILED",e.getCause() instanceof IOException io?io:new IOException(e.getCause()));
                    }
                }
            } catch(InterruptedException e) { Thread.currentThread().interrupt();throw new IllegalStateException("LEXICAL_BUILD_INTERRUPTED",e); }
            finally { pool.shutdownNow(); }
            try(var directory=FSDirectory.open(path);var analyzer=analyzer()) {
                var writer=new IndexWriter(directory,config(analyzer));
                try {
                    var opened=new ArrayList<Directory>();
                    try {
                        for(Path slice:slices)opened.add(FSDirectory.open(slice));
                        writer.addIndexes(opened.toArray(Directory[]::new));
                    } finally { for(var d:opened)d.close(); }
                    if(!binding.equals(Binding.of(source)))throw new IllegalStateException("SOURCE_BINDING_CHANGED");
                    writer.setLiveCommitData(metadata(binding).entrySet());writer.commit();
                } catch(IOException | RuntimeException | Error failure) {
                    try { writer.rollback(); }catch(IOException rollback) { failure.addSuppressed(rollback); }
                    throw failure;
                } finally { writer.close(); }
            }
        } catch(IOException e) { throw new UncheckedIOException("LEXICAL_BUILD_FAILED",e); }
        finally { for(Path slice:slices)deleteTree(slice); }
    }
    /** Threads for {@link #build}; a slice under {@link #MIN_PER_PART} records is not worth its own. */
    private static final int WORKERS=Math.min(8,Runtime.getRuntime().availableProcessors()), MIN_PER_PART=500;
    private static PerFieldAnalyzerWrapper analyzer() { return new PerFieldAnalyzerWrapper(new StandardAnalyzer(),Map.of(TOPIC,topicAnalyzer())); }
    private static IndexWriterConfig config(Analyzer analyzer) {
        var config=AddOrder.keep(new IndexWriterConfig(analyzer).setOpenMode(IndexWriterConfig.OpenMode.CREATE).setCommitOnClose(false));
        config.setSimilarity(new BM25Similarity());
        return config;
    }
    private static void buildSlice(Path folder,List<String> ids,DocumentationSource source,ParentText.Source parents,Binding binding) throws IOException {
        try(var directory=FSDirectory.open(folder);var analyzer=analyzer();var writer=new IndexWriter(directory,config(analyzer))) {
            for(String id:ids) {
                var record=source.knowledgeRecord(id).orElseThrow(()->new IllegalStateException("MISSING_METADATA"));
                if(!record.id().equals(id) || !record.sdkVersion().equals(binding.source().sdkVersion()))throw new IllegalStateException("FOREIGN_SOURCE_RECORD");
                writer.addDocument(project(record,source,parents));
            }
            writer.commit();
        }
    }
    private static void deleteTree(Path root) {
        try(var paths=Files.walk(root)) { for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p); }
        catch(IOException | UncheckedIOException ignored) { }
    }
    private static Document project(KnowledgeRecord r,DocumentationSource source,ParentText.Source parents) {
        var d=new Document();RecordFields.add(d,r);
        r.symbol().ifPresent(s->{
            boolean callable=s.elementKind().equals("METHOD")||s.elementKind().equals("CONSTRUCTOR");
            String canonical=s.owner()+(s.member().isEmpty()?"":"#"+s.member()+(callable?"("+String.join(",",s.parameterTypes())+")":""));
            exact(d,"canonical",canonical);exact(d,"normalized",normalize(canonical));
            String simple=s.owner().substring(s.owner().lastIndexOf('.')+1);
            for(String name:List.of(canonical,s.owner(),simple,s.member()))if(!name.isEmpty()) {
                exact(d,"symbolPrefix",normalize(name));
                for(String token:camel(name))exact(d,"camel",token);
                d.add(new TextField("prose",name,Field.Store.NO));
            }
        });
        int offset=0,totalBytes=0;boolean deprecated=false;DocumentationPayload.Section first=null;
        while(true) {
            var sections=source.sections(r.id(),offset,SECTION_BATCH);
            if(sections.size()>SECTION_BATCH || offset+sections.size()>DocumentationPayload.MAX_SECTIONS)throw new IllegalStateException("SOURCE_SECTION_LIMIT");
            if(first==null && !sections.isEmpty())first=sections.getFirst();
            for(var section:sections) {
                if (r.recordType()==KnowledgeRecord.RecordType.EXPLANATION && !section.id().equals("explanation")) continue;
                addSegment(d,section.id(),"title",section.title());
                boolean topic=r.recordType()==KnowledgeRecord.RecordType.EXPLANATION;
                if(topic)d.add(new TextField(TOPIC,section.title(),Field.Store.NO));
                if(r.recordType()==KnowledgeRecord.RecordType.EXAMPLE)for(String token:camel(section.title()))exact(d,"camel",token);
                for(var block:section.blocks()) {
                    // Canonical projection includes code, link labels, structured tables and nested lists.
                    String text=DocumentationText.block(block);
                    // The tokenizer keeps "TLspShapeLayerBuilder.newBuilder" as one term; index identifiers separately.
                    if(block.kind()==DocumentationPayload.BlockKind.CODE)
                        d.add(new TextField("prose",String.join(" ",new LinkedHashSet<>(Arrays.asList(text.split("[^A-Za-z0-9_$]+")))),Field.Store.NO));
                    totalBytes+=text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
                    if(totalBytes>DocumentationPayload.MAX_BYTES)throw new IllegalStateException("PAYLOAD_TOO_LARGE");
                    // The @since version is record metadata, not content: keep it out of matching and
                    // excerpts (as the embedding text does); get_record still returns it.
                    if(!block.label().equals("since"))
                        addSegment(d,section.id(),block.label(),text, r.recordType()==KnowledgeRecord.RecordType.GUIDE && block.kind()==DocumentationPayload.BlockKind.NOTE && block.label().equals("notes"));
                    if(topic)d.add(new TextField(TOPIC,text,Field.Store.NO));
                    deprecated|=RecordFields.deprecated(block);
                }
            }
            offset+=sections.size();if(sections.size()<SECTION_BATCH)break;
        }
        if(offset==0)throw new IllegalStateException("MISSING_CONTENT");
        // Words of the parent's first sentence help a subclass doc that only names its parent; never stored, so never shown.
        ParentText.of(r,first,parents).ifPresent(text->d.add(new TextField("prose",text,Field.Store.NO)));
        exact(d,"deprecated",Boolean.toString(deprecated));return d;
    }
    private static void addSegment(Document d,String id,String label,String text) {
        addSegment(d,id,label,text,false);
    }
    private static void addSegment(Document d,String id,String label,String text,boolean informal) {
        d.add(new TextField(informal?"informalNotes":"prose",label+"\n"+text,Field.Store.NO));
        d.add(new StoredField("section",id));d.add(new StoredField("label",label));d.add(new StoredField("projection",text));
    }
    private static String normalize(String s) { return s.replaceAll("\\s+","").toLowerCase(Locale.ROOT); }
    private static List<String> camel(String s) {
        return Arrays.stream(s.replaceAll("([a-z0-9])([A-Z])","$1 $2").replaceAll("([A-Z])([A-Z][a-z])","$1 $2").split("[^A-Za-z0-9]+"))
                .filter(v->!v.isEmpty()).map(v->v.toLowerCase(Locale.ROOT)).toList();
    }
    private List<String> tokens(String text) throws IOException {
        var result=new ArrayList<String>();
        try(var stream=analyzer.tokenStream("prose",text)) {
            var term=stream.addAttribute(CharTermAttribute.class);stream.reset();
            while(stream.incrementToken()) { if(result.size()>=128)throw new IllegalArgumentException("INVALID_REQUEST: too many query tokens");result.add(term.toString()); }
            stream.end();
        }
        // StandardAnalyzer keeps stopwords; for natural-language questions they match nearly every record.
        var content=result.stream().filter(t->!org.apache.lucene.analysis.en.EnglishAnalyzer.ENGLISH_STOP_WORDS_SET.contains(t)).toList();
        return content.isEmpty()?result:content;
    }
    private List<String> topicTerms(String text) throws IOException {
        var result=new LinkedHashSet<String>();
        try(var stream=topicAnalyzer.tokenStream(TOPIC,text)) {
            var term=stream.addAttribute(CharTermAttribute.class);stream.reset();
            while(stream.incrementToken())result.add(term.toString());
            stream.end();
        }
        return List.copyOf(result);
    }
    /**
     * Explanations that cover the question's topic, each with the share of the bonus it gets: they contain at
     * least two of its words, and the words they contain carry enough of the question's weight (full bonus from
     * half the weight, a smaller one from {@link #TOPIC_SHARE_START}). A word weighs more when fewer explanations
     * use it, so common words such as "layer" or "view" cannot carry the match alone. Words are compared stemmed
     * and without common English words, so "keeps" matches "keep" and "my" or "does" do not count. Words no
     * explanation uses are left out.
     */
    private Map<String,Double> coveringExplanations(String text) throws IOException {
        int explanations=reader.getDocCount(TOPIC);
        if(explanations==0)return Map.of();
        // A word no explanation uses cannot tell them apart, so it does not count.
        var terms=new ArrayList<String>();var frequencies=new ArrayList<Integer>();
        for(String term:topicTerms(text)) {
            int df=reader.docFreq(new Term(TOPIC,term));
            if(df>0) { terms.add(term);frequencies.add(df); }
        }
        if(terms.size()<2)return Map.of();
        var weights=new double[terms.size()];double total=0;
        for(int i=0;i<terms.size();i++) {
            int df=frequencies.get(i);
            weights[i]=Math.log(1+(explanations-df+0.5)/(df+0.5));total+=weights[i];
        }
        var found=new TreeMap<String,Double>();
        for(var leaf:reader.leaves()) {
            var postings=leaf.reader().terms(TOPIC);if(postings==null)continue;
            var covered=new HashMap<Integer,double[]>();var iterator=postings.iterator();
            for(int i=0;i<terms.size();i++) {
                if(!iterator.seekExact(new BytesRef(terms.get(i))))continue;
                var docs=iterator.postings(null,PostingsEnum.NONE);
                for(int doc=docs.nextDoc();doc!=DocIdSetIterator.NO_MORE_DOCS;doc=docs.nextDoc()) {
                    var sum=covered.computeIfAbsent(doc,k->new double[2]);sum[0]+=weights[i];sum[1]++;
                }
            }
            var ids=DocValues.getSorted(leaf.reader(),"idOrder");var live=leaf.reader().getLiveDocs();
            for(var entry:new TreeMap<>(covered).entrySet()) {
                int doc=entry.getKey();
                double bonus=topicBonusShare(entry.getValue()[0]/total);
                if(entry.getValue()[1]<2 || bonus<=0 || live!=null && !live.get(doc))continue;
                if(!ids.advanceExact(doc))throw new IllegalStateException("CORRUPT_INDEX_ID");
                found.put(ids.lookupOrd(ids.ordValue()).utf8ToString(),bonus);
            }
        }
        if(found.size()<=TOPIC_MAX_BOOSTED)return found;
        var kept=new TreeMap<String,Double>();
        found.entrySet().stream().sorted(Map.Entry.<String,Double>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(TOPIC_MAX_BOOSTED).forEach(e->kept.put(e.getKey(),e.getValue()));
        return kept;
    }
    /** Part of the topic bonus for an explanation whose words carry this share of the question's weight. */
    static double topicBonusShare(double weightShare) {
        if(weightShare>=TOPIC_SHARE_FULL)return 1;
        if(weightShare<=TOPIC_SHARE_START)return 0;
        return (weightShare-TOPIC_SHARE_START)/(TOPIC_SHARE_FULL-TOPIC_SHARE_START);
    }
    private org.apache.lucene.search.Query query(Query request,List<String> tokens) throws IOException {
        var all=new BooleanQuery.Builder();
        if(request.text().isEmpty())all.add(new MatchAllDocsQuery(),BooleanClause.Occur.MUST);
        else {
            var words=new BooleanQuery.Builder();
            words.add(new BoostQuery(new TermQuery(new Term("canonical",request.text())),8),BooleanClause.Occur.SHOULD);
            words.add(new BoostQuery(new TermQuery(new Term("normalized",normalize(request.text()))),6),BooleanClause.Occur.SHOULD);
            words.add(new BoostQuery(new PrefixQuery(new Term("symbolPrefix",normalize(request.text()))),3),BooleanClause.Occur.SHOULD);
            for(String token:tokens) {
                words.add(new TermQuery(new Term("prose",token)),BooleanClause.Occur.SHOULD);
                words.add(new BoostQuery(new TermQuery(new Term("informalNotes",token)),0.2f),BooleanClause.Occur.SHOULD);
                words.add(new BoostQuery(new PrefixQuery(new Term("camel",token)),2),BooleanClause.Occur.SHOULD);
            }
            request.priorityRecordIds().forEach(id->words.add(new TermQuery(new Term("id",id)),BooleanClause.Occur.SHOULD));
            words.setMinimumNumberShouldMatch(1);all.add(words.build(),BooleanClause.Occur.MUST);
            if (!request.filters().containsKey("knowledgeKind") && !request.filters().containsKey("recordType")) {
                var covering = coveringExplanations(request.text());
                if (!covering.isEmpty()) {
                    // A summary must cover the topic before it gets a boost in mixed results; the boost grows with
                    // how much of the topic it covers.
                    var bonuses = new BooleanQuery.Builder();
                    covering.forEach((id,share) -> bonuses.add(new BoostQuery(new ConstantScoreQuery(new TermQuery(new Term("id",id))),
                            (float)(EXPLANATION_TOPIC_BONUS*share)),BooleanClause.Occur.SHOULD));
                    var explanation = new BooleanQuery.Builder()
                            .add(new TermQuery(new Term("knowledgeKind",KnowledgeRecord.KnowledgeKind.DERIVED_EXPLANATION.name())),BooleanClause.Occur.FILTER)
                            .add(new TermQuery(new Term("approval",KnowledgeRecord.Approval.APPROVED.name())),BooleanClause.Occur.FILTER)
                            .add(bonuses.build(),BooleanClause.Occur.MUST);
                    all.add(explanation.build(),BooleanClause.Occur.SHOULD);
                }
            }
        }
        RecordFields.filter(all,request.filters());
        return all.build();
    }
    /** Treat the two prose fields as one statistical population; rarity in notes must not cancel their lower boost. */
    private static final class SharedProseSearcher extends IndexSearcher {
        SharedProseSearcher(IndexReader reader) { super(reader); }
        private static boolean prose(String field) { return field.equals("prose") || field.equals("informalNotes"); }
        @Override public CollectionStatistics collectionStatistics(String field) throws IOException {
            if(!prose(field))return super.collectionStatistics(field);
            var text=super.collectionStatistics("prose");var notes=super.collectionStatistics("informalNotes");
            if(text==null)return notes;if(notes==null)return text;
            // Each populated field is an observation, including both observations in mixed-content documents.
            return new CollectionStatistics(field,text.maxDoc()+notes.maxDoc(),text.docCount()+notes.docCount(),
                    text.sumTotalTermFreq()+notes.sumTotalTermFreq(),text.sumDocFreq()+notes.sumDocFreq());
        }
        @Override public TermStatistics termStatistics(Term term,int docFreq,long totalTermFreq) throws IOException {
            if(!prose(term.field()))return super.termStatistics(term,docFreq,totalTermFreq);
            var other=new Term(term.field().equals("prose")?"informalNotes":"prose",term.bytes());
            return super.termStatistics(term,docFreq+getIndexReader().docFreq(other),totalTermFreq+getIndexReader().totalTermFreq(other));
        }
    }
    private record Candidate(int doc,String id,float score) { }
    private static final Comparator<Candidate> ORDER=Comparator.comparingDouble((Candidate c)->-c.score()).thenComparing(Candidate::id);
    private static final class BudgetReached extends RuntimeException { }
    @Override public Binding binding() { return binding; }
    @Override public Page search(Query request) {
        Objects.requireNonNull(request);long deadline=System.nanoTime()+request.timeoutMillis()*1_000_000L;
        try {
            var terms=tokens(request.text());var searcher=new SharedProseSearcher(reader);searcher.setSimilarity(new BM25Similarity());
            searcher.setTimeout(()->System.nanoTime()>=deadline);
            int retainedLimit=Math.min(request.offset()+request.pageSize(),request.candidateLimit());
            Comparator<Candidate> order=Comparator.comparing((Candidate c)->!request.priorityRecordIds().contains(c.id())).thenComparing(ORDER);
            var heap=new PriorityQueue<Candidate>(retainedLimit,order.reversed());
            int[] work={0};long[] matched={0};boolean[] bounded={false};String[] reason={"COMPLETE"};
            var collector=new SimpleCollector() {
                Scorable scorer;int base;SortedDocValues ids;
                @Override protected void doSetNextReader(LeafReaderContext context) throws IOException { base=context.docBase;ids=DocValues.getSorted(context.reader(),"idOrder"); }
                @Override public void setScorer(Scorable scorer) { this.scorer=scorer; }
                @Override public ScoreMode scoreMode() { return ScoreMode.COMPLETE; }
                @Override public void collect(int doc) throws IOException {
                    if(System.nanoTime()>=deadline || work[0]>=request.workLimit()) {
                        bounded[0]=true;reason[0]=System.nanoTime()>=deadline?"TIME_LIMIT":"WORK_LIMIT";throw new BudgetReached();
                    }
                    work[0]++;matched[0]++;if(!ids.advanceExact(doc))throw new IllegalStateException("CORRUPT_INDEX_ID");
                    var c=new Candidate(base+doc,ids.lookupOrd(ids.ordValue()).utf8ToString(),request.text().isEmpty()?0:scorer.score());
                    if(heap.size()<retainedLimit)heap.add(c);else if(order.compare(c,heap.peek())<0) { heap.poll();heap.add(c); }
                }
            };
            var luceneQuery=query(request,terms);
            try { searcher.search(luceneQuery,collector); }catch(BudgetReached ignored) { }
            if(searcher.timedOut()) { bounded[0]=true;reason[0]="TIME_LIMIT"; }
            else if(bounded[0] && retainedLimit>0) {
                // The scan above stops in index order, so on a large corpus its retained set is arbitrary.
                // Rank the whole match set with Lucene's top-k scorer instead; counts stay lower bounds.
                heap.clear();
                for(var top:searcher.search(luceneQuery,retainedLimit).scoreDocs) heap.add(candidate(top.doc,top.score));
                if(!request.priorityRecordIds().isEmpty()) {
                    var priority=new BooleanQuery.Builder().add(luceneQuery,BooleanClause.Occur.MUST);
                    var ids=new BooleanQuery.Builder();request.priorityRecordIds().forEach(id->ids.add(new TermQuery(new Term("id",id)),BooleanClause.Occur.SHOULD));
                    priority.add(ids.build(),BooleanClause.Occur.FILTER);
                    for(var top:searcher.search(priority.build(),request.priorityRecordIds().size()).scoreDocs) {
                        var c=candidate(top.doc,top.score);
                        if(heap.stream().noneMatch(h->h.doc()==c.doc())) { heap.add(c);if(heap.size()>retainedLimit)heap.poll(); }
                    }
                }
            }
            var ordered=new ArrayList<>(heap);ordered.sort(order);var hits=new ArrayList<Hit>();
            var stored=reader.storedFields();
            int payloadBytes=32768;boolean payloadLimited=false;
            for(var c:ordered.subList(Math.min(request.offset(),ordered.size()),ordered.size())) {
                var hit=hit(c,stored.document(c.doc()),terms);
                // Conservative JSON escaping allowance; reserve binding/context/framing before hits.
                long bytes=256L+6L*(hit.recordId().getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                        +hit.sectionId().getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                        +hit.label().getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                        +hit.excerpt().getBytes(java.nio.charset.StandardCharsets.UTF_8).length)+hit.highlights().size()*64L;
                if(payloadBytes+bytes>1_048_576) { payloadLimited=true;break; }
                payloadBytes+=(int)bytes;hits.add(hit);
            }
            if(payloadLimited)reason[0]="PAYLOAD_LIMIT";
            else if(!bounded[0] && matched[0]>request.offset()+hits.size())reason[0]=request.candidateLimit()<request.pageSize()?"CANDIDATE_LIMIT":"PAGE_LIMIT";
            return new Page(binding,request.targetSdkVersion(),hits,matched[0],bounded[0]?CountRelation.LOWER_BOUND:CountRelation.EXACT,
                    work[0],bounded[0]||payloadLimited||matched[0]>request.offset()+hits.size(),reason[0]);
        }catch(IOException e) { throw new UncheckedIOException("LEXICAL_SEARCH_FAILED",e); }
    }
    private Candidate candidate(int doc,float score) throws IOException {
        var leaf=reader.leaves().get(ReaderUtil.subIndex(doc,reader.leaves()));
        var ids=DocValues.getSorted(leaf.reader(),"idOrder");
        if(!ids.advanceExact(doc-leaf.docBase))throw new IllegalStateException("CORRUPT_INDEX_ID");
        return new Candidate(doc,ids.lookupOrd(ids.ordValue()).utf8ToString(),score);
    }
    private static Hit hit(Candidate c,Document d,List<String> terms) {
        String[] texts=d.getValues("projection"),ids=d.getValues("section"),labels=d.getValues("label");
        var patterns=terms.stream().map(term->java.util.regex.Pattern.compile(term,
                java.util.regex.Pattern.LITERAL | java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.UNICODE_CASE)).toList();
        int chosen=texts.length>1?1:0,position=0,best=0;
        for(int i=0;i<texts.length;i++) {
            int count=0,first=-1;
            for(var pattern:patterns) {
                var match=pattern.matcher(texts[i]);
                if(match.find()) { count++;int at=match.start();if(first<0 || at<first)first=at; }
                else if(pattern.matcher(labels[i]).find())count++;
            }
            if(count>best) { best=count;chosen=i;position=Math.max(0,first-80); }
        }
        String text=texts[chosen];position=Math.min(position,Math.max(0,text.length()-EXCERPT_CHARS));
        // Keep offsets in Java UTF-16 coordinates without splitting surrogate pairs.
        if(position>0 && Character.isLowSurrogate(text.charAt(position)))position--;
        int end=Math.min(text.length(),position+EXCERPT_CHARS);if(end<text.length() && Character.isHighSurrogate(text.charAt(end-1)))end--;
        String excerpt=text.substring(position,end);var spans=new ArrayList<Span>();
        for(var pattern:patterns) {
            var match=pattern.matcher(excerpt);
            if(match.find() && spans.size()<32)spans.add(new Span(match.start(),match.end()));
        }
        return new Hit(c.id(),c.score(),ids[chosen],labels[chosen],excerpt,spans);
    }
    /** Full segment checksum verification at immutable bundle admission. */
    public void verifyIntegrity() {
        try { for(var leaf:reader.leaves())leaf.reader().checkIntegrity(); }
        catch(IOException e) { throw new UncheckedIOException("CORRUPT_LEXICAL_INDEX",e); }
    }
    @Override public void close() {
        analyzer.close();topicAnalyzer.close();try { reader.close(); }catch(IOException e) { throw new UncheckedIOException(e); }
        finally { try { directory.close(); }catch(IOException e) { throw new UncheckedIOException(e); } }
    }
}
