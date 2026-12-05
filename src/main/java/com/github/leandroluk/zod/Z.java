package com.github.leandroluk.zod;

import java.util.function.Supplier;

/**
 * Entry point for {@code java-zod} runtime schema validation and serialization.
 */
// @spec REQ-CORE-009
// @spec REQ-CORE-013
// @spec REQ-CORE-014
// @spec REQ-CORE-016
public final class Z {
    private Z() {}

    public static String version() {
        return "0.1.0-SNAPSHOT";
    }

    // @spec REQ-CORE-016
    public static ZodConfig config() {
        return ZodConfig.INSTANCE;
    }

    // @spec REQ-CORE-009
    public static void setLocale(Locale locale) {
        Locales.setGlobal(locale);
    }

    // @spec REQ-CORE-009
    public static Locale getLocale() {
        return Locales.getGlobal();
    }

    // @spec REQ-CORE-014
    public static void registerLocale(String tag, Locale locale) {
        Locales.register(tag, locale);
    }

    // @spec REQ-CORE-013
    public static Locale resolveLocale(String tagOrAcceptLanguage) {
        return Locales.resolve(tagOrAcceptLanguage);
    }

    // @spec REQ-CORE-014
    public static <T> T withLocale(String tagOrAcceptLanguage, Supplier<T> action) {
        return Locales.withLocale(tagOrAcceptLanguage, action);
    }

    // @spec REQ-CORE-014
    public static void withLocale(String tagOrAcceptLanguage, Runnable action) {
        Locales.withLocale(tagOrAcceptLanguage, action);
    }
}
