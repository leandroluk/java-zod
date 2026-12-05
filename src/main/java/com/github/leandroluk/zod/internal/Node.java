package com.github.leandroluk.zod.internal;

/**
 * Internal untyped validation/transformation engine interface.
 * Implementations return {@link ParseContext#FAILED} when validation fails (with issues
 * already recorded on {@code ctx}), allowing {@code null} to be a valid parsed output.
 */
// @spec REQ-CORE-001
public interface Node {
    Object parse(ParseContext ctx, Object input);

    NodeKind kind();
}
