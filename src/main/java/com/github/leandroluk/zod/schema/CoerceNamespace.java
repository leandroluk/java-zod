package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.json.JsonNumber;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/**
 * Coercion schema constructors accessed via {@code Z.coerce()}.
 */
// @spec REQ-PRIM-008
public final class CoerceNamespace {
    public static final CoerceNamespace INSTANCE = new CoerceNamespace();

    private CoerceNamespace() {}

    // @spec REQ-PRIM-008
    public StringSchema string() {
        return StringSchema.coerced();
    }

    // @spec REQ-PRIM-008
    public BooleanSchema bool() {
        return new BooleanSchema(new CoercedBoolNode(), Meta.EMPTY);
    }

    // @spec REQ-PRIM-008
    public NumberSchema<Double> number() {
        return NumberSchema.coercedFloat64();
    }

    // @spec REQ-PRIM-008
    public NumberSchema<Double> float64() {
        return NumberSchema.coercedFloat64();
    }

    // @spec REQ-PRIM-008
    public NumberSchema<Float> float32() {
        return NumberSchema.coercedFloat32();
    }

    // @spec REQ-PRIM-008
    public NumberSchema<Integer> int32() {
        return NumberSchema.coercedInt32();
    }

    // @spec REQ-PRIM-008
    public NumberSchema<Integer> integer() {
        return NumberSchema.coercedInt32();
    }

    // @spec REQ-PRIM-008
    public NumberSchema<Long> int64() {
        return NumberSchema.coercedInt64();
    }

    // @spec REQ-PRIM-008
    public BigIntSchema bigInt() {
        return new BigIntSchema();
    }

    // @spec REQ-PRIM-008
    public DateSchema date() {
        return new DateSchema(new CoercedDateNode(), Meta.EMPTY);
    }

    private static final class CoercedBoolNode implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            if (input instanceof Boolean b) {
                return b;
            }
            if (input instanceof Number n) {
                return n.doubleValue() != 0.0d;
            }
            if (input instanceof String s) {
                String lower = s.trim().toLowerCase(Locale.ROOT);
                switch (lower) {
                    case "true", "1", "yes", "on":
                        return Boolean.TRUE;
                    case "false", "0", "no", "off", "":
                        return Boolean.FALSE;
                    default:
                        break;
                }
            }
            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                    .expected("boolean")
                    .input(input));
            return ParseContext.FAILED;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.BOOLEAN;
        }
    }

    private static final class CoercedDateNode implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            if (input instanceof Instant i) {
                return i;
            }
            if (input instanceof OffsetDateTime odt) {
                return odt.toInstant();
            }
            if (input instanceof java.util.Date d) {
                return d.toInstant();
            }
            if (input instanceof String s) {
                String trimmed = s.trim();
                try {
                    return OffsetDateTime.parse(trimmed).toInstant();
                } catch (DateTimeParseException ignored) {
                    try {
                        return Instant.parse(trimmed);
                    } catch (DateTimeParseException ignored2) {
                        try {
                            long millis = Long.parseLong(trimmed);
                            return Instant.ofEpochMilli(millis);
                        } catch (NumberFormatException ignored3) {
                            // Fall through
                        }
                    }
                }
            }
            if (input instanceof JsonNumber jn) {
                return epochToInstant(jn.longValue());
            }
            if (input instanceof Number n) {
                return epochToInstant(n.longValue());
            }
            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                    .expected("date")
                    .input(input));
            return ParseContext.FAILED;
        }

        private static Instant epochToInstant(long value) {
            return Math.abs(value) < 100_000_000_000L
                    ? Instant.ofEpochSecond(value)
                    : Instant.ofEpochMilli(value);
        }

        @Override
        public NodeKind kind() {
            return NodeKind.DATE;
        }
    }
}
