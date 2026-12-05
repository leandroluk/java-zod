package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.AnySchema;
import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.ObjectNode;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.internal.ParseContextPool;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Schema validating input against candidate schemas ({@code union}, {@code xor},
 * and O(1) {@code discriminatedUnion}).
 */
// @spec REQ-COMB-001
// @spec REQ-COMB-002
// @spec REQ-COMB-003
// @spec REQ-COMB-006
// @spec REQ-COMB-008
public final class UnionSchema extends BaseSchema<Object> {

    public enum UnionMode {
        FIRST,
        XOR,
        DISCRIMINATED
    }

    private final List<AnySchema> options;
    private final UnionMode mode;
    private final String discriminator;
    private final Map<String, ObjectNode> discrimMap;
    private final List<Object> discrimOptions;

    private UnionSchema(
            List<AnySchema> options,
            UnionMode mode,
            String discriminator,
            Map<String, ObjectNode> discrimMap,
            List<Object> discrimOptions,
            Meta meta
    ) {
        super(new UnionNodeImpl(options, mode, discriminator, discrimMap, discrimOptions), meta);
        this.options = List.copyOf(options);
        this.mode = mode;
        this.discriminator = discriminator;
        this.discrimMap = discrimMap == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(discrimMap));
        this.discrimOptions = discrimOptions == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(discrimOptions));
    }

    // @spec REQ-COMB-001
    public static UnionSchema union(AnySchema... options) {
        Objects.requireNonNull(options, "options");
        if (options.length == 0) {
            throw new IllegalArgumentException("Z.union requires at least one option");
        }
        return new UnionSchema(Arrays.asList(options), UnionMode.FIRST, null, null, null, Meta.EMPTY);
    }

    // @spec REQ-COMB-003
    public static UnionSchema xor(AnySchema... options) {
        Objects.requireNonNull(options, "options");
        if (options.length == 0) {
            throw new IllegalArgumentException("Z.xor requires at least one option");
        }
        return new UnionSchema(Arrays.asList(options), UnionMode.XOR, null, null, null, Meta.EMPTY);
    }

    // @spec REQ-COMB-002
    public static UnionSchema discriminatedUnion(String discriminator, ObjectNode... options) {
        Objects.requireNonNull(discriminator, "discriminator");
        Objects.requireNonNull(options, "options");
        if (options.length == 0) {
            throw new IllegalArgumentException("Z.discriminatedUnion requires at least one option");
        }

        Map<String, ObjectNode> discrimMap = new LinkedHashMap<>();
        List<Object> discrimOptions = new ArrayList<>();
        List<AnySchema> anyOptions = new ArrayList<>(options.length);

        for (ObjectNode opt : options) {
            Objects.requireNonNull(opt, "option");
            AnySchema fieldSch = opt.fieldSchema(discriminator);
            if (fieldSch == null) {
                throw new IllegalArgumentException(
                        "Z.discriminatedUnion: option lacks discriminator field \"" + discriminator + "\""
                );
            }
            List<String> keys = extractDiscriminatorValues(discriminator, fieldSch);
            for (String val : keys) {
                if (discrimMap.containsKey(val)) {
                    throw new IllegalArgumentException(
                            "Z.discriminatedUnion: duplicate discriminator value \"" + val + "\""
                    );
                }
                discrimMap.put(val, opt);
                discrimOptions.add(val);
            }
            anyOptions.add(opt);
        }

        return new UnionSchema(anyOptions, UnionMode.DISCRIMINATED, discriminator, discrimMap, discrimOptions, Meta.EMPTY);
    }

    private static List<String> extractDiscriminatorValues(String discriminator, AnySchema fieldSchema) {
        if (fieldSchema instanceof LiteralSchema<?> lit) {
            if (lit.values().isEmpty()) {
                throw new IllegalArgumentException("Literal discriminator \"" + discriminator + "\" has no values");
            }
            List<String> vals = new ArrayList<>(lit.values().size());
            for (Object v : lit.values()) {
                vals.add(Objects.toString(v));
            }
            return vals;
        }
        if (fieldSchema instanceof EnumSchema<?> es) {
            return es.stringValues();
        }
        throw new IllegalArgumentException(
                "Z.discriminatedUnion: discriminator field \"" + discriminator + "\" must be a Literal or Enum"
        );
    }

    public List<AnySchema> options() {
        return options;
    }

    public UnionMode mode() {
        return mode;
    }

    public String discriminator() {
        return discriminator;
    }

    public UnionSchema meta(Consumer<MetaBuilder> configure) {
        return new UnionSchema(options, mode, discriminator, discrimMap, discrimOptions, applyMeta(getMeta(), configure));
    }

    public UnionSchema error(String message) {
        return new UnionSchema(options, mode, discriminator, discrimMap, discrimOptions,
                getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public UnionSchema errorFn(Function<ZodIssue, String> fn) {
        return new UnionSchema(options, mode, discriminator, discrimMap, discrimOptions,
                getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record UnionNodeImpl(
            List<AnySchema> options,
            UnionMode mode,
            String discriminator,
            Map<String, ObjectNode> discrimMap,
            List<Object> discrimOptions
    ) implements Node {

        @Override
        public Object parse(ParseContext ctx, Object input) {
            ctx.checkCancelled();
            return switch (mode) {
                case DISCRIMINATED -> parseDiscriminated(ctx, input);
                case XOR -> parseXor(ctx, input);
                case FIRST -> parseFirst(ctx, input);
            };
        }

        private Object parseDiscriminated(ParseContext ctx, Object input) {
            if (!(input instanceof Map<?, ?> rawMap)) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("object")
                        .input(input));
                return ParseContext.FAILED;
            }
            if (!rawMap.containsKey(discriminator)) {
                ctx.pushKey(discriminator);
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_UNION)
                        .discriminator(discriminator)
                        .options(discrimOptions)
                        .note("No matching discriminator"));
                ctx.popPath();
                return ParseContext.FAILED;
            }
            Object discVal = rawMap.get(discriminator);
            String key = Objects.toString(discVal, "null");
            ObjectNode target = discrimMap.get(key);
            if (target == null) {
                ctx.pushKey(discriminator);
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_UNION)
                        .discriminator(discriminator)
                        .options(discrimOptions)
                        .note("No matching discriminator")
                        .input(discVal));
                ctx.popPath();
                return ParseContext.FAILED;
            }
            return InternalSchemaAccess.nodeOf(target).parse(ctx, input);
        }

        private Object parseXor(ParseContext ctx, Object input) {
            List<Integer> matchedIndices = new ArrayList<>();
            Object lastOut = null;
            List<List<ZodIssue>> allIssues = new ArrayList<>(options.size());

            for (int i = 0; i < options.size(); i++) {
                ParseContext branchCtx = ParseContextPool.acquire(ctx.options());
                try {
                    Object out = InternalSchemaAccess.nodeOf(options.get(i)).parse(branchCtx, input);
                    if (out != ParseContext.FAILED && !branchCtx.hasIssues()) {
                        matchedIndices.add(i);
                        lastOut = out;
                    } else {
                        allIssues.add(List.copyOf(branchCtx.issues()));
                    }
                } finally {
                    ParseContextPool.release(branchCtx);
                }
            }

            if (matchedIndices.size() == 1) {
                return lastOut;
            }
            if (matchedIndices.isEmpty()) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_UNION)
                        .errors(allIssues)
                        .inclusive(true)
                        .input(input));
                return ParseContext.FAILED;
            }
            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_UNION)
                    .inclusive(false)
                    .matches(matchedIndices)
                    .message("Invalid input: more than one option matched")
                    .input(input));
            return ParseContext.FAILED;
        }

        private Object parseFirst(ParseContext ctx, Object input) {
            List<List<ZodIssue>> allIssues = new ArrayList<>(options.size());
            for (AnySchema opt : options) {
                ParseContext branchCtx = ParseContextPool.acquire(ctx.options());
                try {
                    Object out = InternalSchemaAccess.nodeOf(opt).parse(branchCtx, input);
                    if (out != ParseContext.FAILED && !branchCtx.hasIssues()) {
                        return out;
                    }
                    allIssues.add(List.copyOf(branchCtx.issues()));
                } finally {
                    ParseContextPool.release(branchCtx);
                }
            }
            ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_UNION)
                    .errors(allIssues)
                    .inclusive(true)
                    .input(input));
            return ParseContext.FAILED;
        }

        @Override
        public NodeKind kind() {
            return mode == UnionMode.DISCRIMINATED ? NodeKind.DISCRIMINATED_UNION : NodeKind.UNION;
        }
    }
}
