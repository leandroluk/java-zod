package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class CoerceTest {

    // @spec REQ-PRIM-008
    @Test
    void coerceSchemasShouldCoerceBeforeRunningValidation() {
        assertEquals("42", Z.coerce().string().min(2).parse(42));
        assertEquals("", Z.coerce().string().parse(null));
        assertEquals("TRUE", Z.coerce().string().toUpperCase().parse(true));

        assertEquals(Boolean.TRUE, Z.coerce().bool().parse("yes"));
        assertEquals(Boolean.FALSE, Z.coerce().bool().parse(""));
        assertEquals(Boolean.TRUE, Z.coerce().bool().parse(1));
        assertThrows(ZodException.class, () -> Z.coerce().bool().parse("maybe"));

        assertEquals(42.5, Z.coerce().number().gt(40.0).parse(" 42.5 "));
        assertEquals(10, Z.coerce().int32().min(5).parse("10"));
        assertEquals(9007199254740993L, Z.coerce().int64().parse("9007199254740993"));
        assertEquals(Instant.ofEpochSecond(1_700_000_000L), Z.coerce().date().parse(1_700_000_000L));
        assertEquals(Instant.parse("2025-01-01T00:00:00Z"), Z.coerce().date().parse("2025-01-01T00:00:00Z"));
    }
}
