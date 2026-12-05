package com.github.leandroluk.zod;

import java.util.List;

/**
 * Common structural contract satisfied by {@link com.github.leandroluk.zod.schema.ObjectSchema}
 * and {@link com.github.leandroluk.zod.schema.StructSchema}, used by {@code Z.discriminatedUnion}
 * and schema exporters.
 */
// @spec REQ-OBJ-009
public interface ObjectNode extends AnySchema {
    List<String> fieldNames();

    AnySchema fieldSchema(String name);

    UnknownKeysMode unknownKeysMode();

    AnySchema catchallSchema();
}
