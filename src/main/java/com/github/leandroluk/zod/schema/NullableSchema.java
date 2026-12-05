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
 * Wrapper schema accepting explicit {@code null} (object key is still required).
 *
 * @param <T> inner output type
 */
// @spec REQ-OBJ-003
public final class NullableSchema<T> extends BaseSchema<T> {
    private final Schema<T> inner;

    public NullableSchema(Schema<T> inner) {
        this(inner, Meta.EMPTY);
    }

    private NullableSchema(Schema<T> inner, Meta meta) {
        super(new NullableNode<>(Objects.requireNonNull(inner, "inner")), meta);
        this.inner = inner;
    }

    public Schema<T> unwrap() {
        return inner;
    }

    public NullableSchema<T> meta(Consumer<MetaBuilder> configure) {
        return new NullableSchema<>(inner, applyMeta(getMeta(), configure));
    }

    public NullableSchema<T> error(String message) {
        return new NullableSchema<>(inner, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public NullableSchema<T> errorFn(Function<ZodIssue, String> fn) {
        return new NullableSchema<>(inner, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record NullableNode<T>(Schema<T> inner) implements UnwrappingNode {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            if (input == null) {
                return null;
            }
            return InternalSchemaAccess.nodeOf(inner).parse(ctx, input);
        }

        @Override
        public NodeKind kind() {
            return NodeKind.NULLABLE;
        }

        @Override
        public AnySchema unwrap() {
            return inner;
        }
    }
}
