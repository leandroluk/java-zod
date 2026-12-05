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
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Schema validating unique sets of elements, collapsing duplicate inputs.
 *
 * @param <T> element output type
 */
// @spec REQ-COLL-004
// @spec REQ-COLL-006
public final class SetSchema<T> extends BaseSchema<Set<T>> {
    private final Schema<T> element;
    private final Integer minSize;
    private final Integer maxSize;
    private final Integer exactSize;

    public SetSchema(Schema<T> element) {
        this(element, null, null, null, Meta.EMPTY);
    }

    private SetSchema(Schema<T> element, Integer minSize, Integer maxSize, Integer exactSize, Meta meta) {
        super(new SetNode<>(Objects.requireNonNull(element, "element"), minSize, maxSize, exactSize), meta);
        this.element = element;
        this.minSize = minSize;
        this.maxSize = maxSize;
        this.exactSize = exactSize;
    }

    public SetSchema<T> min(int n) {
        return new SetSchema<>(element, n, maxSize, exactSize, getMeta());
    }

    public SetSchema<T> max(int n) {
        return new SetSchema<>(element, minSize, n, exactSize, getMeta());
    }

    public SetSchema<T> size(int n) {
        return new SetSchema<>(element, minSize, maxSize, n, getMeta());
    }

    public SetSchema<T> nonEmpty() {
        return min(1);
    }

    public Schema<T> element() {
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

    public SetSchema<T> meta(Consumer<MetaBuilder> configure) {
        return new SetSchema<>(element, minSize, maxSize, exactSize, applyMeta(getMeta(), configure));
    }

    public SetSchema<T> error(String message) {
        return new SetSchema<>(element, minSize, maxSize, exactSize,
                getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public SetSchema<T> errorFn(Function<ZodIssue, String> fn) {
        return new SetSchema<>(element, minSize, maxSize, exactSize,
                getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record SetNode<T>(
            Schema<T> element,
            Integer minSize,
            Integer maxSize,
            Integer exactSize
    ) implements Node {
        @Override
        @SuppressWarnings("unchecked")
        public Object parse(ParseContext ctx, Object input) {
            if (!(input instanceof Collection<?> items)) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("set")
                        .input(input));
                return ParseContext.FAILED;
            }

            Node elemNode = InternalSchemaAccess.nodeOf(element);
            Set<T> result = new LinkedHashSet<>();
            boolean allOk = true;
            int idx = 0;
            for (Object item : items) {
                ctx.checkCancelled();
                ctx.pushIndex(idx++);
                Object parsed;
                try {
                    parsed = elemNode.parse(ctx, item);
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

            if (!allOk) {
                return ParseContext.FAILED;
            }

            int count = result.size();
            if (exactSize != null && count != exactSize) {
                ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                        .origin("set")
                        .minimum(exactSize)
                        .exact(true)
                        .inclusive(true)
                        .input(input));
                return ParseContext.FAILED;
            }
            if (minSize != null && count < minSize) {
                ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                        .origin("set")
                        .minimum(minSize)
                        .inclusive(true)
                        .input(input));
                return ParseContext.FAILED;
            }
            if (maxSize != null && count > maxSize) {
                ctx.addIssue(ZodIssue.builder(IssueCode.TOO_BIG)
                        .origin("set")
                        .maximum(maxSize)
                        .inclusive(true)
                        .input(input));
                return ParseContext.FAILED;
            }
            return Collections.unmodifiableSet(result);
        }

        @Override
        public NodeKind kind() {
            return NodeKind.SET;
        }
    }
}
