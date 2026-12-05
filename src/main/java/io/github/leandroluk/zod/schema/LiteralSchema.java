package io.github.leandroluk.zod.schema;

import io.github.leandroluk.zod.BaseSchema;
import io.github.leandroluk.zod.IssueCode;
import io.github.leandroluk.zod.Meta;
import io.github.leandroluk.zod.MetaBuilder;
import io.github.leandroluk.zod.ZodIssue;
import io.github.leandroluk.zod.internal.ErrorOverride;
import io.github.leandroluk.zod.internal.Node;
import io.github.leandroluk.zod.internal.NodeKind;
import io.github.leandroluk.zod.internal.ParseContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Schema matching one or more exact literal values.
 *
 * @param <T> literal value type
 */
// @spec REQ-PRIM-001
// @spec REQ-PRIM-009
public final class LiteralSchema<T> extends BaseSchema<T> {
    private final List<T> values;

    @SafeVarargs
    public LiteralSchema(T... values) {
        this(Arrays.asList(Objects.requireNonNull(values, "values")), Meta.EMPTY);
    }

    private LiteralSchema(List<T> values, Meta meta) {
        super(new LiteralNode<>(values), meta);
        this.values = Collections.unmodifiableList(new ArrayList<>(values));
    }

    public List<T> values() {
        return values;
    }

    public LiteralSchema<T> meta(Consumer<MetaBuilder> configure) {
        return new LiteralSchema<>(values, applyMeta(getMeta(), configure));
    }

    public LiteralSchema<T> error(String message) {
        return new LiteralSchema<>(values, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public LiteralSchema<T> errorFn(Function<ZodIssue, String> fn) {
        return new LiteralSchema<>(values, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private static final class LiteralNode<T> implements Node {
        private final List<T> values;

        LiteralNode(List<T> values) {
            this.values = Collections.unmodifiableList(new ArrayList<>(values));
        }

        @Override
        public Object parse(ParseContext ctx, Object input) {
            for (T expected : values) {
                if (Objects.equals(expected, input) || numericLiteralMatches(expected, input)) {
                    return expected;
                }
            }
            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_VALUE)
                    .values(new ArrayList<Object>(values))
                    .input(input));
            return ParseContext.FAILED;
        }

        private static boolean numericLiteralMatches(Object expected, Object input) {
            if (expected instanceof Number e && input instanceof Number i) {
                if (e instanceof Integer || e instanceof Long || e instanceof Short || e instanceof Byte) {
                    if (i instanceof Double d && d == Math.rint(d) && !Double.isInfinite(d)) {
                        return e.longValue() == d.longValue();
                    }
                    if (i instanceof Integer || i instanceof Long || i instanceof Short || i instanceof Byte) {
                        return e.longValue() == i.longValue();
                    }
                }
                return Double.compare(e.doubleValue(), i.doubleValue()) == 0;
            }
            return false;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.LITERAL;
        }
    }
}
