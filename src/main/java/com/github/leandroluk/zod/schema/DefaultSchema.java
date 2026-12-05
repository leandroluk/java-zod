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
import java.util.function.Supplier;

/**
 * Wrapper schema returning a short-circuit default value when input is absent.
 *
 * @param <T> inner output type
 */
// @spec REQ-OBJ-003
public final class DefaultSchema<T> extends BaseSchema<T> {
    private final Schema<T> inner;
    private final Supplier<T> defaultSupplier;
    private final boolean dynamic;

    public DefaultSchema(Schema<T> inner, T defaultValue) {
        this(inner, () -> defaultValue, false, Meta.EMPTY);
    }

    public DefaultSchema(Schema<T> inner, Supplier<T> defaultSupplier) {
        this(inner, Objects.requireNonNull(defaultSupplier, "defaultSupplier"), true, Meta.EMPTY);
    }

    private DefaultSchema(Schema<T> inner, Supplier<T> defaultSupplier, boolean dynamic, Meta meta) {
        super(new DefaultNode<>(Objects.requireNonNull(inner, "inner"), defaultSupplier, dynamic), meta);
        this.inner = inner;
        this.defaultSupplier = defaultSupplier;
        this.dynamic = dynamic;
    }

    public Schema<T> unwrap() {
        return inner;
    }

    public boolean isDynamic() {
        return dynamic;
    }

    public T staticDefault() {
        return dynamic ? null : defaultSupplier.get();
    }

    public DefaultSchema<T> meta(Consumer<MetaBuilder> configure) {
        return new DefaultSchema<>(inner, defaultSupplier, dynamic, applyMeta(getMeta(), configure));
    }

    public DefaultSchema<T> error(String message) {
        return new DefaultSchema<>(inner, defaultSupplier, dynamic,
                getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public DefaultSchema<T> errorFn(Function<ZodIssue, String> fn) {
        return new DefaultSchema<>(inner, defaultSupplier, dynamic,
                getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record DefaultNode<T>(
            Schema<T> inner,
            Supplier<T> defaultSupplier,
            boolean dynamic
    ) implements UnwrappingNode, AbsentHandler {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            if (input == null || input == Absent.INSTANCE) {
                return defaultSupplier.get();
            }
            return InternalSchemaAccess.nodeOf(inner).parse(ctx, input);
        }

        @Override
        public Object parseAbsent(ParseContext ctx) {
            return defaultSupplier.get();
        }

        @Override
        public NodeKind kind() {
            return NodeKind.DEFAULT;
        }

        @Override
        public AnySchema unwrap() {
            return inner;
        }
    }
}
