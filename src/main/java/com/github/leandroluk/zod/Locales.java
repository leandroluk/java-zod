package com.github.leandroluk.zod;

import com.github.leandroluk.zod.i18n.LocaleEN;
import com.github.leandroluk.zod.i18n.LocaleES;
import com.github.leandroluk.zod.i18n.LocalePtBR;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Built-in locales, thread-safe registry, global default locale, and {@code Accept-Language} resolution.
 */
// @spec REQ-CORE-009
// @spec REQ-CORE-013
// @spec REQ-CORE-014
public final class Locales {
    public static final Locale EN = new LocaleEN();
    public static final Locale PT_BR = new LocalePtBR();
    public static final Locale ES = new LocaleES();

    private static final AtomicReference<Locale> GLOBAL_LOCALE = new AtomicReference<>(EN);
    private static final ConcurrentHashMap<String, Locale> REGISTRY = new ConcurrentHashMap<>();
    private static final ThreadLocal<Locale> SCOPED_LOCALE = new ThreadLocal<>();

    static {
        register("en", EN);
        register("en-US", EN);
        register("pt-BR", PT_BR);
        register("pt", PT_BR);
        register("es", ES);
        register("es-ES", ES);
    }

    private Locales() {}

    // @spec REQ-CORE-009
    public static void setGlobal(Locale locale) {
        GLOBAL_LOCALE.set(locale == null ? EN : locale);
    }

    // @spec REQ-CORE-009
    public static Locale getGlobal() {
        return GLOBAL_LOCALE.get();
    }

    // @spec REQ-CORE-014
    public static void register(String tag, Locale locale) {
        Objects.requireNonNull(tag, "tag");
        Objects.requireNonNull(locale, "locale");
        String normalized = tag.trim().toLowerCase(java.util.Locale.ROOT);
        if (!normalized.isEmpty()) {
            REGISTRY.put(normalized, locale);
        }
    }

    // @spec REQ-CORE-013
    public static Locale resolve(String headerOrTag) {
        if (headerOrTag == null || headerOrTag.isBlank()) {
            return null;
        }

        record LangPref(String tag, double q, int order) {}

        List<LangPref> prefs = new ArrayList<>();
        String[] parts = headerOrTag.split(",");
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i].trim();
            if (part.isEmpty()) {
                continue;
            }
            String[] subparts = part.split(";");
            String tag = subparts[0].trim().toLowerCase(java.util.Locale.ROOT);
            if (tag.isEmpty() || "*".equals(tag)) {
                continue;
            }
            double q = 1.0;
            for (int j = 1; j < subparts.length; j++) {
                String param = subparts[j].trim();
                if (param.startsWith("q=")) {
                    try {
                        q = Double.parseDouble(param.substring(2).trim());
                    } catch (NumberFormatException ignored) {
                        // Ignore malformed q parameter
                    }
                }
            }
            prefs.add(new LangPref(tag, q, i));
        }

        prefs.sort(Comparator.comparingDouble(LangPref::q).reversed().thenComparingInt(LangPref::order));

        for (LangPref pref : prefs) {
            if (pref.q() <= 0.0) {
                continue;
            }
            Locale exact = REGISTRY.get(pref.tag());
            if (exact != null) {
                return exact;
            }
            int dash = pref.tag().indexOf('-');
            String prefix = dash >= 0 ? pref.tag().substring(0, dash) : pref.tag();
            Locale byPrefix = REGISTRY.get(prefix);
            if (byPrefix != null) {
                return byPrefix;
            }
            for (Map.Entry<String, Locale> entry : REGISTRY.entrySet()) {
                if (entry.getKey().startsWith(prefix + "-") || entry.getKey().equals(prefix)) {
                    return entry.getValue();
                }
            }
        }
        return null;
    }

    // @spec REQ-CORE-013
    public static Locale resolveActive(ParseOptions options) {
        if (options != null) {
            if (options.locale() != null) {
                return options.locale();
            }
            if (options.localeTag() != null && !options.localeTag().isBlank()) {
                Locale resolved = resolve(options.localeTag());
                if (resolved != null) {
                    return resolved;
                }
            }
        }
        Locale scoped = SCOPED_LOCALE.get();
        if (scoped != null) {
            return scoped;
        }
        Locale global = GLOBAL_LOCALE.get();
        return global != null ? global : EN;
    }

    // @spec REQ-CORE-014
    public static <T> T withLocale(String tag, Supplier<T> action) {
        Objects.requireNonNull(action, "action");
        Locale resolved = resolve(tag);
        if (resolved == null) {
            return action.get();
        }
        return withLocale(resolved, action);
    }

    // @spec REQ-CORE-014
    public static <T> T withLocale(Locale locale, Supplier<T> action) {
        Objects.requireNonNull(action, "action");
        Locale prev = SCOPED_LOCALE.get();
        SCOPED_LOCALE.set(locale);
        try {
            return action.get();
        } finally {
            if (prev == null) {
                SCOPED_LOCALE.remove();
            } else {
                SCOPED_LOCALE.set(prev);
            }
        }
    }

    // @spec REQ-CORE-014
    public static void withLocale(String tag, Runnable action) {
        Objects.requireNonNull(action, "action");
        withLocale(tag, () -> {
            action.run();
            return null;
        });
    }
}
