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
 * Schema validating explicit {@code null} values.
 */
// @spec REQ-PRIM-001
// @spec REQ-PRIM-009
public final class NullSchema extends BaseSchema<Void> {

    public NullSchema() {
        this(new NullNode(), Meta.EMPTY);
    }

    private NullSchema(Node node, Meta meta) {
        super(node, meta);
    }

    public NullSchema meta(Consumer<MetaBuilder> configure) {
        return new NullSchema(rawNode(), applyMeta(getMeta(), configure));
    }

    public NullSchema error(String message) {
        return new NullSchema(rawNode(), getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public NullSchema errorFn(Function<ZodIssue, String> fn) {
        return new NullSchema(rawNode(), getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private static final class NullNode implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            if (input == null) {
                return null;
            }
            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                    .expected("null")
                    .input(input));
            return ParseContext.FAILED;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.NULLABLE;
        }
    }
}
