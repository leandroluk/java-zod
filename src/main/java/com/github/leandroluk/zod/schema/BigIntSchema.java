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
 * Schema validating arbitrary-precision {@link BigInteger} values.
 */
// @spec REQ-PRIM-007
// @spec REQ-PRIM-009
public final class BigIntSchema extends BaseSchema<BigInteger> {

    private enum CheckKind {
        GT, GTE, LT, LTE, MULTIPLE_OF
    }

    private record BigIntCheck(CheckKind kind, BigInteger value, ErrorOverride override) {}

    private final List<BigIntCheck> checks;

    public BigIntSchema() {
        this(List.of(), Meta.EMPTY);
    }

    private BigIntSchema(List<BigIntCheck> checks, Meta meta) {
        super(new BigIntNode(List.copyOf(checks)), meta);
        this.checks = List.copyOf(checks);
    }

    public BigIntSchema gt(BigInteger min, CheckOption... opts) {
        return appendCheck(new BigIntCheck(CheckKind.GT, Objects.requireNonNull(min, "min"), CheckOption.combine(opts)));
    }

    public BigIntSchema gte(BigInteger min, CheckOption... opts) {
        return appendCheck(new BigIntCheck(CheckKind.GTE, Objects.requireNonNull(min, "min"), CheckOption.combine(opts)));
    }

    public BigIntSchema min(BigInteger min, CheckOption... opts) {
        return gte(min, opts);
    }

    public BigIntSchema lt(BigInteger max, CheckOption... opts) {
        return appendCheck(new BigIntCheck(CheckKind.LT, Objects.requireNonNull(max, "max"), CheckOption.combine(opts)));
    }

    public BigIntSchema lte(BigInteger max, CheckOption... opts) {
        return appendCheck(new BigIntCheck(CheckKind.LTE, Objects.requireNonNull(max, "max"), CheckOption.combine(opts)));
    }

    public BigIntSchema max(BigInteger max, CheckOption... opts) {
        return lte(max, opts);
    }

    public BigIntSchema positive(CheckOption... opts) {
        return gt(BigInteger.ZERO, opts);
    }

    public BigIntSchema nonNegative(CheckOption... opts) {
        return gte(BigInteger.ZERO, opts);
    }

    public BigIntSchema negative(CheckOption... opts) {
        return lt(BigInteger.ZERO, opts);
    }

    public BigIntSchema nonPositive(CheckOption... opts) {
        return lte(BigInteger.ZERO, opts);
    }

    public BigIntSchema multipleOf(BigInteger divisor, CheckOption... opts) {
        return appendCheck(new BigIntCheck(CheckKind.MULTIPLE_OF, Objects.requireNonNull(divisor, "divisor"), CheckOption.combine(opts)));
    }

    public BigIntSchema meta(Consumer<MetaBuilder> configure) {
        return new BigIntSchema(checks, applyMeta(getMeta(), configure));
    }

    public BigIntSchema error(String message) {
        return new BigIntSchema(checks, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public BigIntSchema errorFn(Function<ZodIssue, String> fn) {
        return new BigIntSchema(checks, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private BigIntSchema appendCheck(BigIntCheck check) {
        List<BigIntCheck> next = new ArrayList<>(checks);
        next.add(check);
        return new BigIntSchema(next, getMeta());
    }

    private record BigIntNode(List<BigIntCheck> checks) implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            BigInteger val = convert(input);
            if (val == null) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("bigint")
                        .input(input));
                return ParseContext.FAILED;
            }

            boolean allOk = true;
            for (BigIntCheck ch : checks) {
                ctx.checkCancelled();
                int mark = ctx.beginCheck(ch.override());
                switch (ch.kind()) {
                    case GT -> {
                        if (val.compareTo(ch.value()) <= 0) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                                    .origin("bigint")
                                    .minimum(ch.value())
                                    .inclusive(false)
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case GTE -> {
                        if (val.compareTo(ch.value()) < 0) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                                    .origin("bigint")
                                    .minimum(ch.value())
                                    .inclusive(true)
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case LT -> {
                        if (val.compareTo(ch.value()) >= 0) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_BIG)
                                    .origin("bigint")
                                    .maximum(ch.value())
                                    .inclusive(false)
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case LTE -> {
                        if (val.compareTo(ch.value()) > 0) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_BIG)
                                    .origin("bigint")
                                    .maximum(ch.value())
                                    .inclusive(true)
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case MULTIPLE_OF -> {
                        if (ch.value().signum() == 0 || !val.mod(ch.value().abs()).equals(BigInteger.ZERO)) {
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

        private static BigInteger convert(Object input) {
            if (input instanceof BigInteger bi) {
                return bi;
            }
            if (input instanceof JsonNumber jn) {
                try {
                    return jn.bigIntegerValue();
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            if (input instanceof String s) {
                try {
                    return new BigInteger(s.trim(), 10);
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            if (input instanceof Byte || input instanceof Short || input instanceof Integer || input instanceof Long) {
                return BigInteger.valueOf(((Number) input).longValue());
            }
            if (input instanceof Double d && !Double.isNaN(d) && !Double.isInfinite(d) && d == Math.rint(d)) {
                return BigDecimal.valueOf(d).toBigIntegerExact();
            }
            if (input instanceof BigDecimal bd) {
                BigDecimal stripped = bd.stripTrailingZeros();
                if (stripped.scale() <= 0) {
                    return stripped.toBigIntegerExact();
                }
            }
            return null;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.BIG_INT;
        }
    }
}
