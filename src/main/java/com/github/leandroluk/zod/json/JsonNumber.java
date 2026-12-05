package com.github.leandroluk.zod.json;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Objects;

/**
 * Precision-preserving JSON number wrapper for integers outside exact IEEE-754 {@code double} range.
 */
// @spec REQ-CORE-003
public final class JsonNumber extends Number {
    private final String raw;

    public JsonNumber(String raw) {
        this.raw = Objects.requireNonNull(raw, "raw");
    }

    public String raw() {
        return raw;
    }

    public BigInteger bigIntegerValue() {
        return new BigInteger(raw);
    }

    public BigDecimal bigDecimalValue() {
        return new BigDecimal(raw);
    }

    @Override
    public int intValue() {
        return bigDecimalValue().intValue();
    }

    @Override
    public long longValue() {
        return bigDecimalValue().longValue();
    }

    @Override
    public float floatValue() {
        return Float.parseFloat(raw);
    }

    @Override
    public double doubleValue() {
        return Double.parseDouble(raw);
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof JsonNumber other && raw.equals(other.raw);
    }

    @Override
    public int hashCode() {
        return raw.hashCode();
    }

    @Override
    public String toString() {
        return raw;
    }
}
