package com.github.leandroluk.zod.schema;

import static com.github.leandroluk.zod.schema.CovPrimSupport.code;
import static com.github.leandroluk.zod.schema.CovPrimSupport.first;
import static com.github.leandroluk.zod.schema.CovPrimSupport.issues;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.ParseOptions;
import com.github.leandroluk.zod.Z;
import com.github.leandroluk.zod.json.JsonNumber;
import com.github.leandroluk.zod.schema.NumberSchema.NumberKind;
import java.math.BigDecimal;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class CovPrimNumberTest {

    @Test
    void numberKindShouldExposeBoundsAndIntegerFlag() {
        assertTrue(NumberKind.BYTE.isInteger());
        assertTrue(NumberKind.LONG.isInteger());
        assertFalse(NumberKind.FLOAT.isInteger());
        assertFalse(NumberKind.DOUBLE.isInteger());
        assertEquals(Byte.MIN_VALUE, NumberKind.BYTE.minBound());
        assertEquals(Byte.MAX_VALUE, NumberKind.BYTE.maxBound());
        assertEquals(Short.MIN_VALUE, NumberKind.SHORT.minBound());
        assertEquals(Short.MAX_VALUE, NumberKind.SHORT.maxBound());
        assertEquals(Integer.MIN_VALUE, NumberKind.INT.minBound());
        assertEquals(Integer.MAX_VALUE, NumberKind.INT.maxBound());
        assertEquals(Long.MIN_VALUE, NumberKind.LONG.minBound());
        assertEquals(Long.MAX_VALUE, NumberKind.LONG.maxBound());
        assertNull(NumberKind.FLOAT.minBound());
        assertNull(NumberKind.FLOAT.maxBound());
        assertNull(NumberKind.DOUBLE.minBound());
        assertNull(NumberKind.DOUBLE.maxBound());
    }

    @Test
    void factoriesShouldExposeKindAndCoercionFlags() {
        assertEquals(NumberKind.DOUBLE, Z.number().numberKind());
        assertEquals(NumberKind.DOUBLE, Z.float64().numberKind());
        assertEquals(NumberKind.FLOAT, Z.float32().numberKind());
        assertEquals(NumberKind.BYTE, Z.int8().numberKind());
        assertEquals(NumberKind.SHORT, Z.int16().numberKind());
        assertEquals(NumberKind.INT, Z.int32().numberKind());
        assertEquals(NumberKind.INT, Z.integer().numberKind());
        assertEquals(NumberKind.LONG, Z.int64().numberKind());
        assertFalse(Z.number().isCoerced());
        assertTrue(Z.coerce().number().isCoerced());
        assertTrue(Z.coerce().float32().isCoerced());
        assertTrue(Z.coerce().integer().isCoerced());
        assertTrue(Z.coerce().float64().isCoerced());
        assertTrue(Z.coerce().int64().isCoerced());
        assertTrue(Z.number().checks().isEmpty());
        var s = Z.number().gt(1.0).lt(5.0);
        assertEquals(2, s.checks().size());
        assertEquals(NumberSchema.CheckKind.GT, s.checks().get(0).kind());
        assertEquals(5.0, s.checks().get(1).value());
    }

    @Test
    void checksShouldReportBoundariesWithCodesAndMetadata() {
        var gt = Z.int32().gt(5);
        assertEquals(6, gt.parse(6));
        var i = first(gt, 5);
        assertEquals(IssueCode.TOO_SMALL, i.code());
        assertFalse(i.inclusive());
        assertEquals(5, i.minimum());
        assertEquals("number", i.origin());
        assertEquals(5, gt.checks().getFirst().value());

        var gte = Z.int32().gte(5);
        assertEquals(5, gte.parse(5));
        assertTrue(first(gte, 4).inclusive());
        assertEquals(5, Z.int32().min(5).parse(5));
        assertEquals(IssueCode.TOO_SMALL, code(Z.int32().min(5), 4));

        var lt = Z.int32().lt(5);
        assertEquals(4, lt.parse(4));
        var j = first(lt, 5);
        assertEquals(IssueCode.TOO_BIG, j.code());
        assertFalse(j.inclusive());
        assertEquals(5, j.maximum());

        var lte = Z.int32().lte(5);
        assertEquals(5, lte.parse(5));
        assertTrue(first(lte, 6).inclusive());
        assertEquals(IssueCode.TOO_BIG, code(Z.int32().max(5), 6));

        var mo = Z.int32().multipleOf(3);
        assertEquals(9, mo.parse(9));
        var k = first(mo, 10);
        assertEquals(IssueCode.NOT_MULTIPLE_OF, k.code());
        assertEquals(3, k.divisor());
        assertEquals(12, Z.int32().step(4).parse(12));
        assertEquals(IssueCode.NOT_MULTIPLE_OF, code(Z.int32().step(4), 13));
        assertEquals(IssueCode.NOT_MULTIPLE_OF, code(Z.int32().multipleOf(0), 13));
    }

    @Test
    void signHelpersShouldWorkForEveryNumericKind() {
        assertEquals((byte) 1, Z.int8().positive().parse(1));
        assertEquals(IssueCode.TOO_SMALL, code(Z.int8().positive(), 0));
        assertEquals((short) 0, Z.int16().nonNegative().parse(0));
        assertEquals(IssueCode.TOO_SMALL, code(Z.int16().nonNegative(), -1));
        assertEquals(-1, Z.int32().negative().parse(-1));
        assertEquals(IssueCode.TOO_BIG, code(Z.int32().negative(), 0));
        assertEquals(0L, Z.int64().nonPositive().parse(0));
        assertEquals(IssueCode.TOO_BIG, code(Z.int64().nonPositive(), 1));
        assertEquals(0.5f, Z.float32().positive().parse(0.5f));
        assertEquals(IssueCode.TOO_SMALL, code(Z.float32().positive(), 0.0f));
        assertEquals(0.0, Z.number().nonNegative().parse(0.0));
        assertEquals(IssueCode.TOO_BIG, code(Z.number().nonPositive(), 0.1));
        assertEquals(IssueCode.TOO_BIG, code(Z.number().negative(), 0.0));
    }

    @Test
    void floatingPointMultipleOfShouldUseTolerance() {
        var s = Z.number().multipleOf(0.1);
        assertEquals(0.3, s.parse(0.3));
        assertEquals(IssueCode.NOT_MULTIPLE_OF, code(s, 0.35));
        assertEquals(IssueCode.NOT_MULTIPLE_OF, code(Z.number().multipleOf(0.0), 1.0));
        assertEquals(IssueCode.NOT_MULTIPLE_OF, code(Z.float32().multipleOf(0.5f), 0.7f));
    }

    @Test
    void safeShouldBoundLongAndDoubleOnly() {
        var l = Z.int64().safe();
        assertEquals(9007199254740991L, l.parse(9007199254740991L));
        assertEquals(IssueCode.TOO_BIG, code(l, 9007199254740992L));
        assertEquals(IssueCode.TOO_SMALL, code(l, -9007199254740992L));
        var d = Z.number().safe();
        assertEquals(1.0, d.parse(1.0));
        assertEquals(IssueCode.TOO_BIG, code(d, 9007199254740992.0));
        assertEquals(IssueCode.TOO_SMALL, code(d, -9007199254740992.0));
        var i = Z.int32();
        assertSame(i, i.safe());
        var f = Z.float32();
        assertSame(f, f.finite());
    }

    @Test
    void nullArgumentsShouldBeRejected() {
        assertThrows(NullPointerException.class, () -> Z.int32().gt(null));
        assertThrows(NullPointerException.class, () -> Z.int32().gte(null));
        assertThrows(NullPointerException.class, () -> Z.int32().lt(null));
        assertThrows(NullPointerException.class, () -> Z.int32().lte(null));
        assertThrows(NullPointerException.class, () -> Z.int32().multipleOf(null));
    }

    @Test
    void messagesAndMetaShouldPropagate() {
        var s = Z.int32().gt(5, Z.message("too low")).lt(10, Z.messageFn(is -> "hi " + is.input()));
        assertEquals("too low", first(s, 1).message());
        assertEquals("hi 11", first(s, 11).message());
        assertEquals("boom", first(Z.int32().error("boom"), "x").message());
        assertEquals("fn x", first(Z.int32().errorFn(is -> "fn " + is.input()), "x").message());
        var m = Z.int32().meta(b -> b.title("T").description("D"));
        assertEquals("T", m.getMeta().title());
        assertEquals("D", m.getMeta().description());
        assertEquals(3, m.parse(3));
        // meta preserves checks
        assertEquals(IssueCode.TOO_SMALL, code(Z.int32().gt(5).meta(b -> b.title("x")), 1));
    }

    @Test
    void abortOptionAndAbortEarlyShouldStopAtFirstFailingCheck() {
        var s = Z.int32().gt(5, Z.abort(true)).multipleOf(3);
        assertEquals(1, issues(s, 1).size());
        var t = Z.int32().gt(5).multipleOf(3);
        assertEquals(2, issues(t, 1).size());
        assertEquals(1, t.safeParse(1, ParseOptions.abortEarly(true)).error().issues().size());
    }

    @Test
    void integerKindsShouldConvertAllInputTypes() {
        // small integer wrappers
        assertEquals((byte) 5, Z.int8().parse((byte) 5));
        assertEquals((short) 5, Z.int16().parse((short) 5));
        assertEquals(5, Z.int32().parse(5L));
        assertEquals(IssueCode.TOO_BIG, code(Z.int16(), 40000));
        assertEquals(IssueCode.TOO_SMALL, code(Z.int16(), -40000));
        assertEquals(IssueCode.TOO_BIG, code(Z.int32(), Long.MAX_VALUE));
        assertEquals(IssueCode.TOO_SMALL, code(Z.int32(), Long.MIN_VALUE));
        assertEquals(IssueCode.TOO_BIG, code(Z.int8(), 1000L));
        assertEquals(IssueCode.TOO_SMALL, code(Z.int8(), -1000L));
        // floating point integral
        assertEquals(3, Z.int32().parse(3.0f));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.int32(), 3.5f));
        assertEquals(IssueCode.TOO_BIG, code(Z.int64(), 1e19));
        assertEquals(IssueCode.TOO_SMALL, code(Z.int64(), -1e19));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.int64(), Double.NaN));
        assertEquals(IssueCode.TOO_BIG, code(Z.int32(), Double.POSITIVE_INFINITY));
        assertEquals(IssueCode.TOO_SMALL, code(Z.int32(), Double.NEGATIVE_INFINITY));
        // BigInteger
        assertEquals(7, Z.int32().parse(BigInteger.valueOf(7)));
        assertEquals(IssueCode.TOO_SMALL, code(Z.int32(), BigInteger.valueOf(Long.MIN_VALUE)));
        assertEquals(IssueCode.TOO_BIG, code(Z.int32(), BigInteger.TWO.pow(70)));
        // BigDecimal
        assertEquals(7, Z.int32().parse(new BigDecimal("7.00")));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.int32(), new BigDecimal("7.5")));
        // JsonNumber
        assertEquals(12, Z.int32().parse(new JsonNumber("12")));
        assertEquals(1, Z.int32().parse(new JsonNumber("1.0")));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.int32(), new JsonNumber("1.5")));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.int32(), new JsonNumber("abc")));
        assertEquals(IssueCode.TOO_BIG, code(Z.int32(), new JsonNumber("99999999999")));
        // invalid kinds
        assertEquals(IssueCode.INVALID_TYPE, code(Z.int32(), null));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.int32(), "12"));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.int32(), true));
    }

    @Test
    void floatingKindsShouldConvertAllInputTypes() {
        assertEquals(5.0, Z.number().parse(5));
        assertEquals(5.0f, Z.float32().parse(5L));
        assertEquals(2.5f, Z.float32().parse(2.5));
        assertEquals(2.5, Z.number().parse(2.5f));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.number(), Double.NaN));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.number(), Double.POSITIVE_INFINITY));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.float32(), Float.NaN));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.float32(), 1e300));
        // BigInteger
        assertEquals(10.0, Z.number().parse(BigInteger.TEN));
        assertEquals(10.0f, Z.float32().parse(BigInteger.TEN));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.number(), BigInteger.TEN.pow(400)));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.float32(), BigInteger.TEN.pow(100)));
        // BigDecimal
        assertEquals(1.5, Z.number().parse(new BigDecimal("1.5")));
        assertEquals(1.5f, Z.float32().parse(new BigDecimal("1.5")));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.number(), new BigDecimal("1e400")));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.float32(), new BigDecimal("1e100")));
        // JsonNumber
        assertEquals(1.25, Z.number().parse(new JsonNumber("1.25")));
        assertEquals(1.25f, Z.float32().parse(new JsonNumber("1.25")));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.number(), new JsonNumber("1e999")));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.number(), new JsonNumber("nope")));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.float32(), new JsonNumber("1e300")));
        // others
        assertEquals(IssueCode.INVALID_TYPE, code(Z.number(), "1"));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.number(), null));
        // longs for each
        assertEquals(1.0f, Z.float32().parse(1));
        assertEquals(1.0, Z.float64().parse(1));
        assertEquals(Long.MAX_VALUE, Z.int64().parse(Long.MAX_VALUE));
    }

    @Test
    void nodeKindsShouldBeNumberForAllVariants() {
        var number = com.github.leandroluk.zod.internal.NodeKind.NUMBER;
        assertEquals(number, Z.number().zodNode().kind());
        assertEquals(number, Z.coerce().number().zodNode().kind());
        assertEquals(number, Z.coerce().int32().zodNode().kind());
        assertEquals(number, Z.coerce().int64().zodNode().kind());
        assertEquals(number, Z.bigDecimal().zodNode().kind());
        assertEquals(com.github.leandroluk.zod.internal.NodeKind.BIG_INT, Z.bigInt().zodNode().kind());
    }

    @Test
    void jsonNumberNanShouldBeRejectedForFloats() {
        assertEquals(IssueCode.INVALID_TYPE, code(Z.number(), new JsonNumber("NaN")));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.float32(), new JsonNumber("Infinity")));
    }

    @Test
    void coercedNumbersShouldParseStringsAndFallThrough() {
        assertEquals(1.5, Z.coerce().number().parse(" 1.5 "));
        assertEquals(1.5f, Z.coerce().float32().parse("1.5"));
        assertEquals(2.0, Z.coerce().number().parse(2));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.coerce().number(), "abc"));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.coerce().number(), "NaN"));
        assertEquals(42, Z.coerce().int32().parse(" 42 "));
        assertEquals(7, Z.coerce().int32().parse(7));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.coerce().int32(), "4.2"));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.coerce().int32(), "xyz"));
        assertEquals(IssueCode.TOO_BIG, code(Z.coerce().int32(), "99999999999"));
        assertEquals(9007199254740993L, Z.coerce().int64().parse("9007199254740993"));
        assertEquals(5L, Z.coerce().int64().parse(5L));
        assertEquals(IssueCode.INVALID_TYPE, code(Z.coerce().int64(), "1.5"));
        // coercion preserves checks
        assertEquals(IssueCode.TOO_SMALL, code(Z.coerce().int32().min(10), "3"));
        // NumberFormatException path in CoercedIntNode: JsonNumber constructor rejecting?
        assertEquals(IssueCode.INVALID_TYPE, code(Z.coerce().int32(), ""));
    }
}
