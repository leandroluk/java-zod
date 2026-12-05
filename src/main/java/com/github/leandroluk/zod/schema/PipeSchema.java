package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Pipeline schema passing the validated output of {@code left} as input to {@code right}.
 *
 * @param <T> left output type
 * @param <U> right output type
 */
// @spec REQ-PIPE-004
public final class PipeSchema<T, U> extends BaseSchema<U> {
    private final Schema<T> left;
    private final Schema<U> right;

    public PipeSchema(Schema<T> left, Schema<U> right) {
        this(left, right, right.getMeta());
    }

    private PipeSchema(Schema<T> left, Schema<U> right, Meta meta) {
        super(new PipeNode<>(
                Objects.requireNonNull(left, "left"),
                Objects.requireNonNull(right, "right")), meta);
        this.left = left;
        this.right = right;
    }

    public Schema<T> input() {
        return left;
    }

    public Schema<U> output() {
        return right;
    }

    public PipeSchema<T, U> meta(Consumer<MetaBuilder> configure) {
        return new PipeSchema<>(left, right, applyMeta(getMeta(), configure));
    }

    public PipeSchema<T, U> error(String message) {
        return new PipeSchema<>(left, right, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public PipeSchema<T, U> errorFn(Function<ZodIssue, String> fn) {
        return new PipeSchema<>(left, right, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record PipeNode<T, U>(Schema<T> left, Schema<U> right) implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            Object first = InternalSchemaAccess.nodeOf(left).parse(ctx, input);
            if (first == ParseContext.FAILED) {
                return ParseContext.FAILED;
            }
            return InternalSchemaAccess.nodeOf(right).parse(ctx, first);
        }

        @Override
        public NodeKind kind() {
            return NodeKind.PIPE;
        }
    }
}
