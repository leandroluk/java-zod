package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.AnySchema;
import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.ZodIntersectionException;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Schema requiring both left and right schemas to succeed and recursively merging their outputs.
 * Unmergeable conflicts throw {@link ZodIntersectionException}.
 */
// @spec REQ-COMB-004
// @spec REQ-COMB-006
// @spec REQ-COMB-008
public final class IntersectionSchema extends BaseSchema<Object> {
    private final AnySchema left;
    private final AnySchema right;

    public IntersectionSchema(AnySchema left, AnySchema right) {
        this(left, right, Meta.EMPTY);
    }

    private IntersectionSchema(AnySchema left, AnySchema right, Meta meta) {
        super(new IntersectionNodeImpl(
                Objects.requireNonNull(left, "left"),
                Objects.requireNonNull(right, "right")), meta);
        this.left = left;
        this.right = right;
    }

    public AnySchema left() {
        return left;
    }

    public AnySchema right() {
        return right;
    }

    public IntersectionSchema meta(Consumer<MetaBuilder> configure) {
        return new IntersectionSchema(left, right, applyMeta(getMeta(), configure));
    }

    public IntersectionSchema error(String message) {
        return new IntersectionSchema(left, right, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public IntersectionSchema errorFn(Function<ZodIssue, String> fn) {
        return new IntersectionSchema(left, right, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private static Object mergeValues(Object a, Object b, String path) {
        if (a == null && b == null) {
            return null;
        }
        if (a == null || b == null) {
            throw new ZodIntersectionException("Unmergeable intersection at path \"" + path + "\": null vs non-nil");
        }
        if (a instanceof Map<?, ?> aMap && b instanceof Map<?, ?> bMap) {
            Map<String, Object> merged = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : aMap.entrySet()) {
                merged.put(Objects.toString(entry.getKey(), "null"), entry.getValue());
            }
            for (Map.Entry<?, ?> entry : bMap.entrySet()) {
                String k = Objects.toString(entry.getKey(), "null");
                if (merged.containsKey(k)) {
                    String subPath = path.isEmpty() ? k : path + "." + k;
                    merged.put(k, mergeValues(merged.get(k), entry.getValue(), subPath));
                } else {
                    merged.put(k, entry.getValue());
                }
            }
            return Collections.unmodifiableMap(merged);
        }
        if (a instanceof List<?> aList && b instanceof List<?> bList) {
            if (aList.size() != bList.size()) {
                throw new ZodIntersectionException(
                        "Unmergeable intersection at path \"" + path + "\": array lengths differ ("
                                + aList.size() + " != " + bList.size() + ")"
                );
            }
            List<Object> merged = new ArrayList<>(aList.size());
            for (int i = 0; i < aList.size(); i++) {
                merged.add(mergeValues(aList.get(i), bList.get(i), path + "[" + i + "]"));
            }
            return Collections.unmodifiableList(merged);
        }
        if (Objects.equals(a, b)) {
            return a;
        }
        throw new ZodIntersectionException(
                "Unmergeable intersection at path \"" + path + "\": conflicting values (" + a + " != " + b + ")"
        );
    }

    private record IntersectionNodeImpl(AnySchema left, AnySchema right) implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            ctx.checkCancelled();
            Object leftOut = InternalSchemaAccess.nodeOf(left).parse(ctx, input);
            if (leftOut == ParseContext.FAILED) {
                return ParseContext.FAILED;
            }
            Object rightOut = InternalSchemaAccess.nodeOf(right).parse(ctx, input);
            if (rightOut == ParseContext.FAILED) {
                return ParseContext.FAILED;
            }
            return mergeValues(leftOut, rightOut, "");
        }

        @Override
        public NodeKind kind() {
            return NodeKind.INTERSECTION;
        }
    }
}
