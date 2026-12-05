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
import java.util.Base64;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Schema validating {@code byte[]} values or Base64-encoded strings.
 */
// @spec REQ-PRIM-001
// @spec REQ-PRIM-009
public final class BytesSchema extends BaseSchema<byte[]> {

    public BytesSchema() {
        this(new BytesNode(), Meta.EMPTY);
    }

    private BytesSchema(Node node, Meta meta) {
        super(node, meta);
    }

    public BytesSchema meta(Consumer<MetaBuilder> configure) {
        return new BytesSchema(rawNode(), applyMeta(getMeta(), configure));
    }

    public BytesSchema error(String message) {
        return new BytesSchema(rawNode(), getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public BytesSchema errorFn(Function<ZodIssue, String> fn) {
        return new BytesSchema(rawNode(), getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private static final class BytesNode implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            if (input instanceof byte[] bytes) {
                return bytes;
            }
            if (input instanceof String s) {
                try {
                    return Base64.getDecoder().decode(s);
                } catch (IllegalArgumentException ignored) {
                    // Fall through to issue
                }
            }
            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                    .expected("bytes")
                    .input(input));
            return ParseContext.FAILED;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.BYTES;
        }
    }
}
