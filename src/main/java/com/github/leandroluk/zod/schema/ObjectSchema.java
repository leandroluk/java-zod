package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.AnySchema;
import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.ObjectNode;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.UnknownKeysMode;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.AbsentHandler;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.internal.UnwrappingNode;
import java.util.ArrayList;
import java.util.Arrays;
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
 * Schema validating dynamic {@code Map<String, Object>} payloads with Zod v4 unknown-key modes
 * and shape operations.
 */
// @spec REQ-OBJ-001
// @spec REQ-OBJ-002
// @spec REQ-OBJ-003
// @spec REQ-OBJ-009
public final class ObjectSchema extends BaseSchema<Map<String, Object>> implements ObjectNode {

    public record FieldEntry(String name, AnySchema schema) {}

    public static final class ObjectBuilder {
        private final List<FieldEntry> fields = new ArrayList<>();
        private final Set<String> seenNames = new LinkedHashSet<>();

        public ObjectBuilder field(String name, AnySchema schema) {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(schema, "Z.object: field schema cannot be null for \"" + name + "\"");
            if (!seenNames.add(name)) {
                throw new IllegalArgumentException("Duplicate field \"" + name + "\" registered in Z.object");
            }
            fields.add(new FieldEntry(name, schema));
            return this;
        }
    }

    private final List<FieldEntry> fields;
    private final UnknownKeysMode mode;
    private final AnySchema catchallSchema;

    private ObjectSchema(List<FieldEntry> fields, UnknownKeysMode mode, AnySchema catchallSchema, Meta meta) {
        super(new ObjectNodeImpl(List.copyOf(fields), mode, catchallSchema), meta);
        this.fields = List.copyOf(fields);
        this.mode = Objects.requireNonNull(mode, "mode");
        this.catchallSchema = catchallSchema;
    }

    public static ObjectSchema create(Consumer<ObjectBuilder> build) {
        return create(build, UnknownKeysMode.STRIP);
    }

    public static ObjectSchema create(Consumer<ObjectBuilder> build, UnknownKeysMode initialMode) {
        Objects.requireNonNull(build, "build");
        ObjectBuilder builder = new ObjectBuilder();
        build.accept(builder);
        return new ObjectSchema(builder.fields, initialMode, null, Meta.EMPTY);
    }

    public ObjectSchema strict() {
        return new ObjectSchema(fields, UnknownKeysMode.STRICT, null, getMeta());
    }

    public ObjectSchema loose() {
        return new ObjectSchema(fields, UnknownKeysMode.LOOSE, null, getMeta());
    }

    public ObjectSchema strip() {
        return new ObjectSchema(fields, UnknownKeysMode.STRIP, null, getMeta());
    }

    public ObjectSchema catchall(AnySchema catchallSchema) {
        Objects.requireNonNull(catchallSchema, "catchallSchema");
        return new ObjectSchema(fields, UnknownKeysMode.CATCHALL, catchallSchema, getMeta());
    }

    public ObjectSchema extend(Consumer<ObjectBuilder> build) {
        Objects.requireNonNull(build, "build");
        ObjectBuilder sub = new ObjectBuilder();
        build.accept(sub);
        Map<String, FieldEntry> merged = new LinkedHashMap<>();
        for (FieldEntry existing : fields) {
            merged.put(existing.name(), existing);
        }
        for (FieldEntry added : sub.fields) {
            merged.put(added.name(), added);
        }
        return new ObjectSchema(new ArrayList<>(merged.values()), mode, catchallSchema, getMeta());
    }

    public ObjectSchema pick(String... keys) {
        Objects.requireNonNull(keys, "keys");
        Map<String, FieldEntry> byName = indexFields();
        List<FieldEntry> picked = new ArrayList<>(keys.length);
        for (String key : keys) {
            FieldEntry entry = byName.get(key);
            if (entry == null) {
                throw new IllegalArgumentException("Unknown key \"" + key + "\" in .pick()");
            }
            picked.add(entry);
        }
        return new ObjectSchema(picked, mode, catchallSchema, getMeta());
    }

    public ObjectSchema omit(String... keys) {
        Objects.requireNonNull(keys, "keys");
        Map<String, FieldEntry> byName = indexFields();
        Set<String> omitted = new LinkedHashSet<>(Arrays.asList(keys));
        for (String key : omitted) {
            if (!byName.containsKey(key)) {
                throw new IllegalArgumentException("Unknown key \"" + key + "\" in .omit()");
            }
        }
        List<FieldEntry> kept = new ArrayList<>();
        for (FieldEntry entry : fields) {
            if (!omitted.contains(entry.name())) {
                kept.add(entry);
            }
        }
        return new ObjectSchema(kept, mode, catchallSchema, getMeta());
    }

    public ObjectSchema partial(String... keys) {
        Set<String> targets = resolveTargetKeys(keys, ".partial()");
        List<FieldEntry> updated = new ArrayList<>(fields.size());
        for (FieldEntry entry : fields) {
            if (targets == null || targets.contains(entry.name())) {
                updated.add(new FieldEntry(entry.name(), makeOptional(entry.schema())));
            } else {
                updated.add(entry);
            }
        }
        return new ObjectSchema(updated, mode, catchallSchema, getMeta());
    }

    public ObjectSchema required(String... keys) {
        Set<String> targets = resolveTargetKeys(keys, ".required()");
        List<FieldEntry> updated = new ArrayList<>(fields.size());
        for (FieldEntry entry : fields) {
            if (targets == null || targets.contains(entry.name())) {
                updated.add(new FieldEntry(entry.name(), unwrapOptional(entry.schema())));
            } else {
                updated.add(entry);
            }
        }
        return new ObjectSchema(updated, mode, catchallSchema, getMeta());
    }

    public EnumSchema<String> keyof() {
        return EnumSchema.ofStrings(fieldNames());
    }

    @Override
    public List<String> fieldNames() {
        List<String> names = new ArrayList<>(fields.size());
        for (FieldEntry entry : fields) {
            names.add(entry.name());
        }
        return List.copyOf(names);
    }

    @Override
    public AnySchema fieldSchema(String name) {
        for (FieldEntry entry : fields) {
            if (entry.name().equals(name)) {
                return entry.schema();
            }
        }
        return null;
    }

    @Override
    public UnknownKeysMode unknownKeysMode() {
        return mode;
    }

    @Override
    public AnySchema catchallSchema() {
        return catchallSchema;
    }

    public ObjectSchema meta(Consumer<MetaBuilder> configure) {
        return new ObjectSchema(fields, mode, catchallSchema, applyMeta(getMeta(), configure));
    }

    public ObjectSchema error(String message) {
        return new ObjectSchema(fields, mode, catchallSchema,
                getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public ObjectSchema errorFn(Function<ZodIssue, String> fn) {
        return new ObjectSchema(fields, mode, catchallSchema,
                getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private Map<String, FieldEntry> indexFields() {
        Map<String, FieldEntry> map = new LinkedHashMap<>(fields.size());
        for (FieldEntry entry : fields) {
            map.put(entry.name(), entry);
        }
        return map;
    }

    private Set<String> resolveTargetKeys(String[] keys, String opName) {
        if (keys == null || keys.length == 0) {
            return null;
        }
        Map<String, FieldEntry> byName = indexFields();
        Set<String> set = new LinkedHashSet<>();
        for (String key : keys) {
            if (!byName.containsKey(key)) {
                throw new IllegalArgumentException("Unknown key \"" + key + "\" in " + opName);
            }
            set.add(key);
        }
        return set;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static AnySchema makeOptional(AnySchema schema) {
        NodeKind k = InternalSchemaAccess.nodeOf(schema).kind();
        if (k == NodeKind.OPTIONAL || k == NodeKind.NULLISH) {
            return schema;
        }
        if (schema instanceof Schema s) {
            return new OptionalSchema<>(s);
        }
        return schema;
    }

    private static AnySchema unwrapOptional(AnySchema schema) {
        Node n = InternalSchemaAccess.nodeOf(schema);
        if (n.kind() == NodeKind.OPTIONAL && n instanceof UnwrappingNode u) {
            return u.unwrap();
        }
        if (n.kind() == NodeKind.NULLISH && n instanceof UnwrappingNode u) {
            AnySchema inner = u.unwrap();
            if (inner instanceof Schema<?> s) {
                return new NullableSchema<>(s);
            }
        }
        return schema;
    }

    private record ObjectNodeImpl(
            List<FieldEntry> fields,
            UnknownKeysMode mode,
            AnySchema catchallSchema
    ) implements Node {

        @Override
        public Object parse(ParseContext ctx, Object input) {
            if (!(input instanceof Map<?, ?> rawMap)) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("object")
                        .input(input));
                return ParseContext.FAILED;
            }

            Map<String, Object> result = new LinkedHashMap<>();
            Set<String> seenKeys = new LinkedHashSet<>(fields.size());
            boolean allOk = true;

            for (FieldEntry field : fields) {
                ctx.checkCancelled();
                seenKeys.add(field.name());
                boolean present = rawMap.containsKey(field.name());
                Node fieldNode = InternalSchemaAccess.nodeOf(field.schema());
                NodeKind kind = fieldNode.kind();

                if (!present) {
                    if (kind == NodeKind.OPTIONAL || kind == NodeKind.NULLISH) {
                        continue;
                    }
                    if (fieldNode instanceof AbsentHandler handler) {
                        ctx.pushKey(field.name());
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
                            result.put(field.name(), out);
                        }
                        continue;
                    }

                    ctx.pushKey(field.name());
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

                Object rawVal = rawMap.get(field.name());
                ctx.pushKey(field.name());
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
                result.put(field.name(), out);
            }

            if (!allOk && ctx.shouldAbort()) {
                return ParseContext.FAILED;
            }

            List<String> unrecognized = null;
            Node catchallNode = catchallSchema != null ? InternalSchemaAccess.nodeOf(catchallSchema) : null;
            for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                String key = Objects.toString(entry.getKey(), "null");
                if (seenKeys.contains(key)) {
                    continue;
                }
                switch (mode) {
                    case STRIP -> {
                        // Strip unknown keys (Zod v4 default)
                    }
                    case STRICT -> {
                        if (unrecognized == null) {
                            unrecognized = new ArrayList<>();
                        }
                        unrecognized.add(key);
                    }
                    case LOOSE -> result.put(key, entry.getValue());
                    case CATCHALL -> {
                        if (catchallNode != null) {
                            ctx.pushKey(key);
                            Object out;
                            try {
                                out = catchallNode.parse(ctx, entry.getValue());
                            } finally {
                                ctx.popPath();
                            }
                            if (out == ParseContext.FAILED) {
                                allOk = false;
                                if (ctx.shouldAbort()) {
                                    return ParseContext.FAILED;
                                }
                                continue;
                            }
                            result.put(key, out);
                        }
                    }
                }
            }

            if (unrecognized != null && !unrecognized.isEmpty()) {
                Collections.sort(unrecognized);
                ctx.addIssue(ZodIssue.builder(IssueCode.UNRECOGNIZED_KEYS)
                        .keys(unrecognized));
                allOk = false;
            }

            return allOk ? Collections.unmodifiableMap(result) : ParseContext.FAILED;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.OBJECT;
        }
    }
}
