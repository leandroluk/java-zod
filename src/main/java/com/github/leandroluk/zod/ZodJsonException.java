package com.github.leandroluk.zod;

/**
 * Runtime exception thrown when JSON input is syntactically malformed.
 */
// @spec REQ-CORE-003
public class ZodJsonException extends RuntimeException {
    public ZodJsonException(String message) {
        super(message);
    }

    public ZodJsonException(String message, Throwable cause) {
        super(message, cause);
    }
}
