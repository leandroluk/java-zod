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
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Schema rejecting every input with {@link IssueCode#INVALID_TYPE} expecting {@code "never"}.
 */
// @spec REQ-PRIM-001
// @spec REQ-PRIM-009
public final class NeverSchema extends BaseSchema<Object> {

    public NeverSchema() {
        this(new NeverNode(), Meta.EMPTY);
    }

    private NeverSchema(Node node, Meta meta) {
        super(node, meta);
    }

    public NeverSchema meta(Consumer<MetaBuilder> configure) {
        return new NeverSchema(rawNode(), applyMeta(getMeta(), configure));
    }

    public NeverSchema error(String message) {
        return new NeverSchema(rawNode(), getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public NeverSchema errorFn(Function<ZodIssue, String> fn) {
        return new NeverSchema(rawNode(), getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private static final class NeverNode implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                    .expected("never")
                    .input(input));
            return ParseContext.FAILED;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.UNKNOWN;
        }
    }
}
