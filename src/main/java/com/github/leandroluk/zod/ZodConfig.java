package com.github.leandroluk.zod;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * Global startup configuration for {@code java-zod}, accessed via {@link Z#config()}.
 */
// @spec REQ-CORE-016
public final class ZodConfig {
    public static final ZodConfig INSTANCE = new ZodConfig();

    private final AtomicBoolean defaultAbortEarly = new AtomicBoolean(false);
    private final AtomicReference<Function<ZodIssue, String>> globalErrorMapper = new AtomicReference<>();

    private ZodConfig() {}

    // @spec REQ-CORE-016
    public ZodConfig useLocale(Locale locale) {
        Locales.setGlobal(locale);
        return this;
    }

    // @spec REQ-CORE-016
    public ZodConfig useLocale(String tag) {
        Locale resolved = Locales.resolve(tag);
        if (resolved != null) {
            Locales.setGlobal(resolved);
        }
        return this;
    }

    // @spec REQ-CORE-016
    public ZodConfig useAbortEarly(boolean abortEarly) {
        defaultAbortEarly.set(abortEarly);
        return this;
    }

    public boolean isDefaultAbortEarly() {
        return defaultAbortEarly.get();
    }

    // @spec REQ-CORE-016
    public ZodConfig useError(Function<ZodIssue, String> errorMapper) {
        globalErrorMapper.set(errorMapper);
        return this;
    }

    public Function<ZodIssue, String> globalErrorMapper() {
        return globalErrorMapper.get();
    }

    // @spec REQ-CORE-016
    public ZodConfig reset() {
        Locales.setGlobal(Locales.EN);
        defaultAbortEarly.set(false);
        globalErrorMapper.set(null);
        return this;
    }
}
