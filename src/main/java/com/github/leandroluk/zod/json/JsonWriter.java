package com.github.leandroluk.zod.json;

import java.lang.reflect.Array;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Zero-dependency RFC 8259 JSON serializer supporting compact and deterministic sorted output.
 */
// @spec REQ-PIPE-008
public final class JsonWriter {
    private JsonWriter() {}

    public static String stringify(Object value) {
        StringBuilder sb = new StringBuilder(64);
        writeValue(sb, value, false, false, 0);
        return sb.toString();
    }

    public static String stringifySorted(Object value) {
        StringBuilder sb = new StringBuilder(64);
        writeValue(sb, value, true, false, 0);
        return sb.toString();
    }

    public static String prettySorted(Object value) {
        StringBuilder sb = new StringBuilder(128);
        writeValue(sb, value, true, true, 0);
        return sb.toString();
    }

    private static void writeValue(StringBuilder sb, Object value, boolean sortKeys, boolean pretty, int indent) {
        if (value == null) {
            sb.append("null");
            return;
        }
        if (value instanceof Boolean b) {
            sb.append(b ? "true" : "false");
            return;
        }
        if (value instanceof JsonNumber jn) {
            sb.append(jn.raw());
            return;
        }
        if (value instanceof Byte || value instanceof Short || value instanceof Integer
                || value instanceof Long || value instanceof BigInteger) {
            sb.append(value.toString());
            return;
        }
        if (value instanceof Float f) {
            if (Float.isNaN(f) || Float.isInfinite(f)) {
                throw new IllegalArgumentException("Cannot serialize non-finite float to JSON: " + f);
            }
            sb.append(formatDouble(f.doubleValue()));
            return;
        }
        if (value instanceof Double d) {
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                throw new IllegalArgumentException("Cannot serialize non-finite double to JSON: " + d);
            }
            sb.append(formatDouble(d));
            return;
        }
        if (value instanceof BigDecimal bd) {
            sb.append(bd.toString());
            return;
        }
        if (value instanceof CharSequence cs) {
            writeString(sb, cs.toString());
            return;
        }
        if (value instanceof Enum<?> e) {
            writeString(sb, e.name());
            return;
        }
        if (value instanceof Map<?, ?> map) {
            writeMap(sb, map, sortKeys, pretty, indent);
            return;
        }
        if (value instanceof Collection<?> col) {
            writeCollection(sb, col, sortKeys, pretty, indent);
            return;
        }
        if (value.getClass().isArray()) {
            int len = Array.getLength(value);
            List<Object> list = new ArrayList<>(len);
            for (int i = 0; i < len; i++) {
                list.add(Array.get(value, i));
            }
            writeCollection(sb, list, sortKeys, pretty, indent);
            return;
        }
        writeString(sb, Objects.toString(value));
    }

    private static String formatDouble(double d) {
        if (d == Math.rint(d) && !Double.isInfinite(d) && Math.abs(d) < 9e15) {
            return Long.toString((long) d);
        }
        return Double.toString(d);
    }

    private static void writeMap(
            StringBuilder sb,
            Map<?, ?> map,
            boolean sortKeys,
            boolean pretty,
            int indent
    ) {
        if (map.isEmpty()) {
            sb.append("{}");
            return;
        }
        List<String> keys = new ArrayList<>(map.size());
        Map<String, Object> strMap = new java.util.LinkedHashMap<>(map.size());
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            String k = Objects.toString(entry.getKey(), "null");
            keys.add(k);
            strMap.put(k, entry.getValue());
        }
        if (sortKeys) {
            Collections.sort(keys);
        }

        sb.append('{');
        for (int i = 0; i < keys.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            if (pretty) {
                sb.append('\n');
                appendIndent(sb, indent + 2);
            }
            String key = keys.get(i);
            writeString(sb, key);
            sb.append(pretty ? ": " : ":");
            writeValue(sb, strMap.get(key), sortKeys, pretty, indent + 2);
        }
        if (pretty) {
            sb.append('\n');
            appendIndent(sb, indent);
        }
        sb.append('}');
    }

    private static void writeCollection(
            StringBuilder sb,
            Collection<?> col,
            boolean sortKeys,
            boolean pretty,
            int indent
    ) {
        if (col.isEmpty()) {
            sb.append("[]");
            return;
        }
        sb.append('[');
        int i = 0;
        for (Object item : col) {
            if (i > 0) {
                sb.append(',');
            }
            if (pretty) {
                sb.append('\n');
                appendIndent(sb, indent + 2);
            }
            writeValue(sb, item, sortKeys, pretty, indent + 2);
            i++;
        }
        if (pretty) {
            sb.append('\n');
            appendIndent(sb, indent);
        }
        sb.append(']');
    }

    private static void appendIndent(StringBuilder sb, int spaces) {
        for (int i = 0; i < spaces; i++) {
            sb.append(' ');
        }
    }

    private static void writeString(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }
}
