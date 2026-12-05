package com.github.leandroluk.zod;

/**
 * Non-generic base schema marker for heterogeneous combinators ({@code union}, {@code tuple}, {@code catchall})
 * and schema exporters.
 */
// @spec REQ-CORE-002
public interface AnySchema {
    Meta getMeta();
}
