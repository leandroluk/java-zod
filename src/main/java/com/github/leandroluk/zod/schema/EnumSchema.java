package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Schema validating against a fixed set of string literals or Java {@link Enum} constants.
 *
 * @param <T> enum output type ({@link String} or an {@link Enum} type)
 */
// @spec REQ-COLL-001
// @spec REQ-COLL-006
public final class EnumSchema<T> extends BaseSchema<T> {
    private final List<T> values;
    private final Map<String, T> byName;

    private EnumSchema(List<T> values, Map<String, T> byName, Meta meta) {
        super(new EnumNode<>(values, byName), meta);
        this.values = List.copyOf(values);
        this.byName = Collections.unmodifiableMap(new LinkedHashMap<>(byName));
    }

    public static EnumSchema<String> ofStrings(String... values) {
        Objects.requireNonNull(values, "values");
        if (values.length == 0) {
            throw new IllegalArgumentException("Enum schema requires at least one value");
        }
        return ofStrings(Arrays.asList(values));
    }

    public static EnumSchema<String> ofStrings(List<String> values) {
        Objects.requireNonNull(values, "values");
        if (values.isEmpty()) {
            throw new IllegalArgumentException("Enum schema requires at least one value");
        }
        Map<String, String> byName = new LinkedHashMap<>();
        List<String> deduped = new ArrayList<>();
        for (String v : values) {
            Objects.requireNonNull(v, "enum value");
            if (byName.putIfAbsent(v, v) == null) {
                deduped.add(v);
            }
        }
        return new EnumSchema<>(deduped, byName, Meta.EMPTY);
    }

    public static <E extends Enum<E>> EnumSchema<E> ofEnum(Class<E> enumClass) {
        Objects.requireNonNull(enumClass, "enumClass");
        E[] constants = enumClass.getEnumConstants();
        if (constants == null || constants.length == 0) {
            throw new IllegalArgumentException("Enum class has no constants: " + enumClass.getName());
        }
        Map<String, E> byName = new LinkedHashMap<>();
        for (E c : constants) {
            byName.put(c.name(), c);
        }
        return new EnumSchema<>(Arrays.asList(constants), byName, Meta.EMPTY);
    }

    public List<T> values() {
        return values;
    }

    public List<String> stringValues() {
        return List.copyOf(byName.keySet());
    }

    @SafeVarargs
    public final EnumSchema<T> extract(T... keptValues) {
        List<T> target = Arrays.asList(Objects.requireNonNull(keptValues, "keptValues"));
        List<T> kept = new ArrayList<>();
        Map<String, T> keptMap = new LinkedHashMap<>();
        for (T val : values) {
            if (target.contains(val)) {
                kept.add(val);
                keptMap.put(val instanceof Enum<?> e ? e.name() : val.toString(), val);
            }
        }
        if (kept.isEmpty()) {
            throw new IllegalArgumentException("extract() resulted in an empty enum");
        }
        return new EnumSchema<>(kept, keptMap, getMeta());
    }

    @SafeVarargs
    public final EnumSchema<T> exclude(T... removedValues) {
        List<T> target = Arrays.asList(Objects.requireNonNull(removedValues, "removedValues"));
        List<T> kept = new ArrayList<>();
        Map<String, T> keptMap = new LinkedHashMap<>();
        for (T val : values) {
            if (!target.contains(val)) {
                kept.add(val);
                keptMap.put(val instanceof Enum<?> e ? e.name() : val.toString(), val);
            }
        }
        if (kept.isEmpty()) {
            throw new IllegalArgumentException("exclude() resulted in an empty enum");
        }
        return new EnumSchema<>(kept, keptMap, getMeta());
    }

    public EnumSchema<T> meta(Consumer<MetaBuilder> configure) {
        return new EnumSchema<>(values, byName, applyMeta(getMeta(), configure));
    }

    public EnumSchema<T> error(String message) {
        return new EnumSchema<>(values, byName, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public EnumSchema<T> errorFn(Function<ZodIssue, String> fn) {
        return new EnumSchema<>(values, byName, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record EnumNode<T>(List<T> values, Map<String, T> byName) implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            String key;
            if (input instanceof String s) {
                key = s;
            } else if (input instanceof Enum<?> e) {
                key = e.name();
            } else {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("string")
                        .input(input));
                return ParseContext.FAILED;
            }

            T matched = byName.get(key);
            if (matched != null) {
                return matched;
            }
            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_VALUE)
                    .values(List.copyOf(byName.keySet()))
                    .input(input));
            return ParseContext.FAILED;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.ENUM;
        }
    }
}
