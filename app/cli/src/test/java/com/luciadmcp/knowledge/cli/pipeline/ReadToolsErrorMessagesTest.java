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

/** Part G of the 5.9 spec: every error message says what is wrong, names the field and the value sent, and the limit or allowed values. */
class ReadToolsErrorMessagesTest {
 @TempDir Path temp;
 static final String BUILD=ReadToolsBoundaryTest.BUILD;
 static Map<String,Object> q(Object... pairs) { var m=new LinkedHashMap<String,Object>();for(int i=0;i<pairs.length;i+=2)m.put((String)pairs[i],pairs[i+1]);return m; }
 static String message(Map<String,Object> response,String code) {
  var error=(Map<?,?>)response.get("error");assertNotNull(error,"error expected");assertEquals(code,error.get("code"));
  String message=(String)error.get("message");assertNotEquals(code,message);
  assertFalse(message.contains("Exception") || message.contains("\tat ") || message.contains("com.luciad") || message.contains("java.") || message.matches("(?s).*[A-Za-z]:\\\\.*") || message.contains(".java"),message);
  return message;
 }
 interface Check { void run(ReadTools tools,String id) throws Exception; }
 void withTools(Check check) throws Exception {
  Path db=temp.resolve("catalog.sqlite"),lexical=temp.resolve("lexical");String id;
  try(var store=new SqliteCatalogStore(db);var graph=new SqliteRelationshipStore(db)) {
   store.bindManifest(IndexManifest.withDocumentation(BUILD,"1",ContentHashes.runtimeFingerprint()));
   id=ReadToolsBoundaryTest.add(store,"p.Widget",3,"saved();");ReadToolsBoundaryTest.add(store,"q.Widget",1,"small();");
  }
  try(var source=new SqliteSymbolSource(db)) { LuceneLexicalIndex.build(lexical,source); }
  try(var source=new SqliteSymbolSource(db);var index=new LuceneLexicalIndex(lexical,LexicalIndex.Binding.of(source))) {
   check.run(new ReadTools(source,source,index,new byte[32],false,"Partial ingestion specimen"),id);
  }
 }
 static String call(ReadTools tools,String name,String code,Object... pairs) { return message(tools.call(name,q(pairs)),code); }

 @Test void tooManyItems() throws Exception { withTools((tools,id)-> {
  var names=new ArrayList<String>();for(int i=0;i<60;i++)names.add("a.B"+i);
  assertEquals("symbols: 60 items, at most 50 are allowed. Split the request.",call(tools,"check_symbols","INVALID_REQUEST","symbols",names));
 }); }
 @Test void numberOverTheMaximum() throws Exception { withTools((tools,id)->
  assertEquals("pageSize: 500 is over the maximum of 50.",call(tools,"search_knowledge","INVALID_REQUEST","query","x","pageSize",500))); }
 @Test void numberUnderTheMinimum() throws Exception { withTools((tools,id)->
  assertEquals("pageSize: 0 is under the minimum of 1.",call(tools,"search_knowledge","INVALID_REQUEST","query","x","pageSize",0))); }
 @Test void unknownField() throws Exception { withTools((tools,id)-> {
  String m=call(tools,"search_knowledge","INVALID_REQUEST","query","x","maxHits",5);
  assertTrue(m.startsWith("maxHits is not a field of search_knowledge. Fields: "),m);assertTrue(m.contains("query") && m.contains("pageSize") && m.contains("mode"),m);
  String nested=call(tools,"get_record","INVALID_REQUEST","recordIds",List.of(id),"limits",q("speed",1));assertTrue(nested.startsWith("speed is not a field of limits."),nested);
 }); }
 @Test void valueNotInAList() throws Exception { withTools((tools,id)->
  assertEquals("direction: \"UP\" is not allowed. Allowed: OUT, IN, BOTH.",call(tools,"get_relationships","INVALID_REQUEST","seed",id,"direction","UP"))); }
 @Test void tooFewItemsAndEmptyString() throws Exception { withTools((tools,id)-> {
  assertEquals("recordIds: at least 1 item is required.",call(tools,"get_record","INVALID_REQUEST","recordIds",List.of()));
  assertEquals("symbol: must not be empty.",call(tools,"resolve_symbol","INVALID_REQUEST","symbol",""));
 }); }
 @Test void otherSchemaErrorsKeepTheValidatorMessageWithTheFieldAndAtMostThree() throws Exception { withTools((tools,id)-> {
  String m=call(tools,"search_knowledge","INVALID_REQUEST","query",12,"pageSize","ten","kinds","x","mode",7);
  assertTrue(m.contains("query") && m.contains("12"),m);assertTrue(m.split("\\. ").length<=3+1,m);
  String missing=call(tools,"resolve_symbol","INVALID_REQUEST");assertTrue(missing.contains("symbol"),missing);
 }); }
 @Test void requestOver8Megabytes() {
  var big=new byte[8388609];Arrays.fill(big,(byte)' ');
  var e=assertThrows(IllegalArgumentException.class,()->Wire.parse(big));
  assertEquals("The input is 8,388,609 bytes; at most 8,388,608 are allowed.",e.getMessage());
 }
 @Test void unknownTool() throws Exception { withTools((tools,id)-> {
  String m=message(tools.call("search",q("query","x")),"INVALID_REQUEST");
  assertEquals("No tool named \"search\". Tools: search_knowledge, resolve_symbol, get_record, get_relationships, check_symbols, index_status.",m);
 }); }
 @Test void unknownSdk() throws Exception { withTools((tools,id)->
  assertEquals("sourceSdkVersion \"2023.1\" is not served. This server serves 1.",call(tools,"search_knowledge","UNKNOWN_SDK","query","x","sourceSdkVersion","2023.1"))); }
 @Test void unknownBuild() throws Exception { withTools((tools,id)-> {
  String other="b-"+"b".repeat(64);
  assertEquals("buildId \""+other+"\" is not the active build. The active build is b-"+"a".repeat(16)+".",call(tools,"search_knowledge","BUILD_UNAVAILABLE","query","x","buildId",other));
  assertEquals("buildId \""+other+"\" is not the active build. The active build is "+BUILD+".",call(tools,"search_knowledge","BUILD_UNAVAILABLE","contractVersion","read-tools/4","query","x","buildId",other));
 }); }
 @Test void invalidContinuation() throws Exception { withTools((tools,id)->
  assertEquals("continuation: \"xyz\" does not belong to this request or build. Send the request again without it.",call(tools,"get_record","INVALID_CONTINUATION","recordIds",List.of(id),"continuation","xyz"))); }
 @Test void tooManyRecordIds() throws Exception { withTools((tools,id)-> {
  assertEquals("recordIds: 2 IDs, at most 1 (limits.candidates) per call.",call(tools,"get_record","WORK_LIMIT","recordIds",List.of(id,"missing"),"limits",q("candidates",1)));
 }); }
 @Test void workLimitNamesTheLimitAndItsValue() throws Exception { withTools((tools,id)-> {
  String m=call(tools,"resolve_symbol","WORK_LIMIT","symbol","p.Widget","limits",q("work",1));
  assertEquals("limits.work: the work limit of 1 was reached. A narrower request or a higher limits.work helps.",m);
 }); }
 @Test void deadlineNamesTheLimitAndItsValue() throws Exception {
  Path db=temp.resolve("d.sqlite"),lexical=temp.resolve("d-lexical");
  try(var store=new SqliteCatalogStore(db);var graph=new SqliteRelationshipStore(db)) {
   store.bindManifest(IndexManifest.withDocumentation(BUILD,"1",ContentHashes.runtimeFingerprint()));ReadToolsBoundaryTest.add(store,"p.Widget",1,"x();");
  }
  try(var source=new SqliteSymbolSource(db)) { LuceneLexicalIndex.build(lexical,source); }
  try(var source=new SqliteSymbolSource(db);var index=new LuceneLexicalIndex(lexical,LexicalIndex.Binding.of(source))) {
   SymbolSource slow=new SymbolSource() {
    public SymbolSourceBinding binding() { return source.binding(); }
    public Optional<StoredCatalogRecord> canonical(String name) { try { Thread.sleep(50); }catch(InterruptedException e) { Thread.currentThread().interrupt(); }return source.canonical(name); }
    public List<StoredCatalogRecord> after(String id,int limit) { return source.after(id,limit); }
    public void close() { }
   };
   var r=new ReadTools(source,slow,index,new byte[32],true,"").call("resolve_symbol",q("symbol","p.Widget","limits",q("executionMillis",1)));
   assertEquals("limits.executionMillis: the time limit of 1 ms was reached. A narrower request or a higher limits.executionMillis helps.",message(r,"DEADLINE"));
  }
 }
 @Test void payloadTooLargeNamesTheByteLimit() throws Exception { withTools((tools,id)-> {
  var ids=new ArrayList<String>();for(int i=0;i<50;i++)ids.add(i==0?id:"missing"+i+"x".repeat(2000));
  String m=call(tools,"get_record","PAYLOAD_TOO_LARGE","recordIds",ids,"includeContent",true,"pageSize",50,"limits",q("responseBytes",65536));
  assertTrue(m.startsWith("The response would be over 65,536 bytes (limits.responseBytes). Ask for fewer records or sectionIds"),m);
 }); }
 @Test void internalErrorSaysNothingAboutTheCause() throws Exception {
  Path db=temp.resolve("i.sqlite"),lexical=temp.resolve("i-lexical");
  try(var store=new SqliteCatalogStore(db);var graph=new SqliteRelationshipStore(db)) {
   store.bindManifest(IndexManifest.withDocumentation(BUILD,"1",ContentHashes.runtimeFingerprint()));ReadToolsBoundaryTest.add(store,"p.Widget",1,"x();");
  }
  try(var source=new SqliteSymbolSource(db)) { LuceneLexicalIndex.build(lexical,source); }
  try(var source=new SqliteSymbolSource(db);var index=new LuceneLexicalIndex(lexical,LexicalIndex.Binding.of(source))) {
   SymbolSource broken=new SymbolSource() {
    public SymbolSourceBinding binding() { return source.binding(); }
    public Optional<StoredCatalogRecord> canonical(String name) { throw new IllegalStateException("secret D:\\x\\Y.java com.luciadmcp.Z"); }
    public List<StoredCatalogRecord> after(String id,int limit) { return source.after(id,limit); }
    public void close() { }
   };
   var r=new ReadTools(source,broken,index,new byte[32],true,"").call("resolve_symbol",q("symbol","p.Widget"));
   assertEquals("The server failed on this request.",message(r,"INTERNAL_ERROR"));
  }
  assertEquals("The server failed on this request.",message(ReadTools.error("get_record",q(),"INTERNAL_ERROR"),"INTERNAL_ERROR"));
 }

 /** The 8 bad requests of the spec's part G table: each message names the field and the value sent, and the limit or allowed values. */
 @Test void theEightRequestsOfThePartGTable() throws Exception { withTools((tools,id)-> {
  var names=new ArrayList<String>();for(int i=0;i<60;i++)names.add("a.B"+i);
  var all=new LinkedHashMap<String,String>();
  all.put("check_symbols 60 names",call(tools,"check_symbols","INVALID_REQUEST","symbols",names));
  all.put("search_knowledge pageSize 500",call(tools,"search_knowledge","INVALID_REQUEST","query","x","pageSize",500));
  all.put("search_knowledge maxHits",call(tools,"search_knowledge","INVALID_REQUEST","query","x","maxHits",5));
  all.put("search_knowledge sourceSdkVersion",call(tools,"search_knowledge","UNKNOWN_SDK","query","x","sourceSdkVersion","2023.1"));
  all.put("get_record recordIds []",call(tools,"get_record","INVALID_REQUEST","recordIds",List.of()));
  all.put("get_record continuation",call(tools,"get_record","INVALID_CONTINUATION","recordIds",List.of(id),"continuation","xyz"));
  all.put("resolve_symbol empty",call(tools,"resolve_symbol","INVALID_REQUEST","symbol",""));
  all.put("get_relationships UP",call(tools,"get_relationships","INVALID_REQUEST","seed",id,"direction","UP"));
  assertEquals(8,all.size());
  assertTrue(all.get("check_symbols 60 names").contains("symbols") && all.get("check_symbols 60 names").contains("60") && all.get("check_symbols 60 names").contains("50"));
  assertTrue(all.get("search_knowledge pageSize 500").contains("pageSize") && all.get("search_knowledge pageSize 500").contains("500") && all.get("search_knowledge pageSize 500").contains("50"));
  assertTrue(all.get("search_knowledge maxHits").contains("maxHits") && all.get("search_knowledge maxHits").contains("Fields:"));
  assertTrue(all.get("search_knowledge sourceSdkVersion").contains("sourceSdkVersion") && all.get("search_knowledge sourceSdkVersion").contains("2023.1"));
  assertTrue(all.get("get_record recordIds []").contains("recordIds"));
  assertTrue(all.get("resolve_symbol empty").contains("symbol"));
  assertTrue(all.get("get_relationships UP").contains("direction") && all.get("get_relationships UP").contains("UP") && all.get("get_relationships UP").contains("BOTH"));
  all.forEach((k,v)->System.out.println("PART-G "+k+" => "+v));
 }); }
 @Test void everyContractVersionGetsTheMessage() throws Exception { withTools((tools,id)-> {
  for(String version:List.of("read-tools/2","read-tools/3","read-tools/4","read-tools/5"))
   assertEquals("pageSize: 500 is over the maximum of 50.",call(tools,"search_knowledge","INVALID_REQUEST","contractVersion",version,"query","x","pageSize",500));
  assertEquals("contractVersion: \"read-tools/9\" is not supported. Supported: read-tools/5, read-tools/4, read-tools/3, read-tools/2. Leaving it out means read-tools/5.",call(tools,"search_knowledge","INVALID_REQUEST","contractVersion","read-tools/9","query","x"));
 }); }
 /** H10 (request side): read-tools/5 matches a buildId on its first 16 characters after b- as well as in full; the other versions need the full ID. */
 @Test void aBuildIdIsMatchedOnItsSixteenCharacterFormUnderFive() throws Exception { withTools((tools,id)-> {
  String shortBuild="b-"+"a".repeat(16);
  assertNull(tools.call("search_knowledge",q("query","Widget","buildId",shortBuild)).get("error"));
  assertNull(tools.call("search_knowledge",q("query","Widget","buildId",BUILD)).get("error"));
  assertNull(tools.call("resolve_symbol",q("symbol","p.Widget","buildId",shortBuild)).get("error"));
  assertEquals("BUILD_UNAVAILABLE",((Map<?,?>)tools.call("search_knowledge",q("contractVersion","read-tools/4","query","Widget","buildId",shortBuild)).get("error")).get("code"));
  assertEquals("BUILD_UNAVAILABLE",((Map<?,?>)tools.call("search_knowledge",q("query","Widget","buildId","b-"+"b".repeat(16))).get("error")).get("code"));
  assertEquals(shortBuild,tools.call("search_knowledge",q("query","Widget")).get("buildId"));
 }); }
 /** The error shape (read-tools/5): an error response holds only the error and the build; the other versions keep the whole envelope. */
 @Test void anErrorResponseUnderFiveHoldsOnlyTheErrorAndTheBuild() throws Exception { withTools((tools,id)-> {
  var bound=tools.call("get_record",q("recordIds",List.of(id),"continuation","xyz"));
  assertEquals(List.of("error","buildId"),List.copyOf(bound.keySet()));assertEquals("b-"+"a".repeat(16),bound.get("buildId"));
  var unbound=tools.call("resolve_symbol",q("symbol",""));assertEquals(List.of("error"),List.copyOf(unbound.keySet()));
  var old=tools.call("get_record",q("contractVersion","read-tools/4","recordIds",List.of(id),"continuation","xyz"));
  assertTrue(old.containsKey("tool") && old.containsKey("proof") && old.containsKey("counts") && old.containsKey("coverage"));
 }); }
}
