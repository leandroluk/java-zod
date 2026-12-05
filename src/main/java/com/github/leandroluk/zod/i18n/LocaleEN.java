package com.github.leandroluk.zod.i18n;

import com.github.leandroluk.zod.Locale;
import com.github.leandroluk.zod.ZodIssue;
import java.util.Objects;

/**
 * English ({@code en}) locale catalog matching Zod v4 error messages.
 */
// @spec REQ-CORE-008
// @spec REQ-CORE-009
public final class LocaleEN implements Locale {
    @Override
    public String tag() {
        return "en";
    }

    @Override
    public String formatMessage(ZodIssue issue) {
        return switch (issue.code()) {
            case INVALID_TYPE -> {
                String expected = issue.expected();
                yield (expected != null && !expected.isEmpty())
                        ? "Expected " + expected
                        : "Invalid input";
            }
            case TOO_BIG -> formatTooBig(issue);
            case TOO_SMALL -> formatTooSmall(issue);
            case INVALID_FORMAT -> formatInvalidFormat(issue);
            case NOT_MULTIPLE_OF -> "Number must be a multiple of " + formatValue(issue.divisor());
            case UNRECOGNIZED_KEYS -> "Unrecognized key(s) in object: " + String.join(", ", issue.keys());
            case INVALID_UNION -> "Invalid input matching union";
            case INVALID_KEY -> "Invalid key in " + nullToEmpty(issue.origin());
            case INVALID_ELEMENT -> "Invalid element in " + nullToEmpty(issue.origin());
            case INVALID_VALUE -> "Invalid value";
            case CUSTOM -> "Invalid input";
        };
    }

    private static String formatTooBig(ZodIssue issue) {
        String limit = formatValue(issue.maximum());
        boolean exact = issue.exact();
        boolean inclusive = issue.inclusive();
        return switch (nullToEmpty(issue.origin())) {
            case "string" -> exact ? "String must contain exactly " + limit + " character(s)"
                    : inclusive ? "String must contain at most " + limit + " character(s)"
                    : "String must contain less than " + limit + " character(s)";
            case "array" -> exact ? "Array must contain exactly " + limit + " element(s)"
                    : inclusive ? "Array must contain at most " + limit + " element(s)"
                    : "Array must contain less than " + limit + " element(s)";
            case "set" -> exact ? "Set must contain exactly " + limit + " element(s)"
                    : inclusive ? "Set must contain at most " + limit + " element(s)"
                    : "Set must contain less than " + limit + " element(s)";
            case "map" -> exact ? "Map must contain exactly " + limit + " entry/entries"
                    : inclusive ? "Map must contain at most " + limit + " entry/entries"
                    : "Map must contain less than " + limit + " entry/entries";
            case "bytes", "file" -> exact ? "File/bytes must contain exactly " + limit + " byte(s)"
                    : inclusive ? "File/bytes must contain at most " + limit + " byte(s)"
                    : "File/bytes must contain less than " + limit + " byte(s)";
            case "date" -> inclusive ? "Date must be before or equal to " + limit
                    : "Date must be before " + limit;
            default -> inclusive ? "Number must be less than or equal to " + limit
                    : "Number must be less than " + limit;
        };
    }

    private static String formatTooSmall(ZodIssue issue) {
        String limit = formatValue(issue.minimum());
        boolean exact = issue.exact();
        boolean inclusive = issue.inclusive();
        return switch (nullToEmpty(issue.origin())) {
            case "string" -> exact ? "String must contain exactly " + limit + " character(s)"
                    : inclusive ? "String must contain at least " + limit + " character(s)"
                    : "String must contain more than " + limit + " character(s)";
            case "array" -> exact ? "Array must contain exactly " + limit + " element(s)"
                    : inclusive ? "Array must contain at least " + limit + " element(s)"
                    : "Array must contain more than " + limit + " element(s)";
            case "set" -> exact ? "Set must contain exactly " + limit + " element(s)"
                    : inclusive ? "Set must contain at least " + limit + " element(s)"
                    : "Set must contain more than " + limit + " element(s)";
            case "map" -> exact ? "Map must contain exactly " + limit + " entry/entries"
                    : inclusive ? "Map must contain at least " + limit + " entry/entries"
                    : "Map must contain more than " + limit + " entry/entries";
            case "bytes", "file" -> exact ? "File/bytes must contain exactly " + limit + " byte(s)"
                    : inclusive ? "File/bytes must contain at least " + limit + " byte(s)"
                    : "File/bytes must contain more than " + limit + " byte(s)";
            case "date" -> inclusive ? "Date must be after or equal to " + limit
                    : "Date must be after " + limit;
            default -> inclusive ? "Number must be greater than or equal to " + limit
                    : "Number must be greater than " + limit;
        };
    }

    private static String formatInvalidFormat(ZodIssue issue) {
        if (nonEmpty(issue.pattern())) {
            return "Invalid string: must match regex " + issue.pattern();
        }
        if (nonEmpty(issue.prefix())) {
            return "Invalid string: must start with \"" + issue.prefix() + "\"";
        }
        if (nonEmpty(issue.suffix())) {
            return "Invalid string: must end with \"" + issue.suffix() + "\"";
        }
        if (nonEmpty(issue.includes())) {
            return "Invalid string: must include \"" + issue.includes() + "\"";
        }
        String format = nonEmpty(issue.format()) ? issue.format() : "input";
        return "Invalid " + format;
    }

    private static boolean nonEmpty(String s) {
        return s != null && !s.isEmpty();
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    private static String formatValue(Object v) {
        return v == null ? "" : Objects.toString(v);
    }
}
