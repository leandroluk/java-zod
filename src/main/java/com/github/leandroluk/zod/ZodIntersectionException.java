package com.github.leandroluk.zod;

/**
 * Runtime exception thrown when an {@code Z.intersection} produces unmergeable values.
 */
// @spec REQ-COMB-004
public class ZodIntersectionException extends RuntimeException {
    public ZodIntersectionException(String message) {
        super(message);
    }
}
