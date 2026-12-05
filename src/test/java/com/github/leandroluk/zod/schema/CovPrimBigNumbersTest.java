package com.github.leandroluk.zod.schema;

import static com.github.leandroluk.zod.schema.CovPrimSupport.code;
import static com.github.leandroluk.zod.schema.CovPrimSupport.first;
import static com.github.leandroluk.zod.schema.CovPrimSupport.issues;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.ParseOptions;
import com.github.leandroluk.zod.Z;
import com.github.leandroluk.zod.json.JsonNumber;
import java.math.BigDecimal;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class CovPrimBigNumbersTest {

    private static BigInteger bi(long v) {
        return BigInteger.valueOf(v);
    }

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    @Test
    void bigIntChecksShouldReportBoundariesAndMetadata() {
        var gt = Z.bigInt().gt(bi(5));
        assertEquals(bi(6), gt.parse(bi(6)));
        var a = first(gt, bi(5));
        assertEquals(IssueCode.TOO_SMALL, a.code());
        assertEquals("bigint", a.origin());
        assertFalse(a.inclusive());
        assertEquals(bi(5), a.minimum());

        assertEquals(bi(5), Z.bigInt().gte(bi(5)).parse(bi(5)));
        assertEquals(IssueCode.TOO_SMALL, code(Z.bigInt().gte(bi(5)), bi(4)));
        assertEquals(IssueCode.TOO_SMALL, code(Z.bigInt().min(bi(5)), bi(4)));

        var lt = Z.bigInt().lt(bi(5));
        assertEquals(bi(4), lt.parse(bi(4)));
        var b = first(lt, bi(5));
        assertEquals(IssueCode.TOO_BIG, b.code());
        assertEquals(bi(5), b.maximum());
        assertFalse(b.inclusive());

        assertEquals(bi(5), Z.bigInt().lte(bi(5)).parse(bi(5)));
        assertEquals(IssueCode.TOO_BIG, code(Z.bigInt().lte(bi(5)), bi(6)));
        assertEquals(IssueCode.TOO_BIG, code(Z.bigInt().max(bi(5)), bi(6)));

        var mo = Z.bigInt().multipleOf(bi(3));
        assertEquals(bi(-9), mo.parse(bi(-9)));
        var c = first(mo, bi(10));
        assertEquals(IssueCode.NOT_MULTIPLE_OF, c.code());
        assertEquals(bi(3), c.divisor());
        assertEquals(bi(9), Z.bigInt().multipleOf(bi(-3)).parse(bi(9)));
        assertEquals(IssueCode.NOT_MULTIPLE_OF, code(Z.bigInt().multipleOf(BigInteger.ZERO), bi(1)));

        assertEquals(bi(1), Z.bigInt().positive().parse(bi(1)));
        assertEquals(IssueCode.TOO_SMALL, code(Z.bigInt().positive(), BigInteger.ZERO));
        assertEquals(BigInteger.ZERO, Z.bigInt().nonNegative().parse(BigInteger.ZERO));
        assertEquals(IssueCode.TOO_SMALL, code(Z.bigInt().nonNegative(), bi(-1)));
        assertEquals(bi(-1), Z.bigInt().negative().parse(bi(-1)));
        assertEquals(IssueCode.TOO_BIG, code(Z.bigInt().negative(), BigInteger.ZERO));
        assertEquals(BigInteger.ZERO, Z.bigInt().nonPositive().parse(BigInteger.ZERO));
        assertEquals(IssueCode.TOO_BIG, code(Z.bigInt().nonPositive(), bi(1)));
    }

    @Test
    void bigIntShouldConvertInputTypes() {
        var s = Z.bigInt();
        assertEquals(bi(7), s.parse((byte) 7));
        assertEquals(bi(7), s.parse((short) 7));
        assertEquals(bi(7), s.parse(7));
        assertEquals(bi(7), s.parse(7L));
        assertEquals(bi(7), s.parse(" 7 "));
        assertEquals(bi(7), s.parse(7.0));
        assertEquals(bi(7), s.parse(new JsonNumber("7")));
        assertEquals(bi(7), s.parse(bd("7.00")));
        assertEquals(new BigInteger("100"), s.parse(bd("1E+2")));
        assertEquals(new BigInteger("12345678901234567890"), s.parseJson("12345678901234567890"));
        assertEquals(IssueCode.INVALID_TYPE, code(s, "abc"));
        assertEquals(IssueCode.INVALID_TYPE, code(s, new JsonNumber("1.5")));
        assertEquals(IssueCode.INVALID_TYPE, code(s, 1.5));
        assertEquals(IssueCode.INVALID_TYPE, code(s, Double.NaN));
        assertEquals(IssueCode.INVALID_TYPE, code(s, Double.POSITIVE_INFINITY));
        assertEquals(IssueCode.INVALID_TYPE, code(s, bd("1.5")));
        assertEquals(IssueCode.INVALID_TYPE, code(s, 1.5f));
        assertEquals(IssueCode.INVALID_TYPE, code(s, null));
        assertEquals("bigint", first(s, true).expected());
        // coerce namespace delegates to the same schema
        assertEquals(bi(9), Z.coerce().bigInt().parse("9"));
    }

    @Test
    void bigIntMessagesMetaAndAbortShouldWork() {
        assertEquals("low", first(Z.bigInt().gt(bi(5), Z.message("low")), bi(1)).message());
        assertEquals("boom", first(Z.bigInt().error("boom"), "x").message());
        assertEquals("fn x", first(Z.bigInt().errorFn(i -> "fn " + i.input()), "x").message());
        var m = Z.bigInt().meta(b -> b.title("big"));
        assertEquals("big", m.getMeta().title());
        assertEquals(bi(1), m.parse(1));
        var abort = Z.bigInt().gt(bi(5), Z.abort(true)).multipleOf(bi(3));
        assertEquals(1, issues(abort, bi(1)).size());
        var plain = Z.bigInt().gt(bi(5)).multipleOf(bi(3));
        assertEquals(2, issues(plain, bi(1)).size());
        assertEquals(1, plain.safeParse(bi(1), ParseOptions.abortEarly(true)).error().issues().size());
        assertThrows(NullPointerException.class, () -> Z.bigInt().gt(null));
        assertThrows(NullPointerException.class, () -> Z.bigInt().gte(null));
        assertThrows(NullPointerException.class, () -> Z.bigInt().lt(null));
        assertThrows(NullPointerException.class, () -> Z.bigInt().lte(null));
        assertThrows(NullPointerException.class, () -> Z.bigInt().multipleOf(null));
    }

    @Test
    void bigDecimalChecksShouldReportBoundariesAndMetadata() {
        var gt = Z.bigDecimal().gt(bd("1.5"));
        assertEquals(bd("1.6"), gt.parse(bd("1.6")));
        var a = first(gt, bd("1.5"));
        assertEquals(IssueCode.TOO_SMALL, a.code());
        assertEquals("number", a.origin());
        assertFalse(a.inclusive());
        assertEquals(bd("1.5"), a.minimum());

        assertEquals(bd("1.50"), Z.bigDecimal().gte(bd("1.5")).parse(bd("1.50")));
        assertEquals(IssueCode.TOO_SMALL, code(Z.bigDecimal().gte(bd("1.5")), bd("1.4")));
        assertEquals(IssueCode.TOO_SMALL, code(Z.bigDecimal().min(bd("1.5")), bd("1.4")));

        var lt = Z.bigDecimal().lt(bd("1.5"));
        assertEquals(bd("1.4"), lt.parse(bd("1.4")));
        var b = first(lt, bd("1.5"));
        assertEquals(IssueCode.TOO_BIG, b.code());
        assertEquals(bd("1.5"), b.maximum());

        assertEquals(bd("1.5"), Z.bigDecimal().lte(bd("1.5")).parse(bd("1.5")));
        assertEquals(IssueCode.TOO_BIG, code(Z.bigDecimal().lte(bd("1.5")), bd("1.6")));
        assertEquals(IssueCode.TOO_BIG, code(Z.bigDecimal().max(bd("1.5")), bd("1.6")));

        var mo = Z.bigDecimal().multipleOf(bd("0.25"));
        assertEquals(bd("0.75"), mo.parse(bd("0.75")));
        var c = first(mo, bd("0.8"));
        assertEquals(IssueCode.NOT_MULTIPLE_OF, c.code());
        assertEquals(bd("0.25"), c.divisor());
        assertEquals(IssueCode.NOT_MULTIPLE_OF, code(Z.bigDecimal().multipleOf(BigDecimal.ZERO), bd("1")));

        assertEquals(bd("0.1"), Z.bigDecimal().positive().parse(bd("0.1")));
        assertEquals(IssueCode.TOO_SMALL, code(Z.bigDecimal().positive(), BigDecimal.ZERO));
        assertEquals(BigDecimal.ZERO, Z.bigDecimal().nonNegative().parse(BigDecimal.ZERO));
        assertEquals(IssueCode.TOO_SMALL, code(Z.bigDecimal().nonNegative(), bd("-0.1")));
        assertEquals(bd("-0.1"), Z.bigDecimal().negative().parse(bd("-0.1")));
        assertEquals(IssueCode.TOO_BIG, code(Z.bigDecimal().negative(), BigDecimal.ZERO));
        assertEquals(BigDecimal.ZERO, Z.bigDecimal().nonPositive().parse(BigDecimal.ZERO));
        assertEquals(IssueCode.TOO_BIG, code(Z.bigDecimal().nonPositive(), bd("0.1")));
    }

    @Test
    void bigDecimalShouldConvertInputTypes() {
        var s = Z.bigDecimal();
        assertEquals(bd("7"), s.parse(bi(7)));
        assertEquals(bd("7"), s.parse((byte) 7));
        assertEquals(bd("7"), s.parse((short) 7));
        assertEquals(bd("7"), s.parse(7));
        assertEquals(bd("7"), s.parse(7L));
        assertEquals(bd("1.25"), s.parse(new JsonNumber("1.25")));
        assertEquals(bd("1.5"), s.parse(1.5f));
        assertEquals(bd("2.5"), s.parse(2.5));
        assertEquals(bd("1234.5"), s.parseJson("1234.5"));
        assertEquals(IssueCode.INVALID_TYPE, code(s, new JsonNumber("zz")));
        assertEquals(IssueCode.INVALID_TYPE, code(s, Float.NaN));
        assertEquals(IssueCode.INVALID_TYPE, code(s, Float.POSITIVE_INFINITY));
        assertEquals(IssueCode.INVALID_TYPE, code(s, Double.NaN));
        assertEquals(IssueCode.INVALID_TYPE, code(s, Double.NEGATIVE_INFINITY));
        assertEquals(IssueCode.INVALID_TYPE, code(s, "1.5"));
        assertEquals(IssueCode.INVALID_TYPE, code(s, null));
        assertEquals("number", first(s, true).expected());
    }

    @Test
    void bigDecimalMessagesMetaAndAbortShouldWork() {
        assertEquals("low", first(Z.bigDecimal().gt(bd("5"), Z.message("low")), bd("1")).message());
        assertEquals("boom", first(Z.bigDecimal().error("boom"), "x").message());
        assertEquals("fn x", first(Z.bigDecimal().errorFn(i -> "fn " + i.input()), "x").message());
        var m = Z.bigDecimal().meta(b -> b.description("dec"));
        assertEquals("dec", m.getMeta().description());
        assertEquals(bd("1"), m.parse(bd("1")));
        var abort = Z.bigDecimal().gt(bd("5"), Z.abort(true)).multipleOf(bd("3"));
        assertEquals(1, issues(abort, bd("1")).size());
        var plain = Z.bigDecimal().gt(bd("5")).multipleOf(bd("3"));
        assertEquals(2, issues(plain, bd("1")).size());
        assertEquals(1, plain.safeParse(bd("1"), ParseOptions.abortEarly(true)).error().issues().size());
        assertThrows(NullPointerException.class, () -> Z.bigDecimal().gt(null));
        assertThrows(NullPointerException.class, () -> Z.bigDecimal().gte(null));
        assertThrows(NullPointerException.class, () -> Z.bigDecimal().lt(null));
        assertThrows(NullPointerException.class, () -> Z.bigDecimal().lte(null));
        assertThrows(NullPointerException.class, () -> Z.bigDecimal().multipleOf(null));
    }
}
