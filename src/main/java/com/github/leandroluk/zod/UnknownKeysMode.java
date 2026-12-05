package com.github.leandroluk.zod;

/**
 * Policy for unrecognized object keys during validation and schema export.
 */
// @spec REQ-OBJ-002
public enum UnknownKeysMode {
    STRIP,
    STRICT,
    LOOSE,
    CATCHALL
}
