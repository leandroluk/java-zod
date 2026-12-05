package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.AnySchema;
import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.Absent;
import com.github.leandroluk.zod.internal.AbsentHandler;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.internal.UnwrappingNode;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Wrapper schema catching inner validation failures and returning a fallback value.
 *
 * @param <T> inner output type
 */
// @spec REQ-OBJ-003
public final class CatchSchema<T> extends BaseSchema<T> {
    private final Schema<T> inner;
    private final Function<List<ZodIssue>, T> catchFn;

    public CatchSchema(Schema<T> inner, T fallback) {
        this(inner, issues -> fallback, Meta.EMPTY);
    }

    public CatchSchema(Schema<T> inner, Function<List<ZodIssue>, T> catchFn) {
        this(inner, Objects.requireNonNull(catchFn, "catchFn"), Meta.EMPTY);
    }

    private CatchSchema(Schema<T> inner, Function<List<ZodIssue>, T> catchFn, Meta meta) {
        super(new CatchNode<>(Objects.requireNonNull(inner, "inner"), catchFn), meta);
        this.inner = inner;
        this.catchFn = catchFn;
    }

    public Schema<T> unwrap() {
        return inner;
    }

    public CatchSchema<T> meta(Consumer<MetaBuilder> configure) {
        return new CatchSchema<>(inner, catchFn, applyMeta(getMeta(), configure));
    }

    public CatchSchema<T> error(String message) {
        return new CatchSchema<>(inner, catchFn, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public CatchSchema<T> errorFn(Function<ZodIssue, String> fn) {
        return new CatchSchema<>(inner, catchFn, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record CatchNode<T>(
            Schema<T> inner,
            Function<List<ZodIssue>, T> catchFn
    ) implements UnwrappingNode, AbsentHandler {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            if (input == Absent.INSTANCE) {
                return parseAbsent(ctx);
            }
            int mark = ctx.issueCount();
            Object out = InternalSchemaAccess.nodeOf(inner).parse(ctx, input);
            if (out != ParseContext.FAILED && ctx.issueCount() == mark) {
                return out;
            }
            List<ZodIssue> captured = ctx.copyIssuesFrom(mark);
            ctx.truncateIssues(mark);
            return catchFn.apply(captured);
        }

        @Override
        public Object parseAbsent(ParseContext ctx) {
            ZodIssue requiredIssue = ZodIssue.builder(IssueCode.INVALID_TYPE)
                    .expected("required")
                    .path(ctx.currentPath())
                    .message(ctx.locale().formatMessage(
                            ZodIssue.builder(IssueCode.INVALID_TYPE).expected("required").build()
                    ))
                    .build();
            return catchFn.apply(List.of(requiredIssue));
        }

        @Override
        public NodeKind kind() {
            return NodeKind.CATCH;
        }

        @Override
        public AnySchema unwrap() {
            return inner;
        }
    }
}
