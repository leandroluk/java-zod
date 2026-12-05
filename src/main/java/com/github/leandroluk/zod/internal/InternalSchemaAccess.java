package com.github.leandroluk.zod.internal;

import com.github.leandroluk.zod.AnySchema;
import com.github.leandroluk.zod.Meta;

/**
 * Internal bridge allowing schemas and exporters to inspect the underlying {@link Node}
 * without exposing engine internals on the public {@code Schema<T>} interface.
 */
// @spec REQ-CORE-002
public final class InternalSchemaAccess {
    private InternalSchemaAccess() {}

    public interface NodeHolder {
        Node zodNode();

        Meta getMeta();
    }

    public static Node nodeOf(AnySchema schema) {
        if (schema instanceof NodeHolder holder) {
            return holder.zodNode();
        }
        throw new IllegalArgumentException("Unsupported schema implementation: " + (schema == null ? "null" : schema.getClass().getName()));
    }
}
