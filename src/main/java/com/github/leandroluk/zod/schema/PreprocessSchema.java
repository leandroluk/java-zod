package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.AnySchema;
import com.github.leandroluk.zod.BaseSchema;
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
 * Schema transforming raw input before passing it into the inner schema.
 *
 * @param <T> inner output type
 */
// @spec REQ-PIPE-004
public final class PreprocessSchema<T> extends BaseSchema<T> {
    private final Function<Object, Object> preprocessor;
    private final Schema<T> inner;

    public PreprocessSchema(Function<Object, Object> preprocessor, Schema<T> inner) {
        this(preprocessor, inner, inner.getMeta());
    }

    private PreprocessSchema(Function<Object, Object> preprocessor, Schema<T> inner, Meta meta) {
        super(new PreprocessNode<>(
                Objects.requireNonNull(preprocessor, "preprocessor"),
                Objects.requireNonNull(inner, "inner")), meta);
        this.preprocessor = preprocessor;
        this.inner = inner;
    }

    public Schema<T> unwrap() {
        return inner;
    }

    public PreprocessSchema<T> meta(Consumer<MetaBuilder> configure) {
        return new PreprocessSchema<>(preprocessor, inner, applyMeta(getMeta(), configure));
    }

    public PreprocessSchema<T> error(String message) {
        return new PreprocessSchema<>(preprocessor, inner,
                getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public PreprocessSchema<T> errorFn(Function<ZodIssue, String> fn) {
        return new PreprocessSchema<>(preprocessor, inner,
                getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record PreprocessNode<T>(
            Function<Object, Object> preprocessor,
            Schema<T> inner
    ) implements UnwrappingNode {

        @Override
        public Object parse(ParseContext ctx, Object input) {
            Object pre = preprocessor.apply(input);
            return InternalSchemaAccess.nodeOf(inner).parse(ctx, pre);
        }

        @Override
        public NodeKind kind() {
            return NodeKind.CUSTOM;
        }

        @Override
        public AnySchema unwrap() {
            return inner;
        }
    }
}
