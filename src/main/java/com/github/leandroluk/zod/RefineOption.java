package com.github.leandroluk.zod;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Configuration option for {@link Schema#refine} and {@link Schema#refineCtx}.
 */
// @spec REQ-PIPE-003
public sealed interface RefineOption permits
        RefineOption.Message,
        RefineOption.MessageFn,
        RefineOption.Code,
        RefineOption.Path,
        RefineOption.Abort {

    static RefineOption message(String message) {
        return new Message(Objects.requireNonNull(message, "message"));
    }

    static RefineOption messageFn(Function<ZodIssue, String> fn) {
        return new MessageFn(Objects.requireNonNull(fn, "fn"));
    }

    static RefineOption code(IssueCode code) {
        return new Code(Objects.requireNonNull(code, "code"));
    }

    static RefineOption path(PathSegment... path) {
        return new Path(Arrays.asList(Objects.requireNonNull(path, "path")));
    }

    static RefineOption path(String... propertyKeys) {
        return new Path(Arrays.stream(Objects.requireNonNull(propertyKeys, "propertyKeys"))
                .map(PathSegment::property)
                .toList());
    }

    static RefineOption abort(boolean abort) {
        return new Abort(abort);
    }

    record Message(String message) implements RefineOption {}

    record MessageFn(Function<ZodIssue, String> fn) implements RefineOption {}

    record Code(IssueCode code) implements RefineOption {}

    record Path(List<PathSegment> path) implements RefineOption {
        public Path {
            path = List.copyOf(path);
        }
    }

    record Abort(boolean abort) implements RefineOption {}
}
