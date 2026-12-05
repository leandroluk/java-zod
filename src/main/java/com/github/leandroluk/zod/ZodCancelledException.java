package com.github.leandroluk.zod;

/**
 * Runtime exception thrown when validation or JSON decoding is cancelled or exceeds a deadline.
 */
// @spec REQ-CORE-017
public class ZodCancelledException extends RuntimeException {
    public ZodCancelledException(String message) {
        super(message);
    }
}
