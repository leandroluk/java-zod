package com.github.leandroluk.zod;

import java.util.List;
import java.util.Map;

/**
 * Flattened representation of validation issues, matching Zod v4 {@code flattenError}.
 *
 * @param formErrors  issues with empty path
 * @param fieldErrors issues keyed strictly by their first path segment
 */
// @spec REQ-CORE-007
public record FlattenedErrors(
        List<String> formErrors,
        Map<String, List<String>> fieldErrors
) {
    public FlattenedErrors {
        formErrors = formErrors == null ? List.of() : List.copyOf(formErrors);
        fieldErrors = fieldErrors == null ? Map.of() : Map.copyOf(fieldErrors);
    }
}
