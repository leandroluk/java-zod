package com.github.leandroluk.zod.internal;

import com.github.leandroluk.zod.ZodIssue;
import java.util.Objects;
import java.util.function.Function;

/**
 * Immutable error message / abort override attached to a schema or check.
 */
// @spec REQ-CORE-001
public record ErrorOverride(
        String message,
        Function<ZodIssue, String> messageFn,
        boolean abort
) {
    public static ErrorOverride ofMessage(String message) {
        return new ErrorOverride(message, null, false);
    }

    public static ErrorOverride ofFunction(Function<ZodIssue, String> fn) {
        return new ErrorOverride(null, Objects.requireNonNull(fn, "fn"), false);
    }

    public String resolve(ZodIssue issue) {
        if (messageFn != null) {
            String resolved = messageFn.apply(issue);
            if (resolved != null && !resolved.isEmpty()) {
                return resolved;
            }
        }
        if (message != null && !message.isEmpty()) {
            return message;
        }
        return "";
    }
}
