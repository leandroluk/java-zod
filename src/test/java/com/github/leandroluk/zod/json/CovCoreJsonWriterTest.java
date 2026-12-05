package com.github.leandroluk.zod.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class CovCoreJsonWriterTest {
    enum Color { RED, GREEN }

    @Test
    void scalars() {
        assertEquals("null", JsonWriter.stringify(null));
        assertEquals("true", JsonWriter.stringify(true));
        assertEquals("false", JsonWriter.stringify(false));
        assertEquals("123456789012345678901234567890", JsonWriter.stringify(new JsonNumber("123456789012345678901234567890")));
        assertEquals("1", JsonWriter.stringify((byte) 1));
        assertEquals("2", JsonWriter.stringify((short) 2));
        assertEquals("3", JsonWriter.stringify(3));
        assertEquals("4", JsonWriter.stringify(4L));
        assertEquals("99999999999999999999", JsonWriter.stringify(new BigInteger("99999999999999999999")));
        assertEquals("1.50", JsonWriter.stringify(new BigDecimal("1.50")));
        assertEquals("\"RED\"", JsonWriter.stringify(Color.RED));
        assertEquals("\"abc\"", JsonWriter.stringify(new StringBuilder("abc")));
        assertEquals("\"42:x\"", JsonWriter.stringify(new Object() {
            @Override
            public String toString() {
                return "42:x";
            }
        }));
    }

    @Test
    void floatingPoint() {
        assertEquals("2", JsonWriter.stringify(2.0));
        assertEquals("-3", JsonWriter.stringify(-3.0f));
        assertEquals("1.5", JsonWriter.stringify(1.5));
        assertEquals("0.5", JsonWriter.stringify(0.5f));
        assertEquals("1.0E16", JsonWriter.stringify(1e16));
        assertEquals("1.0E-5", JsonWriter.stringify(1e-5));
        assertThrows(IllegalArgumentException.class, () -> JsonWriter.stringify(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> JsonWriter.stringify(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> JsonWriter.stringify(Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> JsonWriter.stringify(Float.NEGATIVE_INFINITY));
    }

    @Test
    void stringEscaping() {
        String in = "q\" b\\ \b \f \n \r \t \u0001 \u001f é";
        assertEquals("\"q\\\" b\\\\ \\b \\f \\n \\r \\t \\u0001 \\u001f é\"", JsonWriter.stringify(in));
        assertEquals("\"\"", JsonWriter.stringify(""));
    }

    @Test
    void collectionsAndArrays() {
        assertEquals("[]", JsonWriter.stringify(List.of()));
        assertEquals("[1,\"a\",null]", JsonWriter.stringify(java.util.Arrays.asList(1, "a", null)));
        assertEquals("[1,2,3]", JsonWriter.stringify(new int[] {1, 2, 3}));
        assertEquals("[\"a\"]", JsonWriter.stringify(new String[] {"a"}));
        assertEquals("[]", JsonWriter.stringify(new int[0]));
    }

    @Test
    void mapsCompactAndSorted() {
        assertEquals("{}", JsonWriter.stringify(Map.of()));
        Map<Object, Object> m = new LinkedHashMap<>();
        m.put("b", 1);
        m.put("a", List.of(true));
        m.put(null, null);
        m.put(5, "x");
        assertEquals("{\"b\":1,\"a\":[true],\"null\":null,\"5\":\"x\"}", JsonWriter.stringify(m));
        assertEquals("{\"5\":\"x\",\"a\":[true],\"b\":1,\"null\":null}", JsonWriter.stringifySorted(m));
        assertFalse(JsonWriter.stringify(new TreeMap<>(Map.of("k", "v"))).contains(" "));
    }

    @Test
    void prettySorted() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("z", new ArrayList<>(List.of(1, Map.of("q", 2))));
        m.put("a", Map.of());
        m.put("e", List.of());
        String expected = "{\n"
                + "  \"a\": {},\n"
                + "  \"e\": [],\n"
                + "  \"z\": [\n"
                + "    1,\n"
                + "    {\n"
                + "      \"q\": 2\n"
                + "    }\n"
                + "  ]\n"
                + "}";
        assertEquals(expected, JsonWriter.prettySorted(m));
        assertEquals("[]", JsonWriter.prettySorted(List.of()));
    }

    @Test
    void jsonNumberAccessors() {
        JsonNumber n = new JsonNumber("12345678901234567890");
        assertEquals("12345678901234567890", n.raw());
        assertEquals(new BigInteger("12345678901234567890"), n.bigIntegerValue());
        assertEquals(new BigDecimal("12345678901234567890"), n.bigDecimalValue());
        assertEquals(42, new JsonNumber("42").intValue());
        assertEquals(42L, new JsonNumber("42").longValue());
        assertEquals(1.5f, new JsonNumber("1.5").floatValue());
        assertEquals(1.5d, new JsonNumber("1.5").doubleValue());
        assertEquals(new JsonNumber("7"), new JsonNumber("7"));
        assertEquals(new JsonNumber("7").hashCode(), new JsonNumber("7").hashCode());
        assertEquals("7", new JsonNumber("7").toString());
        JsonNumber same = new JsonNumber("7");
        assertEquals(same, same);
        assertFalse(same.equals(new JsonNumber("8")));
        assertFalse(same.equals("7"));
        assertThrows(NullPointerException.class, () -> new JsonNumber(null));
    }
}
