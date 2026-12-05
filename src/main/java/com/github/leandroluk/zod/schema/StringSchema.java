package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.CheckOption;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.json.JsonNumber;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Schema validating and transforming {@link String} values.
 */
// @spec REQ-PRIM-002
// @spec REQ-PRIM-009
public final class StringSchema extends BaseSchema<String> {

    private enum CheckKind {
        MIN, MAX, LENGTH, REGEX, INCLUDES, STARTS_WITH, ENDS_WITH, LOWERCASE, UPPERCASE, CUSTOM
    }

    private record StringCheck(
            CheckKind kind,
            int intVal,
            String strVal,
            Pattern regex,
            Predicate<String> custom,
            String formatTag,
            ErrorOverride override
    ) {}

    private enum TransformKind {
        TRIM, TO_LOWER_CASE, TO_UPPER_CASE, SLUGIFY, NORMALIZE
    }

    private record StringTransform(TransformKind kind, Normalizer.Form normForm) {}

    private final List<StringCheck> checks;
    private final List<StringTransform> transforms;
    private final String formatName;
    private final boolean coerce;

    public StringSchema() {
        this(List.of(), List.of(), "", false, Meta.EMPTY);
    }

    private StringSchema(
            List<StringCheck> checks,
            List<StringTransform> transforms,
            String formatName,
            boolean coerce,
            Meta meta
    ) {
        super(createNode(checks, transforms, formatName, coerce), meta);
        this.checks = List.copyOf(checks);
        this.transforms = List.copyOf(transforms);
        this.formatName = formatName == null ? "" : formatName;
        this.coerce = coerce;
    }

    private static Node createNode(
            List<StringCheck> checks,
            List<StringTransform> transforms,
            String formatName,
            boolean coerce
    ) {
        Node base = new StringNode(List.copyOf(checks), List.copyOf(transforms), formatName == null ? "" : formatName);
        return coerce ? new CoercedStringNode(base) : base;
    }

    static StringSchema coerced() {
        return new StringSchema(List.of(), List.of(), "", true, Meta.EMPTY);
    }

    public boolean isCoerced() {
        return coerce;
    }

    public String formatName() {
        return formatName;
    }

    public Integer minLength() {
        Integer result = null;
        for (StringCheck c : checks) {
            if (c.kind() == CheckKind.MIN || c.kind() == CheckKind.LENGTH) {
                result = result == null ? c.intVal() : Math.max(result, c.intVal());
            }
        }
        return result;
    }

    public Integer maxLength() {
        Integer result = null;
        for (StringCheck c : checks) {
            if (c.kind() == CheckKind.MAX || c.kind() == CheckKind.LENGTH) {
                result = result == null ? c.intVal() : Math.min(result, c.intVal());
            }
        }
        return result;
    }

    public String firstPattern() {
        for (StringCheck c : checks) {
            if (c.kind() == CheckKind.REGEX && c.regex() != null) {
                return c.regex().pattern();
            }
        }
        return null;
    }

    // @spec REQ-PRIM-002
    public StringSchema min(int minLength, CheckOption... opts) {
        return appendCheck(new StringCheck(CheckKind.MIN, minLength, null, null, null, null, CheckOption.combine(opts)));
    }

    // @spec REQ-PRIM-002
    public StringSchema nonEmpty(CheckOption... opts) {
        return min(1, opts);
    }

    // @spec REQ-PRIM-002
    public StringSchema max(int maxLength, CheckOption... opts) {
        return appendCheck(new StringCheck(CheckKind.MAX, maxLength, null, null, null, null, CheckOption.combine(opts)));
    }

    // @spec REQ-PRIM-002
    public StringSchema length(int exactLength, CheckOption... opts) {
        return appendCheck(new StringCheck(CheckKind.LENGTH, exactLength, null, null, null, null, CheckOption.combine(opts)));
    }

    // @spec REQ-PRIM-002
    public StringSchema regex(Pattern pattern, CheckOption... opts) {
        Objects.requireNonNull(pattern, "pattern");
        return appendCheck(new StringCheck(CheckKind.REGEX, 0, null, pattern, null, null, CheckOption.combine(opts)));
    }

    // @spec REQ-PRIM-002
    public StringSchema regex(String pattern, CheckOption... opts) {
        Objects.requireNonNull(pattern, "pattern");
        return regex(Pattern.compile(pattern), opts);
    }

    // @spec REQ-PRIM-002
    public StringSchema includes(String substring, CheckOption... opts) {
        Objects.requireNonNull(substring, "substring");
        return appendCheck(new StringCheck(CheckKind.INCLUDES, 0, substring, null, null, null, CheckOption.combine(opts)));
    }

    // @spec REQ-PRIM-002
    public StringSchema startsWith(String prefix, CheckOption... opts) {
        Objects.requireNonNull(prefix, "prefix");
        return appendCheck(new StringCheck(CheckKind.STARTS_WITH, 0, prefix, null, null, null, CheckOption.combine(opts)));
    }

    // @spec REQ-PRIM-002
    public StringSchema endsWith(String suffix, CheckOption... opts) {
        Objects.requireNonNull(suffix, "suffix");
        return appendCheck(new StringCheck(CheckKind.ENDS_WITH, 0, suffix, null, null, null, CheckOption.combine(opts)));
    }

    // @spec REQ-PRIM-002
    public StringSchema lowercase(CheckOption... opts) {
        return appendCheck(new StringCheck(CheckKind.LOWERCASE, 0, null, null, null, null, CheckOption.combine(opts)));
    }

    // @spec REQ-PRIM-002
    public StringSchema uppercase(CheckOption... opts) {
        return appendCheck(new StringCheck(CheckKind.UPPERCASE, 0, null, null, null, null, CheckOption.combine(opts)));
    }

    // @spec REQ-PRIM-002
    public StringSchema trim() {
        return appendTransform(new StringTransform(TransformKind.TRIM, null));
    }

    // @spec REQ-PRIM-002
    public StringSchema toLowerCase() {
        return appendTransform(new StringTransform(TransformKind.TO_LOWER_CASE, null));
    }

    // @spec REQ-PRIM-002
    public StringSchema toUpperCase() {
        return appendTransform(new StringTransform(TransformKind.TO_UPPER_CASE, null));
    }

    // @spec REQ-PRIM-002
    public StringSchema slugify() {
        return appendTransform(new StringTransform(TransformKind.SLUGIFY, null));
    }

    // @spec REQ-PRIM-002
    public StringSchema normalize() {
        return normalize(Normalizer.Form.NFC);
    }

    // @spec REQ-PRIM-002
    public StringSchema normalize(Normalizer.Form form) {
        Objects.requireNonNull(form, "form");
        return appendTransform(new StringTransform(TransformKind.NORMALIZE, form));
    }

    public StringSchema withCustomCheck(String formatTag, Predicate<String> predicate, CheckOption... opts) {
        Objects.requireNonNull(predicate, "predicate");
        List<StringCheck> next = new ArrayList<>(checks);
        next.add(new StringCheck(CheckKind.CUSTOM, 0, null, null, predicate, formatTag, CheckOption.combine(opts)));
        String nextFormat = formatName.isEmpty() && formatTag != null ? formatTag : formatName;
        return new StringSchema(next, transforms, nextFormat, coerce, getMeta());
    }

    public StringSchema meta(Consumer<MetaBuilder> configure) {
        return new StringSchema(checks, transforms, formatName, coerce, applyMeta(getMeta(), configure));
    }

    public StringSchema error(String message) {
        return new StringSchema(checks, transforms, formatName, coerce, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public StringSchema errorFn(Function<ZodIssue, String> fn) {
        return new StringSchema(checks, transforms, formatName, coerce, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private StringSchema appendCheck(StringCheck check) {
        List<StringCheck> next = new ArrayList<>(checks);
        next.add(check);
        return new StringSchema(next, transforms, formatName, coerce, getMeta());
    }

    private StringSchema appendTransform(StringTransform transform) {
        List<StringTransform> next = new ArrayList<>(transforms);
        next.add(transform);
        return new StringSchema(checks, next, formatName, coerce, getMeta());
    }

    private static String slugifyValue(String input) {
        String lower = input.trim().toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(lower.length());
        boolean dash = false;
        for (int i = 0; i < lower.length(); i++) {
            int cp = lower.codePointAt(i);
            if (Character.isSupplementaryCodePoint(cp)) {
                i++;
            }
            if (Character.isLetterOrDigit(cp)) {
                sb.appendCodePoint(cp);
                dash = false;
            } else if (!dash && !sb.isEmpty()) {
                sb.append('-');
                dash = true;
            }
        }
        if (!sb.isEmpty() && sb.charAt(sb.length() - 1) == '-') {
            sb.setLength(sb.length() - 1);
        }
        return sb.toString();
    }

    private record StringNode(
            List<StringCheck> checks,
            List<StringTransform> transforms,
            String formatName
    ) implements Node {

        @Override
        public Object parse(ParseContext ctx, Object input) {
            if (!(input instanceof String val)) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("string")
                        .input(input));
                return ParseContext.FAILED;
            }

            for (StringTransform t : transforms) {
                val = switch (t.kind()) {
                    case TRIM -> val.trim();
                    case TO_LOWER_CASE -> val.toLowerCase(Locale.ROOT);
                    case TO_UPPER_CASE -> val.toUpperCase(Locale.ROOT);
                    case SLUGIFY -> slugifyValue(val);
                    case NORMALIZE -> Normalizer.normalize(val, t.normForm());
                };
            }

            boolean allOk = true;
            for (StringCheck ch : checks) {
                ctx.checkCancelled();
                int mark = ctx.beginCheck(ch.override());
                switch (ch.kind()) {
                    case MIN -> {
                        if (val.length() < ch.intVal()) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                                    .origin("string")
                                    .minimum(ch.intVal())
                                    .inclusive(true)
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case MAX -> {
                        if (val.length() > ch.intVal()) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_BIG)
                                    .origin("string")
                                    .maximum(ch.intVal())
                                    .inclusive(true)
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case LENGTH -> {
                        if (val.length() != ch.intVal()) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                                    .origin("string")
                                    .minimum(ch.intVal())
                                    .exact(true)
                                    .inclusive(true)
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case REGEX -> {
                        if (!ch.regex().matcher(val).find()) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_FORMAT)
                                    .format("regex")
                                    .pattern(ch.regex().pattern())
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case INCLUDES -> {
                        if (!val.contains(ch.strVal())) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_FORMAT)
                                    .format("includes")
                                    .includes(ch.strVal())
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case STARTS_WITH -> {
                        if (!val.startsWith(ch.strVal())) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_FORMAT)
                                    .format("starts_with")
                                    .prefix(ch.strVal())
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case ENDS_WITH -> {
                        if (!val.endsWith(ch.strVal())) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_FORMAT)
                                    .format("ends_with")
                                    .suffix(ch.strVal())
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case LOWERCASE -> {
                        if (!val.toLowerCase(Locale.ROOT).equals(val)) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_FORMAT)
                                    .format("lowercase")
                                    .pattern("^[a-z0-9_]*$")
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case UPPERCASE -> {
                        if (!val.toUpperCase(Locale.ROOT).equals(val)) {
                            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_FORMAT)
                                    .format("uppercase")
                                    .pattern("^[A-Z0-9_]*$")
                                    .input(val));
                            allOk = false;
                        }
                    }
                    case CUSTOM -> {
                        if (!ch.custom().test(val)) {
                            String fmt = (ch.formatTag() != null && !ch.formatTag().isEmpty())
                                    ? ch.formatTag()
                                    : formatName;
                            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_FORMAT)
                                    .format(fmt)
                                    .input(val));
                            allOk = false;
                        }
                    }
                }
                if (ctx.endCheck(mark, ch.override())) {
                    return ParseContext.FAILED;
                }
                if (!allOk && ctx.shouldAbort()) {
                    break;
                }
            }
            return allOk ? val : ParseContext.FAILED;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.STRING;
        }
    }

    private record CoercedStringNode(Node inner) implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            String coerced;
            if (input == null) {
                coerced = "";
            } else if (input instanceof String s) {
                coerced = s;
            } else if (input instanceof JsonNumber jn) {
                coerced = jn.raw();
            } else if (input instanceof Double d && d == Math.rint(d) && !Double.isInfinite(d)
                    && Math.abs(d) < 9e15) {
                coerced = Long.toString(d.longValue());
            } else {
                coerced = input.toString();
            }
            return inner.parse(ctx, coerced);
        }

        @Override
        public NodeKind kind() {
            return NodeKind.STRING;
        }
    }
}
