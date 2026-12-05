package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Schema validating {@link Instant} values (accepting {@link Instant}, {@link OffsetDateTime},
 * {@link ZonedDateTime}, {@link Date}, or RFC-3339 strings).
 */
// @spec REQ-PRIM-001
// @spec REQ-PRIM-009
public final class DateSchema extends BaseSchema<Instant> {
    private final Instant minDate;
    private final Instant maxDate;

    public DateSchema() {
        this(null, null, Meta.EMPTY);
    }

    public DateSchema(Node customNode, Meta meta) {
        super(customNode, meta);
        this.minDate = null;
        this.maxDate = null;
    }

    private DateSchema(Instant minDate, Instant maxDate, Meta meta) {
        super(new DateNode(minDate, maxDate), meta);
        this.minDate = minDate;
        this.maxDate = maxDate;
    }

    public DateSchema min(Instant min) {
        Objects.requireNonNull(min, "min");
        return new DateSchema(min, maxDate, getMeta());
    }

    public DateSchema max(Instant max) {
        Objects.requireNonNull(max, "max");
        return new DateSchema(minDate, max, getMeta());
    }

    public Instant minDate() {
        return minDate;
    }

    public Instant maxDate() {
        return maxDate;
    }

    public DateSchema meta(Consumer<MetaBuilder> configure) {
        if (rawNode() instanceof DateNode) {
            return new DateSchema(minDate, maxDate, applyMeta(getMeta(), configure));
        }
        return new DateSchema(rawNode(), applyMeta(getMeta(), configure));
    }

    public DateSchema error(String message) {
        if (rawNode() instanceof DateNode) {
            return new DateSchema(minDate, maxDate, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
        }
        return new DateSchema(rawNode(), getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public DateSchema errorFn(Function<ZodIssue, String> fn) {
        if (rawNode() instanceof DateNode) {
            return new DateSchema(minDate, maxDate, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
        }
        return new DateSchema(rawNode(), getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    static Object checkRange(ParseContext ctx, Instant value, Instant min, Instant max) {
        boolean ok = true;
        if (min != null && value.isBefore(min)) {
            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                    .origin("date")
                    .minimum(min)
                    .inclusive(true)
                    .input(value));
            ok = false;
        }
        if (max != null && value.isAfter(max)) {
            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_BIG)
                    .origin("date")
                    .maximum(max)
                    .inclusive(true)
                    .input(value));
            ok = false;
        }
        return ok ? value : ParseContext.FAILED;
    }

    private static final class DateNode implements Node {
        private final Instant min;
        private final Instant max;

        DateNode(Instant min, Instant max) {
            this.min = min;
            this.max = max;
        }

        @Override
        public Object parse(ParseContext ctx, Object input) {
            Instant instant = null;
            if (input instanceof Instant i) {
                instant = i;
            } else if (input instanceof OffsetDateTime odt) {
                instant = odt.toInstant();
            } else if (input instanceof ZonedDateTime zdt) {
                instant = zdt.toInstant();
            } else if (input instanceof Date d) {
                instant = d.toInstant();
            } else if (input instanceof String s) {
                try {
                    instant = OffsetDateTime.parse(s).toInstant();
                } catch (DateTimeParseException ignored) {
                    try {
                        instant = Instant.parse(s);
                    } catch (DateTimeParseException ignored2) {
                        // Fall through to issue
                    }
                }
            }
            if (instant == null) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("date")
                        .input(input));
                return ParseContext.FAILED;
            }
            return checkRange(ctx, instant, min, max);
        }

        @Override
        public NodeKind kind() {
            return NodeKind.DATE;
        }
    }
}
