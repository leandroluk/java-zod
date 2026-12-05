package com.github.leandroluk.zod;

/**
 * Runtime exception thrown when exporting or importing JSON Schema / OpenAPI / GraphQL SDL fails.
 */
// @spec REQ-EXP-003
// @spec REQ-EXP-004
// @spec REQ-EXP-005
// @spec REQ-GQL-005
public class ZodExportException extends RuntimeException {
    public ZodExportException(String message) {
        super(message);
    }

    public ZodExportException(String message, Throwable cause) {
        super(message, cause);
    }
}
