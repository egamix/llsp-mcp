import com.luciadmcp.knowledge.cli.BundleRepository;
import com.luciadmcp.knowledge.config.ApplicationConfig;
import com.luciadmcp.knowledge.mcp.*;
import io.modelcontextprotocol.client.*;
import io.modelcontextprotocol.client.transport.*;
import io.modelcontextprotocol.spec.McpSchema;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.sql.*;
import java.security.MessageDigest;
import static com.luciadmcp.knowledge.mcp.Wire.map;

/** Isolated real-index replay; never activates, publishes, ingests, or writes the catalog. */
public class RequestReliabilityReplay {
 static final String SDK="2024.0";
 static final List<Object> records=new ArrayList<>();
 static Map<String,String> inventory(Path root) throws Exception {
  var result=new TreeMap<String,String>();
  try(var paths=Files.walk(root)) {
   for(Path path:paths.filter(Files::isRegularFile).sorted().toList()) {
    var digest=MessageDigest.getInstance("SHA-256");
    try(var in=Files.newInputStream(path)) { byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1)digest.update(buffer,0,n); }
    result.put(root.relativize(path).toString(),HexFormat.of().formatHex(digest.digest()));
   }
  }
  return result;
 }
 static Map<String,Object> call(McpSyncClient client,String probe,String tool,Map<String,Object> q) {
  long start=System.nanoTime();
  var response=client.callTool(new McpSchema.CallToolRequest(tool,q));
  Map<String,Object> result=Wire.JSON.convertValue(response.structuredContent(),Map.class);
  Wire.validate(tool+".response",result);
  return map("probe",probe,"elapsedMs",(System.nanoTime()-start)/1_000_000.0,"request",q,"response",result);
 }
 static void required(boolean condition,String message) { if(!condition)throw new AssertionError(message); }
 static void complete(Map<String,Object> record,int count) {
  var response=Wire.JSON.valueToTree(record.get("response"));
  required(response.path("error").isNull(),"Unexpected error: "+response.path("error"));
  required(!response.path("truncated").asBoolean(),"Incomplete batch");
  required(response.path("data").path("verdicts").size()==count,"Missing batch verdict");
  for(var verdict:response.path("data").path("verdicts"))required(verdict.path("proof").asText().equals("EXACT"),"Unexpected proof: "+verdict);
 }
 public static void main(String[] args) throws Exception {
  Path root=Path.of(args[0]),baseline=Path.of(args[1]),output=Path.of(args[2]);
  String phase=args[3];boolean candidate=phase.equals("candidate");
  var baselineJson=Wire.JSON.readTree(Files.readAllBytes(baseline));String build=baselineJson.path("buildId").asText();
  List<String> symbols=Wire.JSON.convertValue(baselineJson.path("batchSymbols"),List.class);
  Path bundle=root.resolve(SDK).resolve(build);var before=inventory(bundle);
  long start=System.nanoTime();
  var repository=new BundleRepository(new ApplicationConfig(root,SDK,18766,false));
  try(var handle=repository.validate(SDK,build);var endpoint=new McpEndpoint(18766,false,(name,q)->handle.tools.call(name,q))) {
   endpoint.start();double startup=(System.nanoTime()-start)/1_000_000.0;
   var runtime=Runtime.getRuntime();long startupHeap=runtime.totalMemory()-runtime.freeMemory();
   try(var client=McpClient.sync(HttpClientStreamableHttpTransport.builder("http://127.0.0.1:18766").endpoint("/mcp").build()).requestTimeout(Duration.ofSeconds(15)).build()) {
    client.initialize();
    var search=map("contractVersion","read-tools/2","sourceSdkVersion",SDK,"query","create selectable Lightspeed shape layer model polygon outline fill style","pageSize",15);
    for(int run=0;run<2;run++) {
     var result=call(client,run==0?"broad-search-cold":"broad-search-warm","search_knowledge",search);records.add(result);
     if(candidate) {
      var response=Wire.JSON.valueToTree(result.get("response"));required(response.path("error").isNull(),"Search error");
      required(response.path("data").path("hits").size()>0,"No search hits");
      for(var hit:response.path("data").path("hits"))for(var citation:hit.path("citations")) {
       required(citation.path("sdkVersion").asText().equals(SDK),"Citation SDK mismatch");
       required(citation.path("buildId").asText().equals(build),"Citation build mismatch");
       required(!citation.path("locator").path("relativePath").asText().isEmpty(),"Missing locator");
      }
     }
    }
    for(int run=0;run<2;run++) {
     var result=call(client,"21-symbol-batch-"+run,"check_symbols",map("contractVersion","read-tools/2","symbols",symbols));records.add(result);
     if(candidate)complete(result,21);
    }
    var known=new ArrayList<String>();
    try(var db=DriverManager.getConnection("jdbc:sqlite:"+bundle.resolve("catalog.sqlite").toUri()+"?mode=ro");var stmt=db.createStatement();var rows=stmt.executeQuery("SELECT canonical_key FROM records WHERE sdk_version='2024.0' AND canonical_key=type_fqn ORDER BY record_id LIMIT 50")) {
     while(rows.next())known.add(rows.getString(1));
    }
    required(known.size()==50,"Need 50 known types");
    var fifty=call(client,"50-known-types","check_symbols",map("contractVersion","read-tools/2","symbols",known));records.add(fifty);if(candidate)complete(fifty,50);
    for(int run=0;run<3;run++) {
     try(var executor=Executors.newVirtualThreadPerTaskExecutor()) {
      var gate=new CountDownLatch(1);var futures=new ArrayList<Future<Map<String,Object>>>();
      for(String name:List.of("ILcdModel","ILspLayer","TLspShapeLayerBuilder","TLspLineStyle","TLspFillStyle","TLspPaintState"))
       futures.add(executor.submit(()-> { gate.await();return call(client,"six-call-burst","resolve_symbol",map("contractVersion","read-tools/2","symbol",name)); }));
      gate.countDown();
      for(var future:futures) {
       var result=future.get(15,TimeUnit.SECONDS);records.add(result);
       if(candidate)required(Wire.JSON.valueToTree(result.get("response")).path("proof").asText().equals("EXACT"),"Burst did not resolve exactly");
      }
     }
    }
    for(var limits:List.of(map("work",1),map("executionMillis",1))) {
     var limited=call(client,"explicit-budget","check_symbols",map("contractVersion","read-tools/2","symbols",symbols,"limits",limits));records.add(limited);
     var response=Wire.JSON.valueToTree(limited.get("response"));
     required(response.path("data").path("verdicts").size()==21,"Explicit budget lost verdicts");
     required(response.path("proof").asText().equals("INCOMPLETE_EVIDENCE"),"Explicit exhausted batch falsely complete");
    }
    records.add(call(client,"explicit-search-budget","search_knowledge",map("contractVersion","read-tools/2","query",search.get("query"),"limits",map("executionMillis",1))));
    var after=inventory(bundle);required(before.equals(after),"Published bundle changed");
    var report=map("phase",phase,"sdkVersion",SDK,"buildId",build,"startupMs",startup,"startupUsedHeapBytes",startupHeap,
      "endUsedHeapBytes",runtime.totalMemory()-runtime.freeMemory(),"bundleBytesUnchanged",true,"assetSha256",before,"records",records);
    Files.write(output,Wire.bytes(report));System.out.println("REPLAY_OK "+phase+" startupMs="+startup+" heap="+startupHeap+" records="+records.size());
   }
  }
 }
}
