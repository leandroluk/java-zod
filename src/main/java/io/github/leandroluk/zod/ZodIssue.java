package io.github.leandroluk.zod;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Describes a single validation failure matching the Zod v4 issue taxonomy.
 */
// @spec REQ-CORE-006
public record ZodIssue(
        IssueCode code,
        List<PathSegment> path,
        String message,
        Object input,
        String expected,
        String origin,
        Object maximum,
        Object minimum,
        boolean inclusive,
        boolean exact,
        String format,
        String pattern,
        String prefix,
        String suffix,
        String includes,
        String algorithm,
        Object divisor,
        List<String> keys,
        List<List<ZodIssue>> errors,
        String discriminator,
        List<Object> options,
        List<Integer> matches,
        String note,
        Object key,
        List<ZodIssue> issues,
        List<Object> values,
        Map<String, Object> params
) {
    public ZodIssue {
        Objects.requireNonNull(code, "code");
        path = path == null ? List.of() : List.copyOf(path);
        message = message == null ? "" : message;
        keys = keys == null ? List.of() : List.copyOf(keys);
        errors = errors == null ? List.of() : errors.stream().map(List::copyOf).toList();
        options = options == null ? List.of() : Collections.unmodifiableList(List.copyOf(options));
        matches = matches == null ? List.of() : List.copyOf(matches);
        issues = issues == null ? List.of() : List.copyOf(issues);
        values = values == null ? List.of() : Collections.unmodifiableList(new java.util.ArrayList<>(values));
        params = params == null ? Map.of() : Map.copyOf(params);
    }

    public static Builder builder(IssueCode code) {
        return new Builder(code);
    }

    public ZodIssue withPath(List<PathSegment> newPath) {
        return toBuilder().path(newPath).build();
    }

    public ZodIssue withMessage(String newMessage) {
        return toBuilder().message(newMessage).build();
    }

    public Builder toBuilder() {
        return new Builder(code)
                .path(path)
                .message(message)
                .input(input)
                .expected(expected)
                .origin(origin)
                .maximum(maximum)
                .minimum(minimum)
                .inclusive(inclusive)
                .exact(exact)
                .format(format)
                .pattern(pattern)
                .prefix(prefix)
                .suffix(suffix)
                .includes(includes)
                .algorithm(algorithm)
                .divisor(divisor)
                .keys(keys)
                .errors(errors)
                .discriminator(discriminator)
                .options(options)
                .matches(matches)
                .note(note)
                .key(key)
                .issues(issues)
                .values(values)
                .params(params);
    }

    public static final class Builder {
        private final IssueCode code;
        private List<PathSegment> path = List.of();
        private String message = "";
        private Object input;
        private String expected;
        private String origin;
        private Object maximum;
        private Object minimum;
        private boolean inclusive;
        private boolean exact;
        private String format;
        private String pattern;
        private String prefix;
        private String suffix;
        private String includes;
        private String algorithm;
        private Object divisor;
        private List<String> keys = List.of();
        private List<List<ZodIssue>> errors = List.of();
        private String discriminator;
        private List<Object> options = List.of();
        private List<Integer> matches = List.of();
        private String note;
        private Object key;
        private List<ZodIssue> issues = List.of();
        private List<Object> values = List.of();
        private Map<String, Object> params = Map.of();

        private Builder(IssueCode code) {
            this.code = Objects.requireNonNull(code, "code");
        }

        public Builder path(List<PathSegment> path) {
            this.path = path;
            return this;
        }

        public Builder message(String message) {
            this.message = message;
            return this;
        }

        public Builder input(Object input) {
            this.input = input;
            return this;
        }

        public Builder expected(String expected) {
            this.expected = expected;
            return this;
        }

        public Builder origin(String origin) {
            this.origin = origin;
            return this;
        }

        public Builder maximum(Object maximum) {
            this.maximum = maximum;
            return this;
        }

        public Builder minimum(Object minimum) {
            this.minimum = minimum;
            return this;
        }

        public Builder inclusive(boolean inclusive) {
            this.inclusive = inclusive;
            return this;
        }

        public Builder exact(boolean exact) {
            this.exact = exact;
            return this;
        }

        public Builder format(String format) {
            this.format = format;
            return this;
        }

        public Builder pattern(String pattern) {
            this.pattern = pattern;
            return this;
        }

        public Builder prefix(String prefix) {
            this.prefix = prefix;
            return this;
        }

        public Builder suffix(String suffix) {
            this.suffix = suffix;
            return this;
        }

        public Builder includes(String includes) {
            this.includes = includes;
            return this;
        }

        public Builder algorithm(String algorithm) {
            this.algorithm = algorithm;
            return this;
        }

        public Builder divisor(Object divisor) {
            this.divisor = divisor;
            return this;
        }

        public Builder keys(List<String> keys) {
            this.keys = keys;
            return this;
        }

        public Builder errors(List<List<ZodIssue>> errors) {
            this.errors = errors;
            return this;
        }

        public Builder discriminator(String discriminator) {
            this.discriminator = discriminator;
            return this;
        }

        public Builder options(List<Object> options) {
            this.options = options;
            return this;
        }

        public Builder matches(List<Integer> matches) {
            this.matches = matches;
            return this;
        }

        public Builder note(String note) {
            this.note = note;
            return this;
        }

        public Builder key(Object key) {
            this.key = key;
            return this;
        }

        public Builder issues(List<ZodIssue> issues) {
            this.issues = issues;
            return this;
        }

        public Builder values(List<Object> values) {
            this.values = values;
            return this;
        }

        public Builder params(Map<String, Object> params) {
            this.params = params;
            return this;
        }

        public ZodIssue build() {
            return new ZodIssue(
                    code, path, message, input, expected, origin,
                    maximum, minimum, inclusive, exact,
                    format, pattern, prefix, suffix, includes, algorithm,
                    divisor, keys, errors, discriminator, options, matches, note,
                    key, issues, values, params
            );
        }
    }
}
