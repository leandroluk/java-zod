package io.github.leandroluk.zod.schema;

import io.github.leandroluk.zod.BaseSchema;
import io.github.leandroluk.zod.IssueCode;
import io.github.leandroluk.zod.Meta;
import io.github.leandroluk.zod.MetaBuilder;
import io.github.leandroluk.zod.Schema;
import io.github.leandroluk.zod.ZodIssue;
import io.github.leandroluk.zod.internal.ErrorOverride;
import io.github.leandroluk.zod.internal.InternalSchemaAccess;
import io.github.leandroluk.zod.internal.Node;
import io.github.leandroluk.zod.internal.NodeKind;
import io.github.leandroluk.zod.internal.ParseContext;
import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Schema validating ordered lists of elements against an element schema.
 *
 * @param <T> element output type
 */
// @spec REQ-COLL-002
// @spec REQ-COLL-006
public final class ArraySchema<T> extends BaseSchema<List<T>> {
    private final Schema<T> element;
    private final Integer minSize;
    private final Integer maxSize;
    private final Integer exactSize;

    public ArraySchema(Schema<T> element) {
        this(element, null, null, null, Meta.EMPTY);
    }

    private ArraySchema(Schema<T> element, Integer minSize, Integer maxSize, Integer exactSize, Meta meta) {
        super(new ArrayNode<>(Objects.requireNonNull(element, "element"), minSize, maxSize, exactSize), meta);
        this.element = element;
        this.minSize = minSize;
        this.maxSize = maxSize;
        this.exactSize = exactSize;
    }

    public ArraySchema<T> min(int n) {
        return new ArraySchema<>(element, n, maxSize, exactSize, getMeta());
    }

    public ArraySchema<T> max(int n) {
        return new ArraySchema<>(element, minSize, n, exactSize, getMeta());
    }

    public ArraySchema<T> length(int n) {
        return new ArraySchema<>(element, minSize, maxSize, n, getMeta());
    }

    public ArraySchema<T> nonEmpty() {
        return min(1);
    }

    public Schema<T> element() {
        return element;
    }

    public Schema<T> unwrap() {
        return element;
    }

    public Integer minSize() {
        return minSize;
    }

    public Integer maxSize() {
        return maxSize;
    }

    public Integer exactSize() {
        return exactSize;
    }

    public ArraySchema<T> meta(Consumer<MetaBuilder> configure) {
        return new ArraySchema<>(element, minSize, maxSize, exactSize, applyMeta(getMeta(), configure));
    }

    public ArraySchema<T> error(String message) {
        return new ArraySchema<>(element, minSize, maxSize, exactSize,
                getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public ArraySchema<T> errorFn(Function<ZodIssue, String> fn) {
        return new ArraySchema<>(element, minSize, maxSize, exactSize,
                getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record ArrayNode<T>(
            Schema<T> element,
            Integer minSize,
            Integer maxSize,
            Integer exactSize
    ) implements Node {

        @Override
        @SuppressWarnings("unchecked")
        public Object parse(ParseContext ctx, Object input) {
            List<?> items = toList(input);
            if (items == null) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("array")
                        .input(input));
                return ParseContext.FAILED;
            }

            int count = items.size();
            boolean allOk = true;
            if (exactSize != null && count != exactSize) {
                ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                        .origin("array")
                        .minimum(exactSize)
                        .exact(true)
                        .inclusive(true)
                        .input(input));
                allOk = false;
            }
            if (minSize != null && count < minSize) {
                ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                        .origin("array")
                        .minimum(minSize)
                        .inclusive(true)
                        .input(input));
                allOk = false;
            }
            if (maxSize != null && count > maxSize) {
                ctx.addIssue(ZodIssue.builder(IssueCode.TOO_BIG)
                        .origin("array")
                        .maximum(maxSize)
                        .inclusive(true)
                        .input(input));
                allOk = false;
            }

            Node elementNode = InternalSchemaAccess.nodeOf(element);
            List<T> result = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                ctx.checkCancelled();
                ctx.pushIndex(i);
                Object parsed;
                try {
                    parsed = elementNode.parse(ctx, items.get(i));
                } finally {
                    ctx.popPath();
                }
                if (parsed == ParseContext.FAILED) {
                    allOk = false;
                    if (ctx.shouldAbort()) {
                        break;
                    }
                    continue;
                }
                result.add((T) parsed);
            }

            return allOk ? Collections.unmodifiableList(result) : ParseContext.FAILED;
        }

        private static List<?> toList(Object input) {
            if (input == null) {
                return null;
            }
            if (input instanceof List<?> list) {
                return list;
            }
            if (input instanceof Collection<?> col) {
                return new ArrayList<>(col);
            }
            if (input.getClass().isArray()) {
                int len = Array.getLength(input);
                List<Object> list = new ArrayList<>(len);
                for (int i = 0; i < len; i++) {
                    list.add(Array.get(input, i));
                }
                return list;
            }
            return null;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.ARRAY;
        }
    }
}
