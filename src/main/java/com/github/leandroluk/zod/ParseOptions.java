package com.github.leandroluk.zod;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

/**
 * Immutable per-call options for schema parsing and JSON decoding.
 */
// @spec REQ-CORE-011
// @spec REQ-CORE-017
public final class ParseOptions {
    private static final ParseOptions DEFAULTS = new ParseOptions(null, null, null, null, null, null);

    private final Locale locale;
    private final String localeTag;
    private final Boolean abortEarly;
    private final Function<ZodIssue, String> errorMapper;
    private final BooleanSupplier cancelled;
    private final Instant deadline;

    private ParseOptions(
            Locale locale,
            String localeTag,
            Boolean abortEarly,
            Function<ZodIssue, String> errorMapper,
            BooleanSupplier cancelled,
            Instant deadline
    ) {
        this.locale = locale;
        this.localeTag = localeTag;
        this.abortEarly = abortEarly;
        this.errorMapper = errorMapper;
        this.cancelled = cancelled;
        this.deadline = deadline;
    }

    public static ParseOptions defaults() {
        return DEFAULTS;
    }

    public static ParseOptions locale(Locale locale) {
        return DEFAULTS.withLocale(locale);
    }

    public static ParseOptions locale(String tagOrAcceptLanguage) {
        return DEFAULTS.withLocale(tagOrAcceptLanguage);
    }

    public static ParseOptions abortEarly(boolean abortEarly) {
        return DEFAULTS.withAbortEarly(abortEarly);
    }

    public static ParseOptions timeout(Duration timeout) {
        Objects.requireNonNull(timeout, "timeout");
        return DEFAULTS.withTimeout(timeout);
    }

    public ParseOptions withLocale(Locale locale) {
        return new ParseOptions(locale, null, abortEarly, errorMapper, cancelled, deadline);
    }

    public ParseOptions withLocale(String tagOrAcceptLanguage) {
        return new ParseOptions(null, tagOrAcceptLanguage, abortEarly, errorMapper, cancelled, deadline);
    }

    public ParseOptions withAbortEarly(boolean abortEarly) {
        return new ParseOptions(locale, localeTag, abortEarly, errorMapper, cancelled, deadline);
    }

    public ParseOptions withErrorMapper(Function<ZodIssue, String> errorMapper) {
        return new ParseOptions(locale, localeTag, abortEarly, errorMapper, cancelled, deadline);
    }

    public ParseOptions withCancelled(BooleanSupplier cancelled) {
        return new ParseOptions(locale, localeTag, abortEarly, errorMapper, cancelled, deadline);
    }

    public ParseOptions withDeadline(Instant deadline) {
        return new ParseOptions(locale, localeTag, abortEarly, errorMapper, cancelled, deadline);
    }

    public ParseOptions withTimeout(Duration timeout) {
        Objects.requireNonNull(timeout, "timeout");
        return withDeadline(Instant.now().plus(timeout));
    }

    public Locale locale() {
        return locale;
    }

    public String localeTag() {
        return localeTag;
    }

    public Boolean abortEarlyValue() {
        return abortEarly;
    }

    public boolean isAbortEarly() {
        return abortEarly != null ? abortEarly : ZodConfig.INSTANCE.isDefaultAbortEarly();
    }

    public Function<ZodIssue, String> errorMapper() {
        return errorMapper;
    }

    public BooleanSupplier cancelled() {
        return cancelled;
    }

    public Instant deadline() {
        return deadline;
    }

    public boolean hasCancellationChecks() {
        return cancelled != null || deadline != null;
    }

    public boolean isCancelledNow() {
        if (Thread.currentThread().isInterrupted()) {
            return true;
        }
        if (cancelled != null && cancelled.getAsBoolean()) {
            return true;
        }
        return deadline != null && !Instant.now().isBefore(deadline);
    }

    public String cancellationReason() {
        if (Thread.currentThread().isInterrupted()) {
            return "Validation interrupted";
        }
        if (cancelled != null && cancelled.getAsBoolean()) {
            return "Validation cancelled";
        }
        if (deadline != null && !Instant.now().isBefore(deadline)) {
            return "Validation deadline exceeded";
        }
        return "Validation cancelled";
    }
}
