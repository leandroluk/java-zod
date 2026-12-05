package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.IssueCode;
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
 * Schema validating {@link Boolean} values.
 */
// @spec REQ-PRIM-001
// @spec REQ-PRIM-009
public final class BooleanSchema extends BaseSchema<Boolean> {

    public BooleanSchema() {
        this(new BooleanNode(), Meta.EMPTY);
    }

    public BooleanSchema(Node node, Meta meta) {
        super(node, meta);
    }

    public BooleanSchema meta(Consumer<MetaBuilder> configure) {
        return new BooleanSchema(rawNode(), applyMeta(getMeta(), configure));
    }

    public BooleanSchema error(String message) {
        return new BooleanSchema(rawNode(), getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public BooleanSchema errorFn(Function<ZodIssue, String> fn) {
        return new BooleanSchema(rawNode(), getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private static final class BooleanNode implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            if (input instanceof Boolean b) {
                return b;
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
