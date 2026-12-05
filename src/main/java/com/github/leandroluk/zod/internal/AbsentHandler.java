package com.github.leandroluk.zod.internal;

/**
 * Internal hook implemented by fallback/presence nodes ({@code Default}, {@code Prefault}, {@code Catch})
 * to handle absent object keys without treating absence as {@code null}.
 */
// @spec REQ-OBJ-003
public interface AbsentHandler {
    Object parseAbsent(ParseContext ctx);
}
