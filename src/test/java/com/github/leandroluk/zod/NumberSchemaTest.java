package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.leandroluk.zod.json.JsonNumber;
import java.math.BigDecimal;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class NumberSchemaTest {

    // @spec REQ-PRIM-007
    @Test
    void integerSchemasShouldEnforceRangesRejectFractionalsAndPreserve64BitPrecision() {
        assertEquals(7, Z.int32().parse(7));
        assertEquals(3, Z.int32().parse(3.0));
        assertEquals(IssueCode.INVALID_TYPE,
                assertThrows(ZodException.class, () -> Z.int32().parse(1.5)).issues().getFirst().code());
        assertEquals(IssueCode.INVALID_TYPE,
                assertThrows(ZodException.class, () -> Z.int32().parse(Double.NaN)).issues().getFirst().code());
        assertEquals(IssueCode.TOO_BIG,
                assertThrows(ZodException.class, () -> Z.int32().parse(Double.POSITIVE_INFINITY)).issues().getFirst().code());
        assertEquals(IssueCode.TOO_SMALL,
                assertThrows(ZodException.class, () -> Z.int32().parse(Double.NEGATIVE_INFINITY)).issues().getFirst().code());

        assertEquals((byte) 127, Z.int8().parse(127));
        assertEquals(IssueCode.TOO_BIG,
                assertThrows(ZodException.class, () -> Z.int8().parse(128)).issues().getFirst().code());
        assertEquals(IssueCode.TOO_SMALL,
                assertThrows(ZodException.class, () -> Z.int8().parse(-129)).issues().getFirst().code());

        assertEquals(Long.MAX_VALUE, Z.int64().parseJson("9223372036854775807"));
        assertEquals(Long.MIN_VALUE, Z.int64().parseJson("-9223372036854775808"));
        assertEquals(IssueCode.TOO_BIG,
                assertThrows(ZodException.class, () -> Z.int64().parseJson("9223372036854775808")).issues().getFirst().code());
        assertEquals(IssueCode.TOO_BIG,
                assertThrows(ZodException.class, () -> Z.int64().parse(9223372036854775808.0d)).issues().getFirst().code());
        assertEquals(Long.MIN_VALUE, Z.int64().parse(-9223372036854775808.0d));
    }

    // @spec REQ-PRIM-007
    @Test
    void numericChecksBigIntAndBigDecimalShouldValidateCorrectly() {
        var score = Z.number().gt(0.0).lte(100.0).multipleOf(0.5);
        assertEquals(99.5, score.parse(99.5));
        assertEquals(IssueCode.TOO_SMALL,
                assertThrows(ZodException.class, () -> score.parse(0.0)).issues().getFirst().code());
        assertEquals(IssueCode.NOT_MULTIPLE_OF,
                assertThrows(ZodException.class, () -> score.parse(1.3)).issues().getFirst().code());

        var big = Z.bigInt().positive().multipleOf(BigInteger.TEN);
        assertEquals(new BigInteger("999999999999999999999990"),
                big.parse(new JsonNumber("999999999999999999999990")));
        assertEquals(IssueCode.NOT_MULTIPLE_OF,
                assertThrows(ZodException.class, () -> big.parse("15")).issues().getFirst().code());

        var dec = Z.bigDecimal().min(new BigDecimal("10.00")).max(new BigDecimal("20.00"));
        assertEquals(new BigDecimal("12.50"), dec.parse(new BigDecimal("12.50")));
        assertEquals(IssueCode.TOO_BIG,
                assertThrows(ZodException.class, () -> dec.parse(new BigDecimal("20.01"))).issues().getFirst().code());
    }
}
