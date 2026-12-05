package io.github.leandroluk.zod.schema;

import io.github.leandroluk.zod.BaseSchema;
import io.github.leandroluk.zod.IssueCode;
import io.github.leandroluk.zod.Meta;
import io.github.leandroluk.zod.MetaBuilder;
import io.github.leandroluk.zod.ZodIssue;
import io.github.leandroluk.zod.internal.ErrorOverride;
import io.github.leandroluk.zod.internal.Node;
import io.github.leandroluk.zod.internal.NodeKind;
import io.github.leandroluk.zod.internal.ParseContext;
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
    private final boolean coerce;

    public DateSchema() {
        this(null, null, false, Meta.EMPTY);
    }

    static DateSchema coerced() {
        return new DateSchema(null, null, true, Meta.EMPTY);
    }

    public DateSchema(Node customNode, Meta meta) {
        super(customNode, meta);
        this.minDate = null;
        this.maxDate = null;
        this.coerce = false;
    }

    private DateSchema(Instant minDate, Instant maxDate, boolean coerce, Meta meta) {
        super(new DateNode(minDate, maxDate, coerce), meta);
        this.minDate = minDate;
        this.maxDate = maxDate;
        this.coerce = coerce;
    }

    public DateSchema min(Instant min) {
        Objects.requireNonNull(min, "min");
        return new DateSchema(min, maxDate, coerce, getMeta());
    }

    public DateSchema max(Instant max) {
        Objects.requireNonNull(max, "max");
        return new DateSchema(minDate, max, coerce, getMeta());
    }

    public Instant minDate() {
        return minDate;
    }

    public Instant maxDate() {
        return maxDate;
    }

    public DateSchema meta(Consumer<MetaBuilder> configure) {
        if (rawNode() instanceof DateNode) {
            return new DateSchema(minDate, maxDate, coerce, applyMeta(getMeta(), configure));
        }
        return new DateSchema(rawNode(), applyMeta(getMeta(), configure));
    }

    public DateSchema error(String message) {
        if (rawNode() instanceof DateNode) {
            return new DateSchema(minDate, maxDate, coerce, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
        }
        return new DateSchema(rawNode(), getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public DateSchema errorFn(Function<ZodIssue, String> fn) {
        if (rawNode() instanceof DateNode) {
            return new DateSchema(minDate, maxDate, coerce, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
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
        private final boolean coerce;

        DateNode(Instant min, Instant max, boolean coerce) {
            this.min = min;
            this.max = max;
            this.coerce = coerce;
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
                instant = parseString(coerce ? s.trim() : s);
            } else if (coerce && input instanceof Number n) {
                instant = epochToInstant(n.longValue());
            }
            if (instant == null) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("date")
                        .input(input));
                return ParseContext.FAILED;
            }
            return checkRange(ctx, instant, min, max);
        }

        private Instant parseString(String s) {
            try {
                return OffsetDateTime.parse(s).toInstant();
            } catch (DateTimeParseException ignored) {
                try {
                    return Instant.parse(s);
                } catch (DateTimeParseException ignored2) {
                    if (coerce) {
                        try {
                            return Instant.ofEpochMilli(Long.parseLong(s));
                        } catch (NumberFormatException ignored3) {
                            // Fall through to issue
                        }
                    }
                    return null;
                }
            }
        }

        private static Instant epochToInstant(long value) {
            return Math.abs(value) < 100_000_000_000L
                    ? Instant.ofEpochSecond(value)
                    : Instant.ofEpochMilli(value);
        }

        @Override
        public NodeKind kind() {
            return NodeKind.DATE;
        }
    }
}
