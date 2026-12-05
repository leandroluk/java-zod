package io.github.leandroluk.zod.schema;

import io.github.leandroluk.zod.AnySchema;
import io.github.leandroluk.zod.BaseSchema;
import io.github.leandroluk.zod.IssueCode;
import io.github.leandroluk.zod.Meta;
import io.github.leandroluk.zod.MetaBuilder;
import io.github.leandroluk.zod.ParseOptions;
import io.github.leandroluk.zod.PathSegment;
import io.github.leandroluk.zod.RefineContext;
import io.github.leandroluk.zod.RefineOption;
import io.github.leandroluk.zod.Schema;
import io.github.leandroluk.zod.ZodIssue;
import io.github.leandroluk.zod.internal.ErrorOverride;
import io.github.leandroluk.zod.internal.InternalSchemaAccess;
import io.github.leandroluk.zod.internal.NodeKind;
import io.github.leandroluk.zod.internal.ParseContext;
import io.github.leandroluk.zod.internal.UnwrappingNode;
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

        /** Whether a failure of this step stops the remaining steps (Zod {@code abort: true}). */
        default boolean abortOnFailure() {
            return false;
        }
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

        RefinementStep<T> step = (ctx, val) -> {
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
                return false;
            }
            return true;
        };
        return abort ? new AbortingStep<>(step) : step;
    }

    private record AbortingStep<T>(RefinementStep<T> delegate) implements RefinementStep<T> {
        @Override
        public boolean apply(ParseContext ctx, T value) {
            return delegate.apply(ctx, value);
        }

        @Override
        public boolean abortOnFailure() {
            return true;
        }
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
                if (!step.apply(ctx, typed) && (step.abortOnFailure() || ctx.shouldAbort())) {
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
