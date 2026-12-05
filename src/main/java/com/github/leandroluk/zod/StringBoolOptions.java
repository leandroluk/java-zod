package com.github.leandroluk.zod;

import java.util.List;
import java.util.Objects;

/**
 * Configuration options for {@link Z#stringBool(StringBoolOptions)}.
 */
// @spec REQ-PIPE-006
public record StringBoolOptions(
        List<String> truthy,
        List<String> falsy,
        boolean caseSensitive
) {
    public static final StringBoolOptions DEFAULT = new StringBoolOptions(
            List.of("true", "1", "yes", "y", "on"),
            List.of("false", "0", "no", "n", "off"),
            false
    );

    public StringBoolOptions {
        truthy = truthy == null ? DEFAULT.truthy() : List.copyOf(truthy);
        falsy = falsy == null ? DEFAULT.falsy() : List.copyOf(falsy);
    }

    public static StringBoolOptions of() {
        return DEFAULT;
    }

    public StringBoolOptions withTruthy(String... values) {
        Objects.requireNonNull(values, "values");
        return new StringBoolOptions(List.of(values), falsy, caseSensitive);
    }

    public StringBoolOptions withFalsy(String... values) {
        Objects.requireNonNull(values, "values");
        return new StringBoolOptions(truthy, List.of(values), caseSensitive);
    }

    public StringBoolOptions withCaseSensitive(boolean caseSensitive) {
        return new StringBoolOptions(truthy, falsy, caseSensitive);
    }
}
