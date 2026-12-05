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
 * Wrapper schema marking metadata {@code readOnly = true} for exporters.
 *
 * @param <T> inner output type
 */
// @spec REQ-OBJ-003
public final class ReadonlySchema<T> extends BaseSchema<T> {
    private final Schema<T> inner;

    public ReadonlySchema(Schema<T> inner) {
        this(Objects.requireNonNull(inner, "inner"), inner.getMeta().withReadOnly(true));
    }

    private ReadonlySchema(Schema<T> inner, Meta meta) {
        super(new ReadonlyNode<>(inner), meta);
        this.inner = inner;
    }

    public Schema<T> unwrap() {
        return inner;
    }

    public ReadonlySchema<T> meta(Consumer<MetaBuilder> configure) {
        return new ReadonlySchema<>(inner, applyMeta(getMeta(), configure).withReadOnly(true));
    }

    public ReadonlySchema<T> error(String message) {
        return new ReadonlySchema<>(inner, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public ReadonlySchema<T> errorFn(Function<ZodIssue, String> fn) {
        return new ReadonlySchema<>(inner, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record ReadonlyNode<T>(Schema<T> inner) implements UnwrappingNode {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            return InternalSchemaAccess.nodeOf(inner).parse(ctx, input);
        }

        @Override
        public NodeKind kind() {
            return NodeKind.READONLY;
        }

        @Override
        public AnySchema unwrap() {
            return inner;
        }
    }
}
