package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.AnySchema;
import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Schema validating fixed-length heterogeneous positional arrays, with optional trailing {@code rest} schema.
 */
// @spec REQ-COLL-003
// @spec REQ-COLL-006
public final class TupleSchema extends BaseSchema<List<Object>> {
    private final List<AnySchema> items;
    private final AnySchema rest;

    public TupleSchema(AnySchema... items) {
        this(Arrays.asList(Objects.requireNonNull(items, "items")), null, Meta.EMPTY);
    }

    private TupleSchema(List<AnySchema> items, AnySchema rest, Meta meta) {
        super(new TupleNode(List.copyOf(items), rest), meta);
        this.items = List.copyOf(items);
        this.rest = rest;
    }

    public TupleSchema rest(AnySchema restSchema) {
        return new TupleSchema(items, Objects.requireNonNull(restSchema, "restSchema"), getMeta());
    }

    public List<AnySchema> items() {
        return items;
    }

    public AnySchema restSchema() {
        return rest;
    }

    public TupleSchema meta(Consumer<MetaBuilder> configure) {
        return new TupleSchema(items, rest, applyMeta(getMeta(), configure));
    }

    public TupleSchema error(String message) {
        return new TupleSchema(items, rest, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public TupleSchema errorFn(Function<ZodIssue, String> fn) {
        return new TupleSchema(items, rest, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record TupleNode(List<AnySchema> items, AnySchema rest) implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            if (input == null) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("tuple")
                        .input(null));
                return ParseContext.FAILED;
            }
            if (!(input instanceof List<?> arr)) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("array")
                        .input(input));
                return ParseContext.FAILED;
            }

            int itemCount = items.size();
            int inputLen = arr.size();
            if (rest == null) {
                if (inputLen < itemCount) {
                    ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                            .origin("array")
                            .minimum(itemCount)
                            .exact(true)
                            .inclusive(true)
                            .input(input));
                    return ParseContext.FAILED;
                }
                if (inputLen > itemCount) {
                    ctx.addIssue(ZodIssue.builder(IssueCode.TOO_BIG)
                            .origin("array")
                            .maximum(itemCount)
                            .exact(true)
                            .inclusive(true)
                            .input(input));
                    return ParseContext.FAILED;
                }
            } else if (inputLen < itemCount) {
                ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                        .origin("array")
                        .minimum(itemCount)
                        .inclusive(true)
                        .input(input));
                return ParseContext.FAILED;
            }

            List<Object> result = new ArrayList<>(inputLen);
            boolean allOk = true;
            Node restNode = rest != null ? InternalSchemaAccess.nodeOf(rest) : null;
            for (int i = 0; i < inputLen; i++) {
                ctx.checkCancelled();
                Node targetNode = i < itemCount ? InternalSchemaAccess.nodeOf(items.get(i)) : restNode;
                ctx.pushIndex(i);
                Object parsed;
                try {
                    parsed = targetNode.parse(ctx, arr.get(i));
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
                result.add(parsed);
            }
            return allOk ? Collections.unmodifiableList(result) : ParseContext.FAILED;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.TUPLE;
        }
    }
}
