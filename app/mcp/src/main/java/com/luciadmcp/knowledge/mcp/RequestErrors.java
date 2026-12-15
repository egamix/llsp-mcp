package com.luciadmcp.knowledge.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.networknt.schema.Error;
import java.util.*;

/**
 * Turns schema validator errors into plain sentences that name the request field and the value sent, and the limit or
 * the allowed values where there are any. Never contains a class name, stack trace or file path.
 */
final class RequestErrors {
    private RequestErrors() {}
    /** At most this many errors are described. */
    static final int MAX_SENTENCES = 3;
    private static final int MAX_VALUE_CHARS = 80;

    /** A request refused with a message written for the agent. */
    static final class Refusal extends IllegalArgumentException {
        Refusal(String message) { super(message); }
    }

    /** @param tool the tool whose request schema was used, for the field list of an unknown field; null for other schemas */
    static String describe(String tool, List<Error> errors) {
        var sentences = new LinkedHashSet<String>();
        for (Error e : errors) {
            sentences.add(sentence(tool, e));
            if (sentences.size() >= MAX_SENTENCES) break;
        }
        return String.join(" ", sentences);
    }

    private static String sentence(String tool, Error e) {
        String field = field(e);
        JsonNode value = node(e.getInstanceNode()), schema = node(e.getSchemaNode());
        String keyword = e.getKeyword() == null ? "" : e.getKeyword();
        switch (keyword) {
            case "maxItems":
                return field + ": " + count(value.size(), "item") + ", at most " + number(schema.asInt()) + " " + (schema.asInt() == 1 ? "is" : "are") + " allowed. Split the request.";
            case "minItems":
                return field + ": at least " + count(schema.asInt(), "item") + " " + (schema.asInt() == 1 ? "is" : "are") + " required.";
            case "maximum":
                return field + ": " + shown(value) + " is over the maximum of " + schema.asText() + ".";
            case "minimum":
                return field + ": " + shown(value) + " is under the minimum of " + schema.asText() + ".";
            case "enum":
                return field + ": " + shown(value) + " is not allowed. Allowed: " + join(schema) + ".";
            case "const":
                return field + ": " + shown(value) + " is not allowed. Allowed: " + shown(schema) + ".";
            case "minLength":
                return schema.asInt() <= 1 ? field + ": must not be empty." : field + ": at least " + count(schema.asInt(), "character") + " " + (schema.asInt() == 1 ? "is" : "are") + " required.";
            case "maxLength":
                return field + ": " + count(value.asText("").length(), "character") + ", at most " + number(schema.asInt()) + " " + (schema.asInt() == 1 ? "is" : "are") + " allowed.";
            case "additionalProperties": case "unevaluatedProperties": {
                String property = e.getProperty() != null ? e.getProperty() : last(field);
                boolean root = field.equals("request");
                String fields = fieldNames(tool, root ? "" : field);
                return property + " is not a field of " + (root ? tool != null ? tool : "this request" : field) + "."
                    + (fields.isEmpty() ? "" : " Fields: " + fields + ".");
            }
            case "required":
                return (e.getProperty() != null ? e.getProperty() : field) + " is required.";
            case "type":
                return field + ": expected " + (schema.isArray() ? join(schema) : schema.asText()) + ", got " + typeOf(value) + " " + shown(value) + ".";
            default:
                return field + ": " + safe(e.getMessage());
        }
    }

    /** The validator reads JSON with its own Jackson; the rest of the server uses another. */
    private static JsonNode node(tools.jackson.databind.JsonNode n) {
        try { return n == null ? com.fasterxml.jackson.databind.node.MissingNode.getInstance() : Wire.JSON.readTree(n.toString()); }
        catch (java.io.IOException ex) { return com.fasterxml.jackson.databind.node.MissingNode.getInstance(); }
    }

    /** The field path in the form a request uses: {@code limits.work}, {@code recordIds[2]}. The validator gives a JSON pointer. */
    private static String field(Error e) {
        String pointer = e.getInstanceLocation() == null ? "" : e.getInstanceLocation().toString();
        if (pointer.startsWith("$")) pointer = pointer.substring(1).replace('.', '/');
        var out = new StringBuilder();
        for (String part : pointer.split("/")) {
            if (part.isEmpty()) continue;
            if (part.matches("\\d+")) out.append('[').append(part).append(']');
            else out.append(out.length() == 0 ? "" : ".").append(part);
        }
        return out.length() == 0 ? "request" : out.toString();
    }
    private static String last(String path) { return path.substring(path.lastIndexOf('.') + 1); }

    /** The field names the request schema allows at a path ({@code ""} is the request itself); empty when unknown. */
    private static String fieldNames(String tool, String path) {
        if (tool == null) return "";
        JsonNode root = Wire.schema(tool + ".request"), schema = root;
        for (String part : path.split("\\.")) {
            if (part.isEmpty()) continue;
            schema = resolve(root, schema).path("properties").path(part);
        }
        var names = new ArrayList<String>();
        resolve(root, schema).path("properties").fieldNames().forEachRemaining(names::add);
        return String.join(", ", names);
    }
    /** A schema's own definition: its "$ref" (read as "#/$defs/name" within the same schema) followed. */
    private static JsonNode resolve(JsonNode root, JsonNode schema) {
        return schema.has("$ref") ? root.at(schema.get("$ref").asText().substring(schema.get("$ref").asText().indexOf('#') + 1)) : schema;
    }
    private static String join(JsonNode list) {
        if (!list.isArray()) return list.asText();
        var parts = new ArrayList<String>();
        list.forEach(n -> parts.add(n.isTextual() ? n.asText() : n.toString()));
        return String.join(", ", parts);
    }
    private static String typeOf(JsonNode value) {
        return value.isTextual() ? "a string" : value.isNumber() ? "a number" : value.isBoolean() ? "a boolean" : value.isArray() ? "a list" : value.isObject() ? "an object" : "null";
    }
    private static String count(int n, String noun) { return number(n) + " " + noun + (n == 1 ? "" : "s"); }
    static String number(long n) { return String.format(Locale.ROOT, "%,d", n); }
    /** A value as sent, cut when long; strings are quoted. */
    static String shown(JsonNode value) {
        if (value == null || value.isMissingNode()) return "(none)";
        return value.isTextual() ? quote(value.asText()) : cut(value.toString());
    }
    static String quote(String text) { return "\"" + cut(text) + "\""; }
    private static String cut(String text) { return text.length() <= MAX_VALUE_CHARS ? text : text.substring(0, MAX_VALUE_CHARS) + "…"; }
    /** A validator message without anything that looks like a class name or a path. */
    private static String safe(String message) {
        String m = message == null ? "is not valid." : message.replaceAll("^\\$\\.?[\\w.\\[\\]]*:\\s*", "");
        return m.endsWith(".") ? m : m + ".";
    }
}
