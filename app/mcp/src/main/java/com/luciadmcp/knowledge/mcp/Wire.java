package com.luciadmcp.knowledge.mcp;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.core.JsonFactory;
import com.networknt.schema.*;
import java.util.*;
import java.io.*;

/** Canonical packaged schemas are used for both validation and SDK tool declarations. */
public final class Wire {
    private Wire() {}
    public static final ObjectMapper JSON=new ObjectMapper(JsonFactory.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build()).enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    // Builds without vectors keep their manifest bytes: the embedding entry is omitted, not null.
    static { JSON.configOverride(com.luciadmcp.knowledge.domain.EmbeddingFingerprint.class).setIncludeAsProperty(
            com.fasterxml.jackson.annotation.JsonInclude.Value.construct(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL,null));
        // Likewise builds without picture vectors (Story 4.7).
        JSON.configOverride(com.luciadmcp.knowledge.domain.EmbeddingFingerprint.Pictures.class).setIncludeAsProperty(
            com.fasterxml.jackson.annotation.JsonInclude.Value.construct(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL,null)); }
    private static final Map<String,Schema> VALIDATORS=new java.util.concurrent.ConcurrentHashMap<>();
    public static LinkedHashMap<String,Object> map(Object... pairs) {
        var result=new LinkedHashMap<String,Object>();for(int i=0;i<pairs.length;i+=2)result.put((String)pairs[i],pairs[i+1]);return result;
    }
    public static byte[] bytes(Object value) {
        try { return JSON.writeValueAsBytes(value); }catch(IOException e) { throw new IllegalStateException("SERIALIZATION_FAILED"); }
    }
    public static JsonNode parse(byte[] bytes) { return parse(bytes,8388608); }
    /** Operator metadata (ingestion reports of full SDKs list tens of thousands of warnings) may exceed request size. */
    public static JsonNode parse(byte[] bytes,int max) {
        if(bytes.length>max)throw new RequestErrors.Refusal("The input is "+RequestErrors.number(bytes.length)+" bytes; at most "+RequestErrors.number(max)+" are allowed.");
        try { return JSON.readTree(bytes); }catch(IOException e) { throw new RequestErrors.Refusal("The input is not valid JSON, or repeats a field name."); }
    }
    public static final int MAX_REPORT_BYTES=64*1024*1024;
    private static JsonNode load(String name) {
        try(var in=Wire.class.getResourceAsStream("/contracts/"+name+".schema.json")) {
            if(in==null)throw new IllegalStateException("MISSING_CONTRACT");return JSON.readTree(in);
        } catch(IOException e) { throw new IllegalStateException("MISSING_CONTRACT"); }
    }
    public static ObjectNode schema(String name) {
        ObjectNode node=(ObjectNode)load(name);node.remove("$id");
        node.set("$defs",load("common").get("$defs"));rewrite(node);return node;
    }
    private static void rewrite(JsonNode node) {
        if(node.isObject()) {
            var o=(ObjectNode)node;
            if(o.has("$ref"))o.put("$ref",o.get("$ref").asText().replace("common.schema.json#","#"));
            o.elements().forEachRemaining(Wire::rewrite);
        } else if(node.isArray())node.elements().forEachRemaining(Wire::rewrite);
    }
    public static Map<String,Object> schemaMap(String name) { return JSON.convertValue(schema(name),Map.class); }
    /**
     * The response schema a client is given: the full schema without its required and dependentRequired lists, because read-tools/5 leaves
     * out fields with repeated or default values. Lists inside an "if" stay, so each condition keeps its meaning.
     * The server still checks every response against the full schema before compacting it.
     */
    public static Map<String,Object> advertisedSchemaMap(String name) {
        var node=schema(name);optional(node);return JSON.convertValue(node,Map.class);
    }
    /** A hash that read-tools/5 may give by its first 16 characters. */
    private static final String HASH="^[0-9a-f]{64}$",SHORT_OR_FULL_HASH="^[0-9a-f]{16}(?:[0-9a-f]{48})?$";
    private static void optional(JsonNode node) {
        if(node.isObject()) {
            var o=(ObjectNode)node;o.remove("required");o.remove("dependentRequired");
            // read-tools/5 gives four keys shorter names; the schema allows both names, the old for the other versions.
            if(o.path("properties") instanceof ObjectNode properties)
                CompactResponse.RENAMES.forEach((old,renamed)->{ if(properties.has(old) && !properties.has(renamed))properties.set(renamed,properties.get(old).deepCopy()); });
            if(o.path("pattern").asText().equals(HASH))o.put("pattern",SHORT_OR_FULL_HASH);
            o.properties().forEach(e->{ if(!e.getKey().equals("if"))optional(e.getValue()); });
        } else if(node.isArray())node.elements().forEachRemaining(Wire::optional);
    }
    /** Checks a response against the schema clients are given ({@link #advertisedSchemaMap}). */
    public static void validateAdvertised(String name,Object value) {
        var validator=VALIDATORS.computeIfAbsent(name+"#advertised",n->SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
            .getSchema(JSON.valueToTree(advertisedSchemaMap(name)).toString(),InputFormat.JSON));
        var errors=validator.validate(new String(bytes(value),java.nio.charset.StandardCharsets.UTF_8),InputFormat.JSON);
        if(!errors.isEmpty())throw new IllegalArgumentException("INVALID_RESPONSE: "+errors.stream().limit(5).toList());
    }
    public static void validate(String name,Object value) {
        var validator=VALIDATORS.computeIfAbsent(name,n->SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(schema(n).toString(),InputFormat.JSON));
        var errors=validator.validate(new String(bytes(value),java.nio.charset.StandardCharsets.UTF_8),InputFormat.JSON);
        if(!errors.isEmpty())throw new RequestErrors.Refusal(RequestErrors.describe(name.endsWith(".request")?name.substring(0,name.length()-".request".length()):null,errors));
    }
}
