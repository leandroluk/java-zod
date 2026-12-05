package io.github.leandroluk.zod.schema;

import io.github.leandroluk.zod.AnySchema;
import io.github.leandroluk.zod.BaseSchema;
import io.github.leandroluk.zod.Meta;
import io.github.leandroluk.zod.MetaBuilder;
import io.github.leandroluk.zod.Schema;
import io.github.leandroluk.zod.ZodIssue;
import io.github.leandroluk.zod.internal.ErrorOverride;
import io.github.leandroluk.zod.internal.InternalSchemaAccess;
import io.github.leandroluk.zod.internal.NodeKind;
import io.github.leandroluk.zod.internal.ParseContext;
import io.github.leandroluk.zod.internal.UnwrappingNode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Wrapper schema equivalent to Zod v4 {@code .readonly()}: marks metadata {@code readOnly = true} for exporters
 * and freezes the parsed result. Lists, sets and maps (recursively, including nested ones) are returned as
 * unmodifiable copies; null elements are preserved. Java arrays, records and POJOs cannot be frozen beyond their
 * own immutability and are returned as parsed.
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
            Object out = InternalSchemaAccess.nodeOf(inner).parse(ctx, input);
            return out == ParseContext.FAILED ? out : freeze(out);
        }

        private static Object freeze(Object value) {
            if (value instanceof List<?> list) {
                List<Object> copy = new ArrayList<>(list.size());
                for (Object e : list) {
                    copy.add(freeze(e));
                }
                return Collections.unmodifiableList(copy);
            }
            if (value instanceof Set<?> set) {
                Set<Object> copy = new LinkedHashSet<>();
                for (Object e : set) {
                    copy.add(freeze(e));
                }
                return Collections.unmodifiableSet(copy);
            }
            if (value instanceof Map<?, ?> map) {
                Map<Object, Object> copy = new LinkedHashMap<>();
                for (Map.Entry<?, ?> e : map.entrySet()) {
                    copy.put(freeze(e.getKey()), freeze(e.getValue()));
                }
                return Collections.unmodifiableMap(copy);
            }
            return value;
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
