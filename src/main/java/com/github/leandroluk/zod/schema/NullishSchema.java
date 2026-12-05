package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.AnySchema;
import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.Absent;
import com.github.leandroluk.zod.internal.AbsentHandler;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.internal.UnwrappingNode;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Wrapper schema accepting both absent keys and explicit {@code null}.
 *
 * @param <T> inner output type
 */
// @spec REQ-OBJ-003
public final class NullishSchema<T> extends BaseSchema<T> {
    private final Schema<T> inner;

    public NullishSchema(Schema<T> inner) {
        this(inner, Meta.EMPTY);
    }

    private NullishSchema(Schema<T> inner, Meta meta) {
        super(new NullishNode<>(Objects.requireNonNull(inner, "inner")), meta);
        this.inner = inner;
    }

    public Schema<T> unwrap() {
        return inner;
    }

    public NullishSchema<T> meta(Consumer<MetaBuilder> configure) {
        return new NullishSchema<>(inner, applyMeta(getMeta(), configure));
    }

    public NullishSchema<T> error(String message) {
        return new NullishSchema<>(inner, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public NullishSchema<T> errorFn(Function<ZodIssue, String> fn) {
        return new NullishSchema<>(inner, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record NullishNode<T>(Schema<T> inner) implements UnwrappingNode, AbsentHandler {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            if (input == null || input == Absent.INSTANCE) {
                return null;
            }
            return InternalSchemaAccess.nodeOf(inner).parse(ctx, input);
        }

        @Override
        public Object parseAbsent(ParseContext ctx) {
            return null;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.NULLISH;
        }

        @Override
        public AnySchema unwrap() {
            return inner;
        }
    }
}
