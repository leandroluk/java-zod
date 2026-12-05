package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Schema accepting any value without validation ({@code Z.any()} / {@code Z.unknown()}).
 */
// @spec REQ-PRIM-001
// @spec REQ-PRIM-009
public final class AnyPrimitiveSchema extends BaseSchema<Object> {

    public AnyPrimitiveSchema() {
        this(new AnyNode(), Meta.EMPTY);
    }

    private AnyPrimitiveSchema(Node node, Meta meta) {
        super(node, meta);
    }

    public AnyPrimitiveSchema meta(Consumer<MetaBuilder> configure) {
        return new AnyPrimitiveSchema(rawNode(), applyMeta(getMeta(), configure));
    }

    public AnyPrimitiveSchema error(String message) {
        return new AnyPrimitiveSchema(rawNode(), getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public AnyPrimitiveSchema errorFn(Function<ZodIssue, String> fn) {
        return new AnyPrimitiveSchema(rawNode(), getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private static final class AnyNode implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            return input;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.UNKNOWN;
        }
    }
}
