package com.luciadmcp.knowledge.cli.pipeline;

import com.luciadmcp.knowledge.cli.*;
import com.luciadmcp.knowledge.config.ApplicationConfig;
import com.luciadmcp.knowledge.mcp.*;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import java.time.Duration;
import java.net.*;
import java.net.http.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.luciadmcp.knowledge.mcp.Wire.map;

class MvpConnectionTest {
    @TempDir Path temp;
    static final String SUBTYPE="<html><body class=\"class-declaration-page\"><h1 class=\"title\">Class U</h1><section class=\"class-description\" id=\"type-doc\">"
        +"<div class=\"type-signature\">public class U extends <a href=\"T.html\">T</a></div><div class=\"block\"><p>Subtype of T.</p></div></section>"
        +"<section class=\"constructor-details\" id=\"constructor-detail\"><section class=\"detail\" id=\"&lt;init&gt;(int)\"><h3>U</h3>"
        +"<div class=\"member-signature\">public U(int size)</div><div class=\"block\"><p>Creates a U.</p></div></section></section>"
        +"<section class=\"method-details\"><section class=\"detail\" id=\"make()\"><h3>make</h3><div class=\"member-signature\"><a href=\"T.html\">T</a> make()</div>"
        +"<div class=\"block\"><p>Makes a T.</p></div></section></section></body></html>";
    /** An interface with one abstract and one default method. */
    static final String FACE="<html><body class=\"class-declaration-page\"><h1 class=\"title\">Interface Face</h1><section class=\"class-description\" id=\"type-doc\">"
        +"<div class=\"type-signature\">public interface Face</div><div class=\"block\"><p>A face.</p></div></section>"
        +"<section class=\"method-details\"><section class=\"detail\" id=\"spin()\"><h3>spin</h3><div class=\"member-signature\">void spin()</div><div class=\"block\"><p>Spins.</p></div></section>"
        +"<section class=\"detail\" id=\"stop()\"><h3>stop</h3><div class=\"member-signature\">default void stop()</div><div class=\"block\"><p>Stops.</p></div></section></section></body></html>";
    /** A class whose superclass is a JDK class, linked to the JDK documentation as Javadoc does. */
    static final String ACT="<html><body class=\"class-declaration-page\"><h1 class=\"title\">Class Act</h1><section class=\"class-description\" id=\"type-doc\">"
        +"<div class=\"type-signature\">public class Act extends <a href=\"https://docs.oracle.com/en/java/javase/21/docs/api/java.desktop/javax/swing/AbstractAction.html\" class=\"external-link\">AbstractAction</a></div>"
        +"<div class=\"block\"><p>An action.</p></div></section><section class=\"method-details\"><section class=\"detail\" id=\"actionPerformed(java.awt.event.ActionEvent)\"><h3>actionPerformed</h3>"
        +"<div class=\"member-signature\">public final void actionPerformed(ActionEvent e)</div><div class=\"block\"><p>Acts.</p></div></section></section></body></html>";
    /** A class of constants, as the SDK writes them (static final fields, not an enum). */
    static final String MODE="<html><body class=\"class-declaration-page\"><h1 class=\"title\">Class Mode</h1><section class=\"class-description\" id=\"type-doc\">"
        +"<div class=\"type-signature\">public final class Mode</div><div class=\"block\"><p>Altitude modes.</p></div></section>"
        +"<section class=\"field-details\" id=\"field-detail\">"+field("Mode","ABOVE_GROUND_LEVEL")+field("Mode","ABOVE_ELLIPSOID")+field("Mode","ABOVE_OBJECT")+"</section>"
        +"<section class=\"method-details\"><section class=\"detail\" id=\"isAbove()\"><h3>isAbove</h3><div class=\"member-signature\">public boolean isAbove()</div>"
        +"<div class=\"block\"><p>Whether above.</p></div></section></section></body></html>";
    /** An interface whose class description, member text and implementer notes state rules. */
    static final String STORE="<html><body class=\"class-declaration-page\"><h1 class=\"title\">Interface Store</h1><section class=\"class-description\" id=\"type-doc\">"
        +"<div class=\"type-signature\">public interface Store</div><div class=\"block\"><p>A store of items. When you change a store, you must take a write lock. "
        +"Implementations must keep insertion order.</p></div></section>"
        +"<section class=\"method-details\"><section class=\"detail\" id=\"addItem(java.lang.Object,int)\"><h3>addItem</h3>"
        +"<div class=\"member-signature\">void addItem(Object aItem, int aMode)</div><div class=\"block\"><p>Adds an item. This method must only be called from the event dispatch thread. "
        +"aItem must not be null. aMode must be between 0 and 2.</p></div>"
        +"<dl class=\"notes\"><dt>Implementation Requirements:</dt><dd>The default must copy the item.</dd><dt>Parameters:</dt><dd><code>aItem</code> - the item; it must be bounded</dd></dl></section></section></body></html>";
    /** A concrete class implementing Store: its members point to its class rules and Store's (5.10). */
    static final String ARRAY_STORE="<html><body class=\"class-declaration-page\"><h1 class=\"title\">Class ArrayStore</h1><section class=\"class-description\" id=\"type-doc\">"
        +"<div class=\"type-signature\">public class ArrayStore implements <a href=\"Store.html\">Store</a></div><div class=\"block\"><p>An array store. "
        +"For read-write access, external locking must be used.</p></div></section>"
        +"<section class=\"method-details\"><section class=\"detail\" id=\"put(java.lang.Object)\"><h3>put</h3>"
        +"<div class=\"member-signature\">public void put(Object aItem)</div><div class=\"block\"><p>Puts an item. Do not call this while iterating.</p></div></section>"
        +"<section class=\"detail\" id=\"addItem(java.lang.Object,int)\"><h3>addItem</h3>"
        +"<div class=\"member-signature\">public void addItem(Object aItem, int aMode)</div><div class=\"block\"><p>Adds an item at the end.</p></div></section></section></body></html>";
    /** A subclass of ArrayStore that declares nothing: its members are inherited (5.10). */
    static final String SHELF="<html><body class=\"class-declaration-page\"><h1 class=\"title\">Class Shelf</h1><section class=\"class-description\" id=\"type-doc\">"
        +"<div class=\"type-signature\">public class Shelf extends <a href=\"ArrayStore.html\">ArrayStore</a></div><div class=\"block\"><p>A shelf. Shelves must be level. "
        +"Each put must be followed by a flush.</p></div></section></body></html>";
    /** A type whose class description states more rules than one name returns. */
    static final String STRICT="<html><body class=\"class-declaration-page\"><h1 class=\"title\">Class Strict</h1><section class=\"class-description\" id=\"type-doc\">"
        +"<div class=\"type-signature\">public class Strict</div><div class=\"block\"><p>Strict rules. Rule one must hold. Rule two must hold. Rule three must hold. "
        +"Rule four must hold. Rule five must hold. Rule six must hold. Rule seven must hold. Rule eight must hold. Rule nine must hold.</p></div></section></body></html>";
    /** Members that declare exceptions: one SDK type, one type variable, a constructor, and a method without a clause. */
    static final String THROWER="<html><body class=\"class-declaration-page\"><h1 class=\"title\">Class Thrower</h1><section class=\"class-description\" id=\"type-doc\">"
        +"<div class=\"type-signature\">public class Thrower</div><div class=\"block\"><p>Throws things.</p></div></section>"
        +"<section class=\"constructor-details\"><section class=\"detail\" id=\"&lt;init&gt;(int)\"><h3>Thrower</h3><div class=\"member-signature\">public Thrower(int a) throws <a href=\"Err.html\">Err</a></div><div class=\"block\"><p>Makes.</p></div></section></section>"
        +"<section class=\"method-details\"><section class=\"detail\" id=\"risky(int)\"><h3>risky</h3><div class=\"member-signature\">public void risky(int a) throws <a href=\"Err.html\">Err</a>, java.io.IOException</div>"
        +"<div class=\"block\"><p>Risky.</p></div><dl class=\"notes\"><dt>Throws:</dt><dd><code>IllegalStateException</code> - never in the clause</dd></dl></section>"
        +"<section class=\"detail\" id=\"generic()\"><h3>generic</h3><div class=\"member-signature\">public &lt;E extends Exception&gt; void generic() throws E</div><div class=\"block\"><p>Generic.</p></div></section>"
        +"<section class=\"detail\" id=\"safe()\"><h3>safe</h3><div class=\"member-signature\">public void safe()</div><div class=\"block\"><p>Safe.</p></div></section></section></body></html>";
    static final String ERR="<html><body class=\"class-declaration-page\"><h1 class=\"title\">Class Err</h1><section class=\"class-description\" id=\"type-doc\">"
        +"<div class=\"type-signature\">public class Err extends Exception</div><div class=\"block\"><p>An error.</p></div></section></body></html>";
    static String field(String owner,String name) {
        return "<section class=\"detail\" id=\""+name+"\"><h3>"+name+"</h3><div class=\"member-signature\">public static final <a href=\""+owner+".html\">"+owner+"</a> "+name+"</div>"
            +"<div class=\"block\"><p>Mode "+name+".</p></div></section>";
    }
    /** A type with more declared members than one get_record lists. */
    static String big() {
        // Long names, so 200 members do not fit a 64 KiB response.
        var fields=new StringBuilder();for(int i=0;i<205;i++)fields.append(field("Big",String.format(BIG_FIELD,i)));
        return "<html><body class=\"class-declaration-page\"><h1 class=\"title\">Class Big</h1><section class=\"class-description\" id=\"type-doc\">"
            +"<div class=\"type-signature\">public class Big</div><div class=\"block\"><p>Many constants.</p></div></section>"
            +"<section class=\"field-details\" id=\"field-detail\">"+fields+"</section></body></html>";
    }
    /** Constant names of p.Big: long enough that its 200 listed members pass the smallest response budget. */
    static final String BIG_FIELD="F%03d_"+"A_RATHER_LONG_CONSTANT_NAME_TO_FILL_".repeat(9);
    /** A type with a large first section and a small second one (its subclass list), so it can stop between them. */
    static String huge() {
        var text=new StringBuilder();for(int i=0;i<1200;i++)text.append("Filler sentence number ").append(i).append(" describes nothing in particular. ");
        return "<html><body class=\"class-declaration-page\"><h1 class=\"title\">Class Huge</h1><section class=\"class-description\" id=\"type-doc\">"
            +"<div class=\"type-signature\">public class Huge</div><div class=\"block\"><p>"+text+"</p></div>"
            +"<dl class=\"notes\"><dt>Direct Known Subclasses:</dt><dd><code><a href=\"HugeChild.html\">HugeChild</a></code></dd></dl></section>"
            +"<section class=\"field-details\" id=\"field-detail\">"+field("Huge","ONLY")+"</section></body></html>";
    }
    /** A class page p/{name}.html with the given class description and members; {@code parent} may be null. */
    static String page(String name,String parent,String text,String... methods) {
        var members=new StringBuilder();
        for(String m:methods)members.append("<section class=\"detail\" id=\""+m+"()\"><h3>"+m+"</h3><div class=\"member-signature\">public void "+m+"()</div><div class=\"block\"><p>Does "+m+".</p></div></section>");
        return "<html><body class=\"class-declaration-page\"><h1 class=\"title\">Class "+name+"</h1><section class=\"class-description\" id=\"type-doc\">"
            +"<div class=\"type-signature\">public class "+name+(parent==null?"":" extends <a href=\""+parent+".html\">"+parent+"</a>")+"</div>"
            +"<div class=\"block\"><p>"+text+"</p></div></section><section class=\"method-details\">"+members+"</section></body></html>";
    }
    PipelineResult ingest(Path root) throws Exception { return ingest(root,Map.of()); }
    PipelineResult ingest(Path root,Map<String,String> more) throws Exception {
        var args=StructuredDocumentationRoundtripTest.args(root);
        StructuredDocumentationRoundtripTest.copy(StructuredDocumentationRoundtripTest.fixtures().resolve("modern"),args.javadoc());
        Files.writeString(args.javadoc().resolve("p/U.html"),SUBTYPE);
        Files.writeString(args.javadoc().resolve("p/Face.html"),FACE);
        Files.writeString(args.javadoc().resolve("p/Act.html"),ACT);
        Files.writeString(args.javadoc().resolve("p/Mode.html"),MODE);
        Files.writeString(args.javadoc().resolve("p/Store.html"),STORE);
        Files.writeString(args.javadoc().resolve("p/ArrayStore.html"),ARRAY_STORE);
        Files.writeString(args.javadoc().resolve("p/Shelf.html"),SHELF);
        Files.writeString(args.javadoc().resolve("p/Strict.html"),STRICT);
        Files.writeString(args.javadoc().resolve("p/Thrower.html"),THROWER);
        Files.writeString(args.javadoc().resolve("p/Err.html"),ERR);
        Files.writeString(args.javadoc().resolve("p/Big.html"),big());
        Files.writeString(args.javadoc().resolve("p/Huge.html"),huge());
        Files.writeString(args.javadoc().resolve("p/HugeChild.html"),"<html><body class=\"class-declaration-page\"><h1 class=\"title\">Class HugeChild</h1><section class=\"class-description\" id=\"type-doc\">"
            +"<div class=\"type-signature\">public class HugeChild extends <a href=\"Huge.html\">Huge</a></div><div class=\"block\"><p>A child.</p></div></section></body></html>");
        for(var e:more.entrySet())Files.writeString(args.javadoc().resolve("p/"+e.getKey()+".html"),e.getValue());
        Files.createDirectories(args.samples().resolve("demo"));
        Files.writeString(args.samples().resolve("demo/Spinner.java"),"package demo;\nimport p.T;\n/** Spins a widget. */\npublic class Spinner {\n  void spinWidget(T t) {\n    t.run();\n    t.run();\n  }\n}\n");
        // This clean protocol specimen has no empty link target; separate test covers the stored/wire gap.
        try(var files=Files.walk(args.javadoc())) { for(Path p:files.filter(Files::isRegularFile).toList())Files.writeString(p,Files.readString(p).replace("<a href=\"\">Empty</a>","Empty")); }
        var result=IngestPipelineRunner.withCatalogStage(FailurePolicy.COLLECT_AND_CONTINUE,args).runToResult(args);
        assertFalse(result.aborted(),result.failures().toString());
        StructuredDocumentationRoundtripTest.removeInputs(args.javadoc());return result;
    }
    static Map<String,Object> request(Object... values) { var r=map("contractVersion","read-tools/5");for(int i=0;i<values.length;i+=2)r.put((String)values[i],values[i+1]);return r; }
    static Map<String,Object> call(io.modelcontextprotocol.client.McpSyncClient client,String name,Map<String,Object> request) {
        var result=client.callTool(new McpSchema.CallToolRequest(name,request));
        Map<String,Object> body=Wire.JSON.convertValue(result.structuredContent(),Map.class);
        var text=(McpSchema.TextContent)result.content().getFirst();
        assertEquals(new String(Wire.bytes(body)),new String(Wire.bytes(Wire.parse(text.text().getBytes(java.nio.charset.StandardCharsets.UTF_8)))));
        assertTrue(Wire.bytes(result).length<=1048576);
        Wire.validate(name+".response",body);assertNull(body.get("error"),body.toString());return body;
    }
    /** The data.nodeSummaries entries, asserted to pair one-to-one and in order with data.nodes. */
    static List<Map<String,Object>> summaries(Map<String,Object> body) {
        var data=(Map<?,?>)body.get("data");var summaries=(List<Map<String,Object>>)data.get("nodeSummaries");
        assertEquals(data.get("nodes"),summaries.stream().map(s->s.get("key")).toList(),body.toString());return summaries;
    }
    static Map<String,Object> summary(Map<String,Object> body,String key) {
        return summaries(body).stream().filter(s->s.get("key").equals(key)).findFirst().orElseThrow(()->new AssertionError(key+" not reached: "+body));
    }
    @Test void publishedImportSurvivesDeletionAndRealSdkConnection() throws Exception {
        var result=ingest(temp.resolve("input"));int port;try(var socket=new java.net.ServerSocket(0)) { port=socket.getLocalPort(); }
        var config=new ApplicationConfig(temp.resolve("index"),"synthetic",port,false);var repo=new BundleRepository(config);
        try(var writer=BundleRepository.writer(config.indexRoot())) { repo.publish(result);repo.activate("1",result.manifest().buildId()); }
        try(var service=new BundleRepository.Serving(repo);var endpoint=new McpEndpoint(port,false,(name,input)-> { try(var lease=service.lease()) { return lease.tools().uncompacted(name,input); } })) {
            endpoint.start();
            var transport=HttpClientStreamableHttpTransport.builder("http://127.0.0.1:"+port).endpoint("/mcp").build();
            try(var client=McpClient.sync(transport).requestTimeout(Duration.ofSeconds(10)).build()) {
                var initialized=client.initialize();
                assertNotNull(initialized.instructions());
                var opening=initialized.instructions().substring(0,Math.min(512,initialized.instructions().length()));
                for(var tool:ReadTools.NAMES)assertTrue(opening.contains(tool),opening);
                assertTrue(opening.contains("read-tools/5"),opening);
                var tools=client.listTools().tools();
                assertEquals(ReadTools.NAMES,tools.stream().map(McpSchema.Tool::name).toList());
                assertEquals(6,tools.stream().map(McpSchema.Tool::description).distinct().count());
                for(var tool:tools)assertFalse(tool.description().isBlank());
                var resolved=call(client,"resolve_symbol",request("symbol","p.T#run()","targetSdkVersion","future"));assertEquals("EXACT",resolved.get("proof"));assertEquals("1",resolved.get("sdkVersion"));assertEquals(List.of(),resolved.get("versionNotices"));
                var matches=(List<Map<String,Object>>)((Map<?,?>)resolved.get("data")).get("matches");String id=(String)matches.getFirst().get("recordId");
                var fetched=call(client,"get_record",request("recordIds",List.of(id,"not-found"),"includeContent",true));
                var records=(List<Map<String,Object>>)((Map<?,?>)fetched.get("data")).get("records");assertEquals(2,records.size());assertEquals("NOT_FOUND",records.get(1).get("status"));
                assertTrue(Wire.JSON.valueToTree(records.getFirst()).toString().contains("run();"));
                var searched=call(client,"search_knowledge",request("query","cache","targetSdkVersion","older"));assertFalse(((List<?>)((Map<?,?>)searched.get("data")).get("hits")).isEmpty());
                try(var lease=service.lease()) { assertEquals(new String(Wire.bytes(searched)),new String(Wire.bytes(lease.tools().uncompacted("search_knowledge",request("query","cache","targetSdkVersion","older"))))); }
                var supertypes=call(client,"get_relationships",request("seed","p.U","types",List.of("EXTENDS_CLASS")));
                assertEquals("EXACT",supertypes.get("proof"));
                var edges=(List<Map<String,Object>>)((Map<?,?>)supertypes.get("data")).get("edges");
                assertTrue(edges.stream().anyMatch(e->e.get("sourceId").equals("p.U") && e.get("targetId").equals("p.T") && e.get("type").equals("EXTENDS_CLASS")),edges.toString());
                var type=summary(supertypes,"p.T");
                assertNotNull(type.get("recordId"));assertEquals("API",type.get("recordType"));assertEquals("TYPE",type.get("kind"));assertEquals("public class T",type.get("signature"));
                assertEquals("First Local External Escape Empty.",type.get("summary"));
                assertEquals("p/T.html",((Map<?,?>)type.get("locator")).get("relativePath"));
                var typeRecord=call(client,"get_record",request("recordIds",List.of(type.get("recordId"))));
                assertEquals("FOUND",((List<Map<String,Object>>)((Map<?,?>)typeRecord.get("data")).get("records")).getFirst().get("status"));
                // A work budget that runs out after traversal keeps the graph and marks the summaries incomplete.
                var starved=call(client,"get_relationships",request("seed","p.U","types",List.of("EXTENDS_CLASS"),"limits",map("work",1)));
                assertEquals("EXACT",starved.get("proof"));assertEquals(true,starved.get("truncated"));
                assertFalse(((List<?>)((Map<?,?>)starved.get("data")).get("edges")).isEmpty(),starved.toString());
                for(var s:summaries(starved))for(String field:List.of("recordId","recordType","kind","signature","summary","locator"))assertNull(s.get(field),starved.toString());
                var subtypes=call(client,"get_relationships",request("seed","p.T","direction","IN"));
                assertTrue(((List<Map<String,Object>>)((Map<?,?>)subtypes.get("data")).get("edges")).stream().anyMatch(e->e.get("sourceId").equals("p.U")),subtypes.toString());
                assertEquals("public class U extends T",summary(subtypes,"p.U").get("signature"));
                var noEdges=call(client,"get_relationships",request("seed","p.U","types",List.of("THROWS_TYPE")));
                assertEquals(List.of(),((Map<?,?>)noEdges.get("data")).get("nodes"));assertEquals(List.of(),summaries(noEdges));
                var unknownSeed=call(client,"get_relationships",request("seed","q.Missing"));
                assertEquals("UNKNOWN_IN_SCOPE",unknownSeed.get("proof"));assertEquals(List.of(),summaries(unknownSeed));
                var checked=call(client,"check_symbols",request("symbols",List.of("p.T","p.T#run()","p.Missing")));
                var verdicts=(List<Map<String,Object>>)((Map<?,?>)checked.get("data")).get("verdicts");
                assertEquals(List.of("EXACT","EXACT","UNKNOWN_IN_SCOPE"),verdicts.stream().map(v->v.get("proof")).toList());
                assertNotNull(verdicts.getFirst().get("selectedRecordId"));
                assertEquals("UNKNOWN_IN_SCOPE",checked.get("proof"));
                var status=call(client,"index_status",request());
                var data=(Map<String,Object>)status.get("data");
                assertEquals("ACTIVE",data.get("state"));assertEquals("1",data.get("sdkVersion"));assertEquals(result.manifest().buildId(),data.get("buildId"));
                assertNotNull(((Map<?,?>)data.get("coverage")).get("records"),data.toString());
                var example=call(client,"search_knowledge",request("query","spinWidget"));
                var exampleHits=(List<Map<String,Object>>)((Map<?,?>)example.get("data")).get("hits");
                var method=exampleHits.stream().filter(h->"EXAMPLE".equals(h.get("recordType"))).findFirst().orElseThrow(()->new AssertionError(exampleHits.toString()));
                var cited=(Map<String,Object>)((Map<String,Object>)((List<?>)method.get("citations")).getFirst()).get("locator");
                assertEquals("demo/Spinner.java",cited.get("relativePath"));assertNotNull(cited.get("lines"));
                var exampleRecord=call(client,"get_record",request("recordIds",List.of(method.get("recordId")),"includeContent",true));
                assertTrue(Wire.JSON.valueToTree(exampleRecord).toString().contains("t.run();"),exampleRecord.toString());
                var usedBy=call(client,"get_relationships",request("seed","p.T","direction","IN","types",List.of("CALLS","USES_TYPE")));
                var usage=(List<Map<String,Object>>)((Map<?,?>)usedBy.get("data")).get("edges");
                assertTrue(usage.stream().anyMatch(e->e.get("sourceId").equals(method.get("recordId")) && e.get("type").equals("USES_TYPE") && e.get("targetId").equals("p.T")),usage.toString());
                var sample=summary(usedBy,(String)method.get("recordId"));
                assertEquals(method.get("recordId"),sample.get("recordId"));assertEquals("EXAMPLE",sample.get("recordType"));assertNull(sample.get("kind"));
                assertEquals("demo.Spinner#spinWidget(T)",sample.get("signature"));assertNull(sample.get("summary"));
                assertEquals("demo/Spinner.java",((Map<?,?>)sample.get("locator")).get("relativePath"));assertNotNull(((Map<?,?>)sample.get("locator")).get("lines"));
                var calls=call(client,"get_relationships",request("seed",method.get("recordId"),"types",List.of("CALLS")));
                assertEquals(List.of("p.T#run()"),((List<Map<String,Object>>)((Map<?,?>)calls.get("data")).get("edges")).stream().map(e->e.get("targetId")).toList());
                var member=summary(calls,"p.T#run()");
                assertEquals("API",member.get("recordType"));assertEquals("METHOD",member.get("kind"));assertEquals("void run()",member.get("signature"));assertEquals("Run first.",member.get("summary"));
                assertEquals("run-real",((Map<?,?>)member.get("locator")).get("anchor"));
                var invalid=client.callTool(new McpSchema.CallToolRequest("search_knowledge",request("query","cache","sourceSdkVersion","missing")));
                var body=Wire.JSON.valueToTree(invalid.structuredContent());assertEquals("UNKNOWN_SDK",body.path("error").path("code").asText());Wire.validate("search_knowledge.response",body);
            }
            var http=HttpClient.newHttpClient();
            var hostile=http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/mcp")).header("Origin","https://foreign.invalid").GET().build(),HttpResponse.BodyHandlers.ofString());assertEquals(403,hostile.statusCode());
        }
    }
    /** A reached node whose record has no stored sections keeps its record fields; signature and summary are null, not guessed. */
    @Test void nodeWithoutStoredSectionsKeepsRecordFields() throws Exception {
        var result=ingest(temp.resolve("input"));var context=result.buildContext();byte[] key=new byte[32];
        try(var source=new com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource(context.catalogDbPath());
            var index=new com.luciadmcp.knowledge.search.lucene.LuceneLexicalIndex(context.lexicalIndexPath(),com.luciadmcp.knowledge.domain.LexicalIndex.Binding.of(source));
            var graph=new com.luciadmcp.knowledge.catalog.sqlite.SqliteRelationshipStore(context.catalogDbPath(),result.manifest().buildId(),new com.luciadmcp.knowledge.domain.RelationshipScope("1"),key)) {
            var undocumented=new com.luciadmcp.knowledge.domain.DocumentationSource() {
                public com.luciadmcp.knowledge.domain.SymbolSourceBinding binding() { return source.binding(); }
                public String runtimeFingerprint() { return source.runtimeFingerprint(); }
                public List<String> documentationIdsAfter(String after,int limit) { return source.documentationIdsAfter(after,limit); }
                public Optional<com.luciadmcp.knowledge.domain.KnowledgeRecord> knowledgeRecord(String id) { return source.knowledgeRecord(id); }
                public List<com.luciadmcp.knowledge.domain.DocumentationPayload.Section> sections(String id,int offset,int limit) { return List.of(); }
                public Optional<com.luciadmcp.knowledge.domain.DocumentationStore.SectionPage> sectionPage(String id,int offset,int limit) { return Optional.empty(); }
                public void close() { }
            };
            var tools=new ReadTools(undocumented,source,index,graph,null,key,false,"Synthetic missing-documentation specimen");
            var body=tools.uncompacted("get_relationships",request("seed","p.U","types",List.of("EXTENDS_CLASS")));
            assertNull(body.get("error"),body.toString());Wire.validate("get_relationships.response",body);
            var type=summary(body,"p.T");
            assertNotNull(type.get("recordId"));assertEquals("API",type.get("recordType"));assertEquals("TYPE",type.get("kind"));
            assertEquals("p/T.html",((Map<?,?>)type.get("locator")).get("relativePath"));
            assertNull(type.get("signature"));assertNull(type.get("summary"));
        }
    }

    /** check_symbols names the package of every exact symbol and finds members a type inherits. */
    @Test void checkSymbolsNamesPackagesAndFindsInheritedMembers() throws Exception {
        var result=ingest(temp.resolve("input"));var context=result.buildContext();byte[] key=new byte[32];
        try(var source=new com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource(context.catalogDbPath());
            var index=new com.luciadmcp.knowledge.search.lucene.LuceneLexicalIndex(context.lexicalIndexPath(),com.luciadmcp.knowledge.domain.LexicalIndex.Binding.of(source));
            var graph=new com.luciadmcp.knowledge.catalog.sqlite.SqliteRelationshipStore(context.catalogDbPath(),result.manifest().buildId(),new com.luciadmcp.knowledge.domain.RelationshipScope("1"),key)) {
            var tools=new ReadTools(source,source,index,graph,null,key,false,"Synthetic inheritance specimen");
            var current=request("symbols",List.of("T","p.U#run()","U#run()","p.U#make()","p.U#T()","p.U#missing()","q.T","p.U#<init>(int)","U.<init>(int)","new U(int)","p.U#U(int)"));
            var body=tools.uncompacted("check_symbols",current);
            assertNull(body.get("error"),body.toString());Wire.validate("check_symbols.response",body);
            var verdicts=(List<Map<String,Object>>)((Map<?,?>)body.get("data")).get("verdicts");
            assertEquals(List.of("EXACT","EXACT","EXACT","EXACT","UNKNOWN_IN_SCOPE","UNKNOWN_IN_SCOPE","UNKNOWN_IN_SCOPE","EXACT","EXACT","EXACT","EXACT"),verdicts.stream().map(v->v.get("proof")).toList());
            assertEquals("p.T",verdicts.get(0).get("qualifiedName"));assertTrue(((String)verdicts.get(0).get("reason")).contains("import p.T"),verdicts.get(0).toString());
            assertNull(verdicts.get(0).get("inheritedFrom"));
            for(int i:new int[]{1,2}) {
                assertEquals("p.T#run()",verdicts.get(i).get("qualifiedName"),verdicts.get(i).toString());assertEquals("p.T",verdicts.get(i).get("inheritedFrom"));
                assertTrue(((String)verdicts.get(i).get("reason")).contains("p.U inherits p.T#run()"),verdicts.get(i).toString());
            }
            assertEquals("p.U#make()",verdicts.get(3).get("qualifiedName"));assertNull(verdicts.get(3).get("inheritedFrom"));
            for(int i:new int[]{4,5,6}) { assertNull(verdicts.get(i).get("qualifiedName"));assertNull(verdicts.get(i).get("inheritedFrom")); }
            // Constructors resolve in the Javadoc/bytecode form and as Java source writes them; the input is echoed unchanged.
            for(int i:new int[]{7,8,9,10}) { assertEquals("p.U#U(int)",verdicts.get(i).get("qualifiedName"),verdicts.get(i).toString());assertNull(verdicts.get(i).get("inheritedFrom")); }
            assertEquals("p.U#<init>(int)",verdicts.get(7).get("input"));

            var resolved=request("symbol","p.U#run()");
            var match=tools.uncompacted("resolve_symbol",resolved);
            assertNull(match.get("error"),match.toString());Wire.validate("resolve_symbol.response",match);assertEquals("EXACT",match.get("proof"));
            var matches=(List<Map<String,Object>>)((Map<?,?>)match.get("data")).get("matches");
            assertEquals(1,matches.size());assertEquals("INHERITED",matches.getFirst().get("matchedBy"));
            assertEquals("p/T.html",((Map<?,?>)((Map<?,?>)((List<?>)matches.getFirst().get("citations")).getFirst()).get("locator")).get("relativePath"),matches.toString());

            var init=request("symbol","U#<init>(int)");
            var constructed=tools.uncompacted("resolve_symbol",init);
            assertNull(constructed.get("error"),constructed.toString());assertEquals("EXACT",constructed.get("proof"),constructed.toString());

        }
    }

    /** check_symbols answers the questions code needs about types: modifiers, methods to implement, JDK parents, overloads, samples. */
    @Test void checkSymbolsAnswersTypeQuestions() throws Exception {
        var result=ingest(temp.resolve("input"));var context=result.buildContext();byte[] key=new byte[32];
        try(var source=new com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource(context.catalogDbPath());
            var index=new com.luciadmcp.knowledge.search.lucene.LuceneLexicalIndex(context.lexicalIndexPath(),com.luciadmcp.knowledge.domain.LexicalIndex.Binding.of(source));
            var graph=new com.luciadmcp.knowledge.catalog.sqlite.SqliteRelationshipStore(context.catalogDbPath(),result.manifest().buildId(),new com.luciadmcp.knowledge.domain.RelationshipScope("1"),key)) {
            var tools=new ReadTools(source,source,index,graph,null,key,false,"Synthetic type specimen");
            var request=request("symbols",List.of("p.Face","p.Face#spin()","p.U#make","p.U#make(int)","p.U#hashCode()","p.Act#getKeys()","p.Act#actionPerformed(ActionEvent)","Spinner","p.U#equals"));
            var body=tools.uncompacted("check_symbols",request);
            assertNull(body.get("error"),body.toString());Wire.validate("check_symbols.response",body);
            var v=(List<Map<String,Object>>)((Map<?,?>)body.get("data")).get("verdicts");
            assertEquals(List.of("EXACT","EXACT","EXACT","UNKNOWN_IN_SCOPE","EXACT","EXACT","EXACT","UNKNOWN_IN_SCOPE","EXACT"),v.stream().map(x->x.get("proof")).toList(),v.toString());
            // An interface lists the abstract methods a class must write; the default method is not one of them.
            assertEquals(List.of("p.Face#spin()"),v.get(0).get("toImplement"));assertEquals(List.of("public"),v.get(0).get("modifiers"));
            assertEquals(List.of("public","abstract"),v.get(1).get("modifiers"));assertNull(v.get(1).get("toImplement"));
            // One overload, no parameter list: exact.
            assertEquals("p.U#make()",v.get(2).get("qualifiedName"));
            // Wrong parameter types name the overloads that exist.
            assertTrue(((String)v.get(3).get("reason")).contains("U#make()"),v.get(3).toString());assertEquals(1,((List<?>)v.get(3).get("candidateRecordIds")).size());
            // Members inherited from JDK classes come from the Java runtime and have no record.
            assertEquals("java.lang.Object#hashCode()",v.get(4).get("qualifiedName"));assertEquals("java.lang.Object",v.get(4).get("inheritedFrom"));assertNull(v.get(4).get("selectedRecordId"));
            assertEquals("javax.swing.AbstractAction#getKeys()",v.get(5).get("qualifiedName"));assertEquals("javax.swing.AbstractAction",v.get(5).get("inheritedFrom"));
            assertEquals(List.of("public","final"),v.get(6).get("modifiers"));
            // A sample class is not in the SDK; the answer says where it is.
            assertTrue(((String)v.get(7).get("reason")).contains("sample code (demo/Spinner.java)"),v.get(7).toString());assertFalse(((List<?>)v.get(7).get("candidateRecordIds")).isEmpty());
            assertEquals("java.lang.Object#equals(Object)",v.get(8).get("qualifiedName"));

        }
    }

    /** Work Item 5.10: get_record lists a type's members; check_symbols suggests near names and returns usage rules. */
    /** read-tools/5 (Work Item 5.9): every tool answers as the long form with only the documented values left out, and smaller. */
    @Test void compactResponsesKeepEveryValueOfTheFullOnes() throws Exception {
        var result=ingest(temp.resolve("input"));var context=result.buildContext();byte[] key=new byte[32];
        try(var source=new com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource(context.catalogDbPath());
            var index=new com.luciadmcp.knowledge.search.lucene.LuceneLexicalIndex(context.lexicalIndexPath(),com.luciadmcp.knowledge.domain.LexicalIndex.Binding.of(source));
            var graph=new com.luciadmcp.knowledge.catalog.sqlite.SqliteRelationshipStore(context.catalogDbPath(),result.manifest().buildId(),new com.luciadmcp.knowledge.domain.RelationshipScope("1"),key)) {
            var tools=new ReadTools(source,source,index,graph,null,key,false,"Synthetic compact specimen");
            String store=source.canonical("p.Store").orElseThrow().recordId();
            var calls=List.of(
                List.of("search_knowledge",map("query","store item lock","pageSize",10)),
                List.of("resolve_symbol",map("symbol","p.Store")),
                List.of("get_record",map("recordIds",List.of(store),"includeContent",true)),
                List.of("get_relationships",map("seed","p.T","direction","IN")),
                List.of("check_symbols",map("symbols",List.of("p.Store#addItem(Object,int)","p.Store","p.Nope"))));
            for(var call:calls) {
                String tool=(String)call.get(0);
                var full=new java.util.LinkedHashMap<String,Object>((Map<String,Object>)call.get(1));
                var compact=new java.util.LinkedHashMap<String,Object>((Map<String,Object>)call.get(1));compact.put("contractVersion","read-tools/5");
                var a=tools.uncompacted(tool,full);Map<String,Object> b=tools.call(tool,compact);
                assertNull(a.get("error"),a.toString());assertFalse(b.containsKey("error"),b.toString());
                assertFalse(b.containsKey("contractVersion") || b.containsKey("tool"),"H9: the request said both");
                Wire.validateAdvertised(tool+".response",b);Wire.validateAdvertised(tool+".response",a);
                int compactBytes=Wire.bytes(b).length;
                b=expanded(b,tool,a,(Map<String,Object>)call.get(1),"Synthetic compact specimen");
                if(tool.equals("search_knowledge"))b=withLinkedDetails(b);
                if(tool.equals("check_symbols")) { assertTrue(((Map<?,?>)b.get("data")).containsKey("paths"),"p.Store and its member share a path: "+b);b=withPaths(b); }
                FULL=a;sameValues(a,b,tool,null);
                assertTrue(compactBytes<Wire.bytes(a).length,tool+": "+compactBytes+" not below "+Wire.bytes(a).length);
            }
            // Short IDs and readable symbols go back in.
            var hits=(List<Map<String,Object>>)((Map<?,?>)tools.call("search_knowledge",map("contractVersion","read-tools/5","query","store item lock")).get("data")).get("hits");
            String shortId=(String)hits.getFirst().get("recordId");assertEquals(16,shortId.length());
            var fetched=tools.call("get_record",map("contractVersion","read-tools/5","recordIds",List.of(shortId)));
            var record=((List<Map<String,Object>>)((Map<?,?>)fetched.get("data")).get("records")).getFirst();
            assertEquals("FOUND",record.get("status"),fetched.toString());assertEquals(shortId,record.get("inputRecordId"));
            var resolved=tools.call("resolve_symbol",map("contractVersion","read-tools/5","symbol","p.Store#addItem(Object,int)"));
            var match=((List<Map<String,Object>>)((Map<?,?>)resolved.get("data")).get("matches")).getFirst();
            assertEquals("p.Store#addItem(Object,int)",match.get("symbol"));
            var again=tools.call("resolve_symbol",map("contractVersion","read-tools/5","symbol",match.get("symbol")));
            assertEquals("EXACT",again.get("proof"),again.toString());
            var graphOut=tools.call("get_relationships",map("contractVersion","read-tools/5","seed",store.substring(0,16),"direction","OUT"));
            assertFalse(graphOut.containsKey("error"),graphOut.toString());
            assertEquals(tools.uncompacted("get_relationships",map("seed",store,"direction","OUT")).get("counts"),graphOut.get("counts"));
        }
    }
    private static final Map<String,String> OLD_NAMES=Map.of("type","recordType","moreLinks","linkedTruncated");
    /**
     * Puts back what read-tools/5 gives under another name or leaves out where the response or the request says it (H3, H4, H5, H6,
     * H9, H10, H12); the cuts that cannot be rebuilt (H1, H2, H7, H8, H11) are accepted in {@link #sameValues}.
     */
    private static Map<String,Object> expanded(Map<String,Object> compact,String tool,Map<String,Object> full,Map<String,Object> request,String standingReason) {
        var copy=(Map<String,Object>)Wire.JSON.convertValue(compact,Map.class);
        copy.put("contractVersion","read-tools/5");copy.put("tool",tool);
        String build=(String)copy.get("buildId");
        assertTrue(build.matches("b-[0-9a-f]{16}") && ((String)full.get("buildId")).startsWith(build),"H10: "+build);copy.put("buildId",full.get("buildId"));
        if(!copy.containsKey("coverage")) {
            var coverage=(Map<?,?>)full.get("coverage");
            assertEquals(Map.of("complete",false,"reason",standingReason),coverage,"H6: only the standing coverage is left out");copy.put("coverage",coverage);
        }
        return (Map<String,Object>)expand(copy,null,null,request);
    }
    private static Object expand(Object node,String key,Integer index,Map<String,Object> request) {
        if(node instanceof List<?> list) {
            var out=new ArrayList<Object>();
            for(int i=0;i<list.size();i++)out.add(expand(list.get(i),key,i,request));
            return out;
        }
        if(!(node instanceof Map<?,?> m))return node;
        var out=new java.util.LinkedHashMap<String,Object>();
        boolean verdict="verdicts".equals(key),locator="locator".equals(key);
        if(locator && !m.containsKey("kind"))out.put("kind","SOURCE");
        for(var e:m.entrySet()) {
            String k=(String)e.getKey();Object v=e.getValue();String name=k;
            // A graph edge has always had its own "type" (the relation); a record's type is the one that was renamed.
            if(OLD_NAMES.containsKey(k) && !(k.equals("type") && "edges".equals(key)))name=OLD_NAMES.get(k);
            else if(k.equals("path") && Set.of("locator","original","picture","citation").contains(key))name="relativePath";
            else if(k.equals("recordId") && verdict)name="selectedRecordId";
            if(k.equals("linked") && v instanceof Map<?,?> groups) {
                var links=new ArrayList<Object>();
                groups.forEach((group,ids)->{
                    String[] parts=((String)group).split(" ");
                    for(Object id:(List<?>)ids)links.add(map("recordId",id,"relation",parts[0],"direction",parts[1]));
                });
                out.put("linked",links);continue;
            }
            out.put(name,expand(v,k,null,request));
        }
        if(verdict && index!=null && !out.containsKey("input") && m.containsKey("qualifiedName") && "EXACT".equals(m.get("proof"))) {
            // H5: verdicts are in request order, so the agent's own words are the input.
            out.put("input",((List<?>)request.get("symbols")).get(index));
        }
        return out;
    }
    /** Puts each linked record's details from data.linkedRecords back into its links, as the long form writes them. */
    private static Map<String,Object> withLinkedDetails(Map<String,Object> compact) {
        var copy=(Map<String,Object>)Wire.JSON.convertValue(compact,Map.class);var data=(Map<String,Object>)copy.get("data");
        var table=(Map<String,Map<String,Object>>)data.remove("linkedRecords");
        int links=0;
        for(var hit:(List<Map<String,Object>>)data.get("hits"))for(var link:(List<Map<String,Object>>)hit.getOrDefault("linked",List.of())) {
            links++;assertEquals(Set.of("recordId","relation","direction"),link.keySet(),link.toString());
            if(table!=null && table.containsKey(link.get("recordId")))link.putAll(table.get(link.get("recordId")));
            else assertTrue(((List<Map<String,Object>>)data.get("hits")).stream().anyMatch(h->h.get("recordId").equals(link.get("recordId"))),"no details for "+link);
        }
        assertEquals(table==null?0:table.size(),table==null?0:table.keySet().stream().distinct().count());
        return copy;
    }
    /** Puts each shared path from data.paths back on its verdicts, as the long form writes them; every listed path is used twice or more. */
    private static Map<String,Object> withPaths(Map<String,Object> compact) {
        var copy=(Map<String,Object>)Wire.JSON.convertValue(compact,Map.class);var data=(Map<String,Object>)copy.get("data");
        var paths=(List<String>)data.remove("paths");
        if(paths==null)return copy;
        var uses=new int[paths.size()];
        for(var verdict:(List<Map<String,Object>>)data.get("verdicts"))if(verdict.get("path") instanceof Integer i) { uses[i]++;verdict.put("path",paths.get(i)); }
        for(int n:uses)assertTrue(n>1,"a listed path is shared: "+paths);
        return copy;
    }
    /** The full response being compared: a link's locator may be left out when it is that of the section it names. */
    private static Map<?,?> FULL;
    private static Object sectionLocator(Object target) {
        if(FULL==null || !(FULL.get("data") instanceof Map<?,?> data) || !(data.get("records") instanceof List<?> records))return null;
        for(var r:records)if(r instanceof Map<?,?> found && found.get("sections") instanceof List<?> sections)
            for(var s:sections)if(s instanceof Map<?,?> m && m.get("id").equals(target))return m.get("locator");
        return null;
    }
    /** Values present in the compact response equal the full ones; absent ones are the documented omissions. */
    static void sameValues(Object full,Object compact,String path,String field) {
        if(full instanceof Map<?,?> a) {
            assertTrue(compact instanceof Map,path);var b=(Map<?,?>)compact;
            // A usage rule leaves out its recordId only when it is the verdict's own record.
            if(a.get("usageRules") instanceof List<?> rules && b.get("usageRules") instanceof List<?> kept)
                for(int i=0;i<rules.size();i++)if(!((Map<?,?>)kept.get(i)).containsKey("recordId"))
                    assertEquals(((Map<?,?>)rules.get(i)).get("recordId"),a.get("selectedRecordId"),path+".usageRules["+i+"]");
            for(var e:a.entrySet()) {
                String k=(String)e.getKey();Object v=e.getValue();
                if(b.containsKey(k)) { sameValues(v,b.get(k),path+"."+k,k);continue; }
                boolean omitted=v==null || "".equals(v) || v instanceof List<?> l && l.isEmpty() && !path.endsWith(".data")
                    || Set.of("recordId","sdkVersion","buildId").contains(k) && a.containsKey("locator") && a.containsKey("buildId")
                    || k.equals("applicability") || k.equals("governance") && "APPROVED".equals(((Map<?,?>)v).get("approval"))
                    || k.equals("key") && v.equals(a.get("recordId")) || k.equals("originalToken") && v.equals(a.get("targetId"))
                    // H1: a link with a locator has no raw href unless it names a section of the response; H2: an API hit with a symbol has no citations;
                    // H7: the usual matchedBy; H11: an interface member's usual modifiers.
                    || k.equals("originalTarget") && path.contains(".links[") && a.get("locator") instanceof Map && v instanceof String t && !t.matches("[0-9a-f]{64}") && sectionLocator(t)==null
                    || k.equals("citations") && path.contains(".hits[") && "API".equals(a.get("recordType")) && a.get("symbol") instanceof String sym && !sym.isEmpty()
                    || k.equals("matchedBy") && "LEXICAL_AND_VECTOR".equals(v)
                    || k.equals("modifiers") && List.of("public","abstract").equals(v) && path.contains(".verdicts[") && ((String)a.get("qualifiedName")==null?(String)a.get("input"):(String)a.get("qualifiedName")).contains("#")
                    || k.equals("locator") && path.contains("sections") && !path.contains(".links[")
                    || k.equals("trace") && !path.contains(".")
                    || Set.of("documentContentHash","pageContentHash").contains(k) || k.equals("ordered") && Boolean.FALSE.equals(v)
                    || k.equals("snippet") && a.get("summary") instanceof String
                    || path.contains(".links[") && (k.equals("label") && a.get("locator") instanceof Map<?,?> l && v.equals(l.get("relativePath")) || k.equals("sdkVersion") && v.equals(FULL==null?null:FULL.get("sdkVersion"))
                        || k.equals("locator") && v.equals(sectionLocator(a.get("originalTarget"))))
                    || k.equals("knowledgeKind") && v.equals(Map.of("RECIPE","RECIPE","PRACTICE","EXPERT_APPROVED_PRACTICE","EXPLANATION","DERIVED_EXPLANATION").getOrDefault(a.get("recordType"),"AUTHORITATIVE_FACT"))
                    || k.equals("proof") && "NOT_APPLICABLE".equals(v) && a.containsKey("recordType") && a.containsKey("citations")
                    || path.contains(".linked[") && Set.of("recordType","sourceKind","title","citation").contains(k)
                    || k.equals("reason") && "EXACT".equals(a.get("proof")) && ((String)v).startsWith("Exact match in source ") && !((String)v).contains("; ")
                    || k.equals("qualifiedName") && v.equals(a.get("input"))
                    || Set.of("usageRulesTruncated","forImplementers").contains(k) && Boolean.FALSE.equals(v)
                    || k.equals("recordId") && path.contains(".usageRules[")
                    || path.endsWith(".sourceEvidence") && (k.equals("sourceId") || k.equals("sourceHash") || k.equals("notes") && "not-applicable".equals(v))
                    || k.equals("sourceEvidence") && v instanceof Map<?,?> ev && ev.keySet().stream().allMatch(x->x.equals("sourceId") || x.equals("sourceHash") || x.equals("notes") && "not-applicable".equals(ev.get(x)));
                assertTrue(omitted,path+"."+k+" left out: "+v);
            }
            assertTrue(a.keySet().containsAll(b.keySet()),path+" added "+b.keySet());
        } else if(full instanceof List<?> a && "toImplement".equals(field)) {
            // read-tools/5 groups the keys by declaring type; the same keys, each member under its type.
            assertTrue(compact instanceof Map,path);var expanded=new ArrayList<String>();
            ((Map<?,?>)compact).forEach((type,members)->((List<?>)members).forEach(m->expanded.add(type+"#"+m)));
            assertEquals(a.stream().sorted().toList(),expanded.stream().sorted().toList(),path);
        } else if(full instanceof List<?> a) {
            var b=(List<?>)compact;assertEquals(a.size(),b.size(),path);
            for(int i=0;i<a.size();i++)sameValues(a.get(i),b.get(i),path+"["+i+"]",field);
        } else if(full instanceof String s && !s.equals(compact)) {
            boolean shortened=s.matches("[0-9a-f]{64}") && compact instanceof String c && c.length()==16 && s.startsWith(c);
            boolean readable="symbol".equals(field) && s.startsWith("symbol:1:") && compact instanceof String c && !c.startsWith("symbol:") && c.contains("p.");
            // H8: a linked API title without its modifiers and its extends, implements and permits clauses.
            boolean title="title".equals(field) && path.contains(".linked[") && compact instanceof String c && s.contains(c) && c.matches("(class|interface|enum|record|@interface) \\S.*")
                && !c.contains(" extends ") && !c.contains(" implements ") && !c.contains(" permits ");
            boolean note="reason".equals(field) && s.startsWith("Exact match in source ") && s.endsWith("; "+compact);
            // A source excerpt is plain text: the same conversion of the full text.
            boolean plain="text".equals(field) && path.contains(".blocks[") && HtmlText.hasTag(s) && compact instanceof String c && (HtmlText.plain(s).isEmpty()?c.equals(s):c.equals(HtmlText.plain(s)));
            assertTrue(shortened || readable || note || plain || title || "contractVersion".equals(field),path+": "+s+" became "+compact);
        } else if(!(full instanceof String))assertEquals(full,compact,path);
    }
    /** Work Item 5.9 part D: exceptions in the clause, the path of an exact name, the version default and unknown versions. */
    @Test void exactVerdictsNameThrownTypesAndPathAndTheVersionDefaultsToFive() throws Exception {
        var result=ingest(temp.resolve("input"));var context=result.buildContext();byte[] key=new byte[32];
        try(var source=new com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource(context.catalogDbPath());
            var index=new com.luciadmcp.knowledge.search.lucene.LuceneLexicalIndex(context.lexicalIndexPath(),com.luciadmcp.knowledge.domain.LexicalIndex.Binding.of(source));
            var graph=new com.luciadmcp.knowledge.catalog.sqlite.SqliteRelationshipStore(context.catalogDbPath(),result.manifest().buildId(),new com.luciadmcp.knowledge.domain.RelationshipScope("1"),key)) {
            var tools=new ReadTools(source,source,index,graph,null,key,false,"Synthetic throws specimen");
            var names=List.of("p.Thrower#risky(int)","p.Thrower#generic()","p.Thrower#safe()","p.Thrower","p.Thrower#Thrower(int)","p.Nope");
            var full=map("symbols",names);
            var verdicts=(List<Map<String,Object>>)((Map<?,?>)tools.uncompacted("check_symbols",full).get("data")).get("verdicts");
            assertEquals(List.of("p.Err","java.io.IOException"),verdicts.get(0).get("throws"),"qualified when an edge resolves it, as written otherwise; @throws tags are not in the clause");
            assertEquals(List.of("E"),verdicts.get(1).get("throws"),"a type variable stays as written");
            assertNull(verdicts.get(2).get("throws"),"no clause");assertNull(verdicts.get(3).get("throws"),"a type has none");
            assertEquals(List.of("p.Err"),verdicts.get(4).get("throws"),"a constructor");
            assertNull(verdicts.get(5).get("path"),"only an exact verdict has a path");
            for(int i=0;i<5;i++) {
                var record=source.byRecordId((String)verdicts.get(i).get("selectedRecordId")).orElseThrow();
                assertEquals(source.knowledgeRecord(record.recordId()).orElseThrow().locator().relativePath(),verdicts.get(i).get("path"),verdicts.get(i).toString());
            }
            Wire.validate("check_symbols.response",tools.uncompacted("check_symbols",full));
            // No version, or null: read-tools/5 (short IDs, grouped toImplement, `throws` kept).
            var none=map("symbols",List.of("p.Face","p.Thrower#risky(int)"));
            var five=tools.call("check_symbols",none);assertNull(five.get("error"),five.toString());assertFalse(five.containsKey("contractVersion"),"read-tools/5 leaves out what the request said");assertFalse(five.containsKey("tool"));
            var v5=(List<Map<String,Object>>)((Map<?,?>)five.get("data")).get("verdicts");
            assertEquals(Map.of("p.Face",List.of("spin()")),v5.get(0).get("toImplement"));assertEquals(16,((String)v5.get(1).get("recordId")).length());assertFalse(v5.get(1).containsKey("selectedRecordId"));
            assertEquals(List.of("p.Err","java.io.IOException"),v5.get(1).get("throws"));assertEquals(verdicts.get(0).get("path"),v5.get(1).get("path"));
            var nulled=map("contractVersion",null,"symbols",List.of("p.Face"));assertFalse(tools.call("check_symbols",nulled).containsKey("contractVersion"));
            var status=tools.call("index_status",map());assertNotEquals("INVALID_REQUEST",((Map<?,?>)status.get("error")).get("code"),"index_status needs no version");assertFalse(status.containsKey("tool"));
            // Any other version is refused and the error names the one this server answers.
            var refused=tools.call("index_status",map("contractVersion","read-tools/9"));
            assertEquals("INVALID_REQUEST",((Map<?,?>)refused.get("error")).get("code"));
            String message=(String)((Map<?,?>)refused.get("error")).get("message");
            assertTrue(message.contains("Supported: read-tools/5."),message);
            for(String v:List.of("read-tools/4","read-tools/3","read-tools/2"))
                assertEquals("INVALID_REQUEST",((Map<?,?>)tools.call("index_status",map("contractVersion",v)).get("error")).get("code"),v);
        }
    }

    /** A short section ID returned by read-tools/5 selects its section, in the long form as well; an unknown one selects none. */
    @Test void shortSectionIdsSelectTheirSection() throws Exception {
        var result=ingest(temp.resolve("input"));var context=result.buildContext();byte[] key=new byte[32];
        try(var source=new com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource(context.catalogDbPath());
            var index=new com.luciadmcp.knowledge.search.lucene.LuceneLexicalIndex(context.lexicalIndexPath(),com.luciadmcp.knowledge.domain.LexicalIndex.Binding.of(source))) {
            var tools=new ReadTools(source,source,index,null,null,key,false,"Synthetic section specimen");
            String id=source.canonical("p.Store").orElseThrow().recordId();
            var sections=source.sections(id,0,16);
            // A guide-like record with hash section IDs is not in this fixture; check the lookup rules on the record's own IDs.
            String named=sections.getFirst().id();
            var byName=tools.uncompacted("get_record",map("recordIds",List.of(id),"sectionIds",List.of(named),"includeContent",true));
            assertEquals(1,Wire.JSON.valueToTree(byName).path("data").path("records").get(0).path("sections").size());
            var none=tools.uncompacted("get_record",map("recordIds",List.of(id),"sectionIds",List.of("0123456789abcdef"),"includeContent",true));
            assertNull(none.get("error"));assertEquals(0,Wire.JSON.valueToTree(none).path("data").path("records").get(0).path("sections").size());
        }
    }

    /** The comparison fails on any difference that is not a documented omission or conversion. */
    @Test void compactComparisonRejectsAnUnlistedDifference() {
        FULL=null;
        assertThrows(AssertionError.class,()->sameValues(map("a","x","n",1),map("a","y","n",1),"t",null));
        assertThrows(AssertionError.class,()->sameValues(map("a","x","extra","v"),map("a","x"),"t",null));
        assertThrows(AssertionError.class,()->sameValues(map("sdkVersion","1"),map(),"t",null),"sdkVersion is left out of links only");
        sameValues(map("a","x","documentContentHash","h".repeat(64)),map("a","x"),"t",null);
        // Link fields: an omitted SDK version must be the response's, an omitted locator must be that of a section of the response.
        var locator=map("relativePath","p/a.html");
        var link=map("label","p/a.html","originalTarget","dec5e6719bb649d5","sdkVersion","2024.0","locator",locator);
        FULL=map("sdkVersion","2024.0","data",map("records",List.of(map("sections",List.of(map("id","dec5e6719bb649d5","locator",locator))))));
        sameValues(link,map("originalTarget","dec5e6719bb649d5".substring(0,16)),"t.links[0]",null);
        var other=map("label","p/a.html","originalTarget","dec5e6719bb649d5","sdkVersion","2023.0","locator",locator);
        assertThrows(AssertionError.class,()->sameValues(other,map("originalTarget","dec5e6719bb649d5"),"t.links[0]",null),"a different SDK version is not an omission");
        FULL=map("sdkVersion","2024.0","data",map("records",List.of()));
        assertThrows(AssertionError.class,()->sameValues(link,map("originalTarget","dec5e6719bb649d5"),"t.sections[0].blocks[0].links[0]",null),"a locator of no section of the response is not an omission");
        FULL=null;
    }
    @Test void membersNearNamesAndUsageRules() throws Exception {
        var result=ingest(temp.resolve("input"));var context=result.buildContext();byte[] key=new byte[32];
        try(var source=new com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource(context.catalogDbPath());
            var index=new com.luciadmcp.knowledge.search.lucene.LuceneLexicalIndex(context.lexicalIndexPath(),com.luciadmcp.knowledge.domain.LexicalIndex.Binding.of(source));
            var graph=new com.luciadmcp.knowledge.catalog.sqlite.SqliteRelationshipStore(context.catalogDbPath(),result.manifest().buildId(),new com.luciadmcp.knowledge.domain.RelationshipScope("1"),key)) {
            var tools=new ReadTools(source,source,index,graph,null,key,false,"Synthetic member specimen");
            java.util.function.Function<String,String> id=symbol->source.canonical(symbol).orElseThrow(()->new AssertionError(symbol)).recordId();

            // Member list: constants class, interface, a type with more than 200 members; not on member records or older versions.
            var fetch=request("recordIds",List.of(id.apply("p.Mode"),id.apply("p.Store"),id.apply("p.Big"),id.apply("p.Store#addItem(Object,int)")),"limits",map("responseBytes",1048576));
            var fetched=tools.uncompacted("get_record",fetch);
            assertNull(fetched.get("error"),fetched.toString());Wire.validate("get_record.response",fetched);
            var records=(List<Map<String,Object>>)((Map<?,?>)fetched.get("data")).get("records");
            var mode=(List<Map<String,Object>>)records.get(0).get("members");
            assertEquals(List.of("ABOVE_ELLIPSOID","ABOVE_GROUND_LEVEL","ABOVE_OBJECT","isAbove()"),mode.stream().map(m->m.get("signature")).toList(),mode.toString());
            assertEquals(List.of("FIELD","FIELD","FIELD","METHOD"),mode.stream().map(m->m.get("kind")).toList());
            assertEquals(id.apply("p.Mode#ABOVE_GROUND_LEVEL"),mode.get(1).get("recordId"));assertEquals(false,records.get(0).get("membersTruncated"));
            assertEquals(List.of("addItem(Object,int)"),((List<Map<String,Object>>)records.get(1).get("members")).stream().map(m->m.get("signature")).toList());
            var big=(List<Map<String,Object>>)records.get(2).get("members");
            assertEquals(200,big.size());assertEquals(String.format(BIG_FIELD,0),big.getFirst().get("signature"));assertEquals(true,records.get(2).get("membersTruncated"));
            assertFalse(records.get(3).containsKey("members"),records.get(3).toString());

            // Near names: the verdict stays unknown, candidates hold the closest members; an unknown owner gets none.
            var check=request("symbols",List.of("p.Mode#ABOVE_GROUND","p.Mode#abovegroundlevel","p.Mode#isBelow()","q.Nope#ABOVE_GROUND","p.U#make(int)","p.Mode.Builder"));
            var checked=tools.uncompacted("check_symbols",check);
            assertNull(checked.get("error"),checked.toString());Wire.validate("check_symbols.response",checked);
            var v=(List<Map<String,Object>>)((Map<?,?>)checked.get("data")).get("verdicts");
            for(var verdict:v)assertEquals("UNKNOWN_IN_SCOPE",verdict.get("proof"),verdict.toString());
            assertEquals(id.apply("p.Mode#ABOVE_GROUND_LEVEL"),((List<?>)v.get(0).get("candidateRecordIds")).getFirst(),v.get(0).toString());
            assertTrue(((String)v.get(0).get("reason")).contains("near names: Mode#ABOVE_GROUND_LEVEL"),v.get(0).toString());
            assertTrue(((List<?>)v.get(0).get("candidateRecordIds")).size()<=5);
            assertEquals(id.apply("p.Mode#ABOVE_GROUND_LEVEL"),((List<?>)v.get(1).get("candidateRecordIds")).getFirst(),v.get(1).toString());
            assertEquals(id.apply("p.Mode#isAbove()"),((List<?>)v.get(2).get("candidateRecordIds")).getFirst(),v.get(2).toString());
            assertEquals(List.of(),v.get(3).get("candidateRecordIds"));assertTrue(((String)v.get(3).get("reason")).startsWith("No symbol with this name"));
            assertTrue(((String)v.get(4).get("reason")).contains("U#make()"),"overload advice keeps priority: "+v.get(4));
            // A name sharing nothing with the type's members gets no suggestions.
            assertEquals(List.of(),v.get(5).get("candidateRecordIds"),v.get(5).toString());assertEquals("No symbol with this name in source 1",v.get(5).get("reason"));
            for(var verdict:v)assertNull(verdict.get("usageRules"));

            // Usage rules: the name's own sentences on the verdict, its classes' once in classRules; parameter-value notes dropped.
            var rules=request("symbols",List.of("p.Store#addItem(Object,int)","p.Store","p.Mode#ABOVE_GROUND_LEVEL"));
            var ruled=tools.uncompacted("check_symbols",rules);
            assertNull(ruled.get("error"),ruled.toString());Wire.validate("check_symbols.response",ruled);
            var r=(List<Map<String,Object>>)((Map<?,?>)ruled.get("data")).get("verdicts");
            var first=(List<Map<String,Object>>)r.get(0).get("usageRules");
            // Rules for callers come before rules for implementers.
            assertEquals(List.of("This method must only be called from the event dispatch thread.","The default must copy the item."),texts(first),first.toString());
            assertEquals(List.of(false,true),first.stream().map(x->x.get("forImplementers")).toList());
            assertEquals(id.apply("p.Store#addItem(Object,int)"),first.getFirst().get("recordId"));
            assertEquals(List.of("p.Store"),r.get(0).get("ruleClasses"));
            // The type's own class description is its usageRules; a class without rules is in neither field.
            assertEquals(List.of("When you change a store, you must take a write lock.","Implementations must keep insertion order."),texts(r.get(1).get("usageRules")));
            assertEquals(List.of(),r.get(1).get("ruleClasses"));
            assertEquals(List.of(),r.get(2).get("usageRules"));assertEquals(List.of(),r.get(2).get("ruleClasses"));
            for(var verdict:r)assertEquals(false,verdict.get("usageRulesTruncated"));
            var classes=(Map<String,Map<String,Object>>)((Map<?,?>)ruled.get("data")).get("classRules");
            assertEquals(List.of("p.Store"),List.copyOf(classes.keySet()));
            assertEquals(List.of("When you change a store, you must take a write lock.","Implementations must keep insertion order."),texts(classes.get("p.Store").get("rules")));
            assertFalse(classes.get("p.Store").containsKey("truncated"));

            // A concrete class: its member's rule ("do not") on the verdict, its class and the interface in classRules.
            var concrete=request("symbols",List.of("p.ArrayStore#put(Object)","p.Strict"));
            var con=tools.uncompacted("check_symbols",concrete);
            assertNull(con.get("error"),con.toString());Wire.validate("check_symbols.response",con);
            var c=(List<Map<String,Object>>)((Map<?,?>)con.get("data")).get("verdicts");
            var put=(List<Map<String,Object>>)c.get(0).get("usageRules");
            assertEquals(List.of("Do not call this while iterating."),texts(put),put.toString());
            assertEquals(List.of("p.ArrayStore","p.Store"),c.get(0).get("ruleClasses"));
            assertEquals(List.of("p.ArrayStore","p.Store"),List.copyOf(((Map<String,Object>)((Map<?,?>)con.get("data")).get("classRules")).keySet()));
            assertEquals(false,c.get(0).get("usageRulesTruncated"));
            // More rules than the cap: 8 returned and the cut is reported.
            var strict=(List<Map<String,Object>>)c.get(1).get("usageRules");
            assertEquals(8,strict.size());assertEquals("Rule one must hold.",strict.getFirst().get("text"));assertEquals(true,c.get(1).get("usageRulesTruncated"));

            // A budget that runs out before the rules leaves them out and says so; the verdict is unchanged.
            var one=request("symbols",List.of("p.Store#addItem(Object,int)"));
            int work=(Integer)((Map<?,?>)tools.uncompacted("check_symbols",one).get("trace")).get("workCharged");
            one.put("limits",map("work",work-1));
            var starved=tools.uncompacted("check_symbols",one);
            assertNull(starved.get("error"),starved.toString());Wire.validate("check_symbols.response",starved);
            var s=((List<Map<String,Object>>)((Map<?,?>)starved.get("data")).get("verdicts")).getFirst();
            assertEquals("EXACT",s.get("proof"));assertNull(s.get("usageRules"),s.toString());assertNull(s.get("ruleClasses"),s.toString());
            assertFalse(((Map<?,?>)starved.get("data")).containsKey("classRules"),starved.toString());
            assertTrue(((String)s.get("reason")).endsWith("; usageRules not computed within the request budget"),s.toString());
            assertNotNull(s.get("modifiers"));
        }
    }

    static List<Object> texts(Object rules) { return ((List<Map<String,Object>>)rules).stream().map(x->x.get("text")).toList(); }
    /** ruleClasses and classRules (5.10): which classes a name points to, listed once, with their limits. */
    @Test void ruleClassesAndClassRules() throws Exception {
        // Link0 to Link11, each with a rule except Link5; Many with more rules than one class lists.
        var more=new LinkedHashMap<String,String>();
        more.put("Link0",page("Link0",null,"Link 0 must hold.","go"));
        for(int i=1;i<11;i++)more.put("Link"+i,page("Link"+i,"Link"+(i-1),i==5?"Link 5 holds.":"Link "+i+" must hold."));
        more.put("Link11",page("Link11","Link10","Link 11 must hold.","stay"));
        var many=new StringBuilder("Implementations must sort.");for(int i=1;i<=31;i++)many.append(" Item ").append(i).append(" must hold.");
        more.put("Many",page("Many",null,many.toString()));
        more.put("ManyChild",page("ManyChild","Many","A child."));
        var result=ingest(temp.resolve("input"),more);var context=result.buildContext();byte[] key=new byte[32];
        try(var source=new com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource(context.catalogDbPath());
            var index=new com.luciadmcp.knowledge.search.lucene.LuceneLexicalIndex(context.lexicalIndexPath(),com.luciadmcp.knowledge.domain.LexicalIndex.Binding.of(source));
            var graph=new com.luciadmcp.knowledge.catalog.sqlite.SqliteRelationshipStore(context.catalogDbPath(),result.manifest().buildId(),new com.luciadmcp.knowledge.domain.RelationshipScope("1"),key)) {
            var tools=new ReadTools(source,source,index,graph,null,key,false,"Synthetic usage rule specimen");
            java.util.function.Function<List<String>,Map<String,Object>> check=names->{
                var checked=tools.uncompacted("check_symbols",request("symbols",names));
                assertNull(checked.get("error"),checked.toString());Wire.validate("check_symbols.response",checked);
                return (Map<String,Object>)checked.get("data");
            };
            java.util.function.BiFunction<Map<String,Object>,Integer,Map<String,Object>> verdict=(data,i)->{
                var v=((List<Map<String,Object>>)data.get("verdicts")).get(i);
                assertEquals("EXACT",v.get("proof"),v.toString());return v;
            };

            // Inherited member: the named type, the declaring type, its supertypes. Declared member and type name alike.
            var data=check.apply(List.of("p.Shelf#put(Object)","p.ArrayStore#put(Object)","p.ArrayStore","p.Shelf"));
            assertEquals(List.of("p.Shelf","p.ArrayStore","p.Store"),verdict.apply(data,0).get("ruleClasses"));
            assertEquals(List.of("p.ArrayStore","p.Store"),verdict.apply(data,1).get("ruleClasses"));
            assertEquals(List.of("p.Store"),verdict.apply(data,2).get("ruleClasses"));
            assertEquals(List.of("p.ArrayStore","p.Store"),verdict.apply(data,3).get("ruleClasses"));
            // usageRules holds only the record's own sentences, for a member and for a type name.
            assertEquals(List.of("Do not call this while iterating."),texts(verdict.apply(data,0).get("usageRules")));
            assertEquals(List.of(),verdict.apply(data,1).get("usageRules"),"already returned for the first name");
            assertEquals(List.of("For read-write access, external locking must be used."),texts(verdict.apply(data,2).get("usageRules")));
            assertEquals(List.of("Shelves must be level.","Each put must be followed by a flush."),texts(verdict.apply(data,3).get("usageRules")));
            // One entry per class, also for a class whose sentences are a verdict's own usageRules.
            var classes=(Map<String,Map<String,Object>>)data.get("classRules");
            assertEquals(List.of("p.Shelf","p.ArrayStore","p.Store"),List.copyOf(classes.keySet()));
            assertEquals(List.of("For read-write access, external locking must be used."),texts(classes.get("p.ArrayStore").get("rules")));

            // At most 10 types: a declared member reads its own class first, a type name starts at its superclass.
            data=check.apply(List.of("p.Link11#stay()","p.Link11","p.Link11#go()"));
            assertEquals(links(11,10,9,8,7,6,4,3,2),verdict.apply(data,0).get("ruleClasses"));
            assertEquals(links(10,9,8,7,6,4,3,2,1),verdict.apply(data,1).get("ruleClasses"));
            assertEquals(links(11,0),verdict.apply(data,2).get("ruleClasses"));
            assertFalse(((Map<?,?>)data.get("classRules")).containsKey("p.Link5"),"a class without rules is absent");

            // A class with more than 30 rule sentences: 30 listed, callers' first, and truncated says so.
            data=check.apply(List.of("p.ManyChild"));
            var entry=((Map<String,Map<String,Object>>)data.get("classRules")).get("p.Many");
            assertEquals(30,((List<?>)entry.get("rules")).size());assertEquals(true,entry.get("truncated"));
            assertEquals("Item 1 must hold.",texts(entry.get("rules")).getFirst());
            assertFalse(texts(entry.get("rules")).contains("Implementations must sort."));

            // As the client reads it: false flags and an empty ruleClasses are left out.
            var compact=tools.call("check_symbols",request("symbols",List.of("p.ArrayStore#put(Object)","p.Store")));
            Wire.validateAdvertised("check_symbols.response",compact);
            var out=(Map<String,Object>)compact.get("data");
            assertFalse(((List<Map<String,Object>>)out.get("verdicts")).get(1).containsKey("ruleClasses"),compact.toString());
            var store=((Map<String,Map<String,Object>>)out.get("classRules")).get("p.Store");
            assertEquals(Map.of("text","When you change a store, you must take a write lock."),((List<?>)store.get("rules")).getFirst());
        }
    }
    private static List<String> links(int... numbers) { return java.util.Arrays.stream(numbers).mapToObj(n->"p.Link"+n).toList(); }

    /** The member list gives way to the response budget: halved until it fits, left out when even an empty list does not fit. */
    @Test void memberListFitsTheResponseBudget() throws Exception {
        var result=ingest(temp.resolve("input"));var context=result.buildContext();byte[] key=new byte[32];
        try(var source=new com.luciadmcp.knowledge.catalog.sqlite.SqliteSymbolSource(context.catalogDbPath());
            var index=new com.luciadmcp.knowledge.search.lucene.LuceneLexicalIndex(context.lexicalIndexPath(),com.luciadmcp.knowledge.domain.LexicalIndex.Binding.of(source));
            var graph=new com.luciadmcp.knowledge.catalog.sqlite.SqliteRelationshipStore(context.catalogDbPath(),result.manifest().buildId(),new com.luciadmcp.knowledge.domain.RelationshipScope("1"),key)) {
            var tools=new ReadTools(source,source,index,graph,null,key,false,"Synthetic member budget specimen");
            // Huge then Mode, with content: the records as fetched under a response budget.
            java.util.function.Function<Integer,List<Map<String,Object>>> fetchBoth=bytes->{
                var r=request("recordIds",List.of(source.canonical("p.Huge").orElseThrow().recordId(),source.canonical("p.Mode").orElseThrow().recordId()),
                    "includeContent",true,"limits",map("responseBytes",bytes));
                var body=tools.uncompacted("get_record",r);
                assertNull(body.get("error"),body.toString());Wire.validate("get_record.response",body);
                return (List<Map<String,Object>>)((Map<?,?>)body.get("data")).get("records");
            };
            // Huge's whole first section, as a roomy budget returns it; a smaller budget may send it in pieces.
            var wholeFirst=((List<?>)fetchBoth.apply(1048576).getFirst().get("sections")).getFirst();
            java.util.function.IntPredicate hugeFits=bytes->{ var first=fetchBoth.apply(bytes).getFirst();
                return "FOUND".equals(first.get("status")) && !((List<?>)first.get("sections")).isEmpty() && ((List<?>)first.get("sections")).getFirst().equals(wholeFirst); };

            // A budget just under the response with the whole list: halved until it fits.
            String bigId=source.canonical("p.Big").orElseThrow().recordId();
            int whole=Wire.bytes(tools.call("get_record",request("recordIds",List.of(bigId),"limits",map("responseBytes",1048576)))).length;
            var small=request("recordIds",List.of(bigId),"limits",map("responseBytes",whole-1));
            var halved=tools.uncompacted("get_record",small);
            assertNull(halved.get("error"),halved.toString());Wire.validate("get_record.response",halved);
            var record=((List<Map<String,Object>>)((Map<?,?>)halved.get("data")).get("records")).getFirst();
            assertEquals("FOUND",record.get("status"));assertEquals(true,record.get("membersTruncated"));
            int listed=((List<?>)record.get("members")).size();
            assertTrue(listed>0 && listed<200,"halved list: "+listed);
            assertTrue(Wire.bytes(tools.call("get_record",small)).length<whole);

            // At the smallest budget that admits Huge's first section, Huge stops before its second and takes the room
            // up to the last byte: not even an empty member list fits, for Huge or for Mode (FOUND, no sections).
            int low=65536,high=1048576;
            assertFalse(hugeFits.test(low),"Huge's whole first section must not fit the smallest budget");
            assertTrue(hugeFits.test(high));
            while(high-low>1) { int mid=(low+high)>>>1; if(hugeFits.test(mid))high=mid; else low=mid; }
            var tight=fetchBoth.apply(high);
            assertEquals(1,((List<?>)tight.get(0).get("sections")).size());assertNotNull(tight.get(0).get("sectionContinuation"));
            assertFalse(tight.get(0).containsKey("members"),"no room left for Huge's own list either");
            var mode=tight.get(1);
            assertEquals("FOUND",mode.get("status"),mode.toString());assertEquals(List.of(),mode.get("sections"));
            assertFalse(mode.containsKey("members"),mode.keySet().toString());assertFalse(mode.containsKey("membersTruncated"));
            var roomy=fetchBoth.apply(high+16384).get(1);
            assertTrue(roomy.containsKey("members"),roomy.keySet().toString());
        }
    }
}
