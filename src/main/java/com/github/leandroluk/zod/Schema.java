package com.github.leandroluk.zod;

import com.github.leandroluk.zod.schema.ArraySchema;
import java.io.InputStream;
import java.io.Reader;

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

    // @spec REQ-COLL-002
    default ArraySchema<T> array() {
        return new ArraySchema<>(this);
    }
}
