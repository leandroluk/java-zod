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
import java.util.function.Supplier;

/**
 * Thread-safe memoized recursive schema wrapper ({@code Z.lazy(() -> ...)}).
 *
 * @param <T> resolved schema output type
 */
// @spec REQ-COMB-005
// @spec REQ-COMB-006
// @spec REQ-COMB-008
public final class LazySchema<T> extends BaseSchema<T> {
    private final LazyNode<T> lazyNode;

    public LazySchema(Supplier<Schema<T>> supplier) {
        this(new LazyNode<>(Objects.requireNonNull(supplier, "supplier")), Meta.EMPTY);
    }

    private LazySchema(LazyNode<T> lazyNode, Meta meta) {
        super(lazyNode, meta);
        this.lazyNode = lazyNode;
    }

    public Schema<T> resolve() {
        return lazyNode.resolve();
    }

    /**
     * Stable identity object per {@code Z.lazy(...)} instance for exporter cycle tracking.
     */
    public Object cycleIdentity() {
        return lazyNode;
    }

    @Override
    public Meta getMeta() {
        Meta own = super.getMeta();
        if (!own.isEmpty()) {
            return own;
        }
        return resolve().getMeta();
    }

    public LazySchema<T> meta(Consumer<MetaBuilder> configure) {
        return new LazySchema<>(lazyNode, applyMeta(super.getMeta(), configure));
    }

    public LazySchema<T> error(String message) {
        return new LazySchema<>(lazyNode, super.getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public LazySchema<T> errorFn(Function<ZodIssue, String> fn) {
        return new LazySchema<>(lazyNode, super.getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private static final class LazyNode<T> implements Node {
        private final Supplier<Schema<T>> supplier;
        private volatile Schema<T> resolved;

        LazyNode(Supplier<Schema<T>> supplier) {
            this.supplier = supplier;
        }

        Schema<T> resolve() {
            Schema<T> current = resolved;
            if (current != null) {
                return current;
            }
            synchronized (this) {
                if (resolved == null) {
                    resolved = Objects.requireNonNull(supplier.get(), "Z.lazy supplier returned null");
                }
                return resolved;
            }
        }

        @Override
        public Object parse(ParseContext ctx, Object input) {
            ctx.checkCancelled();
            return InternalSchemaAccess.nodeOf(resolve()).parse(ctx, input);
        }

        @Override
        public NodeKind kind() {
            return NodeKind.LAZY;
        }
    }
}
