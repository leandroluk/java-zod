package com.github.leandroluk.zod.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.leandroluk.zod.ZodJsonException;
import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JsonDecoderTest {

    // @spec REQ-CORE-003
    @Test
    @SuppressWarnings("unchecked")
    void shouldDecodePrimitivesObjectsArraysAndEscapes() {
        String json = """
                {
                  "str": "hello\\n\\u0041",
                  "num": 42,
                  "flt": 3.5,
                  "ok": true,
                  "nil": null,
                  "arr": [1, "two", false]
                }
                """;
        Object decoded = JsonDecoder.decode(json);
        Map<String, Object> obj = assertInstanceOf(Map.class, decoded);
        assertEquals("hello\nA", obj.get("str"));
        assertEquals(42.0, obj.get("num"));
        assertEquals(3.5, obj.get("flt"));
        assertEquals(Boolean.TRUE, obj.get("ok"));
        assertNull(obj.get("nil"));
        assertEquals(List.of(1.0, "two", false), obj.get("arr"));
    }

    // @spec REQ-CORE-003
    @Test
    void shouldPreserveExactLargeIntegersViaJsonNumber() {
        String large = "9007199254740993";
        Object decoded = JsonDecoder.decode(large);
        JsonNumber number = assertInstanceOf(JsonNumber.class, decoded);
        assertEquals(large, number.raw());
        assertEquals(new BigInteger(large), number.bigIntegerValue());
    }

    // @spec REQ-CORE-003
    @Test
    void shouldDecodeFromReaderAndInputStreamAndRejectMalformedJson() {
        assertEquals("ok", JsonDecoder.decode(new StringReader("\"ok\"")));
        assertEquals(List.of(1.0, 2.0), JsonDecoder.decode(new ByteArrayInputStream("[1,2]".getBytes(StandardCharsets.UTF_8))));

        assertThrows(ZodJsonException.class, () -> JsonDecoder.decode(""));
        assertThrows(ZodJsonException.class, () -> JsonDecoder.decode("{\"a\":1,}"));
        assertThrows(ZodJsonException.class, () -> JsonDecoder.decode("01"));
        assertThrows(ZodJsonException.class, () -> JsonDecoder.decode("{\"a\":1} trailing"));
    }
}
