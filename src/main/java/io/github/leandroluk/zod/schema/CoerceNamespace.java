package io.github.leandroluk.zod.schema;

import io.github.leandroluk.zod.IssueCode;
import io.github.leandroluk.zod.Meta;
import io.github.leandroluk.zod.ZodIssue;
import io.github.leandroluk.zod.internal.Node;
import io.github.leandroluk.zod.internal.NodeKind;
import io.github.leandroluk.zod.internal.ParseContext;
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
        return DateSchema.coerced();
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
}
