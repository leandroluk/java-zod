package com.github.leandroluk.zod.internal;

import com.github.leandroluk.zod.AnySchema;

/**
 * Internal marker for wrapper nodes that delegate to an inner {@link AnySchema}.
 */
// @spec REQ-OBJ-003
public interface UnwrappingNode extends Node {
    AnySchema unwrap();
}
