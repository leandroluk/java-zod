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
 * Schema validating arbitrary-precision {@link BigDecimal} values.
 */
// @spec REQ-PRIM-007
// @spec REQ-PRIM-009
public final class BigDecimalSchema extends BaseSchema<BigDecimal> {

    private enum CheckKind {
        GT, GTE, LT, LTE, MULTIPLE_OF
    }

    private record DecimalCheck(CheckKind kind, BigDecimal value, ErrorOverride override) {}

    private final List<DecimalCheck> checks;

    public BigDecimalSchema() {
        this(List.of(), Meta.EMPTY);
    }

    private BigDecimalSchema(List<DecimalCheck> checks, Meta meta) {
        super(new BigDecimalNode(List.copyOf(checks)), meta);
        this.checks = List.copyOf(checks);
    }

    public BigDecimalSchema gt(BigDecimal min, CheckOption... opts) {
        return appendCheck(new DecimalCheck(CheckKind.GT, Objects.requireNonNull(min, "min"), CheckOption.combine(opts)));
    }

    public BigDecimalSchema gte(BigDecimal min, CheckOption... opts) {
        return appendCheck(new DecimalCheck(CheckKind.GTE, Objects.requireNonNull(min, "min"), CheckOption.combine(opts)));
    }

    public BigDecimalSchema min(BigDecimal min, CheckOption... opts) {
        return gte(min, opts);
    }

    public BigDecimalSchema lt(BigDecimal max, CheckOption... opts) {
        return appendCheck(new DecimalCheck(CheckKind.LT, Objects.requireNonNull(max, "max"), CheckOption.combine(opts)));
    }

    public BigDecimalSchema lte(BigDecimal max, CheckOption... opts) {
        return appendCheck(new DecimalCheck(CheckKind.LTE, Objects.requireNonNull(max, "max"), CheckOption.combine(opts)));
    }

    public BigDecimalSchema max(BigDecimal max, CheckOption... opts) {
        return lte(max, opts);
    }

    public BigDecimalSchema positive(CheckOption... opts) {
        return gt(BigDecimal.ZERO, opts);
    }

    public BigDecimalSchema nonNegative(CheckOption... opts) {
        return gte(BigDecimal.ZERO, opts);
    }

    public BigDecimalSchema negative(CheckOption... opts) {
        return lt(BigDecimal.ZERO, opts);
    }

    public BigDecimalSchema nonPositive(CheckOption... opts) {
        return lte(BigDecimal.ZERO, opts);
    }

    public BigDecimalSchema multipleOf(BigDecimal divisor, CheckOption... opts) {
        return appendCheck(new DecimalCheck(CheckKind.MULTIPLE_OF, Objects.requireNonNull(divisor, "divisor"), CheckOption.combine(opts)));
    }

    public BigDecimalSchema meta(Consumer<MetaBuilder> configure) {
        return new BigDecimalSchema(checks, applyMeta(getMeta(), configure));
    }

    public BigDecimalSchema error(String message) {
        return new BigDecimalSchema(checks, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public BigDecimalSchema errorFn(Function<ZodIssue, String> fn) {
        return new BigDecimalSchema(checks, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private BigDecimalSchema appendCheck(DecimalCheck check) {
        List<DecimalCheck> next = new ArrayList<>(checks);
        next.add(check);
        return new BigDecimalSchema(next, getMeta());
    }

    private record BigDecimalNode(List<DecimalCheck> checks) implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            BigDecimal val = convert(input);
            if (val == null) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("number")
                        .input(input));
                return ParseContext.FAILED;
            }

            boolean allOk = true;
            for (DecimalCheck ch : checks) {
                ctx.checkCancelled();
                int mark = ctx.beginCheck(ch.override());
                switch (ch.kind()) {
                    case GT -> {
                        if (val.compareTo(ch.value()) <= 0) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                                    .origin("number")
                                    .minimum(ch.value())
                                    .inclusive(false)
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case GTE -> {
                        if (val.compareTo(ch.value()) < 0) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                                    .origin("number")
                                    .minimum(ch.value())
                                    .inclusive(true)
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case LT -> {
                        if (val.compareTo(ch.value()) >= 0) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_BIG)
                                    .origin("number")
                                    .maximum(ch.value())
                                    .inclusive(false)
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case LTE -> {
                        if (val.compareTo(ch.value()) > 0) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_BIG)
                                    .origin("number")
                                    .maximum(ch.value())
                                    .inclusive(true)
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case MULTIPLE_OF -> {
                        if (ch.value().signum() == 0 || val.remainder(ch.value()).compareTo(BigDecimal.ZERO) != 0) {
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

        private static BigDecimal convert(Object input) {
            if (input instanceof BigDecimal bd) {
                return bd;
            }
            if (input instanceof BigInteger bi) {
                return new BigDecimal(bi);
            }
            if (input instanceof JsonNumber jn) {
                try {
                    return jn.bigDecimalValue();
                } catch (NumberFormatException e) {
                    return null;
                }
            }
            if (input instanceof Byte || input instanceof Short || input instanceof Integer || input instanceof Long) {
                return BigDecimal.valueOf(((Number) input).longValue());
            }
            if (input instanceof Float f && !Float.isNaN(f) && !Float.isInfinite(f)) {
                return BigDecimal.valueOf(f.doubleValue());
            }
            if (input instanceof Double d && !Double.isNaN(d) && !Double.isInfinite(d)) {
                return BigDecimal.valueOf(d);
            }
            return null;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.NUMBER;
        }
    }
}
