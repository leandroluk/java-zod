package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.AnySchema;
import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.ParseOptions;
import com.github.leandroluk.zod.PathSegment;
import com.github.leandroluk.zod.RefineContext;
import com.github.leandroluk.zod.RefineOption;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.internal.UnwrappingNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Schema wrapping an inner schema with additional custom refinements ({@code check}, {@code refine},
 * {@code superRefine}, {@code refineCtx}).
 *
 * @param <T> validated output type
 */
// @spec REQ-PIPE-003
public final class RefinedSchema<T> extends BaseSchema<T> {

    @FunctionalInterface
    public interface RefinementStep<T> {
        boolean apply(ParseContext ctx, T value);
    }

    private final Schema<T> inner;
    private final List<RefinementStep<T>> steps;

    public RefinedSchema(Schema<T> inner) {
        this(inner, List.of(), inner.getMeta());
    }

    private RefinedSchema(Schema<T> inner, List<RefinementStep<T>> steps, Meta meta) {
        super(new RefinedNode<>(Objects.requireNonNull(inner, "inner"), List.copyOf(steps)), meta);
        this.inner = inner;
        this.steps = List.copyOf(steps);
    }

    public Schema<T> unwrap() {
        return inner;
    }

    @Override
    public RefinedSchema<T> check(Function<T, List<ZodIssue>> checkFn) {
        Objects.requireNonNull(checkFn, "checkFn");
        return appendStep((ctx, val) -> {
            List<ZodIssue> list = checkFn.apply(val);
            if (list != null && !list.isEmpty()) {
                for (ZodIssue issue : list) {
                    ctx.addIssue(issue);
                }
                return false;
            }
            return true;
        });
    }

    @Override
    public RefinedSchema<T> refine(Predicate<T> predicate, RefineOption... opts) {
        Objects.requireNonNull(predicate, "predicate");
        return appendStep(buildPredicateStep((options, val) -> predicate.test(val), opts));
    }

    @Override
    public RefinedSchema<T> refineCtx(BiPredicate<ParseOptions, T> predicate, RefineOption... opts) {
        Objects.requireNonNull(predicate, "predicate");
        return appendStep(buildPredicateStep(predicate, opts));
    }

    @Override
    public RefinedSchema<T> superRefine(java.util.function.BiConsumer<T, RefineContext> inspector) {
        Objects.requireNonNull(inspector, "inspector");
        return appendStep((ctx, val) -> {
            RefineContext rc = new RefineContext(ctx);
            inspector.accept(val, rc);
            return !rc.hasFailed();
        });
    }

    public RefinedSchema<T> meta(Consumer<MetaBuilder> configure) {
        return new RefinedSchema<>(inner, steps, applyMeta(getMeta(), configure));
    }

    public RefinedSchema<T> error(String message) {
        return new RefinedSchema<>(inner, steps, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public RefinedSchema<T> errorFn(Function<ZodIssue, String> fn) {
        return new RefinedSchema<>(inner, steps, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private RefinedSchema<T> appendStep(RefinementStep<T> step) {
        List<RefinementStep<T>> next = new ArrayList<>(steps);
        next.add(step);
        return new RefinedSchema<>(inner, next, getMeta());
    }

    private static <T> RefinementStep<T> buildPredicateStep(
            BiPredicate<ParseOptions, T> predicate,
            RefineOption... opts
    ) {
        String message = "";
        Function<ZodIssue, String> messageFn = null;
        IssueCode code = IssueCode.CUSTOM;
        List<PathSegment> customPath = List.of();
        boolean abort = false;

        if (opts != null) {
            for (RefineOption opt : opts) {
                if (opt instanceof RefineOption.Message m) {
                    message = m.message();
                } else if (opt instanceof RefineOption.MessageFn mf) {
                    messageFn = mf.fn();
                } else if (opt instanceof RefineOption.Code c) {
                    code = c.code();
                } else if (opt instanceof RefineOption.Path p) {
                    customPath = p.path();
                } else if (opt instanceof RefineOption.Abort a) {
                    abort = a.abort();
                }
            }
        }

        final String finalMsg = message;
        final Function<ZodIssue, String> finalMsgFn = messageFn;
        final IssueCode finalCode = code;
        final List<PathSegment> finalPath = customPath;
        final boolean finalAbort = abort;

        return (ctx, val) -> {
            ctx.checkCancelled();
            if (!predicate.test(ctx.options(), val)) {
                for (PathSegment seg : finalPath) {
                    ctx.pushSegment(seg);
                }
                try {
                    ZodIssue.Builder b = ZodIssue.builder(finalCode).input(val);
                    if (!finalMsg.isEmpty()) {
                        b.message(finalMsg);
                    }
                    ZodIssue built = b.build();
                    if (finalMsgFn != null) {
                        String dynamicMsg = finalMsgFn.apply(built);
                        if (dynamicMsg != null && !dynamicMsg.isEmpty()) {
                            built = built.withMessage(dynamicMsg);
                        }
                    }
                    ctx.addIssue(built);
                } finally {
                    for (int i = 0; i < finalPath.size(); i++) {
                        ctx.popPath();
                    }
                }
                if (finalAbort) {
                    return false;
                }
                return false;
            }
            return true;
        };
    }

    private record RefinedNode<T>(Schema<T> inner, List<RefinementStep<T>> steps) implements UnwrappingNode {
        @Override
        @SuppressWarnings("unchecked")
        public Object parse(ParseContext ctx, Object input) {
            int mark = ctx.issueCount();
            Object out = InternalSchemaAccess.nodeOf(inner).parse(ctx, input);
            if (out == ParseContext.FAILED) {
                return ParseContext.FAILED;
            }
            T typed = (T) out;
            for (RefinementStep<T> step : steps) {
                ctx.checkCancelled();
                if (!step.apply(ctx, typed) && ctx.shouldAbort()) {
                    return ParseContext.FAILED;
                }
            }
            return ctx.issueCount() > mark ? ParseContext.FAILED : typed;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.CUSTOM;
        }

        @Override
        public AnySchema unwrap() {
            return inner;
        }
    }
}
