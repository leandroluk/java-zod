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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Additional Zod v4 schemas ({@code custom}, {@code nan}, {@code json}, {@code success}, {@code templateLiteral}).
 */
// @spec REQ-PIPE-009
public final class ExtraSchemas {
    private ExtraSchemas() {}

    public static final class CustomSchema<T> extends BaseSchema<T> {
        private final Class<T> type;
        private final Predicate<Object> predicate;
        private final String message;

        public CustomSchema(Class<T> type, Predicate<Object> predicate, String message) {
            this(type, predicate, message, Meta.EMPTY);
        }

        private CustomSchema(Class<T> type, Predicate<Object> predicate, String message, Meta meta) {
            super(new CustomNode<>(
                    Objects.requireNonNull(type, "type"),
                    Objects.requireNonNull(predicate, "predicate"),
                    message), meta);
            this.type = type;
            this.predicate = predicate;
            this.message = message;
        }

        public CustomSchema<T> meta(Consumer<MetaBuilder> configure) {
            return new CustomSchema<>(type, predicate, message, applyMeta(getMeta(), configure));
        }

        public CustomSchema<T> error(String msg) {
            return new CustomSchema<>(type, predicate, message,
                    getMeta().withErrorOverride(ErrorOverride.ofMessage(msg)));
        }

        public CustomSchema<T> errorFn(Function<ZodIssue, String> fn) {
            return new CustomSchema<>(type, predicate, message,
                    getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
        }

        private record CustomNode<T>(Class<T> type, Predicate<Object> predicate, String message) implements Node {
            @Override
            public Object parse(ParseContext ctx, Object input) {
                if (!type.isInstance(input) || !predicate.test(input)) {
                    ZodIssue.Builder b = ZodIssue.builder(IssueCode.CUSTOM).input(input);
                    if (message != null && !message.isEmpty()) {
                        b.message(message);
                    }
                    ctx.addIssue(b);
                    return ParseContext.FAILED;
                }
                return type.cast(input);
            }

            @Override
            public NodeKind kind() {
                return NodeKind.UNKNOWN;
            }
        }
    }

    public static final class NanSchema extends BaseSchema<Double> {
        public NanSchema() {
            this(Meta.EMPTY);
        }

        private NanSchema(Meta meta) {
            super(new NanNode(), meta);
        }

        public NanSchema meta(Consumer<MetaBuilder> configure) {
            return new NanSchema(applyMeta(getMeta(), configure));
        }

        private static final class NanNode implements Node {
            @Override
            public Object parse(ParseContext ctx, Object input) {
                if (input instanceof Double d && Double.isNaN(d)) {
                    return d;
                }
                if (input instanceof Float f && Float.isNaN(f)) {
                    return f.doubleValue();
                }
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE).expected("nan").input(input));
                return ParseContext.FAILED;
            }

            @Override
            public NodeKind kind() {
                return NodeKind.UNKNOWN;
            }
        }
    }

    public static final class JsonValueSchema extends BaseSchema<Object> {
        public JsonValueSchema() {
            this(Meta.EMPTY);
        }

        private JsonValueSchema(Meta meta) {
            super(new JsonValueNode(), meta);
        }

        public JsonValueSchema meta(Consumer<MetaBuilder> configure) {
            return new JsonValueSchema(applyMeta(getMeta(), configure));
        }

        private static final class JsonValueNode implements Node {
            @Override
            public Object parse(ParseContext ctx, Object input) {
                if (isJsonValue(input)) {
                    return input;
                }
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE).expected("json").input(input));
                return ParseContext.FAILED;
            }

            private static boolean isJsonValue(Object v) {
                if (v == null || v instanceof Boolean || v instanceof String
                        || v instanceof Byte || v instanceof Short || v instanceof Integer || v instanceof Long) {
                    return true;
                }
                if (v instanceof Double d) {
                    return !Double.isNaN(d) && !Double.isInfinite(d);
                }
                if (v instanceof Float f) {
                    return !Float.isNaN(f) && !Float.isInfinite(f);
                }
                if (v instanceof Number) {
                    return true;
                }
                if (v instanceof List<?> list) {
                    for (Object elem : list) {
                        if (!isJsonValue(elem)) {
                            return false;
                        }
                    }
                    return true;
                }
                if (v instanceof Map<?, ?> map) {
                    for (Object val : map.values()) {
                        if (!isJsonValue(val)) {
                            return false;
                        }
                    }
                    return true;
                }
                return false;
            }

            @Override
            public NodeKind kind() {
                return NodeKind.UNKNOWN;
            }
        }
    }

    public static final class SuccessSchema extends BaseSchema<Boolean> {
        private final Schema<?> inner;

        public SuccessSchema(Schema<?> inner) {
            this(Objects.requireNonNull(inner, "inner"), Meta.EMPTY);
        }

        private SuccessSchema(Schema<?> inner, Meta meta) {
            super(new SuccessNode(inner), meta);
            this.inner = inner;
        }

        public SuccessSchema meta(Consumer<MetaBuilder> configure) {
            return new SuccessSchema(inner, applyMeta(getMeta(), configure));
        }

        private record SuccessNode(Schema<?> inner) implements Node {
            @Override
            public Object parse(ParseContext ctx, Object input) {
                int mark = ctx.issueCount();
                Object out = InternalSchemaAccess.nodeOf(inner).parse(ctx, input);
                boolean passed = out != ParseContext.FAILED;
                ctx.truncateIssues(mark);
                return passed;
            }

            @Override
            public NodeKind kind() {
                return NodeKind.UNKNOWN;
            }
        }
    }

    public static StringSchema templateLiteral(Object... parts) {
        Objects.requireNonNull(parts, "parts");
        StringBuilder sb = new StringBuilder("^");
        for (Object part : parts) {
            if (part instanceof String s) {
                sb.append(Pattern.quote(s));
            } else if (part instanceof StringSchema) {
                sb.append("[\\s\\S]*?");
            } else if (part instanceof BooleanSchema) {
                sb.append("(?:true|false)");
            } else if (part instanceof NumberSchema<?> ns) {
                if (ns.numberKind().isInteger()) {
                    sb.append("-?\\d+");
                } else {
                    sb.append("-?\\d+(?:\\.\\d+)?");
                }
            } else if (part instanceof EnumSchema<?> es) {
                sb.append(alternation(es.stringValues()));
            } else if (part instanceof LiteralSchema<?> ls) {
                List<String> strs = ls.values().stream().map(Objects::toString).toList();
                sb.append(alternation(strs));
            } else {
                throw new IllegalArgumentException("Unsupported templateLiteral part: " + part);
            }
        }
        sb.append("$");
        Pattern compiled = Pattern.compile(sb.toString());
        return new StringSchema().withCustomCheck("template_literal", s -> compiled.matcher(s).matches());
    }

    private static String alternation(List<String> values) {
        List<String> quoted = values.stream().map(Pattern::quote).toList();
        return "(?:" + String.join("|", quoted) + ")";
    }
}
