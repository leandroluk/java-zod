package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.text.Normalizer;
import org.junit.jupiter.api.Test;

class StringSchemaTest {

    // @spec REQ-PRIM-002
    @Test
    void stringTransformsAndChecksShouldExecuteInOrderAndRemainImmutable() {
        var base = Z.string().trim().min(2);
        var upper = base.toUpperCase().max(5);

        assertEquals("ab", base.parse("  ab  "));
        assertEquals("ABCDE", upper.parse(" abcde "));
        assertThrows(ZodException.class, () -> upper.parse("abcdef"));
        assertEquals("abcdef", Z.string().parse("abcdef"));
    }

    // @spec REQ-PRIM-002
    @Test
    void stringShouldSupportAllChecksSlugifyAndNormalize() {
        assertEquals("hello-world-2026", Z.string().slugify().parse("  Hello, World! 2026 "));
        assertEquals("é", Z.string().normalize(Normalizer.Form.NFC).parse("e\u0301"));

        assertEquals("abc", Z.string().length(3).parse("abc"));
        assertEquals(IssueCode.TOO_SMALL,
                assertThrows(ZodException.class, () -> Z.string().length(3).parse("ab")).issues().getFirst().code());

        assertEquals("hello_world", Z.string().startsWith("hello").endsWith("world").includes("_").lowercase().parse("hello_world"));
        assertEquals("ABC", Z.string().uppercase().regex("^[A-Z]+$").parse("ABC"));

        ZodException customCheckErr = assertThrows(ZodException.class,
                () -> Z.string().min(5, Z.message("too short"), Z.abort(true)).max(1).parse("ab"));
        assertEquals(1, customCheckErr.issues().size());
        assertEquals("too short", customCheckErr.issues().getFirst().message());
    }
}
