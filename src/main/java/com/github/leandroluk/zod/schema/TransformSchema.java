package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.AnySchema;
import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.internal.UnwrappingNode;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * One-way transformation schema mapping parsed values from {@code T} to {@code U}.
 *
 * @param <T> input schema output type
 * @param <U> transformed output type
 */
// @spec REQ-PIPE-004
public final class TransformSchema<T, U> extends BaseSchema<U> {
    private final Schema<T> inputSchema;
    private final Function<T, U> transformer;

    public TransformSchema(Schema<T> inputSchema, Function<T, U> transformer) {
        this(inputSchema, transformer, inputSchema.getMeta());
    }

    private TransformSchema(Schema<T> inputSchema, Function<T, U> transformer, Meta meta) {
        super(new TransformNode<>(
                Objects.requireNonNull(inputSchema, "inputSchema"),
                Objects.requireNonNull(transformer, "transformer")), meta);
        this.inputSchema = inputSchema;
        this.transformer = transformer;
    }

    public Schema<T> input() {
        return inputSchema;
    }

    public TransformSchema<T, U> meta(Consumer<MetaBuilder> configure) {
        return new TransformSchema<>(inputSchema, transformer, applyMeta(getMeta(), configure));
    }

    public TransformSchema<T, U> error(String message) {
        return new TransformSchema<>(inputSchema, transformer,
                getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public TransformSchema<T, U> errorFn(Function<ZodIssue, String> fn) {
        return new TransformSchema<>(inputSchema, transformer,
                getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record TransformNode<T, U>(
            Schema<T> inputSchema,
            Function<T, U> transformer
    ) implements UnwrappingNode {

        @Override
        @SuppressWarnings("unchecked")
        public Object parse(ParseContext ctx, Object input) {
            Object parsed = InternalSchemaAccess.nodeOf(inputSchema).parse(ctx, input);
            if (parsed == ParseContext.FAILED) {
                return ParseContext.FAILED;
            }
            try {
                return transformer.apply((T) parsed);
            } catch (RuntimeException ex) {
                ctx.addIssue(ZodIssue.builder(IssueCode.CUSTOM)
                        .message(ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName())
                        .input(parsed));
                return ParseContext.FAILED;
            }
        }

        @Override
        public NodeKind kind() {
            return NodeKind.TRANSFORM;
        }

        @Override
        public AnySchema unwrap() {
            return inputSchema;
        }
    }
}
