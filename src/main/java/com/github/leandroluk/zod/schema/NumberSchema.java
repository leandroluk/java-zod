package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.CheckOption;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.json.JsonNumber;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Schema validating typed {@link Number} values ({@link Double}, {@link Float},
 * {@link Byte}, {@link Short}, {@link Integer}, {@link Long}).
 *
 * @param <T> target Java numeric type
 */
// @spec REQ-PRIM-007
// @spec REQ-PRIM-009
public final class NumberSchema<T extends Number> extends BaseSchema<T> {

    public enum NumberKind {
        BYTE(true, Byte.MIN_VALUE, Byte.MAX_VALUE),
        SHORT(true, Short.MIN_VALUE, Short.MAX_VALUE),
        INT(true, Integer.MIN_VALUE, Integer.MAX_VALUE),
        LONG(true, Long.MIN_VALUE, Long.MAX_VALUE),
        FLOAT(false, 0, 0),
        DOUBLE(false, 0, 0);

        private final boolean integer;
        private final long minInt;
        private final long maxInt;

        NumberKind(boolean integer, long minInt, long maxInt) {
            this.integer = integer;
            this.minInt = minInt;
            this.maxInt = maxInt;
        }

        public boolean isInteger() {
            return integer;
        }

        public Number minBound() {
            return switch (this) {
                case BYTE -> Byte.MIN_VALUE;
                case SHORT -> Short.MIN_VALUE;
                case INT -> Integer.MIN_VALUE;
                case LONG -> Long.MIN_VALUE;
                default -> null;
            };
        }

        public Number maxBound() {
            return switch (this) {
                case BYTE -> Byte.MAX_VALUE;
                case SHORT -> Short.MAX_VALUE;
                case INT -> Integer.MAX_VALUE;
                case LONG -> Long.MAX_VALUE;
                default -> null;
            };
        }
    }

    public enum CheckKind {
        GT, GTE, LT, LTE, MULTIPLE_OF
    }

    public record NumCheck<T extends Number>(CheckKind kind, T value, ErrorOverride override) {}

    private enum CoerceMode {
        NONE, FLOAT, INT, LONG
    }

    private final NumberKind numberKind;
    private final List<NumCheck<T>> checks;
    private final CoerceMode coerceMode;

    private NumberSchema(NumberKind numberKind, List<NumCheck<T>> checks, CoerceMode coerceMode, Meta meta) {
        super(createNode(numberKind, checks, coerceMode), meta);
        this.numberKind = numberKind;
        this.checks = List.copyOf(checks);
        this.coerceMode = coerceMode;
    }

    private static <T extends Number> Node createNode(NumberKind kind, List<NumCheck<T>> checks, CoerceMode coerceMode) {
        Node base = new NumberNode<>(kind, List.copyOf(checks));
        return switch (coerceMode) {
            case NONE -> base;
            case FLOAT -> new CoercedFloatNode(base);
            case INT -> new CoercedIntNode(base);
            case LONG -> new CoercedLongNode(base);
        };
    }

    public static NumberSchema<Double> number() {
        return new NumberSchema<>(NumberKind.DOUBLE, List.of(), CoerceMode.NONE, Meta.EMPTY);
    }

    public static NumberSchema<Double> float64() {
        return new NumberSchema<>(NumberKind.DOUBLE, List.of(), CoerceMode.NONE, Meta.EMPTY);
    }

    public static NumberSchema<Float> float32() {
        return new NumberSchema<>(NumberKind.FLOAT, List.of(), CoerceMode.NONE, Meta.EMPTY);
    }

    public static NumberSchema<Byte> int8() {
        return new NumberSchema<>(NumberKind.BYTE, List.of(), CoerceMode.NONE, Meta.EMPTY);
    }

    public static NumberSchema<Short> int16() {
        return new NumberSchema<>(NumberKind.SHORT, List.of(), CoerceMode.NONE, Meta.EMPTY);
    }

    public static NumberSchema<Integer> int32() {
        return new NumberSchema<>(NumberKind.INT, List.of(), CoerceMode.NONE, Meta.EMPTY);
    }

    public static NumberSchema<Long> int64() {
        return new NumberSchema<>(NumberKind.LONG, List.of(), CoerceMode.NONE, Meta.EMPTY);
    }

    static NumberSchema<Double> coercedFloat64() {
        return new NumberSchema<>(NumberKind.DOUBLE, List.of(), CoerceMode.FLOAT, Meta.EMPTY);
    }

    static NumberSchema<Float> coercedFloat32() {
        return new NumberSchema<>(NumberKind.FLOAT, List.of(), CoerceMode.FLOAT, Meta.EMPTY);
    }

    static NumberSchema<Integer> coercedInt32() {
        return new NumberSchema<>(NumberKind.INT, List.of(), CoerceMode.INT, Meta.EMPTY);
    }

    static NumberSchema<Long> coercedInt64() {
        return new NumberSchema<>(NumberKind.LONG, List.of(), CoerceMode.LONG, Meta.EMPTY);
    }

    public NumberKind numberKind() {
        return numberKind;
    }

    public List<NumCheck<T>> checks() {
        return checks;
    }

    public boolean isCoerced() {
        return coerceMode != CoerceMode.NONE;
    }

    // @spec REQ-PRIM-007
    public NumberSchema<T> gt(T min, CheckOption... opts) {
        return appendCheck(new NumCheck<>(CheckKind.GT, Objects.requireNonNull(min, "min"), CheckOption.combine(opts)));
    }

    // @spec REQ-PRIM-007
    public NumberSchema<T> gte(T min, CheckOption... opts) {
        return appendCheck(new NumCheck<>(CheckKind.GTE, Objects.requireNonNull(min, "min"), CheckOption.combine(opts)));
    }

    // @spec REQ-PRIM-007
    public NumberSchema<T> min(T min, CheckOption... opts) {
        return gte(min, opts);
    }

    // @spec REQ-PRIM-007
    public NumberSchema<T> lt(T max, CheckOption... opts) {
        return appendCheck(new NumCheck<>(CheckKind.LT, Objects.requireNonNull(max, "max"), CheckOption.combine(opts)));
    }

    // @spec REQ-PRIM-007
    public NumberSchema<T> lte(T max, CheckOption... opts) {
        return appendCheck(new NumCheck<>(CheckKind.LTE, Objects.requireNonNull(max, "max"), CheckOption.combine(opts)));
    }

    // @spec REQ-PRIM-007
    public NumberSchema<T> max(T max, CheckOption... opts) {
        return lte(max, opts);
    }

    // @spec REQ-PRIM-007
    public NumberSchema<T> positive(CheckOption... opts) {
        return gt(zeroValue(), opts);
    }

    // @spec REQ-PRIM-007
    public NumberSchema<T> nonNegative(CheckOption... opts) {
        return gte(zeroValue(), opts);
    }

    // @spec REQ-PRIM-007
    public NumberSchema<T> negative(CheckOption... opts) {
        return lt(zeroValue(), opts);
    }

    // @spec REQ-PRIM-007
    public NumberSchema<T> nonPositive(CheckOption... opts) {
        return lte(zeroValue(), opts);
    }

    // @spec REQ-PRIM-007
    public NumberSchema<T> multipleOf(T divisor, CheckOption... opts) {
        return appendCheck(new NumCheck<>(CheckKind.MULTIPLE_OF, Objects.requireNonNull(divisor, "divisor"), CheckOption.combine(opts)));
    }

    // @spec REQ-PIPE-009
    public NumberSchema<T> step(T divisor, CheckOption... opts) {
        return multipleOf(divisor, opts);
    }

    // @spec REQ-PIPE-009
    @SuppressWarnings("unchecked")
    public NumberSchema<T> safe(CheckOption... opts) {
        if (numberKind == NumberKind.LONG) {
            return gte((T) Long.valueOf(-(1L << 53) + 1L), opts).lte((T) Long.valueOf((1L << 53) - 1L), opts);
        }
        if (numberKind == NumberKind.DOUBLE) {
            return gte((T) Double.valueOf(-((1L << 53) - 1L)), opts).lte((T) Double.valueOf((1L << 53) - 1L), opts);
        }
        return this;
    }

    // @spec REQ-PIPE-009
    public NumberSchema<T> finite() {
        return this;
    }

    public NumberSchema<T> meta(Consumer<MetaBuilder> configure) {
        return new NumberSchema<>(numberKind, checks, coerceMode, applyMeta(getMeta(), configure));
    }

    public NumberSchema<T> error(String message) {
        return new NumberSchema<>(numberKind, checks, coerceMode, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public NumberSchema<T> errorFn(Function<ZodIssue, String> fn) {
        return new NumberSchema<>(numberKind, checks, coerceMode, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private NumberSchema<T> appendCheck(NumCheck<T> check) {
        List<NumCheck<T>> next = new ArrayList<>(checks);
        next.add(check);
        return new NumberSchema<>(numberKind, next, coerceMode, getMeta());
    }

    @SuppressWarnings("unchecked")
    private T zeroValue() {
        Number zero = switch (numberKind) {
            case BYTE -> Byte.valueOf((byte) 0);
            case SHORT -> Short.valueOf((short) 0);
            case INT -> Integer.valueOf(0);
            case LONG -> Long.valueOf(0L);
            case FLOAT -> Float.valueOf(0.0f);
            case DOUBLE -> Double.valueOf(0.0d);
        };
        return (T) zero;
    }

    private enum ConvStatus {
        OK, INVALID, TOO_SMALL, TOO_BIG
    }

    private record ConvResult(ConvStatus status, Number value) {}

    private record NumberNode<T extends Number>(NumberKind numberKind, List<NumCheck<T>> checks) implements Node {

        @Override
        public Object parse(ParseContext ctx, Object input) {
            ConvResult conv = convert(numberKind, input);
            switch (conv.status()) {
                case TOO_SMALL -> {
                    ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                            .origin("number")
                            .minimum(numberKind.minBound())
                            .inclusive(true)
                            .input(input));
                    return ParseContext.FAILED;
                }
                case TOO_BIG -> {
                    ctx.addIssue(ZodIssue.builder(IssueCode.TOO_BIG)
                            .origin("number")
                            .maximum(numberKind.maxBound())
                            .inclusive(true)
                            .input(input));
                    return ParseContext.FAILED;
                }
                case INVALID -> {
                    ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                            .expected("number")
                            .input(input));
                    return ParseContext.FAILED;
                }
                case OK -> {
                    // continue
                }
            }

            Number val = conv.value();
            if (!numberKind.isInteger()) {
                double d = val.doubleValue();
                if (Double.isNaN(d) || Double.isInfinite(d)) {
                    ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                            .expected("number")
                            .input(input));
                    return ParseContext.FAILED;
                }
            }

            boolean allOk = true;
            for (NumCheck<T> ch : checks) {
                ctx.checkCancelled();
                int mark = ctx.beginCheck(ch.override());
                switch (ch.kind()) {
                    case GT -> {
                        if (compareNumbers(numberKind, val, ch.value()) <= 0) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                                    .origin("number")
                                    .minimum(ch.value())
                                    .inclusive(false)
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case GTE -> {
                        if (compareNumbers(numberKind, val, ch.value()) < 0) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                                    .origin("number")
                                    .minimum(ch.value())
                                    .inclusive(true)
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case LT -> {
                        if (compareNumbers(numberKind, val, ch.value()) >= 0) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_BIG)
                                    .origin("number")
                                    .maximum(ch.value())
                                    .inclusive(false)
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case LTE -> {
                        if (compareNumbers(numberKind, val, ch.value()) > 0) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_BIG)
                                    .origin("number")
                                    .maximum(ch.value())
                                    .inclusive(true)
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case MULTIPLE_OF -> {
                        if (!isMultipleOf(numberKind, val, ch.value())) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.NOT_MULTIPLE_OF)
                                    .divisor(ch.value())
                                    .input(val));
                            allOk = false;
                        }
                    }
                }
                if (ctx.endCheck(mark, ch.override())) {
                    return ParseContext.FAILED;
                }
                if (!allOk && ctx.shouldAbort()) {
                    break;
                }
            }

            return allOk ? val : ParseContext.FAILED;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.NUMBER;
        }
    }

    private static int compareNumbers(NumberKind kind, Number a, Number b) {
        if (kind.isInteger()) {
            return Long.compare(a.longValue(), b.longValue());
        }
        return Double.compare(a.doubleValue(), b.doubleValue());
    }

    private static boolean isMultipleOf(NumberKind kind, Number val, Number divisor) {
        if (kind.isInteger()) {
            long d = divisor.longValue();
            return d != 0 && (val.longValue() % d) == 0;
        }
        double d = divisor.doubleValue();
        if (d == 0.0) {
            return false;
        }
        double v = val.doubleValue();
        double rem = Math.IEEEremainder(v, d);
        return Math.abs(rem) < 1e-9;
    }

    private static ConvResult convert(NumberKind kind, Object input) {
        if (input == null) {
            return new ConvResult(ConvStatus.INVALID, null);
        }
        if (input instanceof JsonNumber jn) {
            return convertText(kind, jn.raw());
        }
        if (input instanceof BigInteger bi) {
            return convertBigInteger(kind, bi);
        }
        if (input instanceof BigDecimal bd) {
            return convertBigDecimal(kind, bd);
        }
        if (input instanceof Byte || input instanceof Short || input instanceof Integer || input instanceof Long) {
            return convertLong(kind, ((Number) input).longValue());
        }
        if (input instanceof Float f) {
            return convertDouble(kind, f.doubleValue());
        }
        if (input instanceof Double d) {
            return convertDouble(kind, d);
        }
        return new ConvResult(ConvStatus.INVALID, null);
    }

    private static ConvResult convertText(NumberKind kind, String raw) {
        if (!kind.isInteger()) {
            try {
                double d = Double.parseDouble(raw);
                if (Double.isNaN(d) || Double.isInfinite(d)) {
                    return new ConvResult(ConvStatus.INVALID, null);
                }
                return kind == NumberKind.FLOAT
                        ? new ConvResult(ConvStatus.OK, (float) d)
                        : new ConvResult(ConvStatus.OK, d);
            } catch (NumberFormatException e) {
                return new ConvResult(ConvStatus.INVALID, null);
            }
        }
        try {
            return convertBigDecimal(kind, new BigDecimal(raw));
        } catch (NumberFormatException e) {
            return new ConvResult(ConvStatus.INVALID, null);
        }
    }

    private static ConvResult convertBigDecimal(NumberKind kind, BigDecimal bd) {
        if (!kind.isInteger()) {
            double d = bd.doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                return new ConvResult(ConvStatus.INVALID, null);
            }
            return kind == NumberKind.FLOAT
                    ? new ConvResult(ConvStatus.OK, (float) d)
                    : new ConvResult(ConvStatus.OK, d);
        }
        BigDecimal stripped = bd.stripTrailingZeros();
        if (stripped.scale() > 0) {
            return new ConvResult(ConvStatus.INVALID, null);
        }
        return convertBigInteger(kind, stripped.toBigIntegerExact());
    }

    private static ConvResult convertBigInteger(NumberKind kind, BigInteger bi) {
        if (!kind.isInteger()) {
            double d = bi.doubleValue();
            if (Double.isInfinite(d)) {
                return new ConvResult(ConvStatus.INVALID, null);
            }
            return kind == NumberKind.FLOAT
                    ? new ConvResult(ConvStatus.OK, (float) d)
                    : new ConvResult(ConvStatus.OK, d);
        }
        if (bi.compareTo(BigInteger.valueOf(kind.minInt)) < 0) {
            return new ConvResult(ConvStatus.TOO_SMALL, null);
        }
        if (bi.compareTo(BigInteger.valueOf(kind.maxInt)) > 0) {
            return new ConvResult(ConvStatus.TOO_BIG, null);
        }
        return convertLong(kind, bi.longValueExact());
    }

    private static ConvResult convertDouble(NumberKind kind, double d) {
        if (!kind.isInteger()) {
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                return new ConvResult(ConvStatus.INVALID, null);
            }
            if (kind == NumberKind.FLOAT) {
                float f = (float) d;
                if (Float.isInfinite(f)) {
                    return new ConvResult(ConvStatus.INVALID, null);
                }
                return new ConvResult(ConvStatus.OK, f);
            }
            return new ConvResult(ConvStatus.OK, d);
        }
        if (Double.isNaN(d)) {
            return new ConvResult(ConvStatus.INVALID, null);
        }
        if (d == Double.POSITIVE_INFINITY) {
            return new ConvResult(ConvStatus.TOO_BIG, null);
        }
        if (d == Double.NEGATIVE_INFINITY) {
            return new ConvResult(ConvStatus.TOO_SMALL, null);
        }
        if (d != Math.rint(d)) {
            return new ConvResult(ConvStatus.INVALID, null);
        }
        if (d < -9223372036854775808.0d) {
            return new ConvResult(ConvStatus.TOO_SMALL, null);
        }
        if (d >= 9223372036854775808.0d) {
            return new ConvResult(ConvStatus.TOO_BIG, null);
        }
        return convertLong(kind, (long) d);
    }

    private static ConvResult convertLong(NumberKind kind, long val) {
        return switch (kind) {
            case BYTE -> val < Byte.MIN_VALUE ? new ConvResult(ConvStatus.TOO_SMALL, null)
                    : val > Byte.MAX_VALUE ? new ConvResult(ConvStatus.TOO_BIG, null)
                    : new ConvResult(ConvStatus.OK, (byte) val);
            case SHORT -> val < Short.MIN_VALUE ? new ConvResult(ConvStatus.TOO_SMALL, null)
                    : val > Short.MAX_VALUE ? new ConvResult(ConvStatus.TOO_BIG, null)
                    : new ConvResult(ConvStatus.OK, (short) val);
            case INT -> val < Integer.MIN_VALUE ? new ConvResult(ConvStatus.TOO_SMALL, null)
                    : val > Integer.MAX_VALUE ? new ConvResult(ConvStatus.TOO_BIG, null)
                    : new ConvResult(ConvStatus.OK, (int) val);
            case LONG -> new ConvResult(ConvStatus.OK, val);
            case FLOAT -> new ConvResult(ConvStatus.OK, (float) val);
            case DOUBLE -> new ConvResult(ConvStatus.OK, (double) val);
        };
    }

    private record CoercedFloatNode(Node inner) implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            if (input instanceof String s) {
                try {
                    return inner.parse(ctx, Double.parseDouble(s.trim()));
                } catch (NumberFormatException ignored) {
                    // Fall through to inner
                }
            }
            return inner.parse(ctx, input);
        }

        @Override
        public NodeKind kind() {
            return NodeKind.NUMBER;
        }
    }

    private record CoercedIntNode(Node inner) implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            if (input instanceof String s) {
                try {
                    return inner.parse(ctx, new JsonNumber(s.trim()));
                } catch (NumberFormatException ignored) {
                    // Fall through
                }
            }
            return inner.parse(ctx, input);
        }

        @Override
        public NodeKind kind() {
            return NodeKind.NUMBER;
        }
    }

    private record CoercedLongNode(Node inner) implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            if (input instanceof String s) {
                return inner.parse(ctx, new JsonNumber(s.trim()));
            }
            return inner.parse(ctx, input);
        }

        @Override
        public NodeKind kind() {
            return NodeKind.NUMBER;
        }
    }
}
