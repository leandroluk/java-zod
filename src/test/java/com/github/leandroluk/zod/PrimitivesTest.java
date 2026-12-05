package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;

class PrimitivesTest {

    // @spec REQ-PRIM-001
    @Test
    void booleanNullAnyUnknownAndNeverShouldBehavePerZodV4() {
        assertEquals(Boolean.TRUE, Z.bool().parse(true));
        ZodException boolErr = assertThrows(ZodException.class, () -> Z.bool().parse("true"));
        assertEquals(IssueCode.INVALID_TYPE, boolErr.issues().getFirst().code());

        assertNull(Z.nullValue().parse(null));
        assertThrows(ZodException.class, () -> Z.nullValue().parse("x"));

        assertEquals("anything", Z.any().parse("anything"));
        assertNull(Z.unknown().parse(null));

        ZodException neverErr = assertThrows(ZodException.class, () -> Z.never().parse("x"));
        assertEquals("never", neverErr.issues().getFirst().expected());
    }

    // @spec REQ-PRIM-001
    @Test
    void dateBytesAndLiteralShouldValidateCorrectly() {
        Instant min = Instant.parse("2025-01-01T00:00:00Z");
        Instant max = Instant.parse("2025-12-31T23:59:59Z");
        var dateSchema = Z.date().min(min).max(max);

        assertEquals(Instant.parse("2025-06-15T12:00:00Z"), dateSchema.parse("2025-06-15T12:00:00Z"));
        assertEquals(IssueCode.TOO_SMALL,
                assertThrows(ZodException.class, () -> dateSchema.parse("2024-12-31T23:59:59Z")).issues().getFirst().code());
        assertEquals(IssueCode.TOO_BIG,
                assertThrows(ZodException.class, () -> dateSchema.parse("2026-01-01T00:00:00Z")).issues().getFirst().code());

        byte[] raw = "hello".getBytes(StandardCharsets.UTF_8);
        String b64 = Base64.getEncoder().encodeToString(raw);
        assertArrayEquals(raw, Z.bytes().parse(b64));
        assertArrayEquals(raw, Z.bytes().parse(raw));
        assertThrows(ZodException.class, () -> Z.bytes().parse("***"));

        var statusLiteral = Z.literal("active", "pending");
        assertEquals("active", statusLiteral.parse("active"));
        assertEquals(List.of("active", "pending"), statusLiteral.values());
        ZodException litErr = assertThrows(ZodException.class, () -> statusLiteral.parse("closed"));
        assertEquals(IssueCode.INVALID_VALUE, litErr.issues().getFirst().code());

        assertEquals(42, Z.literal(42).parseJson("42"));
        assertTrue(Z.literal("x").error("bad lit").safeParse("y").error().issues().getFirst().message().equals("bad lit"));
    }
}
