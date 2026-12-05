package com.github.leandroluk.zod;

import com.github.leandroluk.zod.internal.ErrorNode;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.internal.ParseContextPool;
import com.github.leandroluk.zod.json.JsonDecoder;
import java.io.InputStream;
import java.io.Reader;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Reusable base implementation for typed {@link Schema} classes, delegating validation to an
 * untyped {@link Node} and managing immutable {@link Meta} and execution context pooling.
 *
 * @param <T> validated output type
 */
// @spec REQ-CORE-002
// @spec REQ-CORE-003
// @spec REQ-CORE-010
// @spec REQ-CORE-012
// @spec REQ-CORE-017
public abstract class BaseSchema<T> implements Schema<T>, InternalSchemaAccess.NodeHolder {
    private final Node innerNode;
    private final Meta meta;

    protected BaseSchema(Node innerNode, Meta meta) {
        this.innerNode = Objects.requireNonNull(innerNode, "innerNode");
        this.meta = meta == null ? Meta.EMPTY : meta;
    }

    protected Node rawNode() {
        return innerNode;
    }

    @Override
    public Node zodNode() {
        if (meta.errorOverride() != null) {
            return new ErrorNode(innerNode, meta.errorOverride());
        }
        return innerNode;
    }

    @Override
    public Meta getMeta() {
        return meta;
    }

    protected static Meta applyMeta(Meta current, Consumer<MetaBuilder> configure) {
        Objects.requireNonNull(configure, "configure");
        MetaBuilder builder = new MetaBuilder(current);
        configure.accept(builder);
        Meta updated = builder.build();
        if (!updated.id().isEmpty() && !updated.defaultId()) {
            Object lineage = updated.lineage();
            if (lineage == null) {
                lineage = new Object();
                updated = updated.withLineage(lineage);
            }
            SchemaIdRegistry.register(updated.id(), lineage);
        }
        return updated;
    }

    @Override
    public T parse(Object input) {
        return parse(input, ParseOptions.defaults());
    }

    @Override
    public T parse(Object input, ParseOptions options) {
        return switch (safeParse(input, options)) {
            case ParseResult.Success<T> s -> s.value();
            case ParseResult.Failure<T> f -> throw f.error();
        };
    }

    @Override
    public ParseResult<T> safeParse(Object input) {
        return safeParse(input, ParseOptions.defaults());
    }

    @Override
    @SuppressWarnings("unchecked")
    public ParseResult<T> safeParse(Object input, ParseOptions options) {
        ParseOptions resolved = options == null ? ParseOptions.defaults() : options;
        if (resolved.isCancelledNow()) {
            throw new ZodCancelledException(resolved.cancellationReason());
        }

        ParseContext ctx = ParseContextPool.acquire(resolved);
        try {
            Object out = zodNode().parse(ctx, input);
            if (out == ParseContext.FAILED || ctx.hasIssues()) {
                List<ZodIssue> issues = List.copyOf(ctx.issues());
                return ParseResult.failure(new ZodException(issues));
            }
            return ParseResult.success((T) out);
        } finally {
            ParseContextPool.release(ctx);
        }
    }

    @Override
    public T parseJson(String json) {
        return parseJson(json, ParseOptions.defaults());
    }

    @Override
    public T parseJson(String json, ParseOptions options) {
        return switch (safeParseJson(json, options)) {
            case ParseResult.Success<T> s -> s.value();
            case ParseResult.Failure<T> f -> throw f.error();
        };
    }

    @Override
    public T parseJson(byte[] utf8Json) {
        return parseJson(utf8Json, ParseOptions.defaults());
    }

    @Override
    public T parseJson(byte[] utf8Json, ParseOptions options) {
        return switch (safeParseJson(utf8Json, options)) {
            case ParseResult.Success<T> s -> s.value();
            case ParseResult.Failure<T> f -> throw f.error();
        };
    }

    @Override
    public ParseResult<T> safeParseJson(String json) {
        return safeParseJson(json, ParseOptions.defaults());
    }

    @Override
    public ParseResult<T> safeParseJson(String json, ParseOptions options) {
        ParseOptions resolved = checkPreDecode(options);
        Object decoded = JsonDecoder.decode(json, cancelSupplier(resolved));
        return safeParse(decoded, resolved);
    }

    @Override
    public ParseResult<T> safeParseJson(byte[] utf8Json) {
        return safeParseJson(utf8Json, ParseOptions.defaults());
    }

    @Override
    public ParseResult<T> safeParseJson(byte[] utf8Json, ParseOptions options) {
        ParseOptions resolved = checkPreDecode(options);
        Object decoded = JsonDecoder.decode(utf8Json, cancelSupplier(resolved));
        return safeParse(decoded, resolved);
    }

    @Override
    public T decode(Reader reader) {
        return decode(reader, ParseOptions.defaults());
    }

    @Override
    public T decode(Reader reader, ParseOptions options) {
        return switch (safeDecode(reader, options)) {
            case ParseResult.Success<T> s -> s.value();
            case ParseResult.Failure<T> f -> throw f.error();
        };
    }

    @Override
    public T decode(InputStream inputStream) {
        return decode(inputStream, ParseOptions.defaults());
    }

    @Override
    public T decode(InputStream inputStream, ParseOptions options) {
        return switch (safeDecode(inputStream, options)) {
            case ParseResult.Success<T> s -> s.value();
            case ParseResult.Failure<T> f -> throw f.error();
        };
    }

    @Override
    public ParseResult<T> safeDecode(Reader reader) {
        return safeDecode(reader, ParseOptions.defaults());
    }

    @Override
    public ParseResult<T> safeDecode(Reader reader, ParseOptions options) {
        ParseOptions resolved = checkPreDecode(options);
        Object decoded = JsonDecoder.decode(reader, cancelSupplier(resolved));
        return safeParse(decoded, resolved);
    }

    @Override
    public ParseResult<T> safeDecode(InputStream inputStream) {
        return safeDecode(inputStream, ParseOptions.defaults());
    }

    @Override
    public ParseResult<T> safeDecode(InputStream inputStream, ParseOptions options) {
        ParseOptions resolved = checkPreDecode(options);
        Object decoded = JsonDecoder.decode(inputStream, cancelSupplier(resolved));
        return safeParse(decoded, resolved);
    }

    private static ParseOptions checkPreDecode(ParseOptions options) {
        ParseOptions resolved = options == null ? ParseOptions.defaults() : options;
        if (resolved.isCancelledNow()) {
            throw new ZodCancelledException(resolved.cancellationReason());
        }
        return resolved;
    }

    private static BooleanSupplier cancelSupplier(ParseOptions options) {
        return options.hasCancellationChecks() ? options::isCancelledNow : null;
    }
}
