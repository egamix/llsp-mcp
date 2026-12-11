package com.luciadmcp.knowledge.config;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
class ApplicationConfigTest {
 @TempDir Path temp;
 @Test void safeStrictBoundedConfiguration() throws Exception {
  Path yaml=temp.resolve("application.yaml");Files.writeString(yaml,"indexRoot: index\nsourceDefault: synthetic\n");
  var config=ApplicationConfig.load(yaml);assertEquals(8766,config.port());assertEquals(temp.resolve("index"),config.indexRoot());assertFalse(config.stdio());
  assertTrue(config.embeddingModel().isEmpty());assertFalse(config.lexicalFallback());
  Files.writeString(yaml,"indexRoot: index\nsourceDefault: synthetic\nembeddingModel: model\nlexicalFallback: true\n");
  var vectors=ApplicationConfig.load(yaml);assertEquals(temp.resolve("model"),vectors.embeddingModel().orElseThrow());assertTrue(vectors.lexicalFallback());
  assertTrue(vectors.rerankModel().isEmpty());
  Files.writeString(yaml,"indexRoot: index\nsourceDefault: synthetic\nembeddingModel: model\nrerankModel: ../rerank\n");
  assertEquals(temp.getParent().resolve("rerank"),ApplicationConfig.load(yaml).rerankModel().orElseThrow());
  assertEquals(256,ApplicationConfig.load(yaml).rerankMaxTokens());
  assertEquals("cpu",ApplicationConfig.load(yaml).rerankDevice());
  assertEquals("127.0.0.1",ApplicationConfig.load(yaml).bindAddress());
  for(String address:new String[]{"0.0.0.0","127.0.0.1","10.1.2.3","::"}) {
   Files.writeString(yaml,"indexRoot: index\nsourceDefault: synthetic\nbindAddress: \""+address+"\"\n");
   assertEquals(address,ApplicationConfig.load(yaml).bindAddress());
  }
  for(String device:new String[]{"cpu","gpu"}) {
   Files.writeString(yaml,"indexRoot: index\nsourceDefault: synthetic\nrerankModel: r\nrerankDevice: "+device+"\n");
   assertEquals(device,ApplicationConfig.load(yaml).rerankDevice());
  }
  for(int tokens:new int[]{128,256,512}) {
   Files.writeString(yaml,"indexRoot: index\nsourceDefault: synthetic\nrerankModel: r\nrerankMaxTokens: "+tokens+"\n");
   assertEquals(tokens,ApplicationConfig.load(yaml).rerankMaxTokens());
  }
  for(String invalid:new String[]{"!!java.lang.ProcessBuilder {}","indexRoot: x\nindexRoot: y\nsourceDefault: a","indexRoot: x\nsourceDefault: a\nport: bad","indexRoot: x\nsourceDefault: a\nembeddingModel: 1","indexRoot: x\nsourceDefault: a\nrerankModel: 1","indexRoot: x\nsourceDefault: a\nrerankModel: [a]","indexRoot: x\nsourceDefault: a\nrerankMaxTokens: 127","indexRoot: x\nsourceDefault: a\nrerankMaxTokens: 513","indexRoot: x\nsourceDefault: a\nrerankMaxTokens: many","indexRoot: x\nsourceDefault: a\nrerankMaxTokens: 256.5","indexRoot: x\nsourceDefault: a\nlexicalFallback: maybe","indexRoot: x\nsourceDefault: a\nrerankDevice: cuda","indexRoot: x\nsourceDefault: a\nbindAddress: localhost","indexRoot: x\nsourceDefault: a\nbindAddress: 256.0.0.1","indexRoot: x\nsourceDefault: a\nbindAddress: 1.2.3","indexRoot: x\nsourceDefault: a\nbindAddress: 8080","indexRoot: x\nsourceDefault: a\nrerankDevice: GPU","indexRoot: x\nsourceDefault: a\nrerankDevice: true","indexRoot: x\nsourceDefault: a\nunknown: x","[bad]"}) {
   Files.writeString(yaml,invalid);assertThrows(IllegalArgumentException.class,()->ApplicationConfig.load(yaml));
  }
 }
}
