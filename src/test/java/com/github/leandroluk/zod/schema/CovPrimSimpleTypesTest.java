package com.github.leandroluk.zod.schema;

import static com.github.leandroluk.zod.schema.CovPrimSupport.code;
import static com.github.leandroluk.zod.schema.CovPrimSupport.first;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Z;
import com.github.leandroluk.zod.internal.NodeKind;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class CovPrimSimpleTypesTest {

    // ---- Literal ----------------------------------------------------------------------------------

    @Test
    void literalShouldMatchExactValuesAndReportAllowedValues() {
        var s = Z.literal("a", "b");
        assertEquals("a", s.parse("a"));
        assertEquals("b", s.parse("b"));
        assertEquals(List.of("a", "b"), s.values());
        var bad = first(s, "c");
        assertEquals(IssueCode.INVALID_VALUE, bad.code());
        assertEquals(List.of("a", "b"), bad.values());
        assertEquals("c", bad.input());
        assertEquals(IssueCode.INVALID_VALUE, code(s, null));
        assertEquals(IssueCode.INVALID_VALUE, code(s, 1));
        assertEquals(NodeKind.LITERAL, s.zodNode().kind());
        assertThrows(UnsupportedOperationException.class, () -> s.values().add("z"));
        assertThrows(NullPointerException.class, () -> new LiteralSchema<String>((String[]) null));
    }

    @Test
    void literalNumbersShouldMatchAcrossNumericRepresentations() {
        var ints = Z.literal(5);
        assertEquals(5, ints.parse(5));
        assertEquals(5, ints.parse(5L));
        assertEquals(5, ints.parse((short) 5));
        assertEquals(5, ints.parse((byte) 5));
        assertEquals(5, ints.parse(5.0));
        assertEquals(IssueCode.INVALID_VALUE, code(ints, 5.5));
        assertEquals(IssueCode.INVALID_VALUE, code(ints, 6));
        assertEquals(IssueCode.INVALID_VALUE, code(ints, Double.POSITIVE_INFINITY));
        assertEquals(IssueCode.INVALID_VALUE, code(ints, Double.NaN));
        // integer literal vs non-integer, non-double Number falls through to double compare
        assertEquals(5, ints.parse(5.0f));
        assertEquals(5, ints.parse(new BigDecimal("5.0")));
        assertEquals(IssueCode.INVALID_VALUE, code(ints, new BigDecimal("5.1")));
        assertEquals(IssueCode.INVALID_VALUE, code(ints, "5"));

        var shorts = Z.literal((short) 4);
        assertEquals((short) 4, shorts.parse(4));
        assertEquals((short) 4, shorts.parse(4.0));
        assertEquals(IssueCode.INVALID_VALUE, code(shorts, 5.0));
        var bytes = Z.literal((byte) 3);
        assertEquals((byte) 3, bytes.parse(3L));
        assertEquals(IssueCode.INVALID_VALUE, code(bytes, 4L));
        assertEquals(IssueCode.INVALID_VALUE, code(Z.literal(5L), 6.0));

        var longs = Z.literal(7L);
        assertEquals(7L, longs.parse(7));
        assertEquals(7L, longs.parse(7.0));

        var doubles = Z.literal(1.5);
        assertEquals(1.5, doubles.parse(1.5));
        assertEquals(1.5, doubles.parse(1.5f));
        assertEquals(IssueCode.INVALID_VALUE, code(doubles, 1));
        assertEquals(IssueCode.INVALID_VALUE, code(doubles, 2.5));

        var mixed = Z.literal(3.0);
        assertEquals(3.0, mixed.parse(3));
        assertEquals(3.0, mixed.parse(3L));
    }

    @Test
    void literalBooleansAndMetaShouldWork() {
        var t = Z.literal(true);
        assertEquals(Boolean.TRUE, t.parse(true));
        assertEquals(IssueCode.INVALID_VALUE, code(t, false));
        assertEquals("only", first(t.error("only"), false).message());
        assertEquals("fn false", first(t.errorFn(i -> "fn " + i.input()), false).message());
        var m = t.meta(b -> b.title("flag"));
        assertEquals("flag", m.getMeta().title());
        assertEquals(Boolean.TRUE, m.parse(true));
        assertEquals(List.of(true), m.values());
    }

    // ---- Boolean ----------------------------------------------------------------------------------

    @Test
    void booleanShouldOnlyAcceptBooleans() {
        var s = Z.bool();
        assertEquals(Boolean.TRUE, s.parse(true));
        assertEquals(Boolean.FALSE, s.parse(false));
        var bad = first(s, "true");
        assertEquals(IssueCode.INVALID_TYPE, bad.code());
        assertEquals("boolean", bad.expected());
        assertEquals(IssueCode.INVALID_TYPE, code(s, 1));
        assertEquals(IssueCode.INVALID_TYPE, code(s, null));
        assertEquals(NodeKind.BOOLEAN, s.zodNode().kind());
        assertEquals("boom", first(s.error("boom"), 1).message());
        assertEquals("fn 1", first(s.errorFn(i -> "fn " + i.input()), 1).message());
        var m = s.meta(b -> b.description("flag"));
        assertEquals("flag", m.getMeta().description());
        assertEquals(Boolean.TRUE, m.parse(true));
    }

    // ---- Null -------------------------------------------------------------------------------------

    @Test
    void nullSchemaShouldOnlyAcceptNull() {
        var s = Z.nullValue();
        assertNull(s.parse(null));
        var bad = first(s, "x");
        assertEquals(IssueCode.INVALID_TYPE, bad.code());
        assertEquals("null", bad.expected());
        assertEquals(IssueCode.INVALID_TYPE, code(Z.nullSchema(), 0));
        assertEquals(NodeKind.NULLABLE, s.zodNode().kind());
        assertEquals("boom", first(s.error("boom"), 1).message());
        assertEquals("fn 1", first(s.errorFn(i -> "fn " + i.input()), 1).message());
        var m = s.meta(b -> b.title("nil"));
        assertEquals("nil", m.getMeta().title());
        assertNull(m.parse(null));
    }

    // ---- Never ------------------------------------------------------------------------------------

    @Test
    void neverSchemaShouldRejectEverything() {
        var s = Z.never();
        for (Object v : new Object[] {null, 1, "x", true, List.of()}) {
            var issue = first(s, v);
            assertEquals(IssueCode.INVALID_TYPE, issue.code());
            assertEquals("never", issue.expected());
        }
        assertEquals(NodeKind.UNKNOWN, s.zodNode().kind());
        assertEquals("boom", first(s.error("boom"), 1).message());
        assertEquals("fn 1", first(s.errorFn(i -> "fn " + i.input()), 1).message());
        assertEquals("nope", s.meta(b -> b.title("nope")).getMeta().title());
        assertEquals(IssueCode.INVALID_TYPE, code(s.meta(b -> b.title("nope")), 1));
    }

    // ---- Bytes ------------------------------------------------------------------------------------

    @Test
    void bytesShouldAcceptArraysAndBase64Strings() {
        var s = Z.bytes();
        byte[] raw = {1, 2, 3};
        assertSame(raw, s.parse(raw));
        assertArrayEquals("hello".getBytes(java.nio.charset.StandardCharsets.UTF_8), s.parse("aGVsbG8="));
        assertArrayEquals(new byte[0], s.parse(""));
        var bad = first(s, "!!!");
        assertEquals(IssueCode.INVALID_TYPE, bad.code());
        assertEquals("bytes", bad.expected());
        assertEquals(IssueCode.INVALID_TYPE, code(s, 5));
        assertEquals(IssueCode.INVALID_TYPE, code(s, null));
        assertEquals(NodeKind.BYTES, s.zodNode().kind());
        assertEquals("boom", first(s.error("boom"), 5).message());
        assertEquals("fn 5", first(s.errorFn(i -> "fn " + i.input()), 5).message());
        var m = s.meta(b -> b.title("blob"));
        assertEquals("blob", m.getMeta().title());
        assertSame(raw, m.parse(raw));
    }

    // ---- Any / Unknown ----------------------------------------------------------------------------

    @Test
    void anyShouldPassThroughEverything() {
        var s = Z.any();
        Object obj = new Object();
        assertSame(obj, s.parse(obj));
        assertNull(s.parse(null));
        assertEquals("x", Z.unknown().parse("x"));
        assertEquals(NodeKind.UNKNOWN, s.zodNode().kind());
        assertTrue(s.safeParse(42).isSuccess());
        var m = s.meta(b -> b.title("anything"));
        assertEquals("anything", m.getMeta().title());
        assertEquals(5, m.parse(5));
        assertEquals(1, s.error("unused").parse(1));
        assertEquals(1, s.errorFn(i -> "unused").parse(1));
    }
}
