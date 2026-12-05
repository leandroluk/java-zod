package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Schema validating key-value maps against key and value schemas.
 *
 * @param <K> key type
 * @param <V> value type
 */
// @spec REQ-COLL-005
// @spec REQ-COLL-006
public final class MapSchema<K, V> extends BaseSchema<Map<K, V>> {
    private final Schema<K> keySchema;
    private final Schema<V> valueSchema;
    private final Integer minSize;
    private final Integer maxSize;
    private final Integer exactSize;

    public MapSchema(Schema<K> keySchema, Schema<V> valueSchema) {
        this(keySchema, valueSchema, null, null, null, Meta.EMPTY);
    }

    private MapSchema(
            Schema<K> keySchema,
            Schema<V> valueSchema,
            Integer minSize,
            Integer maxSize,
            Integer exactSize,
            Meta meta
    ) {
        super(new MapNode<>(
                Objects.requireNonNull(keySchema, "keySchema"),
                Objects.requireNonNull(valueSchema, "valueSchema"),
                minSize, maxSize, exactSize), meta);
        this.keySchema = keySchema;
        this.valueSchema = valueSchema;
        this.minSize = minSize;
        this.maxSize = maxSize;
        this.exactSize = exactSize;
    }

    public MapSchema<K, V> min(int n) {
        return new MapSchema<>(keySchema, valueSchema, n, maxSize, exactSize, getMeta());
    }

    public MapSchema<K, V> max(int n) {
        return new MapSchema<>(keySchema, valueSchema, minSize, n, exactSize, getMeta());
    }

    public MapSchema<K, V> size(int n) {
        return new MapSchema<>(keySchema, valueSchema, minSize, maxSize, n, getMeta());
    }

    public MapSchema<K, V> nonEmpty() {
        return min(1);
    }

    public Schema<K> keySchema() {
        return keySchema;
    }

    public Schema<V> valueSchema() {
        return valueSchema;
    }

    public MapSchema<K, V> meta(Consumer<MetaBuilder> configure) {
        return new MapSchema<>(keySchema, valueSchema, minSize, maxSize, exactSize, applyMeta(getMeta(), configure));
    }

    public MapSchema<K, V> error(String message) {
        return new MapSchema<>(keySchema, valueSchema, minSize, maxSize, exactSize,
                getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public MapSchema<K, V> errorFn(Function<ZodIssue, String> fn) {
        return new MapSchema<>(keySchema, valueSchema, minSize, maxSize, exactSize,
                getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record MapNode<K, V>(
            Schema<K> keySchema,
            Schema<V> valueSchema,
            Integer minSize,
            Integer maxSize,
            Integer exactSize
    ) implements Node {
        @Override
        @SuppressWarnings("unchecked")
        public Object parse(ParseContext ctx, Object input) {
            if (!(input instanceof Map<?, ?> rawMap)) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("map")
                        .input(input));
                return ParseContext.FAILED;
            }

            int count = rawMap.size();
            boolean sizeOk = true;
            if (exactSize != null && count != exactSize) {
                ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                        .origin("map")
                        .minimum(exactSize)
                        .exact(true)
                        .inclusive(true)
                        .input(input));
                sizeOk = false;
            }
            if (minSize != null && count < minSize) {
                ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                        .origin("map")
                        .minimum(minSize)
                        .inclusive(true)
                        .input(input));
                sizeOk = false;
            }
            if (maxSize != null && count > maxSize) {
                ctx.addIssue(ZodIssue.builder(IssueCode.TOO_BIG)
                        .origin("map")
                        .maximum(maxSize)
                        .inclusive(true)
                        .input(input));
                sizeOk = false;
            }
            if (!sizeOk) {
                return ParseContext.FAILED;
            }

            Node kNode = InternalSchemaAccess.nodeOf(keySchema);
            Node vNode = InternalSchemaAccess.nodeOf(valueSchema);
            Map<K, V> result = new LinkedHashMap<>(count);
            boolean allOk = true;

            for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                ctx.checkCancelled();
                Object rawKey = entry.getKey();
                int issueStart = ctx.issueCount();
                Object parsedKey = kNode.parse(ctx, rawKey);
                if (parsedKey == ParseContext.FAILED) {
                    List<ZodIssue> keyIssues = ctx.copyIssuesFrom(issueStart);
                    ctx.truncateIssues(issueStart);
                    ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_KEY)
                            .origin("map")
                            .key(rawKey)
                            .issues(keyIssues)
                            .input(rawKey));
                    allOk = false;
                    if (ctx.shouldAbort()) {
                        break;
                    }
                    continue;
                }

                String pathKey = Objects.toString(rawKey, "null");
                ctx.pushKey(pathKey);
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

            return allOk ? Collections.unmodifiableMap(result) : ParseContext.FAILED;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.MAP;
        }
    }
}
