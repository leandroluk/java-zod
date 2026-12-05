package com.github.leandroluk.zod;

/**
 * Runtime exception thrown when encoding is attempted on a one-way schema or unsupported codec.
 */
// @spec REQ-PIPE-005
public class ZodEncodeException extends RuntimeException {
    public ZodEncodeException(String message) {
        super(message);
    }
}
