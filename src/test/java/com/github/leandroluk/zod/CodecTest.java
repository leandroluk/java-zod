package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CodecTest {

    // @spec REQ-PIPE-005
    // @spec REQ-PIPE-009
    @Test
    void codecShouldDecodeEncodeInvertAndRejectMissingEncoder() {
        var intCodec = Z.codec(
                Z.string(),
                Z.int32().positive(),
                Integer::parseInt,
                i -> Integer.toString(i)
        );
        assertEquals(42, intCodec.decodeValue("42"));
        assertEquals("42", intCodec.encode(42));
        assertThrows(ZodException.class, () -> intCodec.encode(-1));

        var inverted = Z.invertCodec(intCodec);
        assertEquals("7", inverted.decodeValue(7));
        assertEquals(7, inverted.encode("7"));

        var oneWay = Z.codec(Z.string(), Z.int32(), Integer::parseInt, null);
        assertThrows(ZodEncodeException.class, () -> oneWay.encode(10));
    }

    // @spec REQ-PIPE-006
    // @spec REQ-PIPE-008
    @Test
    void stringBoolAndCodecRecipesShouldWorkBidirectionally() {
        var sb = Z.stringBool();
        assertEquals(Boolean.TRUE, sb.parse("YES"));
        assertEquals(Boolean.FALSE, sb.parse("off"));
        assertEquals("true", sb.encode(true));
        assertEquals("false", sb.encode(false));

        var customSb = Z.stringBool(StringBoolOptions.of().withTruthy("sim", "s").withFalsy("nao", "n").withCaseSensitive(true));
        assertEquals(Boolean.TRUE, customSb.parse("sim"));
        assertThrows(ZodException.class, () -> customSb.parse("SIM"));
        assertEquals("sim", customSb.encode(true));
        assertEquals("nao", customSb.encode(false));

        assertEquals(Map.of("a", 1.0), Z.codecs().jsonString().parse("{\"a\":1}"));
        assertEquals("{\"a\":1}", Z.codecs().jsonString().encode(Map.of("a", 1)));

        byte[] raw = "hi".getBytes(StandardCharsets.UTF_8);
        String b64 = Z.codecs().base64Bytes().encode(raw);
        assertArrayEquals(raw, Z.codecs().base64Bytes().decodeValue(b64));

        assertEquals(99, Z.codecs().stringInt().decodeValue("99"));
        assertEquals("99", Z.codecs().stringInt().encode(99));
        assertEquals(3.5, Z.codecs().stringNumber().decodeValue("3.5"));

        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        long millis = Z.codecs().epochDate().encode(now);
        assertEquals(now, Z.codecs().epochDate().decodeValue(millis));
    }
}
