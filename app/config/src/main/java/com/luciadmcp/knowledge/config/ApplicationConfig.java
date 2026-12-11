package com.luciadmcp.knowledge.config;

import java.nio.file.*;
import java.io.*;
import java.util.*;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * The sole serve-time operator configuration. Unknown keys fail closed. {@code rerankDevice} is {@code cpu} (default) or
 * {@code gpu}: where the cross-encoder runs. {@code bindAddress} is the IP address the HTTP endpoint listens on
 * (default {@code 127.0.0.1}); a container sets {@code 0.0.0.0} so a published port reaches it.
 */
public record ApplicationConfig(Path indexRoot,String sourceDefault,int port,boolean stdio,Optional<Path> embeddingModel,boolean lexicalFallback,Optional<Path> rerankModel,int rerankMaxTokens,String rerankDevice,String bindAddress) {
    /** IP literals only, so no name lookup happens at startup. */
    private static final String IP_LITERAL="(25[0-5]|2[0-4]\\d|1?\\d?\\d)(\\.(25[0-5]|2[0-4]\\d|1?\\d?\\d)){3}|::|::1";
    public static final Set<String> RERANK_DEVICES=Set.of("cpu","gpu");
    public ApplicationConfig(Path indexRoot,String sourceDefault,int port,boolean stdio) { this(indexRoot,sourceDefault,port,stdio,Optional.empty(),false); }
    public ApplicationConfig(Path indexRoot,String sourceDefault,int port,boolean stdio,Optional<Path> embeddingModel,boolean lexicalFallback) {
        this(indexRoot,sourceDefault,port,stdio,embeddingModel,lexicalFallback,Optional.empty());
    }
    public ApplicationConfig(Path indexRoot,String sourceDefault,int port,boolean stdio,Optional<Path> embeddingModel,boolean lexicalFallback,Optional<Path> rerankModel) {
        this(indexRoot,sourceDefault,port,stdio,embeddingModel,lexicalFallback,rerankModel,512);
    }
    public ApplicationConfig(Path indexRoot,String sourceDefault,int port,boolean stdio,Optional<Path> embeddingModel,boolean lexicalFallback,Optional<Path> rerankModel,int rerankMaxTokens) {
        this(indexRoot,sourceDefault,port,stdio,embeddingModel,lexicalFallback,rerankModel,rerankMaxTokens,"cpu");
    }
    public ApplicationConfig(Path indexRoot,String sourceDefault,int port,boolean stdio,Optional<Path> embeddingModel,boolean lexicalFallback,Optional<Path> rerankModel,int rerankMaxTokens,String rerankDevice) {
        this(indexRoot,sourceDefault,port,stdio,embeddingModel,lexicalFallback,rerankModel,rerankMaxTokens,rerankDevice,"127.0.0.1");
    }
    public ApplicationConfig {
        Objects.requireNonNull(indexRoot);
        if(sourceDefault==null || !sourceDefault.matches("[A-Za-z0-9][A-Za-z0-9._+-]{0,127}") || port<1 || port>65535 || rerankMaxTokens<128 || rerankMaxTokens>512
            || !RERANK_DEVICES.contains(rerankDevice) || bindAddress==null || !bindAddress.matches(IP_LITERAL))
            throw new IllegalArgumentException("INVALID_CONFIGURATION");
        indexRoot=indexRoot.toAbsolutePath().normalize();
        embeddingModel=embeddingModel.map(p->p.toAbsolutePath().normalize());
        rerankModel=rerankModel.map(p->p.toAbsolutePath().normalize());
    }
    public static ApplicationConfig load(Path path) {
        var options=new LoaderOptions();options.setAllowDuplicateKeys(false);options.setMaxAliasesForCollections(0);
        options.setNestingDepthLimit(8);options.setCodePointLimit(65536);
        try(var input=Files.newInputStream(path)) {
            byte[] bytes=input.readNBytes(65537);if(bytes.length>65536)throw new IllegalArgumentException();
            Object value=new Yaml(new SafeConstructor(options)).load(new ByteArrayInputStream(bytes));
            if(!(value instanceof Map<?,?> m) || !Set.of("indexRoot","sourceDefault","port","stdio","embeddingModel","lexicalFallback","rerankModel","rerankMaxTokens","rerankDevice","bindAddress").containsAll(m.keySet())
                || !(m.get("indexRoot") instanceof String root) || !(m.get("sourceDefault") instanceof String source))throw new IllegalArgumentException();
            Object p=m.containsKey("port")?m.get("port"):8766;
            Object s=m.containsKey("stdio")?m.get("stdio"):false;
            Object f=m.containsKey("lexicalFallback")?m.get("lexicalFallback"):false;
            Object t=m.containsKey("rerankMaxTokens")?m.get("rerankMaxTokens"):256;
            Object d=m.containsKey("rerankDevice")?m.get("rerankDevice"):"cpu";
            Object b=m.containsKey("bindAddress")?m.get("bindAddress"):"127.0.0.1";
            if(!(p instanceof Integer port) || !(s instanceof Boolean stdio) || !(f instanceof Boolean fallback) || !(t instanceof Integer tokens) || !(d instanceof String device) || !(b instanceof String bind)
                || m.containsKey("embeddingModel") && !(m.get("embeddingModel") instanceof String)
                || m.containsKey("rerankModel") && !(m.get("rerankModel") instanceof String))throw new IllegalArgumentException();
            Path base=path.toAbsolutePath().getParent();
            return new ApplicationConfig(base.resolve(root),source,port,stdio,Optional.ofNullable((String)m.get("embeddingModel")).map(base::resolve),fallback,
                    Optional.ofNullable((String)m.get("rerankModel")).map(base::resolve),tokens,device,bind);
        } catch(Exception e) { throw new IllegalArgumentException("INVALID_CONFIGURATION: application.yaml is invalid or unavailable"); }
    }
}
