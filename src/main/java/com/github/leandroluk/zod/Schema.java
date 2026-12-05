package com.github.leandroluk.zod;

import com.github.leandroluk.zod.schema.ArraySchema;
import com.github.leandroluk.zod.schema.CatchSchema;
import com.github.leandroluk.zod.schema.DefaultSchema;
import com.github.leandroluk.zod.schema.NullableSchema;
import com.github.leandroluk.zod.schema.NullishSchema;
import com.github.leandroluk.zod.schema.OptionalSchema;
import com.github.leandroluk.zod.schema.PipeSchema;
import com.github.leandroluk.zod.schema.PrefaultSchema;
import com.github.leandroluk.zod.schema.ReadonlySchema;
import com.github.leandroluk.zod.schema.RefinedSchema;
import com.github.leandroluk.zod.schema.TransformSchema;
import java.io.InputStream;
import java.io.Reader;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Typed schema contract implemented by all {@code java-zod} schemas.
 *
 * @param <T> validated output type
 */
// @spec REQ-CORE-002
public interface Schema<T> extends AnySchema {

    // @spec REQ-CORE-002
    T parse(Object input);

    // @spec REQ-CORE-002
    T parse(Object input, ParseOptions options);

    // @spec REQ-CORE-002
    ParseResult<T> safeParse(Object input);

    // @spec REQ-CORE-002
    ParseResult<T> safeParse(Object input, ParseOptions options);

    // @spec REQ-CORE-003
    T parseJson(String json);

    // @spec REQ-CORE-003
    T parseJson(String json, ParseOptions options);

    // @spec REQ-CORE-003
    T parseJson(byte[] utf8Json);

    // @spec REQ-CORE-003
    T parseJson(byte[] utf8Json, ParseOptions options);

    // @spec REQ-CORE-003
    ParseResult<T> safeParseJson(String json);

    // @spec REQ-CORE-003
    ParseResult<T> safeParseJson(String json, ParseOptions options);

    // @spec REQ-CORE-003
    ParseResult<T> safeParseJson(byte[] utf8Json);

    // @spec REQ-CORE-003
    ParseResult<T> safeParseJson(byte[] utf8Json, ParseOptions options);

    // @spec REQ-CORE-003
    T decode(Reader reader);

    // @spec REQ-CORE-003
    T decode(Reader reader, ParseOptions options);

    // @spec REQ-CORE-003
    T decode(InputStream inputStream);

    // @spec REQ-CORE-003
    T decode(InputStream inputStream, ParseOptions options);

    // @spec REQ-CORE-003
    ParseResult<T> safeDecode(Reader reader);

    // @spec REQ-CORE-003
    ParseResult<T> safeDecode(Reader reader, ParseOptions options);

    // @spec REQ-CORE-003
    ParseResult<T> safeDecode(InputStream inputStream);

    // @spec REQ-CORE-003
    ParseResult<T> safeDecode(InputStream inputStream, ParseOptions options);

    @Override
    Meta getMeta();

    // @spec REQ-CORE-010
    Schema<T> meta(Consumer<MetaBuilder> configure);

    // @spec REQ-COLL-002
    default ArraySchema<T> array() {
        return new ArraySchema<>(this);
    }

    // @spec REQ-OBJ-003
    default OptionalSchema<T> optional() {
        return new OptionalSchema<>(this);
    }

    // @spec REQ-OBJ-003
    default NullableSchema<T> nullable() {
        return new NullableSchema<>(this);
    }

    // @spec REQ-OBJ-003
    default NullishSchema<T> nullish() {
        return new NullishSchema<>(this);
    }

    // @spec REQ-OBJ-003
    default DefaultSchema<T> defaultValue(T fallback) {
        return new DefaultSchema<>(this, fallback);
    }

    // @spec REQ-OBJ-003
    default DefaultSchema<T> defaultFn(Supplier<T> fallbackSupplier) {
        return new DefaultSchema<>(this, fallbackSupplier);
    }

    // @spec REQ-OBJ-003
    default PrefaultSchema<T> prefault(T fallback) {
        return new PrefaultSchema<>(this, fallback);
    }

    // @spec REQ-OBJ-003
    default PrefaultSchema<T> prefaultFn(Supplier<T> fallbackSupplier) {
        return new PrefaultSchema<>(this, fallbackSupplier);
    }

    // @spec REQ-OBJ-003
    default CatchSchema<T> catchValue(T fallback) {
        return new CatchSchema<>(this, fallback);
    }

    // @spec REQ-OBJ-003
    default CatchSchema<T> catchFn(Function<List<ZodIssue>, T> catchFn) {
        return new CatchSchema<>(this, catchFn);
    }

    // @spec REQ-OBJ-003
    default ReadonlySchema<T> readonly() {
        return new ReadonlySchema<>(this);
    }

    // @spec REQ-PIPE-003
    default RefinedSchema<T> check(Function<T, List<ZodIssue>> checkFn) {
        return new RefinedSchema<>(this).check(checkFn);
    }

    // @spec REQ-PIPE-003
    default RefinedSchema<T> refine(Predicate<T> predicate, RefineOption... opts) {
        return new RefinedSchema<>(this).refine(predicate, opts);
    }

    // @spec REQ-PIPE-003
    default RefinedSchema<T> refineCtx(BiPredicate<ParseOptions, T> predicate, RefineOption... opts) {
        return new RefinedSchema<>(this).refineCtx(predicate, opts);
    }

    // @spec REQ-PIPE-003
    default RefinedSchema<T> superRefine(BiConsumer<T, RefineContext> inspector) {
        return new RefinedSchema<>(this).superRefine(inspector);
    }

    // @spec REQ-PIPE-004
    default <U> TransformSchema<T, U> transform(Function<T, U> transformer) {
        return new TransformSchema<>(this, transformer);
    }

    // @spec REQ-PIPE-004
    default <U> PipeSchema<T, U> pipe(Schema<U> next) {
        return new PipeSchema<>(this, next);
    }
}
