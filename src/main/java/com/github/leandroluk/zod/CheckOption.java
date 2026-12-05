package com.github.leandroluk.zod;

import com.github.leandroluk.zod.internal.ErrorOverride;
import java.util.Objects;
import java.util.function.Function;

/**
 * Per-check customization option (message, dynamic message function, abort-on-failure).
 */
// @spec REQ-PRIM-002
public sealed interface CheckOption permits CheckOption.MessageOption, CheckOption.MessageFnOption, CheckOption.AbortOption {

    static CheckOption message(String message) {
        return new MessageOption(Objects.requireNonNull(message, "message"));
    }

    static CheckOption messageFn(Function<ZodIssue, String> fn) {
        return new MessageFnOption(Objects.requireNonNull(fn, "fn"));
    }

    static CheckOption abort(boolean abort) {
        return new AbortOption(abort);
    }

    static ErrorOverride combine(CheckOption... options) {
        if (options == null || options.length == 0) {
            return null;
        }
        String message = null;
        Function<ZodIssue, String> fn = null;
        boolean abort = false;
        for (CheckOption opt : options) {
            if (opt instanceof MessageOption m) {
                message = m.message();
            } else if (opt instanceof MessageFnOption f) {
                fn = f.fn();
            } else if (opt instanceof AbortOption a) {
                abort = a.abort();
            }
        }
        return new ErrorOverride(message, fn, abort);
    }

    record MessageOption(String message) implements CheckOption {}

    record MessageFnOption(Function<ZodIssue, String> fn) implements CheckOption {}

    record AbortOption(boolean abort) implements CheckOption {}
}
