package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.AnySchema;
import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.Nullable;
import com.github.leandroluk.zod.ObjectNode;
import com.github.leandroluk.zod.Option;
import com.github.leandroluk.zod.ParseOptions;
import com.github.leandroluk.zod.ParseResult;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.SerializableAccessor;
import com.github.leandroluk.zod.UnknownKeysMode;
import com.github.leandroluk.zod.ZodCancelledException;
import com.github.leandroluk.zod.ZodException;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.AbsentHandler;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.internal.ParseContextPool;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Strongly-typed struct schema supporting:
 * <ul>
 *   <li>Java {@code record} targets via {@code SerializedLambda} fail-fast validation and a
 *       canonical constructor {@link MethodHandle} resolved once at schema construction (zero parse-time reflection).</li>
 *   <li>Mutable POJOs via {@code Supplier<T>} + {@code BiConsumer<T, F>} setters (zero reflection).</li>
 * </ul>
 *
 * @param <T> target record or class type
 */
// @spec REQ-OBJ-004
// @spec REQ-OBJ-005
// @spec REQ-OBJ-006
// @spec REQ-OBJ-009
public final class StructSchema<T> extends BaseSchema<T> implements ObjectNode {

    private enum ValueAdapter {
        DIRECT,
        JAVA_OPTIONAL,
        ZOD_OPTION,
        ZOD_NULLABLE
    }

    private record RecordFieldBinding(
            String jsonKey,
            int componentIndex,
            Class<?> componentType,
            AnySchema schema,
            ValueAdapter adapter
    ) {}

    private record PojoFieldBinding<T>(
            String jsonKey,
            AnySchema schema,
            BiConsumer<T, Object> setter
    ) {}

    public static final class RecordBuilder<T> {
        private final Class<T> recordClass;
        private final RecordComponent[] components;
        private final Map<String, Integer> componentIndexByName = new LinkedHashMap<>();
        private final List<RecordFieldBinding> bindings = new ArrayList<>();
        private final Set<String> seenJsonKeys = new LinkedHashSet<>();
        private final Set<Integer> seenComponents = new LinkedHashSet<>();

        private RecordBuilder(Class<T> recordClass) {
            this.recordClass = recordClass;
            this.components = recordClass.getRecordComponents();
            for (int i = 0; i < components.length; i++) {
                componentIndexByName.put(components[i].getName(), i);
            }
        }

        public <F> RecordBuilder<T> field(SerializableAccessor<T, F> accessor, Schema<F> schema) {
            String componentName = SerializableAccessor.extractMethodName(recordClass, accessor);
            return register(componentName, componentName, schema, ValueAdapter.DIRECT);
        }

        public <F> RecordBuilder<T> field(String jsonKey, SerializableAccessor<T, F> accessor, Schema<F> schema) {
            String componentName = SerializableAccessor.extractMethodName(recordClass, accessor);
            return register(jsonKey, componentName, schema, ValueAdapter.DIRECT);
        }

        public <F> RecordBuilder<T> fieldOptional(
                SerializableAccessor<T, Optional<F>> accessor,
                Schema<F> schema
        ) {
            String componentName = SerializableAccessor.extractMethodName(recordClass, accessor);
            return register(componentName, componentName, schema, ValueAdapter.JAVA_OPTIONAL);
        }

        public <F> RecordBuilder<T> fieldOptional(
                String jsonKey,
                SerializableAccessor<T, Optional<F>> accessor,
                Schema<F> schema
        ) {
            String componentName = SerializableAccessor.extractMethodName(recordClass, accessor);
            return register(jsonKey, componentName, schema, ValueAdapter.JAVA_OPTIONAL);
        }

        public <F> RecordBuilder<T> fieldOption(
                SerializableAccessor<T, Option<F>> accessor,
                Schema<F> schema
        ) {
            String componentName = SerializableAccessor.extractMethodName(recordClass, accessor);
            return register(componentName, componentName, schema, ValueAdapter.ZOD_OPTION);
        }

        public <F> RecordBuilder<T> fieldOption(
                String jsonKey,
                SerializableAccessor<T, Option<F>> accessor,
                Schema<F> schema
        ) {
            String componentName = SerializableAccessor.extractMethodName(recordClass, accessor);
            return register(jsonKey, componentName, schema, ValueAdapter.ZOD_OPTION);
        }

        public <F> RecordBuilder<T> fieldNullable(
                SerializableAccessor<T, Nullable<F>> accessor,
                Schema<F> schema
        ) {
            String componentName = SerializableAccessor.extractMethodName(recordClass, accessor);
            return register(componentName, componentName, schema, ValueAdapter.ZOD_NULLABLE);
        }

        public <F> RecordBuilder<T> fieldNullable(
                String jsonKey,
                SerializableAccessor<T, Nullable<F>> accessor,
                Schema<F> schema
        ) {
            String componentName = SerializableAccessor.extractMethodName(recordClass, accessor);
            return register(jsonKey, componentName, schema, ValueAdapter.ZOD_NULLABLE);
        }

        public RecordBuilder<T> field(String name, AnySchema schema) {
            return register(name, name, schema, ValueAdapter.DIRECT);
        }

        public RecordBuilder<T> field(String jsonKey, String componentName, AnySchema schema) {
            return register(jsonKey, componentName, schema, ValueAdapter.DIRECT);
        }

        private RecordBuilder<T> register(
                String jsonKey,
                String componentName,
                AnySchema schema,
                ValueAdapter adapter
        ) {
            Objects.requireNonNull(jsonKey, "jsonKey");
            Objects.requireNonNull(componentName, "componentName");
            Objects.requireNonNull(schema, "schema");

            Integer idx = componentIndexByName.get(componentName);
            if (idx == null) {
                throw new IllegalArgumentException(
                        "No record component named \"" + componentName + "\" on " + recordClass.getName()
                );
            }
            if (!seenJsonKeys.add(jsonKey)) {
                throw new IllegalArgumentException("Duplicate JSON key \"" + jsonKey + "\" in Z.struct");
            }
            if (!seenComponents.add(idx)) {
                throw new IllegalArgumentException("Record component \"" + componentName + "\" registered more than once");
            }

            RecordComponent rc = components[idx];
            Class<?> componentType = rc.getType();
            NodeKind nk = InternalSchemaAccess.nodeOf(schema).kind();
            if (componentType.isPrimitive() && adapter == ValueAdapter.DIRECT
                    && (nk == NodeKind.OPTIONAL || nk == NodeKind.NULLABLE || nk == NodeKind.NULLISH)) {
                throw new IllegalArgumentException(
                        "Primitive record component \"" + componentName + "\" (" + componentType.getName()
                                + ") cannot be optional/nullable without a default"
                );
            }

            bindings.add(new RecordFieldBinding(jsonKey, idx, componentType, schema, adapter));
            return this;
        }
    }

    public static final class PojoBuilder<T> {
        private final List<PojoFieldBinding<T>> bindings = new ArrayList<>();
        private final Set<String> seenKeys = new LinkedHashSet<>();

        @SuppressWarnings("unchecked")
        public <F> PojoBuilder<T> field(String jsonKey, Schema<F> schema, BiConsumer<T, F> setter) {
            Objects.requireNonNull(jsonKey, "jsonKey");
            Objects.requireNonNull(schema, "schema");
            Objects.requireNonNull(setter, "setter");
            if (!seenKeys.add(jsonKey)) {
                throw new IllegalArgumentException("Duplicate JSON key \"" + jsonKey + "\" in Z.struct");
            }
            bindings.add(new PojoFieldBinding<>(jsonKey, schema, (target, val) -> setter.accept(target, (F) val)));
            return this;
        }
    }

    private final StructBackend<T> backend;
    private final UnknownKeysMode mode;

    private StructSchema(StructBackend<T> backend, UnknownKeysMode mode, Meta meta) {
        super(new StructNodeImpl<>(backend, mode), meta);
        this.backend = backend;
        this.mode = mode;
    }

    // @spec REQ-OBJ-004
    public static <T extends Record> StructSchema<T> forRecord(
            Class<T> recordClass,
            Consumer<RecordBuilder<T>> build
    ) {
        Objects.requireNonNull(recordClass, "recordClass");
        Objects.requireNonNull(build, "build");
        if (!recordClass.isRecord()) {
            throw new IllegalArgumentException(recordClass.getName() + " is not a Java record");
        }
        RecordBuilder<T> builder = new RecordBuilder<>(recordClass);
        build.accept(builder);

        RecordComponent[] components = recordClass.getRecordComponents();
        Class<?>[] paramTypes = new Class<?>[components.length];
        Object[] defaultArgs = new Object[components.length];
        for (int i = 0; i < components.length; i++) {
            paramTypes[i] = components[i].getType();
            defaultArgs[i] = defaultValueForType(components[i].getType());
        }

        MethodHandle ctorSpreader = resolveRecordConstructorSpreader(recordClass, paramTypes);
        RecordBackend<T> backend = new RecordBackend<>(
                ctorSpreader,
                defaultArgs,
                List.copyOf(builder.bindings)
        );
        return new StructSchema<>(backend, UnknownKeysMode.STRIP, Meta.EMPTY);
    }

    // @spec REQ-OBJ-005
    public static <T> StructSchema<T> forPojo(
            Supplier<T> factory,
            Consumer<PojoBuilder<T>> build
    ) {
        Objects.requireNonNull(factory, "factory");
        Objects.requireNonNull(build, "build");
        PojoBuilder<T> builder = new PojoBuilder<>();
        build.accept(builder);
        PojoBackend<T> backend = new PojoBackend<>(factory, List.copyOf(builder.bindings));
        return new StructSchema<>(backend, UnknownKeysMode.STRIP, Meta.EMPTY);
    }

    private static MethodHandle resolveRecordConstructorSpreader(Class<?> recordClass, Class<?>[] paramTypes) {
        try {
            MethodHandles.Lookup lookup;
            try {
                lookup = MethodHandles.privateLookupIn(recordClass, MethodHandles.lookup());
            } catch (IllegalAccessException e) {
                lookup = MethodHandles.lookup();
            }
            MethodHandle mh = lookup.findConstructor(recordClass, MethodType.methodType(void.class, paramTypes));
            if (paramTypes.length == 0) {
                return mh.asType(MethodType.methodType(Object.class));
            }
            return mh.asType(MethodType.genericMethodType(paramTypes.length))
                    .asSpreader(Object[].class, paramTypes.length);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to bind canonical constructor MethodHandle for " + recordClass.getName(), e);
        }
    }

    private static Object defaultValueForType(Class<?> type) {
        if (!type.isPrimitive()) {
            if (type == Optional.class) {
                return Optional.empty();
            }
            if (type == Option.class) {
                return Option.none();
            }
            if (type == Nullable.class) {
                return Nullable.ofNull();
            }
            return null;
        }
        if (type == boolean.class) {
            return Boolean.FALSE;
        }
        if (type == byte.class) {
            return (byte) 0;
        }
        if (type == short.class) {
            return (short) 0;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == float.class) {
            return 0.0f;
        }
        if (type == double.class) {
            return 0.0d;
        }
        if (type == char.class) {
            return '\0';
        }
        return null;
    }

    // @spec REQ-OBJ-006
    public StructSchema<T> strict() {
        return new StructSchema<>(backend, UnknownKeysMode.STRICT, getMeta());
    }

    // @spec REQ-OBJ-006
    public StructSchema<T> strip() {
        return new StructSchema<>(backend, UnknownKeysMode.STRIP, getMeta());
    }

    // @spec REQ-OBJ-006
    public StructSchema<T> pick(String... keys) {
        return new StructSchema<>(backend.pick(keys), mode, getMeta());
    }

    // @spec REQ-OBJ-006
    public StructSchema<T> omit(String... keys) {
        return new StructSchema<>(backend.omit(keys), mode, getMeta());
    }

    // @spec REQ-OBJ-006
    public EnumSchema<String> keyof() {
        return EnumSchema.ofStrings(fieldNames());
    }

    // @spec REQ-OBJ-005
    public T parseTo(Object input, T destination) {
        return parseTo(input, destination, ParseOptions.defaults());
    }

    // @spec REQ-OBJ-005
    public T parseTo(Object input, T destination, ParseOptions options) {
        Objects.requireNonNull(destination, "destination");
        ParseOptions resolved = options == null ? ParseOptions.defaults() : options;
        if (resolved.isCancelledNow()) {
            throw new ZodCancelledException(resolved.cancellationReason());
        }
        if (!(backend instanceof PojoBackend<T> pojoBackend)) {
            throw new UnsupportedOperationException("parseTo is supported only for mutable POJO Z.struct schemas");
        }
        ParseContext ctx = ParseContextPool.acquire(resolved);
        try {
            Object out = pojoBackend.parseInto(ctx, input, destination, mode);
            if (out == ParseContext.FAILED || ctx.hasIssues()) {
                throw new ZodException(List.copyOf(ctx.issues()));
            }
            return destination;
        } finally {
            ParseContextPool.release(ctx);
        }
    }

    @Override
    public List<String> fieldNames() {
        return backend.fieldNames();
    }

    @Override
    public AnySchema fieldSchema(String name) {
        return backend.fieldSchema(name);
    }

    @Override
    public UnknownKeysMode unknownKeysMode() {
        return mode;
    }

    @Override
    public AnySchema catchallSchema() {
        return null;
    }

    public StructSchema<T> meta(Consumer<MetaBuilder> configure) {
        return new StructSchema<>(backend, mode, applyMeta(getMeta(), configure));
    }

    public StructSchema<T> error(String message) {
        return new StructSchema<>(backend, mode, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public StructSchema<T> errorFn(Function<ZodIssue, String> fn) {
        return new StructSchema<>(backend, mode, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private interface StructBackend<T> {
        Object parse(ParseContext ctx, Object input, UnknownKeysMode mode);

        List<String> fieldNames();

        AnySchema fieldSchema(String name);

        StructBackend<T> pick(String... keys);

        StructBackend<T> omit(String... keys);
    }

    private record RecordBackend<T>(
            MethodHandle constructorSpreader,
            Object[] defaultArgs,
            List<RecordFieldBinding> bindings
    ) implements StructBackend<T> {

        @Override
        public Object parse(ParseContext ctx, Object input, UnknownKeysMode mode) {
            if (!(input instanceof Map<?, ?> rawMap)) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("object")
                        .input(input));
                return ParseContext.FAILED;
            }

            Object[] args = Arrays.copyOf(defaultArgs, defaultArgs.length);
            Set<String> seenKeys = new LinkedHashSet<>(bindings.size());
            boolean allOk = true;

            for (RecordFieldBinding binding : bindings) {
                ctx.checkCancelled();
                seenKeys.add(binding.jsonKey());
                boolean present = rawMap.containsKey(binding.jsonKey());
                Node fieldNode = InternalSchemaAccess.nodeOf(binding.schema());
                NodeKind kind = fieldNode.kind();

                if (!present) {
                    if (kind == NodeKind.OPTIONAL || kind == NodeKind.NULLISH) {
                        args[binding.componentIndex()] = adaptAbsent(binding.adapter(), binding.componentType());
                        continue;
                    }
                    if (fieldNode instanceof AbsentHandler handler) {
                        ctx.pushKey(binding.jsonKey());
                        Object out;
                        try {
                            out = handler.parseAbsent(ctx);
                        } finally {
                            ctx.popPath();
                        }
                        if (out == ParseContext.FAILED) {
                            allOk = false;
                            if (ctx.shouldAbort()) {
                                break;
                            }
                        } else {
                            args[binding.componentIndex()] = adaptPresent(binding.adapter(), out);
                        }
                        continue;
                    }

                    ctx.pushKey(binding.jsonKey());
                    ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                            .expected("required")
                            .input(null));
                    ctx.popPath();
                    allOk = false;
                    if (ctx.shouldAbort()) {
                        break;
                    }
                    continue;
                }

                Object rawVal = rawMap.get(binding.jsonKey());
                ctx.pushKey(binding.jsonKey());
                Object out;
                try {
                    out = fieldNode.parse(ctx, rawVal);
                } finally {
                    ctx.popPath();
                }
                if (out == ParseContext.FAILED) {
                    allOk = false;
                    if (ctx.shouldAbort()) {
                        break;
                    }
                    continue;
                }
                args[binding.componentIndex()] = adaptPresent(binding.adapter(), out);
            }

            if (!allOk && ctx.shouldAbort()) {
                return ParseContext.FAILED;
            }

            if (mode == UnknownKeysMode.STRICT) {
                List<String> unrecognized = collectUnrecognized(rawMap, seenKeys);
                if (!unrecognized.isEmpty()) {
                    ctx.addIssue(ZodIssue.builder(IssueCode.UNRECOGNIZED_KEYS).keys(unrecognized));
                    allOk = false;
                }
            }

            if (!allOk) {
                return ParseContext.FAILED;
            }

            try {
                return defaultArgs.length == 0
                        ? constructorSpreader.invokeExact()
                        : constructorSpreader.invokeExact(args);
            } catch (Throwable t) {
                throw new IllegalStateException("Failed to instantiate record via bound MethodHandle", t);
            }
        }

        private static Object adaptAbsent(ValueAdapter adapter, Class<?> componentType) {
            return switch (adapter) {
                case DIRECT -> defaultValueForType(componentType);
                case JAVA_OPTIONAL -> Optional.empty();
                case ZOD_OPTION -> Option.none();
                case ZOD_NULLABLE -> Nullable.ofNull();
            };
        }

        private static Object adaptPresent(ValueAdapter adapter, Object value) {
            return switch (adapter) {
                case DIRECT -> value;
                case JAVA_OPTIONAL -> Optional.ofNullable(value);
                case ZOD_OPTION -> Option.some(value);
                case ZOD_NULLABLE -> Nullable.of(value);
            };
        }

        @Override
        public List<String> fieldNames() {
            List<String> names = new ArrayList<>(bindings.size());
            for (RecordFieldBinding b : bindings) {
                names.add(b.jsonKey());
            }
            return List.copyOf(names);
        }

        @Override
        public AnySchema fieldSchema(String name) {
            for (RecordFieldBinding b : bindings) {
                if (b.jsonKey().equals(name)) {
                    return b.schema();
                }
            }
            return null;
        }

        @Override
        public StructBackend<T> pick(String... keys) {
            Objects.requireNonNull(keys, "keys");
            Map<String, RecordFieldBinding> map = new LinkedHashMap<>();
            for (RecordFieldBinding b : bindings) {
                map.put(b.jsonKey(), b);
            }
            List<RecordFieldBinding> picked = new ArrayList<>(keys.length);
            for (String k : keys) {
                RecordFieldBinding found = map.get(k);
                if (found == null) {
                    throw new IllegalArgumentException("Unknown key \"" + k + "\" in .pick()");
                }
                picked.add(found);
            }
            return new RecordBackend<>(constructorSpreader, defaultArgs, List.copyOf(picked));
        }

        @Override
        public StructBackend<T> omit(String... keys) {
            Objects.requireNonNull(keys, "keys");
            Set<String> omitted = new LinkedHashSet<>(Arrays.asList(keys));
            Set<String> known = new LinkedHashSet<>(fieldNames());
            for (String k : omitted) {
                if (!known.contains(k)) {
                    throw new IllegalArgumentException("Unknown key \"" + k + "\" in .omit()");
                }
            }
            List<RecordFieldBinding> kept = new ArrayList<>();
            for (RecordFieldBinding b : bindings) {
                if (!omitted.contains(b.jsonKey())) {
                    kept.add(b);
                }
            }
            return new RecordBackend<>(constructorSpreader, defaultArgs, List.copyOf(kept));
        }
    }

    private record PojoBackend<T>(
            Supplier<T> factory,
            List<PojoFieldBinding<T>> bindings
    ) implements StructBackend<T> {

        @Override
        public Object parse(ParseContext ctx, Object input, UnknownKeysMode mode) {
            return parseInto(ctx, input, null, mode);
        }

        Object parseInto(ParseContext ctx, Object input, T existingDest, UnknownKeysMode mode) {
            if (!(input instanceof Map<?, ?> rawMap)) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("object")
                        .input(input));
                return ParseContext.FAILED;
            }

            T dest = existingDest != null ? existingDest : factory.get();
            Set<String> seenKeys = new LinkedHashSet<>(bindings.size());
            boolean allOk = true;

            for (PojoFieldBinding<T> binding : bindings) {
                ctx.checkCancelled();
                seenKeys.add(binding.jsonKey());
                boolean present = rawMap.containsKey(binding.jsonKey());
                Node fieldNode = InternalSchemaAccess.nodeOf(binding.schema());
                NodeKind kind = fieldNode.kind();

                if (!present) {
                    if (kind == NodeKind.OPTIONAL || kind == NodeKind.NULLISH) {
                        continue;
                    }
                    if (fieldNode instanceof AbsentHandler handler) {
                        ctx.pushKey(binding.jsonKey());
                        Object out;
                        try {
                            out = handler.parseAbsent(ctx);
                        } finally {
                            ctx.popPath();
                        }
                        if (out == ParseContext.FAILED) {
                            allOk = false;
                            if (ctx.shouldAbort()) {
                                break;
                            }
                        } else {
                            binding.setter().accept(dest, out);
                        }
                        continue;
                    }
                    ctx.pushKey(binding.jsonKey());
                    ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                            .expected("required")
                            .input(null));
                    ctx.popPath();
                    allOk = false;
                    if (ctx.shouldAbort()) {
                        break;
                    }
                    continue;
                }

                Object rawVal = rawMap.get(binding.jsonKey());
                ctx.pushKey(binding.jsonKey());
                Object out;
                try {
                    out = fieldNode.parse(ctx, rawVal);
                } finally {
                    ctx.popPath();
                }
                if (out == ParseContext.FAILED) {
                    allOk = false;
                    if (ctx.shouldAbort()) {
                        break;
                    }
                    continue;
                }
                binding.setter().accept(dest, out);
            }

            if (!allOk && ctx.shouldAbort()) {
                return ParseContext.FAILED;
            }

            if (mode == UnknownKeysMode.STRICT) {
                List<String> unrecognized = collectUnrecognized(rawMap, seenKeys);
                if (!unrecognized.isEmpty()) {
                    ctx.addIssue(ZodIssue.builder(IssueCode.UNRECOGNIZED_KEYS).keys(unrecognized));
                    allOk = false;
                }
            }

            return allOk ? dest : ParseContext.FAILED;
        }

        @Override
        public List<String> fieldNames() {
            List<String> names = new ArrayList<>(bindings.size());
            for (PojoFieldBinding<T> b : bindings) {
                names.add(b.jsonKey());
            }
            return List.copyOf(names);
        }

        @Override
        public AnySchema fieldSchema(String name) {
            for (PojoFieldBinding<T> b : bindings) {
                if (b.jsonKey().equals(name)) {
                    return b.schema();
                }
            }
            return null;
        }

        @Override
        public StructBackend<T> pick(String... keys) {
            Objects.requireNonNull(keys, "keys");
            Map<String, PojoFieldBinding<T>> map = new LinkedHashMap<>();
            for (PojoFieldBinding<T> b : bindings) {
                map.put(b.jsonKey(), b);
            }
            List<PojoFieldBinding<T>> picked = new ArrayList<>(keys.length);
            for (String k : keys) {
                PojoFieldBinding<T> found = map.get(k);
                if (found == null) {
                    throw new IllegalArgumentException("Unknown key \"" + k + "\" in .pick()");
                }
                picked.add(found);
            }
            return new PojoBackend<>(factory, List.copyOf(picked));
        }

        @Override
        public StructBackend<T> omit(String... keys) {
            Objects.requireNonNull(keys, "keys");
            Set<String> omitted = new LinkedHashSet<>(Arrays.asList(keys));
            Set<String> known = new LinkedHashSet<>(fieldNames());
            for (String k : omitted) {
                if (!known.contains(k)) {
                    throw new IllegalArgumentException("Unknown key \"" + k + "\" in .omit()");
                }
            }
            List<PojoFieldBinding<T>> kept = new ArrayList<>();
            for (PojoFieldBinding<T> b : bindings) {
                if (!omitted.contains(b.jsonKey())) {
                    kept.add(b);
                }
            }
            return new PojoBackend<>(factory, List.copyOf(kept));
        }
    }

    private static List<String> collectUnrecognized(Map<?, ?> rawMap, Set<String> seenKeys) {
        List<String> unrecognized = new ArrayList<>();
        for (Object keyObj : rawMap.keySet()) {
            String key = Objects.toString(keyObj, "null");
            if (!seenKeys.contains(key)) {
                unrecognized.add(key);
            }
        }
        Collections.sort(unrecognized);
        return unrecognized;
    }

    private record StructNodeImpl<T>(StructBackend<T> backend, UnknownKeysMode mode) implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            return backend.parse(ctx, input, mode);
        }

        @Override
        public NodeKind kind() {
            return NodeKind.STRUCT;
        }
    }
}
