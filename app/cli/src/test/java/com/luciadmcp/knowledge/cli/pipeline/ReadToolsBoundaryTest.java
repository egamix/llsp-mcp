package com.luciadmcp.knowledge.cli.pipeline;
import com.luciadmcp.knowledge.domain.*;
import com.luciadmcp.knowledge.catalog.sqlite.*;
import com.luciadmcp.knowledge.search.lucene.*;
import com.luciadmcp.knowledge.mcp.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.luciadmcp.knowledge.mcp.Wire.map;
class ReadToolsBoundaryTest {
 @TempDir Path temp;
 static final String BUILD="b-"+"a".repeat(64);
 static Map<String,Object> q(Object... pairs) { var m=map("contractVersion","read-tools/5");for(int i=0;i<pairs.length;i+=2)m.put((String)pairs[i],pairs[i+1]);return m; }
 static String add(SqliteCatalogStore store,String owner,int count,String text) {
  var tuple=new CatalogRecord("1",owner,"TYPE",owner,"Widget",owner.replace('.','/')+".html","");String id=IdentityFields.recordId(tuple);
  var loc=new SourceLocator(SourceLocator.Kind.SOURCE,tuple.relativePath(),Optional.empty(),"");
  var record=new KnowledgeRecord(id,"1",KnowledgeRecord.RecordType.API,KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT,Optional.of(SymbolCoordinate.from(tuple)),loc,
    new KnowledgeRecord.Governance(KnowledgeRecord.Approval.APPROVED,"javadoc","synthetic","source documentation"),new KnowledgeRecord.Applicability("LuciadLightspeed",List.of("1"),List.of()));
  var sections=new ArrayList<DocumentationPayload.Section>();for(int i=0;i<count;i++)sections.add(new DocumentationPayload.Section("s"+i,"Section "+i,loc,List.of(new DocumentationPayload.Block(DocumentationPayload.BlockKind.CODE,"code",text,List.of()))));
  store.putDocumented(tuple,record,new DocumentationPayload(id,"a".repeat(64),sections,ContentHashes.contentHash(DocumentationPayload.canonicalFields(sections))));return id;
 }
 @Test void exactAmbiguityPagingFetchHashesLimitsAndTypedFailures() throws Exception {
  Path db=temp.resolve("catalog.sqlite"),lexical=temp.resolve("lexical");String paged,small,large;
  try(var store=new SqliteCatalogStore(db);var graph=new SqliteRelationshipStore(db)) {
   store.bindManifest(IndexManifest.withDocumentation(BUILD,"1",ContentHashes.runtimeFingerprint()));
   paged=add(store,"p.Widget",60,"saved();");small=add(store,"q.Widget",1,"small();");large=add(store,"r.Widget",1,"\u0001".repeat(200000));
   for(int i=0;i<57;i++)add(store,"n"+i+".Widget",1,"sample();");
  }
  try(var source=new SqliteSymbolSource(db)) { LuceneLexicalIndex.build(lexical,source); }
  try(var source=new SqliteSymbolSource(db);var index=new LuceneLexicalIndex(lexical,LexicalIndex.Binding.of(source))) {
   var tools=new ReadTools(source,source,index,new byte[32],false,"Partial ingestion specimen");
   var ambiguous=tools.uncompacted("resolve_symbol",q("symbol","Widget","pageSize",50));assertNull(ambiguous.get("error"));assertEquals("AMBIGUOUS",ambiguous.get("proof"));
   var next=q("symbol","Widget","pageSize",50,"continuation",ambiguous.get("continuation"));var last=tools.uncompacted("resolve_symbol",next);
   assertEquals(10,((List<?>)((Map<?,?>)last.get("data")).get("matches")).size());
   next.put("targetSdkVersion","changed");assertEquals("INVALID_CONTINUATION",((Map<?,?>)tools.uncompacted("resolve_symbol",next).get("error")).get("code"));
   var first=tools.uncompacted("get_record",q("recordIds",List.of(paged,small,"missing"),"includeContent",true,"pageSize",50));assertNull(first.get("error"));
   var rows=(List<Map<String,Object>>)((Map<?,?>)first.get("data")).get("records");assertEquals(3,rows.size());assertEquals(50,((List<?>)rows.getFirst().get("sections")).size());assertEquals("NOT_FOUND",rows.get(2).get("status"));
   assertEquals(source.sectionPage(paged,0,50).orElseThrow().pageContentHash(),rows.getFirst().get("pageContentHash"));
   var second=tools.uncompacted("get_record",q("recordIds",List.of(paged,small,"missing"),"includeContent",true,"pageSize",50,"continuation",first.get("continuation")));
   assertNull(second.get("error"));var secondRows=(List<Map<String,Object>>)((Map<?,?>)second.get("data")).get("records");assertEquals(10,((List<?>)secondRows.getFirst().get("sections")).size());assertTrue(((List<?>)secondRows.get(1).get("sections")).isEmpty());assertNull(second.get("continuation"));
   var hugeRequest=q("recordIds",List.of(large,small),"includeContent",true,"limits",map("responseBytes",1048576));
   var huge=tools.uncompacted("get_record",hugeRequest);assertNull(huge.get("error"));assertTrue(Wire.bytes(tools.call("get_record",hugeRequest)).length<=1048576);var hugeRow=Wire.JSON.valueToTree(huge).path("data").path("records").get(0);
   // A first section larger than the budget comes in pieces, not as a verdict.
   assertEquals("FOUND",hugeRow.path("status").asText());assertEquals(1,hugeRow.path("sections").size());assertFalse(hugeRow.path("sectionContinuation").isNull());
   var exhausted=tools.uncompacted("get_record",q("recordIds",List.of(paged,small),"includeContent",true,"limits",map("work",1)));assertEquals(2,Wire.JSON.valueToTree(exhausted).path("data").path("records").size());
   var browse=tools.uncompacted("search_knowledge",q("mode","BROWSE","pageSize",50));assertNotNull(browse.get("continuation"));assertEquals(false,((Map<?,?>)browse.get("coverage")).get("complete"));
   for(var r:List.of(first,second,huge,exhausted))Wire.validate("get_record.response",r);
   assertEquals("INVALID_REQUEST",Wire.JSON.valueToTree(tools.uncompacted("resolve_symbol",q("symbol","Widget","path","forbidden"))).path("error").path("code").asText());
   var badCursor=tools.uncompacted("resolve_symbol",q("symbol","Widget","continuation","tampered"));
   assertEquals("INVALID_CONTINUATION",Wire.JSON.valueToTree(badCursor).path("error").path("code").asText());assertEquals(BUILD,badCursor.get("buildId"));assertEquals("1",badCursor.get("sdkVersion"));
   assertEquals(source.binding().capabilityFingerprint(),Wire.JSON.valueToTree(badCursor).path("trace").path("capabilityFingerprint").asText());Wire.validate("resolve_symbol.response",badCursor);
   var lowResolve=tools.uncompacted("resolve_symbol",q("symbol","p.Widget","limits",map("work",1)));
   assertEquals("WORK_LIMIT",Wire.JSON.valueToTree(lowResolve).path("error").path("code").asText());assertEquals(BUILD,lowResolve.get("buildId"));Wire.validate("resolve_symbol.response",lowResolve);
   var enoughResolve=tools.uncompacted("resolve_symbol",q("symbol","p.Widget","limits",map("work",2)));
   assertNull(enoughResolve.get("error"));assertEquals(2,Wire.JSON.valueToTree(enoughResolve).path("trace").path("workCharged").asInt());
   var lowCandidates=tools.uncompacted("get_record",q("recordIds",List.of(paged,small),"limits",map("candidates",1)));
   assertEquals("WORK_LIMIT",Wire.JSON.valueToTree(lowCandidates).path("error").path("code").asText());assertNull(lowCandidates.get("data"));assertEquals(BUILD,lowCandidates.get("buildId"));
   assertEquals(0,Wire.JSON.valueToTree(lowCandidates).path("trace").path("candidatesExamined").asInt());Wire.validate("get_record.response",lowCandidates);
   var unknown=tools.uncompacted("resolve_symbol",q("symbol","Widget","sourceSdkVersion","absent"));assertNull(unknown.get("sdkVersion"));assertNull(unknown.get("buildId"));
   assertTrue(Wire.JSON.valueToTree(unknown).path("trace").path("capabilityFingerprint").isNull());
   assertThrows(IllegalArgumentException.class,()->Wire.parse("{} {}".getBytes()));
   assertThrows(IllegalArgumentException.class,()->Wire.parse("{\"x\":1,\"x\":2}".getBytes()));
  }
 }
 @Test void fiftyKnownTypesCompleteInOrderAndExplicitWorkAndTimeRemainHonest() throws Exception {
  Path db=temp.resolve("batch.sqlite"),lexical=temp.resolve("batch-lexical");
  var names=new ArrayList<String>();
  try(var store=new SqliteCatalogStore(db);var graph=new SqliteRelationshipStore(db)) {
   store.bindManifest(IndexManifest.withDocumentation(BUILD,"1",ContentHashes.runtimeFingerprint()));
   for(int i=0;i<50;i++) { String name="batch"+i+".Widget";names.add(name);add(store,name,1,"documentation"); }
  }
  try(var source=new SqliteSymbolSource(db)) { LuceneLexicalIndex.build(lexical,source); }
  try(var source=new SqliteSymbolSource(db);var index=new LuceneLexicalIndex(lexical,LexicalIndex.Binding.of(source))) {
   var tools=new ReadTools(source,source,index,new byte[32],true,"");
   var result=Wire.JSON.valueToTree(tools.uncompacted("check_symbols",q("symbols",names)));
   assertTrue(result.path("error").isNull());assertFalse(result.path("truncated").asBoolean());
   assertEquals("EXACT",result.path("proof").asText());assertEquals(50,result.path("data").path("verdicts").size());
   for(int i=0;i<50;i++)assertEquals(names.get(i),result.path("data").path("verdicts").get(i).path("input").asText());
   var low=Wire.JSON.valueToTree(tools.uncompacted("check_symbols",q("symbols",names,"limits",map("work",1))));
   assertTrue(low.path("truncated").asBoolean());assertEquals(50,low.path("data").path("verdicts").size());
   assertEquals("INCOMPLETE_EVIDENCE",low.path("proof").asText());
   SymbolSource slow=new SymbolSource() {
    public SymbolSourceBinding binding() { return source.binding(); }
    public Optional<StoredCatalogRecord> canonical(String name) {
     try { Thread.sleep(1100); }catch(InterruptedException e) { Thread.currentThread().interrupt(); }
     return source.canonical(name);
    }
    public List<StoredCatalogRecord> after(String id,int limit) { return source.after(id,limit); }
    public void close() { }
   };
   var delayed=new ReadTools(source,slow,index,new byte[32],true,"");
   var defaultTime=Wire.JSON.valueToTree(delayed.call("check_symbols",q("symbols",List.of(names.getFirst()))));
   assertEquals("EXACT",defaultTime.path("proof").asText());
   var explicit=Wire.JSON.valueToTree(delayed.call("check_symbols",q("symbols",List.of(names.getFirst()),"limits",map("executionMillis",1))));
   assertEquals("INCOMPLETE_EVIDENCE",explicit.path("proof").asText());assertTrue(explicit.path("truncated").asBoolean());
  }
 }
 /** Follows get_record continuations to the end; returns section ids read per record, and checks every page against the final budget. */
 static Map<String,List<String>> readAll(ReadTools tools,List<String> ids,int bytes) { return readAll(tools,ids,bytes,10); }
 static Map<String,List<String>> readAll(ReadTools tools,List<String> ids,int bytes,int pageSize) {
  var read=new LinkedHashMap<String,List<String>>();for(String id:ids)read.put(id,new ArrayList<>());
  Object cursor=null;int calls=0;
  do {
   var input=q("recordIds",ids,"includeContent",true,"pageSize",pageSize,"limits",map("responseBytes",bytes));if(cursor!=null)input.put("continuation",cursor);
   var r=tools.uncompacted("get_record",input);assertNull(r.get("error"));Wire.validate("get_record.response",r);
   assertTrue(Wire.bytes(tools.call("get_record",input)).length<=bytes,"page within the budget the client receives");
   for(var row:Wire.JSON.valueToTree(r).path("data").path("records")) {
    assertEquals("FOUND",row.path("status").asText(),row.toString().length()>300?row.toString().substring(0,300):row.toString());
    for(var s:row.path("sections"))read.get(row.path("inputRecordId").asText()).add(s.path("id").asText());
   }
   cursor=r.get("continuation");assertTrue(++calls<50,"continuations terminate");
  } while(cursor!=null);
  return read;
 }
 @Test void fetchAdmitsSectionsByTheClientMeasureSoTheFinalCheckNeverDropsARecord() throws Exception {
  Path db=temp.resolve("wrapped.sqlite"),lexical=temp.resolve("wrapped-lexical");String paged,first,second,small,many,fine;
  try(var store=new SqliteCatalogStore(db);var graph=new SqliteRelationshipStore(db)) {
   store.bindManifest(IndexManifest.withDocumentation(BUILD,"1",ContentHashes.runtimeFingerprint()));
   // Three 200 KB sections: two fit a 500,000-byte budget, the third pages.
   paged=add(store,"w.Widget",3,"x".repeat(200000));
   first=add(store,"a.Widget",1,"y".repeat(300000));second=add(store,"b.Widget",1,"z".repeat(300000));small=add(store,"c.Widget",1,"small();");
   many=add(store,"d.Widget",12,"m".repeat(40000));fine=add(store,"e.Widget",60,"f".repeat(2000));
  }
  try(var source=new SqliteSymbolSource(db)) { LuceneLexicalIndex.build(lexical,source); }
  try(var source=new SqliteSymbolSource(db);var index=new LuceneLexicalIndex(lexical,LexicalIndex.Binding.of(source))) {
   var tools=new ReadTools(source,source,index,new byte[32],false,"Partial ingestion specimen");
   var all=source.sectionPage(paged,0,50).orElseThrow().sections().stream().map(ReadTools::section).toList();
   assertTrue(Wire.bytes(all).length<=1048576-20000,"precondition: sections fit unwrapped");
   var oneRequest=q("recordIds",List.of(paged),"includeContent",true,"limits",map("responseBytes",500000));
   var one=tools.uncompacted("get_record",oneRequest);assertNull(one.get("error"));
   var row=Wire.JSON.valueToTree(one).path("data").path("records").get(0);
   assertEquals("FOUND",row.path("status").asText());assertEquals(2,row.path("sections").size());
   assertFalse(row.path("sectionContinuation").isNull());assertEquals(one.get("continuation"),row.path("sectionContinuation").asText());
   assertTrue(Wire.bytes(tools.call("get_record",oneRequest)).length<=500000);
   assertEquals(Map.of(paged,List.of("s0","s1","s2")),readAll(tools,List.of(paged),1048576));
   // Several large records: each is admitted only with the records before it; later ones page instead of being dropped.
   var multiRequest=q("recordIds",List.of(first,second,small),"includeContent",true,"limits",map("responseBytes",500000));
   var multi=tools.uncompacted("get_record",multiRequest);assertNull(multi.get("error"));
   var rows=Wire.JSON.valueToTree(multi).path("data").path("records");
   assertEquals(1,rows.get(0).path("sections").size());
   assertEquals("FOUND",rows.get(1).path("status").asText());assertEquals(0,rows.get(1).path("sections").size());assertFalse(rows.get(1).path("sectionContinuation").isNull());
   assertEquals(1,rows.get(2).path("sections").size());
   assertTrue(Wire.bytes(tools.call("get_record",multiRequest)).length<=500000);
   assertEquals(Map.of(first,List.of("s0"),second,List.of("s0"),small,List.of("s0")),readAll(tools,List.of(first,second,small),1048576));
   // A small client budget pages every record to completion without any record verdict.
   var expectedMany=new ArrayList<String>();for(int i=0;i<12;i++)expectedMany.add("s"+i);
   assertEquals(Map.of(many,expectedMany,small,List.of("s0")),readAll(tools,List.of(many,small),262144));
   // Small sections fill a page to within a few bytes of the budget; the record after them still pages, never a verdict.
   var expectedFine=new ArrayList<String>();for(int i=0;i<60;i++)expectedFine.add("s"+i);
   for(int budget=65536;budget<=200000;budget+=997)assertEquals(Map.of(fine,expectedFine,small,List.of("s0")),readAll(tools,List.of(fine,small),budget,50),"budget "+budget);
   // A first section larger than the whole client budget comes in pieces; other records are unaffected.
   var tight=tools.uncompacted("get_record",q("recordIds",List.of(paged,small),"includeContent",true,"limits",map("responseBytes",131072)));
   var tightRows=Wire.JSON.valueToTree(tight).path("data").path("records");
   assertEquals("FOUND",tightRows.get(0).path("status").asText());assertEquals(1,tightRows.get(0).path("sections").size());assertFalse(tightRows.get(0).path("sectionContinuation").isNull());
   assertEquals("FOUND",tightRows.get(1).path("status").asText());
   // Many long record IDs with a budget near the admission floor: rejected up front, or the first record comes back FOUND.
   var longIds=new ArrayList<String>(List.of(small));for(int i=1;i<50;i++)longIds.add(i+"-"+"k".repeat(1000));
   boolean admitted=false;
   for(int budget=65536;budget<=262144;budget+=1024) {
    var r=Wire.JSON.valueToTree(tools.uncompacted("get_record",q("recordIds",longIds,"includeContent",true,"limits",map("responseBytes",budget))));
    if(!r.path("error").isNull()) { assertEquals("PAYLOAD_TOO_LARGE",r.path("error").path("code").asText());assertFalse(admitted,"admission is monotone in the budget");continue; }
    admitted=true;assertEquals("FOUND",r.path("data").path("records").get(0).path("status").asText(),"budget "+budget);
   }
   assertTrue(admitted);
   var tooMany=new ArrayList<String>();for(int i=0;i<200;i++)tooMany.add("id"+i);
   assertEquals("INVALID_REQUEST",Wire.JSON.valueToTree(tools.uncompacted("get_record",q("recordIds",tooMany,"includeContent",true))).path("error").path("code").asText());
  }
 }
 /** read-tools/5: no limit means 32,768 bytes; a section larger than that comes in pieces that join to the whole text. */
 @Test void compactDefaultBudgetSendsALargeSectionInPiecesAndNeverRefusesWhatTheBigDefaultAnswers() throws Exception {
  Path db=temp.resolve("pieces.sqlite"),lexical=temp.resolve("pieces-lexical");
  var lines=new ArrayList<String>();for(int i=0;i<3000;i++)lines.add("    line"+i+"();");
  String text=String.join("\n",lines),big,small;var many=new ArrayList<String>();
  try(var store=new SqliteCatalogStore(db);var graph=new SqliteRelationshipStore(db)) {
   store.bindManifest(IndexManifest.withDocumentation(BUILD,"1",ContentHashes.runtimeFingerprint()));
   big=add(store,"p.Big",1,text);small=add(store,"c.Widget",1,"small();");
   for(int i=0;i<49;i++)many.add(add(store,"m"+i+".Widget",1,"body"+i+"();"));
  }
  try(var source=new SqliteSymbolSource(db)) { LuceneLexicalIndex.build(lexical,source); }
  try(var source=new SqliteSymbolSource(db);var index=new LuceneLexicalIndex(lexical,LexicalIndex.Binding.of(source))) {
   var tools=new ReadTools(source,source,index,new byte[32],false,"Partial ingestion specimen");
   // One 36 KB section: pieces, each response within 32,768 bytes, the text in order and whole.
   var rebuilt=new StringBuilder();Object cursor=null;int calls=0;
   do {
    var input=q("contractVersion","read-tools/5","recordIds",List.of(big),"includeContent",true);if(cursor!=null)input.put("continuation",cursor);
    var r=tools.call("get_record",input);assertNull(r.get("error"),r.toString());
    assertTrue(Wire.bytes(r).length<=32768,"response "+Wire.bytes(r).length);
    var row=Wire.JSON.valueToTree(r).path("data").path("records").get(0);assertEquals("FOUND",row.path("status").asText(),row.toString());
    for(var section:row.path("sections"))for(var block:section.path("blocks")) { if(rebuilt.length()>0)rebuilt.append('\n');rebuilt.append(block.path("text").asText()); }
    cursor=r.get("continuation");assertTrue(++calls<40,"terminates");
   } while(cursor!=null);
   assertEquals(text,rebuilt.toString());assertTrue(calls>1,"needed pieces");
   // Fifty records at the default: the ones that fit are answered, the rest wait for the continuation; all arrive.
   var ids=new ArrayList<String>(List.of(small));ids.addAll(many);
   var seen=new LinkedHashSet<String>();cursor=null;calls=0;boolean[] deferredSeen={false};
   do {
    var input=q("contractVersion","read-tools/5","recordIds",ids,"includeContent",true);if(cursor!=null)input.put("continuation",cursor);
    var r=tools.call("get_record",input);assertNull(r.get("error"),r.toString());assertTrue(Wire.bytes(r).length<=32768,"response "+Wire.bytes(r).length);
    var rows=Wire.JSON.valueToTree(r).path("data").path("records");assertEquals(ids.size(),rows.size(),"one entry per requested ID");
    for(int i=0;i<rows.size();i++)assertTrue(ids.get(i).startsWith(rows.get(i).path("inputRecordId").asText()),"entry "+i+" is record "+i);
    for(var row:rows)if(row.path("status").asText().equals("FOUND") && row.path("sections").size()>0)seen.add(row.path("inputRecordId").asText());
    for(var row:rows)if(row.path("status").asText().equals("PAYLOAD_TOO_LARGE"))deferredSeen[0]=true;
    cursor=r.get("continuation");assertTrue(++calls<60,"terminates");
   } while(cursor!=null);
   assertEquals(ids.stream().map(v->v.substring(0,16)).collect(java.util.stream.Collectors.toSet()),seen.stream().map(v->v.substring(0,16)).collect(java.util.stream.Collectors.toSet()));
   assertTrue(deferredSeen[0],"the request was large enough to defer records");
   // A 1 MiB limit answers the same record in one response.
   var four=tools.call("get_record",q("recordIds",List.of(big),"includeContent",true,"limits",map("responseBytes",1048576)));assertNull(four.get("error"));
   assertNull(four.get("continuation"));
   // A section prefix of 16 characters selects the section; an unknown one selects nothing.
   var withId=Wire.JSON.valueToTree(tools.call("get_record",q("contractVersion","read-tools/5","recordIds",List.of(small),"includeContent",true,"sectionIds",List.of("s0")))).path("data").path("records").get(0);
   assertEquals(1,withId.path("sections").size());
  }
 }
 /** Section IDs of 64 hex characters: read-tools/5 gives 16, clashing ones stay whole, and 16 characters select their one section. */
 @Test void shortSectionIdsSelectTheirSectionAndClashesStayWhole() throws Exception {
  Path db=temp.resolve("short.sqlite"),lexical=temp.resolve("short-lexical");String id;
  String h1="dec5e6719bb649d5"+"1".repeat(48),h2="ab".repeat(32),h3="dec5e6719bb649d5"+"2".repeat(48),h4="cd".repeat(32);
  try(var store=new SqliteCatalogStore(db);var graph=new SqliteRelationshipStore(db)) {
   store.bindManifest(IndexManifest.withDocumentation(BUILD,"1",ContentHashes.runtimeFingerprint()));
   var tuple=new CatalogRecord("1","s.Widget","TYPE","s.Widget","Widget","s/Widget.html","");id=IdentityFields.recordId(tuple);
   var loc=new SourceLocator(SourceLocator.Kind.SOURCE,tuple.relativePath(),Optional.empty(),"");
   var record=new KnowledgeRecord(id,"1",KnowledgeRecord.RecordType.API,KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT,Optional.of(SymbolCoordinate.from(tuple)),loc,
    new KnowledgeRecord.Governance(KnowledgeRecord.Approval.APPROVED,"javadoc","synthetic","source documentation"),new KnowledgeRecord.Applicability("LuciadLightspeed",List.of("1"),List.of()));
   var sections=new ArrayList<DocumentationPayload.Section>();
   for(String h:List.of(h1,h2,h3,h4))sections.add(new DocumentationPayload.Section(h,"S "+h.substring(0,4),loc,List.of(new DocumentationPayload.Block(DocumentationPayload.BlockKind.CODE,"code","x"+h.substring(0,4),List.of()))));
   store.putDocumented(tuple,record,new DocumentationPayload(id,"a".repeat(64),sections,ContentHashes.contentHash(DocumentationPayload.canonicalFields(sections))));
  }
  try(var source=new SqliteSymbolSource(db)) { LuceneLexicalIndex.build(lexical,source); }
  try(var source=new SqliteSymbolSource(db);var index=new LuceneLexicalIndex(lexical,LexicalIndex.Binding.of(source))) {
   var tools=new ReadTools(source,source,index,new byte[32],false,"Partial ingestion specimen");
   java.util.function.BiFunction<String,List<String>,List<String>> read=(form,selectors)-> {
    var request=q("recordIds",List.of(id),"includeContent",true,"sectionIds",selectors);
    var r=form.equals("long")?tools.uncompacted("get_record",request):tools.call("get_record",request);assertNull(r.get("error"),r.toString());
    var ids=new ArrayList<String>();for(var s:Wire.JSON.valueToTree(r).path("data").path("records").get(0).path("sections"))ids.add(s.path("id").asText());return ids;
   };
   // The response: the unique ones short, the two that share 16 characters whole.
   assertEquals(List.of(h1,h2.substring(0,16),h3,h4.substring(0,16)),read.apply("compact",List.of(h1,h2,h3,h4)));
   assertEquals(List.of(h2.substring(0,16)),read.apply("compact",List.of(h2.substring(0,16))),"a short ID passed back selects its section");
   assertEquals(List.of(h2),read.apply("long",List.of(h2.substring(0,16))),"also in the long form");
   assertEquals(List.of(),read.apply("compact",List.of(h1.substring(0,16))),"two sections start with it: none is selected");
   assertEquals(List.of(h1),read.apply("long",List.of(h1)),"the full ID is an exact match");
   assertEquals(List.of(),read.apply("compact",List.of("0123456789abcdef")),"unknown 16-hex value selects nothing");
   assertEquals(List.of(h2),read.apply("long",List.of(h2,"0123456789abcdef")));
  }
 }
 /** One line of 60 KB with links (an "All known implementing classes" list): read in full through continuations at the default. */
 @Test void aSingleLongLineWithLinksIsReadInFullAtTheDefault() throws Exception {
  Path db=temp.resolve("line.sqlite"),lexical=temp.resolve("line-lexical");String id;
  var text=new StringBuilder();var links=new ArrayList<DocumentationPayload.Link>();
  var loc=new SourceLocator(SourceLocator.Kind.SOURCE,"l/Widget.html",Optional.empty(),"");
  for(int i=0;i<4000;i++) { text.append(i==0?"":", ").append("Impl").append(i);if(i%50==0)links.add(new DocumentationPayload.Link("Impl"+i,"t"+i,"1",loc)); }
  try(var store=new SqliteCatalogStore(db);var graph=new SqliteRelationshipStore(db)) {
   store.bindManifest(IndexManifest.withDocumentation(BUILD,"1",ContentHashes.runtimeFingerprint()));
   var tuple=new CatalogRecord("1","l.Widget","TYPE","l.Widget","Widget","l/Widget.html","");id=IdentityFields.recordId(tuple);
   var record=new KnowledgeRecord(id,"1",KnowledgeRecord.RecordType.API,KnowledgeRecord.KnowledgeKind.AUTHORITATIVE_FACT,Optional.of(SymbolCoordinate.from(tuple)),loc,
    new KnowledgeRecord.Governance(KnowledgeRecord.Approval.APPROVED,"javadoc","synthetic","source documentation"),new KnowledgeRecord.Applicability("LuciadLightspeed",List.of("1"),List.of()));
   var sections=List.of(new DocumentationPayload.Section("implementing-classes","All known implementing classes",loc,
    List.of(new DocumentationPayload.Block(DocumentationPayload.BlockKind.PARAGRAPH,"implementing classes",text.toString(),links))));
   store.putDocumented(tuple,record,new DocumentationPayload(id,"a".repeat(64),sections,ContentHashes.contentHash(DocumentationPayload.canonicalFields(sections))));
  }
  try(var source=new SqliteSymbolSource(db)) { LuceneLexicalIndex.build(lexical,source); }
  try(var source=new SqliteSymbolSource(db);var index=new LuceneLexicalIndex(lexical,LexicalIndex.Binding.of(source))) {
   var tools=new ReadTools(source,source,index,new byte[32],false,"Partial ingestion specimen");
   var joined=new StringBuilder();var seen=new ArrayList<String>();Object cursor=null;int calls=0;
   do {
    var input=q("contractVersion","read-tools/5","recordIds",List.of(id),"includeContent",true);if(cursor!=null)input.put("continuation",cursor);
    var r=tools.call("get_record",input);assertNull(r.get("error"),r.toString());assertTrue(Wire.bytes(r).length<=32768,"response "+Wire.bytes(r).length);
    var row=Wire.JSON.valueToTree(r).path("data").path("records").get(0);assertEquals("FOUND",row.path("status").asText(),row.toString());
    for(var section:row.path("sections"))for(var block:section.path("blocks")) {
     joined.append(block.path("text").asText());
     for(var link:block.path("links")) { seen.add(link.path("label").asText());assertTrue(block.path("text").asText().contains(link.path("label").asText())); }
    }
    cursor=r.get("continuation");assertTrue(++calls<60,"terminates");
   } while(cursor!=null);
   assertEquals(text.toString(),joined.toString());assertTrue(calls>1);
   assertEquals(links.stream().map(DocumentationPayload.Link::label).toList(),seen);
  }
 }
}
