package dev.forgelight.registry.internal;

import com.fasterxml.jackson.core.JsonLocation;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;

/**
 * A YAML node that carries its source {@link JsonLocation}. Built by walking the
 * {@link JsonParser} token stream so every mapping entry, sequence element, and
 * scalar remembers the line/column it came from — the basis for the registry's
 * precise, location-aware validation errors.
 *
 * <p>Internal to the {@code registry} package; not part of the public model.
 *
 * @param value    {@link Map}&lt;String,LocatedNode&gt;, {@link List}&lt;LocatedNode&gt;,
 *                 a scalar ({@link String}/{@link Number}/{@link Boolean}), or {@code null}
 * @param location the 1-based source location of this node's first token
 */
public record LocatedNode(Object value, JsonLocation location) {

    @SuppressWarnings("unchecked")
    public Map<String, LocatedNode> asObject() {
        return isObject() ? (Map<String, LocatedNode>) value : null;
    }

    @SuppressWarnings("unchecked")
    public List<LocatedNode> asArray() {
        return isArray() ? (List<LocatedNode>) value : null;
    }

    public boolean isObject() {
        return value instanceof Map;
    }

    public boolean isArray() {
        return value instanceof List;
    }

    public boolean isNull() {
        return value == null;
    }

    public boolean isScalar() {
        return value != null && !(value instanceof Map) && !(value instanceof List);
    }

    public boolean isNumber() {
        return value instanceof Number;
    }

    public boolean isIntegral() {
        return value instanceof Integer || value instanceof Long;
    }

    public String asText() {
        return value == null ? null : String.valueOf(value);
    }

    public int asInt() {
        return ((Number) value).intValue();
    }

    public double asDouble() {
        return ((Number) value).doubleValue();
    }

    /** The named child of an object node, or {@code null} if absent or not an object. */
    public LocatedNode get(String field) {
        Map<String, LocatedNode> obj = asObject();
        return obj == null ? null : obj.get(field);
    }

    public int line() {
        return location != null ? location.getLineNr() : -1;
    }

    public int column() {
        return location != null ? location.getColumnNr() : -1;
    }

    /** Parses the YAML token stream from {@code parser} into a located tree. */
    public static LocatedNode parse(JsonParser parser) throws IOException {
        JsonToken token = parser.nextToken();
        if (token == null) {
            return new LocatedNode(null, parser.getTokenLocation());
        }
        return read(parser, token);
    }

    private static LocatedNode read(JsonParser parser, JsonToken token) throws IOException {
        JsonLocation loc = parser.getTokenLocation();
        return switch (token) {
            case START_OBJECT -> readObject(parser, loc);
            case START_ARRAY -> readArray(parser, loc);
            case VALUE_STRING -> new LocatedNode(parser.getText(), loc);
            case VALUE_NUMBER_INT -> new LocatedNode(numberInt(parser), loc);
            case VALUE_NUMBER_FLOAT -> new LocatedNode(parser.getDoubleValue(), loc);
            case VALUE_TRUE -> new LocatedNode(Boolean.TRUE, loc);
            case VALUE_FALSE -> new LocatedNode(Boolean.FALSE, loc);
            case VALUE_NULL -> new LocatedNode(null, loc);
            default -> new LocatedNode(parser.getText(), loc);
        };
    }

    private static Number numberInt(JsonParser parser) throws IOException {
        long v = parser.getLongValue();
        return (v >= Integer.MIN_VALUE && v <= Integer.MAX_VALUE) ? (int) v : v;
    }

    private static LocatedNode readObject(JsonParser parser, JsonLocation loc) throws IOException {
        Map<String, LocatedNode> map = new LinkedHashMap<>();
        JsonToken token;
        while ((token = parser.nextToken()) != JsonToken.END_OBJECT && token != null) {
            String name = parser.currentName();
            JsonToken valueToken = parser.nextToken();
            map.put(name, read(parser, valueToken));
        }
        return new LocatedNode(map, loc);
    }

    private static LocatedNode readArray(JsonParser parser, JsonLocation loc) throws IOException {
        List<LocatedNode> list = new ArrayList<>();
        JsonToken token;
        while ((token = parser.nextToken()) != JsonToken.END_ARRAY && token != null) {
            list.add(read(parser, token));
        }
        return new LocatedNode(list, loc);
    }
}
