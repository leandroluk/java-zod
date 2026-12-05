package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.ParseOptions;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.ZodCancelledException;
import com.github.leandroluk.zod.ZodEncodeException;
import com.github.leandroluk.zod.ZodException;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.internal.ParseContextPool;
import com.github.leandroluk.zod.internal.ParseDirection;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Bidirectional codec schema converting between wire representation {@code A} and typed value {@code B}.
 *
 * @param <A> input/wire type
 * @param <B> output/decoded type
 */
// @spec REQ-PIPE-005
public final class CodecSchema<A, B> extends BaseSchema<B> {
    private final Schema<A> inSchema;
    private final Schema<B> outSchema;
    private final Function<A, B> decodeFn;
    private final Function<B, A> encodeFn;

    public CodecSchema(
            Schema<A> inSchema,
            Schema<B> outSchema,
            Function<A, B> decodeFn,
            Function<B, A> encodeFn
    ) {
        this(inSchema, outSchema, decodeFn, encodeFn, outSchema != null ? outSchema.getMeta() : Meta.EMPTY);
    }

    private CodecSchema(
            Schema<A> inSchema,
            Schema<B> outSchema,
            Function<A, B> decodeFn,
            Function<B, A> encodeFn,
            Meta meta
    ) {
        super(new CodecNode<>(
                Objects.requireNonNull(inSchema, "inSchema"),
                outSchema,
                Objects.requireNonNull(decodeFn, "decodeFn")), meta);
        this.inSchema = inSchema;
        this.outSchema = outSchema;
        this.decodeFn = decodeFn;
        this.encodeFn = encodeFn;
    }

    public Schema<A> inSchema() {
        return inSchema;
    }

    public Schema<B> outSchema() {
        return outSchema;
    }

    public B decodeValue(Object input) {
        return parse(input);
    }

    public B decodeValue(Object input, ParseOptions options) {
        return parse(input, options);
    }

    public A encode(B value) {
        return encode(value, ParseOptions.defaults());
    }

    // @spec REQ-PIPE-005
    @SuppressWarnings("unchecked")
    public A encode(B value, ParseOptions options) {
        ParseOptions resolved = options == null ? ParseOptions.defaults() : options;
        if (resolved.isCancelledNow()) {
            throw new ZodCancelledException(resolved.cancellationReason());
        }
        if (encodeFn == null) {
            throw new ZodEncodeException("Encode is unsupported for this transformation");
        }

        if (outSchema != null) {
            validateDirectional(outSchema, value, resolved);
        }

        A encoded;
        try {
            encoded = encodeFn.apply(value);
        } catch (ZodEncodeException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ZodEncodeException(e.getMessage() != null ? e.getMessage() : "Failed to encode value");
        }

        Object validatedIn = validateDirectional(inSchema, encoded, resolved);
        return (A) validatedIn;
    }

    // @spec REQ-PIPE-009
    public CodecSchema<B, A> invert() {
        if (outSchema == null) {
            throw new IllegalStateException("invert() requires a codec with a non-null outSchema");
        }
        Function<B, A> invDecode = encodeFn != null ? encodeFn : b -> {
            throw new ZodEncodeException("Encode is unsupported for this transformation");
        };
        return new CodecSchema<>(outSchema, inSchema, invDecode, decodeFn);
    }

    private static Object validateDirectional(Schema<?> schema, Object value, ParseOptions options) {
        ParseContext ctx = ParseContextPool.acquire(options);
        ctx.setDirection(ParseDirection.ENCODE);
        try {
            Object out = InternalSchemaAccess.nodeOf(schema).parse(ctx, value);
            if (out == ParseContext.FAILED || ctx.hasIssues()) {
                throw new ZodException(List.copyOf(ctx.issues()));
            }
            return out;
        } finally {
            ParseContextPool.release(ctx);
        }
    }

    public CodecSchema<A, B> meta(Consumer<MetaBuilder> configure) {
        return new CodecSchema<>(inSchema, outSchema, decodeFn, encodeFn, applyMeta(getMeta(), configure));
    }

    public CodecSchema<A, B> error(String message) {
        return new CodecSchema<>(inSchema, outSchema, decodeFn, encodeFn,
                getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public CodecSchema<A, B> errorFn(Function<ZodIssue, String> fn) {
        return new CodecSchema<>(inSchema, outSchema, decodeFn, encodeFn,
                getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record CodecNode<A, B>(
            Schema<A> inSchema,
            Schema<B> outSchema,
            Function<A, B> decodeFn
    ) implements Node {

        @Override
        @SuppressWarnings("unchecked")
        public Object parse(ParseContext ctx, Object input) {
            ctx.checkCancelled();
            Object inOut = InternalSchemaAccess.nodeOf(inSchema).parse(ctx, input);
            if (inOut == ParseContext.FAILED) {
                return ParseContext.FAILED;
            }
            B decoded;
            try {
                decoded = decodeFn.apply((A) inOut);
            } catch (RuntimeException ex) {
                ctx.addIssue(ZodIssue.builder(IssueCode.CUSTOM)
                        .message(ex.getMessage() != null ? ex.getMessage() : "Codec decode failed")
                        .input(inOut));
                return ParseContext.FAILED;
            }
            if (outSchema != null) {
                return InternalSchemaAccess.nodeOf(outSchema).parse(ctx, decoded);
            }
            return decoded;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.CODEC;
        }
    }
}
