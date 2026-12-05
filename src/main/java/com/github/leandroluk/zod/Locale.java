package com.github.leandroluk.zod;

/**
 * Formats localized error messages for validation issues.
 */
// @spec REQ-CORE-009
public interface Locale {
    String tag();

    String formatMessage(ZodIssue issue);
}
