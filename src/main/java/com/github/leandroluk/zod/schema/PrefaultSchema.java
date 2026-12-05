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
 * Wrapper schema substituting a pre-parse input when input is absent, then validating through inner.
 *
 * @param <T> inner output type
 */
// @spec REQ-OBJ-003
public final class PrefaultSchema<T> extends BaseSchema<T> {
    private final Schema<T> inner;
    private final Supplier<T> prefaultSupplier;

    public PrefaultSchema(Schema<T> inner, T prefaultValue) {
        this(inner, () -> prefaultValue, Meta.EMPTY);
    }

    public PrefaultSchema(Schema<T> inner, Supplier<T> prefaultSupplier) {
        this(inner, Objects.requireNonNull(prefaultSupplier, "prefaultSupplier"), Meta.EMPTY);
    }

    private PrefaultSchema(Schema<T> inner, Supplier<T> prefaultSupplier, Meta meta) {
        super(new PrefaultNode<>(Objects.requireNonNull(inner, "inner"), prefaultSupplier), meta);
        this.inner = inner;
        this.prefaultSupplier = prefaultSupplier;
    }

    public Schema<T> unwrap() {
        return inner;
    }

    public PrefaultSchema<T> meta(Consumer<MetaBuilder> configure) {
        return new PrefaultSchema<>(inner, prefaultSupplier, applyMeta(getMeta(), configure));
    }

    public PrefaultSchema<T> error(String message) {
        return new PrefaultSchema<>(inner, prefaultSupplier,
                getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public PrefaultSchema<T> errorFn(Function<ZodIssue, String> fn) {
        return new PrefaultSchema<>(inner, prefaultSupplier,
                getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record PrefaultNode<T>(
            Schema<T> inner,
            Supplier<T> prefaultSupplier
    ) implements UnwrappingNode, AbsentHandler {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            Object candidate = (input == null || input == Absent.INSTANCE) ? prefaultSupplier.get() : input;
            return InternalSchemaAccess.nodeOf(inner).parse(ctx, candidate);
        }

        @Override
        public Object parseAbsent(ParseContext ctx) {
            return InternalSchemaAccess.nodeOf(inner).parse(ctx, prefaultSupplier.get());
        }

        @Override
        public NodeKind kind() {
            return NodeKind.PREFAULT;
        }

        @Override
        public AnySchema unwrap() {
            return inner;
        }
    }
}
