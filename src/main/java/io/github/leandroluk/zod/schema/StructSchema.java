package io.github.leandroluk.zod.schema;

import io.github.leandroluk.zod.AnySchema;
import io.github.leandroluk.zod.BaseSchema;
import io.github.leandroluk.zod.IssueCode;
import io.github.leandroluk.zod.Meta;
import io.github.leandroluk.zod.MetaBuilder;
import io.github.leandroluk.zod.Nullable;
import io.github.leandroluk.zod.ObjectNode;
import io.github.leandroluk.zod.Option;
import io.github.leandroluk.zod.ParseOptions;
import io.github.leandroluk.zod.ParseResult;
import io.github.leandroluk.zod.Schema;
import io.github.leandroluk.zod.SerializableAccessor;
import io.github.leandroluk.zod.UnknownKeysMode;
import io.github.leandroluk.zod.ZodCancelledException;
import io.github.leandroluk.zod.ZodException;
import io.github.leandroluk.zod.ZodIssue;
import io.github.leandroluk.zod.internal.AbsentHandler;
import io.github.leandroluk.zod.internal.ErrorOverride;
import io.github.leandroluk.zod.internal.InternalSchemaAccess;
import io.github.leandroluk.zod.internal.Node;
import io.github.leandroluk.zod.internal.NodeKind;
import io.github.leandroluk.zod.internal.ParseContext;
import io.github.leandroluk.zod.internal.ParseContextPool;
import io.github.leandroluk.zod.json.JsonDecoder;
import java.io.IOException;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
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
// @spec REQ-OPT-002
// @spec REQ-OPT-006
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

    private static final class FieldEntry {
        private String jsonKey;
        private final boolean explicitKey;
        private final int componentIndex;
        private final Class<?> componentType;
        private final AnySchema schema;
        private final ValueAdapter adapter;
        private boolean renamed;

        private FieldEntry(
                String jsonKey,
                boolean explicitKey,
                int componentIndex,
                Class<?> componentType,
                AnySchema schema,
                ValueAdapter adapter
        ) {
            this.jsonKey = jsonKey;
            this.explicitKey = explicitKey;
            this.componentIndex = componentIndex;
            this.componentType = componentType;
            this.schema = schema;
            this.adapter = adapter;
        }
    }

    /**
     * Handle returned by every field registration of a record struct. It allows renaming the
     * JSON (wire) key with {@link #key(String)} and also forwards the builder's registration methods, so the
     * classic fluent style {@code s.field(a, x).field(b, y)} keeps working.
     * Key precedence: explicit string key argument, then {@link #key(String)}, then the component name.
     *
     * @param <T> record type
     */
    public static final class FieldHandle<T> {
        private final RecordBuilder<T> builder;
        private final FieldEntry entry;

        private FieldHandle(RecordBuilder<T> builder, FieldEntry entry) {
            this.builder = builder;
            this.entry = entry;
        }

        /**
         * Renames the JSON key of this field.
         *
         * @param wireName the key used on the wire (parsing, errors, exporters)
         * @return this handle
         * @throws IllegalArgumentException if the name is null/blank, the field was already renamed, or an
         *                                  explicit string key different from {@code wireName} was given
         */
        public FieldHandle<T> key(String wireName) {
            if (wireName == null || wireName.isBlank()) {
                throw new IllegalArgumentException("Key passed to .key() must not be null or blank");
            }
            if (entry.renamed) {
                throw new IllegalArgumentException(
                        "Field \"" + entry.jsonKey + "\" already renamed; .key() can only be called once per field"
                );
            }
            if (entry.explicitKey && !entry.jsonKey.equals(wireName)) {
                throw new IllegalArgumentException(
                        "Conflicting JSON keys: explicit key \"" + entry.jsonKey + "\" and .key(\"" + wireName + "\")"
                );
            }
            entry.jsonKey = wireName;
            entry.renamed = true;
            return this;
        }

        public <F> FieldHandle<T> field(SerializableAccessor<T, F> accessor, Schema<F> schema) {
            return builder.field(accessor, schema);
        }

        public <F> FieldHandle<T> field(String jsonKey, SerializableAccessor<T, F> accessor, Schema<F> schema) {
            return builder.field(jsonKey, accessor, schema);
        }

        public <F> FieldHandle<T> fieldOptional(SerializableAccessor<T, Optional<F>> accessor, Schema<F> schema) {
            return builder.fieldOptional(accessor, schema);
        }

        public <F> FieldHandle<T> fieldOptional(
                String jsonKey,
                SerializableAccessor<T, Optional<F>> accessor,
                Schema<F> schema
        ) {
            return builder.fieldOptional(jsonKey, accessor, schema);
        }

        public <F> FieldHandle<T> fieldOption(SerializableAccessor<T, Option<F>> accessor, Schema<F> schema) {
            return builder.fieldOption(accessor, schema);
        }

        public <F> FieldHandle<T> fieldOption(
                String jsonKey,
                SerializableAccessor<T, Option<F>> accessor,
                Schema<F> schema
        ) {
            return builder.fieldOption(jsonKey, accessor, schema);
        }

        public <F> FieldHandle<T> fieldNullable(SerializableAccessor<T, Nullable<F>> accessor, Schema<F> schema) {
            return builder.fieldNullable(accessor, schema);
        }

        public <F> FieldHandle<T> fieldNullable(
                String jsonKey,
                SerializableAccessor<T, Nullable<F>> accessor,
                Schema<F> schema
        ) {
            return builder.fieldNullable(jsonKey, accessor, schema);
        }

        public FieldHandle<T> field(String name, AnySchema schema) {
            return builder.field(name, schema);
        }

        public FieldHandle<T> field(String jsonKey, String componentName, AnySchema schema) {
            return builder.field(jsonKey, componentName, schema);
        }
    }

    public static final class RecordBuilder<T> {
        private final Class<T> recordClass;
        private final RecordComponent[] components;
        private final Map<String, Integer> componentIndexByName = new LinkedHashMap<>();
        private final List<FieldEntry> entries = new ArrayList<>();
        private final Set<Integer> seenComponents = new LinkedHashSet<>();

        private RecordBuilder(Class<T> recordClass) {
            this.recordClass = recordClass;
            this.components = recordClass.getRecordComponents();
            for (int i = 0; i < components.length; i++) {
                componentIndexByName.put(components[i].getName(), i);
            }
        }

        public <F> FieldHandle<T> field(SerializableAccessor<T, F> accessor, Schema<F> schema) {
            String componentName = SerializableAccessor.extractMethodName(recordClass, accessor);
            return register(componentName, false, componentName, schema, ValueAdapter.DIRECT);
        }

        public <F> FieldHandle<T> field(String jsonKey, SerializableAccessor<T, F> accessor, Schema<F> schema) {
            String componentName = SerializableAccessor.extractMethodName(recordClass, accessor);
            return register(jsonKey, true, componentName, schema, ValueAdapter.DIRECT);
        }

        public <F> FieldHandle<T> fieldOptional(
                SerializableAccessor<T, Optional<F>> accessor,
                Schema<F> schema
        ) {
            String componentName = SerializableAccessor.extractMethodName(recordClass, accessor);
            return register(componentName, false, componentName, schema, ValueAdapter.JAVA_OPTIONAL);
        }

        public <F> FieldHandle<T> fieldOptional(
                String jsonKey,
                SerializableAccessor<T, Optional<F>> accessor,
                Schema<F> schema
        ) {
            String componentName = SerializableAccessor.extractMethodName(recordClass, accessor);
            return register(jsonKey, true, componentName, schema, ValueAdapter.JAVA_OPTIONAL);
        }

        public <F> FieldHandle<T> fieldOption(
                SerializableAccessor<T, Option<F>> accessor,
                Schema<F> schema
        ) {
            String componentName = SerializableAccessor.extractMethodName(recordClass, accessor);
            return register(componentName, false, componentName, schema, ValueAdapter.ZOD_OPTION);
        }

        public <F> FieldHandle<T> fieldOption(
                String jsonKey,
                SerializableAccessor<T, Option<F>> accessor,
                Schema<F> schema
        ) {
            String componentName = SerializableAccessor.extractMethodName(recordClass, accessor);
            return register(jsonKey, true, componentName, schema, ValueAdapter.ZOD_OPTION);
        }

        public <F> FieldHandle<T> fieldNullable(
                SerializableAccessor<T, Nullable<F>> accessor,
                Schema<F> schema
        ) {
            String componentName = SerializableAccessor.extractMethodName(recordClass, accessor);
            return register(componentName, false, componentName, schema, ValueAdapter.ZOD_NULLABLE);
        }

        public <F> FieldHandle<T> fieldNullable(
                String jsonKey,
                SerializableAccessor<T, Nullable<F>> accessor,
                Schema<F> schema
        ) {
            String componentName = SerializableAccessor.extractMethodName(recordClass, accessor);
            return register(jsonKey, true, componentName, schema, ValueAdapter.ZOD_NULLABLE);
        }

        public FieldHandle<T> field(String name, AnySchema schema) {
            return register(name, false, name, schema, ValueAdapter.DIRECT);
        }

        public FieldHandle<T> field(String jsonKey, String componentName, AnySchema schema) {
            return register(jsonKey, true, componentName, schema, ValueAdapter.DIRECT);
        }

        private FieldHandle<T> register(
                String jsonKey,
                boolean explicitKey,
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
            if (!seenComponents.add(idx)) {
                throw new IllegalArgumentException("Record component \"" + componentName + "\" registered more than once");
            }

            RecordComponent rc = components[idx];
            Class<?> componentType = rc.getType();
            NodeKind nk = InternalSchemaAccess.nodeOf(schema).kind();
            if (componentType.isPrimitive()
                    && (nk == NodeKind.OPTIONAL || nk == NodeKind.NULLABLE || nk == NodeKind.NULLISH)) {
                throw new IllegalArgumentException(
                        "Primitive record component \"" + componentName + "\" (" + componentType.getName()
                                + ") cannot be optional/nullable without a default"
                );
            }

            FieldEntry entry = new FieldEntry(jsonKey, explicitKey, idx, componentType, schema, adapter);
            entries.add(entry);
            return new FieldHandle<>(this, entry);
        }

        /** Resolves the final wire keys (after any {@code .key()}) and validates collisions. */
        private List<RecordFieldBinding> finish() {
            Set<String> seenJsonKeys = new LinkedHashSet<>();
            List<RecordFieldBinding> out = new ArrayList<>(entries.size());
            for (FieldEntry e : entries) {
                if (!seenJsonKeys.add(e.jsonKey)) {
                    throw new IllegalArgumentException("Duplicate JSON key \"" + e.jsonKey + "\" in Z.struct");
                }
                out.add(new RecordFieldBinding(e.jsonKey, e.componentIndex, e.componentType, e.schema, e.adapter));
            }
            return out;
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
        RecordBackend<T> backend = RecordBackend.of(
                ctorSpreader,
                defaultArgs,
                List.copyOf(builder.finish())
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
        PojoBackend<T> backend = PojoBackend.of(factory, List.copyOf(builder.bindings));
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
        return '\0'; // char: the only remaining primitive a record component can have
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

    // @spec REQ-OPT-002
    public T parseJsonTo(String json, T destination) {
        return parseJsonTo(json, destination, ParseOptions.defaults());
    }

    // @spec REQ-OPT-002
    public T parseJsonTo(String json, T destination, ParseOptions options) {
        return switch (safeParseJsonTo(json, destination, options)) {
            case ParseResult.Success<T> s -> s.value();
            case ParseResult.Failure<T> f -> throw f.error();
        };
    }

    // @spec REQ-OPT-002
    public T parseJsonTo(byte[] utf8Json, T destination) {
        return parseJsonTo(utf8Json, destination, ParseOptions.defaults());
    }

    // @spec REQ-OPT-002
    public T parseJsonTo(byte[] utf8Json, T destination, ParseOptions options) {
        return switch (safeParseJsonTo(utf8Json, destination, options)) {
            case ParseResult.Success<T> s -> s.value();
            case ParseResult.Failure<T> f -> throw f.error();
        };
    }

    // @spec REQ-OPT-002
    public ParseResult<T> safeParseJsonTo(String json, T destination) {
        return safeParseJsonTo(json, destination, ParseOptions.defaults());
    }

    // @spec REQ-OPT-002
    public ParseResult<T> safeParseJsonTo(String json, T destination, ParseOptions options) {
        Objects.requireNonNull(destination, "destination");
        if (!(backend instanceof PojoBackend<T> pojoBackend)) {
            throw new UnsupportedOperationException("parseJsonTo is supported only for mutable POJO Z.struct schemas");
        }
        return parseJsonInternal(json, options, (ctx, cancelCheck) ->
                pojoBackend.parseJsonStream(ctx, json, cancelCheck, destination, mode));
    }

    // @spec REQ-OPT-002
    public ParseResult<T> safeParseJsonTo(byte[] utf8Json, T destination) {
        return safeParseJsonTo(utf8Json, destination, ParseOptions.defaults());
    }

    // @spec REQ-OPT-002
    public ParseResult<T> safeParseJsonTo(byte[] utf8Json, T destination, ParseOptions options) {
        Objects.requireNonNull(utf8Json, "utf8Json");
        return safeParseJsonTo(new String(utf8Json, StandardCharsets.UTF_8), destination, options);
    }

    @Override
    // @spec REQ-OPT-002
    public ParseResult<T> safeParseJson(String json, ParseOptions options) {
        return parseJsonInternal(json, options, (ctx, cancelCheck) ->
                backend.parseJsonStream(ctx, json, cancelCheck, mode));
    }

    @Override
    // @spec REQ-OPT-002
    public ParseResult<T> safeParseJson(byte[] utf8Json, ParseOptions options) {
        Objects.requireNonNull(utf8Json, "utf8Json");
        return safeParseJson(new String(utf8Json, StandardCharsets.UTF_8), options);
    }

    @FunctionalInterface
    private interface StreamExecutor {
        Object run(ParseContext ctx, BooleanSupplier cancelCheck);
    }

    @SuppressWarnings("unchecked")
    private ParseResult<T> parseJsonInternal(String json, ParseOptions options, StreamExecutor executor) {
        ParseOptions resolved = options == null ? ParseOptions.defaults() : options;
        if (resolved.isCancelledNow()) {
            throw new ZodCancelledException(resolved.cancellationReason());
        }
        BooleanSupplier cancelCheck = resolved.hasCancellationChecks() ? resolved::isCancelledNow : null;
        ParseContext ctx = ParseContextPool.acquire(resolved);
        ErrorOverride errOverride = getMeta().errorOverride();
        ErrorOverride prevErr = ctx.getSchemaError();
        int prevDepth = ctx.getSchemaErrorDepth();
        if (errOverride != null) {
            ctx.setSchemaError(errOverride, ctx.pathLength());
        }
        try {
            Object out = executor.run(ctx, cancelCheck);
            if (out == ParseContext.FAILED || ctx.hasIssues()) {
                return ParseResult.failure(new ZodException(List.copyOf(ctx.issues())));
            }
            return ParseResult.success((T) out);
        } finally {
            if (errOverride != null) {
                ctx.setSchemaError(prevErr, prevDepth);
            }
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

        Object parseJsonStream(ParseContext ctx, String json, BooleanSupplier cancelCheck, UnknownKeysMode mode);

        List<String> fieldNames();

        AnySchema fieldSchema(String name);

        StructBackend<T> pick(String... keys);

        StructBackend<T> omit(String... keys);
    }

    private record RecordBackend<T>(
            MethodHandle constructorSpreader,
            Object[] defaultArgs,
            List<RecordFieldBinding> bindings,
            Map<String, Integer> keyIndex
    ) implements StructBackend<T> {

        static <T> RecordBackend<T> of(
                MethodHandle constructorSpreader,
                Object[] defaultArgs,
                List<RecordFieldBinding> bindings
        ) {
            Map<String, Integer> idx = new HashMap<>(bindings.size() * 2);
            for (int i = 0; i < bindings.size(); i++) {
                idx.put(bindings.get(i).jsonKey(), i);
            }
            return new RecordBackend<>(constructorSpreader, defaultArgs, bindings, Map.copyOf(idx));
        }

        @Override
        public Object parse(ParseContext ctx, Object input, UnknownKeysMode mode) {
            if (!(input instanceof Map<?, ?> rawMap)) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("object")
                        .input(input));
                return ParseContext.FAILED;
            }

            Object[] args = Arrays.copyOf(defaultArgs, defaultArgs.length);
            boolean allOk = true;

            for (RecordFieldBinding binding : bindings) {
                ctx.checkCancelled();
                boolean present = rawMap.containsKey(binding.jsonKey());
                if (!present) {
                    if (!handleAbsentRecordField(ctx, binding, args)) {
                        allOk = false;
                        if (ctx.shouldAbort()) {
                            break;
                        }
                    }
                    continue;
                }

                Object rawVal = rawMap.get(binding.jsonKey());
                Node fieldNode = InternalSchemaAccess.nodeOf(binding.schema());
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
                List<String> unrecognized = collectUnrecognized(rawMap, keyIndex);
                if (!unrecognized.isEmpty()) {
                    ctx.addIssue(ZodIssue.builder(IssueCode.UNRECOGNIZED_KEYS).keys(unrecognized));
                    allOk = false;
                }
            }

            return allOk ? instantiateRecord(args) : ParseContext.FAILED;
        }

        @Override
        public Object parseJsonStream(
                ParseContext ctx,
                String json,
                BooleanSupplier cancelCheck,
                UnknownKeysMode mode
        ) {
            Object[] args = Arrays.copyOf(defaultArgs, defaultArgs.length);
            boolean[] seen = new boolean[bindings.size()];
            final boolean[] state = new boolean[]{true, false, false}; // [allOk, nonObject, aborted]
            final List<String>[] unrecognizedRef = new List[]{null};

            JsonDecoder.decodeObjectStream(json, cancelCheck, new JsonDecoder.ObjectStreamHandler() {
                @Override
                public void onField(String key, JsonDecoder.StreamValueReader reader) throws IOException {
                    if (state[2]) {
                        reader.skipValue();
                        return;
                    }
                    ctx.checkCancelled();
                    Integer idxObj = keyIndex.get(key);
                    if (idxObj == null) {
                        if (mode == UnknownKeysMode.STRICT) {
                            if (unrecognizedRef[0] == null) {
                                unrecognizedRef[0] = new ArrayList<>();
                            }
                            unrecognizedRef[0].add(key);
                        }
                        reader.skipValue();
                        return;
                    }
                    int idx = idxObj;
                    seen[idx] = true;
                    RecordFieldBinding binding = bindings.get(idx);
                    Object rawVal = reader.readValue();
                    Node fieldNode = InternalSchemaAccess.nodeOf(binding.schema());
                    ctx.pushKey(key);
                    Object out;
                    try {
                        out = fieldNode.parse(ctx, rawVal);
                    } finally {
                        ctx.popPath();
                    }
                    if (out == ParseContext.FAILED) {
                        state[0] = false;
                        if (ctx.shouldAbort()) {
                            state[2] = true;
                        }
                        return;
                    }
                    args[binding.componentIndex()] = adaptPresent(binding.adapter(), out);
                }

                @Override
                public void onNonObject(Object value) {
                    state[1] = true;
                    state[0] = false;
                    ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                            .expected("object")
                            .input(value));
                }
            });

            if (state[1]) {
                return ParseContext.FAILED;
            }
            boolean allOk = state[0];
            if (!state[2]) {
                for (int i = 0; i < bindings.size(); i++) {
                    if (!seen[i]) {
                        ctx.checkCancelled();
                        if (!handleAbsentRecordField(ctx, bindings.get(i), args)) {
                            allOk = false;
                            if (ctx.shouldAbort()) {
                                return ParseContext.FAILED;
                            }
                        }
                    }
                }
            }
            if (!allOk && ctx.shouldAbort()) {
                return ParseContext.FAILED;
            }
            if (mode == UnknownKeysMode.STRICT && unrecognizedRef[0] != null) {
                Collections.sort(unrecognizedRef[0]);
                ctx.addIssue(ZodIssue.builder(IssueCode.UNRECOGNIZED_KEYS).keys(unrecognizedRef[0]));
                allOk = false;
            }
            return allOk ? instantiateRecord(args) : ParseContext.FAILED;
        }

        private boolean handleAbsentRecordField(ParseContext ctx, RecordFieldBinding binding, Object[] args) {
            Node fieldNode = InternalSchemaAccess.nodeOf(binding.schema());
            NodeKind kind = fieldNode.kind();
            if (kind == NodeKind.OPTIONAL || kind == NodeKind.NULLISH) {
                args[binding.componentIndex()] = adaptAbsent(binding.adapter(), binding.componentType());
                return true;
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
                    return false;
                }
                args[binding.componentIndex()] = adaptPresent(binding.adapter(), out);
                return true;
            }
            ctx.pushKey(binding.jsonKey());
            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                    .expected("required")
                    .input(null));
            ctx.popPath();
            return false;
        }

        private Object instantiateRecord(Object[] args) {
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
            return RecordBackend.of(constructorSpreader, defaultArgs, List.copyOf(picked));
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
            return RecordBackend.of(constructorSpreader, defaultArgs, List.copyOf(kept));
        }
    }

    private record PojoBackend<T>(
            Supplier<T> factory,
            List<PojoFieldBinding<T>> bindings,
            Map<String, Integer> keyIndex
    ) implements StructBackend<T> {

        static <T> PojoBackend<T> of(Supplier<T> factory, List<PojoFieldBinding<T>> bindings) {
            Map<String, Integer> idx = new HashMap<>(bindings.size() * 2);
            for (int i = 0; i < bindings.size(); i++) {
                idx.put(bindings.get(i).jsonKey(), i);
            }
            return new PojoBackend<>(factory, bindings, Map.copyOf(idx));
        }

        @Override
        public Object parse(ParseContext ctx, Object input, UnknownKeysMode mode) {
            return parseInto(ctx, input, null, mode);
        }

        @Override
        public Object parseJsonStream(
                ParseContext ctx,
                String json,
                BooleanSupplier cancelCheck,
                UnknownKeysMode mode
        ) {
            return parseJsonStream(ctx, json, cancelCheck, null, mode);
        }

        Object parseJsonStream(
                ParseContext ctx,
                String json,
                BooleanSupplier cancelCheck,
                T existingDest,
                UnknownKeysMode mode
        ) {
            T dest = existingDest != null ? existingDest : factory.get();
            boolean[] seen = new boolean[bindings.size()];
            final boolean[] state = new boolean[]{true, false, false}; // [allOk, nonObject, aborted]
            final List<String>[] unrecognizedRef = new List[]{null};

            JsonDecoder.decodeObjectStream(json, cancelCheck, new JsonDecoder.ObjectStreamHandler() {
                @Override
                public void onField(String key, JsonDecoder.StreamValueReader reader) throws IOException {
                    if (state[2]) {
                        reader.skipValue();
                        return;
                    }
                    ctx.checkCancelled();
                    Integer idxObj = keyIndex.get(key);
                    if (idxObj == null) {
                        if (mode == UnknownKeysMode.STRICT) {
                            if (unrecognizedRef[0] == null) {
                                unrecognizedRef[0] = new ArrayList<>();
                            }
                            unrecognizedRef[0].add(key);
                        }
                        reader.skipValue();
                        return;
                    }
                    int idx = idxObj;
                    seen[idx] = true;
                    PojoFieldBinding<T> binding = bindings.get(idx);
                    Object rawVal = reader.readValue();
                    Node fieldNode = InternalSchemaAccess.nodeOf(binding.schema());
                    ctx.pushKey(key);
                    Object out;
                    try {
                        out = fieldNode.parse(ctx, rawVal);
                    } finally {
                        ctx.popPath();
                    }
                    if (out == ParseContext.FAILED) {
                        state[0] = false;
                        if (ctx.shouldAbort()) {
                            state[2] = true;
                        }
                        return;
                    }
                    binding.setter().accept(dest, out);
                }

                @Override
                public void onNonObject(Object value) {
                    state[1] = true;
                    state[0] = false;
                    ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                            .expected("object")
                            .input(value));
                }
            });

            if (state[1]) {
                return ParseContext.FAILED;
            }
            boolean allOk = state[0];
            if (!state[2]) {
                for (int i = 0; i < bindings.size(); i++) {
                    if (!seen[i]) {
                        ctx.checkCancelled();
                        if (!handleAbsentPojoField(ctx, bindings.get(i), dest)) {
                            allOk = false;
                            if (ctx.shouldAbort()) {
                                return ParseContext.FAILED;
                            }
                        }
                    }
                }
            }
            if (!allOk && ctx.shouldAbort()) {
                return ParseContext.FAILED;
            }
            if (mode == UnknownKeysMode.STRICT && unrecognizedRef[0] != null) {
                Collections.sort(unrecognizedRef[0]);
                ctx.addIssue(ZodIssue.builder(IssueCode.UNRECOGNIZED_KEYS).keys(unrecognizedRef[0]));
                allOk = false;
            }
            return allOk ? dest : ParseContext.FAILED;
        }

        Object parseInto(ParseContext ctx, Object input, T existingDest, UnknownKeysMode mode) {
            if (!(input instanceof Map<?, ?> rawMap)) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("object")
                        .input(input));
                return ParseContext.FAILED;
            }

            T dest = existingDest != null ? existingDest : factory.get();
            boolean allOk = true;

            for (PojoFieldBinding<T> binding : bindings) {
                ctx.checkCancelled();
                boolean present = rawMap.containsKey(binding.jsonKey());
                if (!present) {
                    if (!handleAbsentPojoField(ctx, binding, dest)) {
                        allOk = false;
                        if (ctx.shouldAbort()) {
                            break;
                        }
                    }
                    continue;
                }

                Object rawVal = rawMap.get(binding.jsonKey());
                Node fieldNode = InternalSchemaAccess.nodeOf(binding.schema());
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
                List<String> unrecognized = collectUnrecognized(rawMap, keyIndex);
                if (!unrecognized.isEmpty()) {
                    ctx.addIssue(ZodIssue.builder(IssueCode.UNRECOGNIZED_KEYS).keys(unrecognized));
                    allOk = false;
                }
            }

            return allOk ? dest : ParseContext.FAILED;
        }

        private boolean handleAbsentPojoField(ParseContext ctx, PojoFieldBinding<T> binding, T dest) {
            Node fieldNode = InternalSchemaAccess.nodeOf(binding.schema());
            NodeKind kind = fieldNode.kind();
            if (kind == NodeKind.OPTIONAL || kind == NodeKind.NULLISH) {
                return true;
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
                    return false;
                }
                binding.setter().accept(dest, out);
                return true;
            }
            ctx.pushKey(binding.jsonKey());
            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                    .expected("required")
                    .input(null));
            ctx.popPath();
            return false;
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
            return PojoBackend.of(factory, List.copyOf(picked));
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
            return PojoBackend.of(factory, List.copyOf(kept));
        }
    }

    private static List<String> collectUnrecognized(Map<?, ?> rawMap, Map<String, Integer> keyIndex) {
        List<String> unrecognized = new ArrayList<>();
        for (Object keyObj : rawMap.keySet()) {
            String key = Objects.toString(keyObj, "null");
            if (!keyIndex.containsKey(key)) {
                unrecognized.add(key);
            }
        }
        if (!unrecognized.isEmpty()) {
            Collections.sort(unrecognized);
        }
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
