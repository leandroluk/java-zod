package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.AbsentHandler;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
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
 * Schema validating dictionary records mapping validated keys to validated values.
 *
 * @param <K> key output type
 * @param <V> value output type
 */
// @spec REQ-OBJ-008
// @spec REQ-OBJ-009
public final class RecordSchema<K, V> extends BaseSchema<Map<K, V>> {

    public enum RecordMode {
        DEFAULT,
        PARTIAL,
        LOOSE
    }

    private final Schema<K> keySchema;
    private final Schema<V> valueSchema;
    private final RecordMode mode;

    private RecordSchema(Schema<K> keySchema, Schema<V> valueSchema, RecordMode mode, Meta meta) {
        super(new RecordNode<>(
                Objects.requireNonNull(keySchema, "keySchema"),
                Objects.requireNonNull(valueSchema, "valueSchema"),
                mode), meta);
        this.keySchema = keySchema;
        this.valueSchema = valueSchema;
        this.mode = mode;
    }

    public static <K, V> RecordSchema<K, V> create(Schema<K> keySchema, Schema<V> valueSchema) {
        return new RecordSchema<>(keySchema, valueSchema, RecordMode.DEFAULT, Meta.EMPTY);
    }

    public static <K, V> RecordSchema<K, V> partial(Schema<K> keySchema, Schema<V> valueSchema) {
        return new RecordSchema<>(keySchema, valueSchema, RecordMode.PARTIAL, Meta.EMPTY);
    }

    public static <K, V> RecordSchema<K, V> loose(Schema<K> keySchema, Schema<V> valueSchema) {
        return new RecordSchema<>(keySchema, valueSchema, RecordMode.LOOSE, Meta.EMPTY);
    }

    public Schema<K> keySchema() {
        return keySchema;
    }

    public Schema<V> valueSchema() {
        return valueSchema;
    }

    public RecordMode mode() {
        return mode;
    }

    public RecordSchema<K, V> meta(Consumer<MetaBuilder> configure) {
        return new RecordSchema<>(keySchema, valueSchema, mode, applyMeta(getMeta(), configure));
    }

    public RecordSchema<K, V> error(String message) {
        return new RecordSchema<>(keySchema, valueSchema, mode,
                getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public RecordSchema<K, V> errorFn(Function<ZodIssue, String> fn) {
        return new RecordSchema<>(keySchema, valueSchema, mode,
                getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record RecordNode<K, V>(
            Schema<K> keySchema,
            Schema<V> valueSchema,
            RecordMode mode
    ) implements Node {

        @Override
        @SuppressWarnings("unchecked")
        public Object parse(ParseContext ctx, Object input) {
            if (!(input instanceof Map<?, ?> rawMap)) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("record")
                        .input(input));
                return ParseContext.FAILED;
            }

            Node kNode = InternalSchemaAccess.nodeOf(keySchema);
            Node vNode = InternalSchemaAccess.nodeOf(valueSchema);
            boolean isEnumKey = kNode.kind() == NodeKind.ENUM && keySchema instanceof EnumSchema<?> es;
            List<String> expectedEnumKeys = isEnumKey ? ((EnumSchema<?>) keySchema).stringValues() : List.of();

            Map<K, V> result = new LinkedHashMap<>();
            Set<String> seenKeys = new LinkedHashSet<>();
            List<String> unrecognized = null;
            boolean allOk = true;

            for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                ctx.checkCancelled();
                String keyStr = Objects.toString(entry.getKey(), "null");
                int mark = ctx.issueCount();
                Object parsedKey = kNode.parse(ctx, keyStr);
                if (parsedKey == ParseContext.FAILED) {
                    if (mode == RecordMode.LOOSE) {
                        ctx.truncateIssues(mark);
                        continue;
                    }
                    if (isEnumKey) {
                        ctx.truncateIssues(mark);
                        if (unrecognized == null) {
                            unrecognized = new ArrayList<>();
                        }
                        unrecognized.add(keyStr);
                        allOk = false;
                        continue;
                    }
                    ctx.truncateIssues(mark);
                    ctx.pushKey(keyStr);
                    ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_KEY)
                            .origin("record")
                            .key(keyStr)
                            .input(keyStr));
                    ctx.popPath();
                    allOk = false;
                    if (ctx.shouldAbort()) {
                        break;
                    }
                    continue;
                }

                seenKeys.add(keyStr);
                ctx.pushKey(keyStr);
                Object parsedVal;
                try {
                    parsedVal = vNode.parse(ctx, entry.getValue());
                } finally {
                    ctx.popPath();
                }
                if (parsedVal == ParseContext.FAILED) {
                    allOk = false;
                    if (ctx.shouldAbort()) {
                        break;
                    }
                    continue;
                }
                result.put((K) parsedKey, (V) parsedVal);
            }

            if (unrecognized != null && !unrecognized.isEmpty()) {
                Collections.sort(unrecognized);
                ctx.addIssue(ZodIssue.builder(IssueCode.UNRECOGNIZED_KEYS).keys(unrecognized));
                allOk = false;
            }

            if (isEnumKey && mode == RecordMode.DEFAULT) {
                NodeKind valKind = vNode.kind();
                for (String expected : expectedEnumKeys) {
                    if (!seenKeys.contains(expected)) {
                        if (valKind == NodeKind.OPTIONAL || valKind == NodeKind.NULLISH) {
                            continue;
                        }
                        if (vNode instanceof AbsentHandler handler) {
                            ctx.pushKey(expected);
                            Object out = handler.parseAbsent(ctx);
                            ctx.popPath();
                            if (out != ParseContext.FAILED) {
                                Object enumKey = kNode.parse(ctx, expected);
                                result.put((K) enumKey, (V) out);
                                continue;
                            }
                        }
                        ctx.pushKey(expected);
                        ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                                .expected("required")
                                .input(null));
                        ctx.popPath();
                        allOk = false;
                    }
                }
            }

            return allOk ? Collections.unmodifiableMap(result) : ParseContext.FAILED;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.RECORD;
        }
    }
}
