package io.github.leandroluk.zod.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leandroluk.zod.ZodCancelledException;
import io.github.leandroluk.zod.ZodJsonException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class CovCoreJsonDecoderTest {

    /** Reader returning one char per read call. */
    private static final class OneCharReader extends Reader {
        private final String s;
        private int pos;

        OneCharReader(String s) {
            this.s = s;
        }

        @Override
        public int read(char[] cbuf, int off, int len) {
            if (pos >= s.length()) {
                return -1;
            }
            cbuf[off] = s.charAt(pos++);
            return 1;
        }

        @Override
        public void close() {}
    }

    private static final class FailingReader extends Reader {
        @Override
        public int read(char[] cbuf, int off, int len) throws IOException {
            throw new IOException("boom");
        }

        @Override
        public void close() {}
    }

    private static List<Object> decodeAll(String json) {
        List<Object> out = new ArrayList<>();
        out.add(JsonDecoder.decode(json));
        out.add(JsonDecoder.decode(json.getBytes(StandardCharsets.UTF_8)));
        out.add(JsonDecoder.decode(new StringReader(json)));
        out.add(JsonDecoder.decode(new OneCharReader(json)));
        out.add(JsonDecoder.decode(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8))));
        out.add(JsonDecoder.decode(json, () -> false));
        return out;
    }

    private static Object ok(String json) {
        List<Object> all = decodeAll(json);
        for (Object o : all) {
            assertEquals(all.get(0), o, json);
        }
        return all.get(0);
    }

    private static void bad(String json, String messagePart) {
        List<Runnable> runs = List.of(
                () -> JsonDecoder.decode(json),
                () -> JsonDecoder.decode(json.getBytes(StandardCharsets.UTF_8)),
                () -> JsonDecoder.decode(new StringReader(json)),
                () -> JsonDecoder.decode(new OneCharReader(json)),
                () -> JsonDecoder.decode(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8))));
        for (Runnable r : runs) {
            ZodJsonException ex = assertThrows(ZodJsonException.class, r::run, json);
            assertTrue(ex.getMessage().contains(messagePart), json + " -> " + ex.getMessage());
        }
    }

    @Test
    void scalarsAndWhitespace() {
        assertEquals(true, ok("true"));
        assertEquals(false, ok("false"));
        assertNull(ok("null"));
        assertEquals("", ok("\"\""));
        assertEquals(List.of(), ok("[]"));
        assertEquals(Map.of(), ok("{}"));
        assertEquals(List.of(), ok(" \t\r\n[ \t\r\n] \n"));
        assertEquals(Map.of("a", List.of(1.0, 2.0)), ok(" { \"a\" : [ 1 , 2 ] } "));
        bad("\f1", "Unexpected character");
    }

    @Test
    void numbers() {
        assertEquals(0.0, ok("0"));
        assertEquals(0.0, ok("-0"));
        assertEquals(12.0, ok("12"));
        assertEquals(-12.0, ok("-12"));
        assertEquals(1.5, ok("1.5"));
        assertEquals(-0.25, ok("-0.25"));
        assertEquals(1500.0, ok("1.5e3"));
        assertEquals(100.0, ok("1E2"));
        assertEquals(0.01, ok("1e-2"));
        assertEquals(10.0, ok("1e+1"));
        assertEquals(0.5, ok("0.5"));
        assertEquals(9007199254740991.0, ok("9007199254740991"));
        assertEquals(-9007199254740991.0, ok("-9007199254740991"));
        assertEquals(new JsonNumber("9007199254740993"), ok("9007199254740993"));
        assertEquals(new JsonNumber("-9007199254740993"), ok("-9007199254740993"));
        assertEquals(new JsonNumber("12345678901234567890"), ok("12345678901234567890"));
        assertEquals(new JsonNumber("-12345678901234567890"), ok("-12345678901234567890"));
        assertEquals(new JsonNumber("123456789012345678901234567890.5"), ok("123456789012345678901234567890.5"));
        assertEquals(new JsonNumber("1e999"), ok("1e999"));
        assertEquals(new JsonNumber("-1E+999"), ok("-1E+999"));
        assertEquals(Double.valueOf(0.0), ok("1e-999"));
    }

    @Test
    void malformedNumbers() {
        bad("-", "Invalid JSON number");
        bad("-a", "Invalid JSON number");
        bad("01", "Leading zero");
        bad("-01", "Leading zero");
        bad("1.", "Expected digit after decimal point");
        bad("1.x", "Expected digit after decimal point");
        bad("1e", "exponent");
        bad("1e+", "exponent");
        bad("1E-x", "exponent");
        bad("[1,-]", "Invalid JSON number");
        bad("1 2", "trailing");
        bad("1x", "trailing");
        bad("0x", "trailing");
        bad("+1", "Unexpected character");
        bad("[,]", "Unexpected character");
        bad("/", "Unexpected character");
    }

    @Test
    void literals() {
        bad("tru", "Invalid JSON literal");
        bad("trux", "Invalid JSON literal");
        bad("fals", "Invalid JSON literal");
        bad("nul", "Invalid JSON literal");
        bad("nulL", "Invalid JSON literal");
        bad("@", "Unexpected character in JSON: '@'");
        bad("   ", "Unexpected end");
        bad("", "Unexpected end");
    }

    @Test
    void strings() {
        assertEquals("a\"b\\c/d\be\ff\ng\rh\ti", ok("\"a\\\"b\\\\c\\/d\\be\\ff\\ng\\rh\\ti\""));
        assertEquals("A", ok("\"\\u0041\""));
        assertEquals("\u00e9\u00FF", ok("\"\\u00e9\\u00FF\""));
        assertEquals("\ud83d\ude00", ok("\"\\ud83d\\ude00\""));
        assertEquals("\ud83d\ude00 x", ok("\"\ud83d\ude00 x\""));
        assertEquals("\u0000", ok("\"\\u0000\""));
        assertEquals("plain text \u00e9", ok("\"plain text \u00e9\""));
        assertEquals("x".repeat(10000), ok("\"" + "x".repeat(10000) + "\""));
        assertEquals("ab\ncd", ok("\"ab\\ncd\""));
        bad("\"abc", "Unterminated JSON string");
        bad("\"ab\\", "Unterminated escape");
        bad("\"ab\\x\"", "Invalid escape sequence");
        bad("\"\\u12G4\"", "unicode escape");
        bad("\"\\u12", "unicode escape");
        bad("\"a\nb\"", "Unescaped control character");
        bad("\"a\\n\u0001\"", "Unescaped control character");
        bad("\"\\n", "Unterminated JSON string");
    }

    @Test
    void containersMalformed() {
        bad("[", "Unexpected end");
        bad("[1", "Expected ',' or ']'");
        bad("[1 2]", "Expected ',' or ']'");
        bad("[1,", "Unexpected end");
        bad("[1,]", "Unexpected character");
        bad("{", "Expected string key");
        bad("{1:2}", "Expected string key");
        bad("{\"a\"}", "Expected ':'");
        bad("{\"a\" 1}", "Expected ':'");
        bad("{\"a\":", "Unexpected end");
        bad("{\"a\":1", "Expected ',' or '}'");
        bad("{\"a\":1 \"b\":2}", "Expected ',' or '}'");
        bad("{\"a\":1,}", "Expected string key");
        bad("{\"a\":1}x", "trailing");
        bad("[1]]", "trailing");
        Object dup = ok("{\"a\":1,\"a\":2}");
        assertEquals(Map.of("a", 2.0), dup);
    }

    @Test
    void objectKeyOrderIsPreserved() {
        Map<?, ?> m = assertInstanceOf(Map.class, JsonDecoder.decode("{\"z\":1,\"a\":2,\"m\":3}"));
        assertEquals(List.of("z", "a", "m"), new ArrayList<>(m.keySet()));
    }

    @Test
    void depthLimit() {
        String ok = "[".repeat(1024) + "]".repeat(1024);
        assertInstanceOf(List.class, JsonDecoder.decode(ok));
        String tooDeep = "[".repeat(1025) + "]".repeat(1025);
        ZodJsonException ex = assertThrows(ZodJsonException.class, () -> JsonDecoder.decode(tooDeep));
        assertTrue(ex.getMessage().contains("nesting depth"));
        String deepObj = "{\"a\":".repeat(1025) + "1" + "}".repeat(1025);
        assertThrows(ZodJsonException.class, () -> JsonDecoder.decode(deepObj));
        assertThrows(ZodJsonException.class, () -> JsonDecoder.decode(new StringReader(tooDeep)));
    }

    @Test
    void nullArguments() {
        assertThrows(ZodJsonException.class, () -> JsonDecoder.decode((String) null));
        assertThrows(ZodJsonException.class, () -> JsonDecoder.decode((byte[]) null));
        assertThrows(ZodJsonException.class, () -> JsonDecoder.decode((Reader) null));
        assertThrows(ZodJsonException.class, () -> JsonDecoder.decode((InputStream) null));
        assertThrows(ZodJsonException.class, () -> JsonDecoder.decode((String) null, () -> false));
        assertThrows(ZodJsonException.class, () -> JsonDecoder.decode((byte[]) null, () -> false));
        assertThrows(ZodJsonException.class, () -> JsonDecoder.decode((Reader) null, () -> false));
        assertThrows(ZodJsonException.class, () -> JsonDecoder.decode((InputStream) null, () -> false));
        assertThrows(ZodJsonException.class, () -> JsonDecoder.decodeObjectStream((String) null, null, new Collector()));
        assertThrows(ZodJsonException.class, () -> JsonDecoder.decodeObjectStream((byte[]) null, null, new Collector()));
    }

    @Test
    void readerIoFailureIsWrapped() {
        ZodJsonException ex = assertThrows(ZodJsonException.class, () -> JsonDecoder.decode(new FailingReader()));
        assertEquals("Failed to read JSON input", ex.getMessage());
        assertInstanceOf(IOException.class, ex.getCause());
    }

    @Test
    void emptyReaderIsUnexpectedEnd() {
        bad("", "Unexpected end");
    }

    @Test
    void cancellation() {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < 300; i++) {
            sb.append(i == 0 ? "" : ",").append(i);
        }
        String big = sb.append("]").toString();
        assertThrows(ZodCancelledException.class, () -> JsonDecoder.decode(big, () -> true));
        assertThrows(ZodCancelledException.class, () -> JsonDecoder.decode(big.getBytes(StandardCharsets.UTF_8), () -> true));
        assertThrows(ZodCancelledException.class, () -> JsonDecoder.decode(new StringReader(big), () -> true));
        assertThrows(ZodCancelledException.class,
                () -> JsonDecoder.decode(new ByteArrayInputStream(big.getBytes(StandardCharsets.UTF_8)), () -> true));
        AtomicInteger calls = new AtomicInteger();
        List<?> decoded = assertInstanceOf(List.class, JsonDecoder.decode(big, () -> {
            calls.incrementAndGet();
            return false;
        }));
        assertEquals(300, decoded.size());
        assertTrue(calls.get() >= 4);
        // few ops never reach the check interval
        assertEquals(List.of(1.0), JsonDecoder.decode("[1]", () -> true));
    }

    // ---- object stream API ----

    private static final class Collector implements JsonDecoder.ObjectStreamHandler {
        final List<String> keys = new ArrayList<>();
        final List<Object> values = new ArrayList<>();
        Object nonObject = "unset";
        boolean skip;

        @Override
        public void onField(String key, JsonDecoder.StreamValueReader reader) throws IOException {
            keys.add(key);
            if (skip) {
                reader.skipValue();
            } else {
                values.add(reader.readValue());
            }
        }

        @Override
        public void onNonObject(Object value) {
            nonObject = value;
        }
    }

    private static Collector stream(String json, boolean skip) {
        Collector c = new Collector();
        c.skip = skip;
        JsonDecoder.decodeObjectStream(json, null, c);
        Collector c2 = new Collector();
        c2.skip = skip;
        JsonDecoder.decodeObjectStream(json.getBytes(StandardCharsets.UTF_8), null, c2);
        assertEquals(c.keys, c2.keys);
        assertEquals(c.values, c2.values);
        return c;
    }

    private static void streamBad(String json, boolean skip, String messagePart) {
        Collector c = new Collector();
        c.skip = skip;
        ZodJsonException ex = assertThrows(ZodJsonException.class, () -> JsonDecoder.decodeObjectStream(json, null, c), json);
        assertTrue(ex.getMessage().contains(messagePart), json + " -> " + ex.getMessage());
    }

    @Test
    void streamReadsFields() {
        Collector c = stream(" {\"a\": 1 , \"b\" :[true,\"x\"], \"c\":{\"d\":null}} ", false);
        assertEquals(List.of("a", "b", "c"), c.keys);
        Map<String, Object> inner = new java.util.LinkedHashMap<>();
        inner.put("d", null);
        assertEquals(List.of(1.0, List.of(true, "x"), inner), c.values);
    }

    @Test
    void streamEmptyObjectAndNonObjects() {
        Collector empty = stream("  { }  ", false);
        assertTrue(empty.keys.isEmpty());
        assertEquals("unset", empty.nonObject);

        Collector arr = stream("[1,2]", false);
        assertEquals(List.of(1.0, 2.0), arr.nonObject);
        assertTrue(arr.keys.isEmpty());

        Collector num = stream(" 5 ", false);
        assertEquals(5.0, num.nonObject);

        Collector nul = stream("null", false);
        assertNull(nul.nonObject);

        streamBad("", false, "Unexpected end");
        streamBad("  ", false, "Unexpected end");
        streamBad("[1] x", false, "trailing");
        streamBad("{} x", false, "trailing");
        streamBad("{\"a\":1} x", false, "trailing");
        streamBad("{\"a\":1}}", false, "trailing");
    }

    @Test
    void streamMalformedStructure() {
        streamBad("{1:2}", false, "Expected string key");
        streamBad("{", false, "Expected string key");
        streamBad("{\"a\" 1}", false, "Expected ':' after object key \"a\"");
        streamBad("{\"a\"", false, "Expected ':'");
        streamBad("{\"a\":1 \"b\":2}", false, "Expected ',' or '}'");
        streamBad("{\"a\":1", false, "Expected ',' or '}'");
        streamBad("{\"a\":1,}", false, "Expected string key");
        streamBad("{\"a\":", false, "Unexpected end");
        streamBad("{\"a\":", true, "Unexpected end");
    }

    @Test
    void streamDepthLimit() {
        String deepArr = "{\"a\":" + "[".repeat(1023) + "]".repeat(1023) + "}";
        Collector c = stream(deepArr, true);
        assertEquals(List.of("a"), c.keys);
        // root object counts as depth 1, so 1024 nested arrays exceed the limit
        String tooDeep = "{\"a\":" + "[".repeat(1024) + "]".repeat(1024) + "}";
        streamBad(tooDeep, false, "nesting depth");
        streamBad("{\"a\":" + "[".repeat(1100) + "}", true, "nesting depth");
    }

    @Test
    void streamSkipValueAllKinds() {
        String json = "{\"s\":\"plain\",\"e\":\"esc\\n\\u0041\\\"\\\\\\/\\b\\f\\r\\t\",\"t\":true,\"f\":false,\"n\":null,"
                + "\"i\":-12,\"d\":1.5e3,\"o\":{},\"o2\":{\"x\":[1,{\"y\":\"z\"}], \"k\" : 2 },\"a\":[],\"a2\":[1,[2],\"three\"],\"last\":1}";
        Collector c = stream(json, true);
        assertEquals(List.of("s", "e", "t", "f", "n", "i", "d", "o", "o2", "a", "a2", "last"), c.keys);
        assertTrue(c.values.isEmpty());
    }

    @Test
    void streamSkipValueMalformed() {
        streamBad("{\"k\":x}", true, "Unexpected character in JSON: 'x'");
        streamBad("{\"k\":-}", true, "Invalid JSON number");
        streamBad("{\"k\":+1}", true, "Unexpected character");
        streamBad("{\"k\":,}", true, "Unexpected character");
        streamBad("{\"k\":/}", true, "Unexpected character");
        streamBad("{\"k\":tru}", true, "Invalid JSON literal");
        streamBad("{\"k\":fals}", true, "Invalid JSON literal");
        streamBad("{\"k\":nul}", true, "Invalid JSON literal");
        streamBad("{\"k\":\"abc}", true, "Unterminated JSON string");
        streamBad("{\"k\":\"a\\", true, "Unterminated escape");
        streamBad("{\"k\":\"a\\q\"}", true, "Invalid escape sequence");
        streamBad("{\"k\":\"a\\u12", true, "unicode escape");
        streamBad("{\"k\":\"a\\u12zz\"}", true, "unicode escape");
        streamBad("{\"k\":\"a\nb\"}", true, "Unescaped control character");
        streamBad("{\"k\":\"a\\n\u0001\"}", true, "Unescaped control character");
        streamBad("{\"k\":{1:2}}", true, "Expected string key");
        streamBad("{\"k\":{\"a\" 1}}", true, "Expected ':'");
        streamBad("{\"k\":{\"a\":1 \"b\":2}}", true, "Expected ',' or '}'");
        streamBad("{\"k\":{\"a\":1", true, "Expected ',' or '}'");
        streamBad("{\"k\":[1 2]}", true, "Expected ',' or ']'");
        streamBad("{\"k\":[1", true, "Expected ',' or ']'");
        streamBad("{\"k\":[", true, "Unexpected end");
    }

    @Test
    void streamSkipCancellation() {
        StringBuilder sb = new StringBuilder("{\"k\":[");
        for (int i = 0; i < 300; i++) {
            sb.append(i == 0 ? "" : ",").append(i);
        }
        String json = sb.append("]}").toString();
        Collector c = new Collector();
        c.skip = true;
        assertThrows(ZodCancelledException.class, () -> JsonDecoder.decodeObjectStream(json, () -> true, c));
        Collector c2 = new Collector();
        assertThrows(ZodCancelledException.class,
                () -> JsonDecoder.decodeObjectStream(json.getBytes(StandardCharsets.UTF_8), () -> true, c2));
    }

    @Test
    void streamHandlerIoExceptionIsWrapped() {
        IOException io = new IOException("handler failure");
        JsonDecoder.ObjectStreamHandler h = new JsonDecoder.ObjectStreamHandler() {
            @Override
            public void onField(String key, JsonDecoder.StreamValueReader reader) throws IOException {
                throw io;
            }

            @Override
            public void onNonObject(Object value) {
                throw new AssertionError();
            }
        };
        ZodJsonException ex = assertThrows(ZodJsonException.class, () -> JsonDecoder.decodeObjectStream("{\"a\":1}", null, h));
        assertEquals("Failed to read JSON input", ex.getMessage());
        assertSame(io, ex.getCause());
    }
}
