package com.github.leandroluk.zod;

import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Explicit presence type representing an optional object field or value that may be absent.
 * Distinct from {@link Nullable}, which represents an explicit {@code null} value.
 *
 * @param <T> the contained value type
 */
// @spec REQ-CORE-004
public final class Option<T> {
    private static final Option<?> NONE = new Option<>(null, false);

    private final T value;
    private final boolean present;

    private Option(T value, boolean present) {
        this.value = value;
        this.present = present;
    }

    // @spec REQ-CORE-004
    public static <T> Option<T> some(T value) {
        return new Option<>(value, true);
    }

    // @spec REQ-CORE-004
    @SuppressWarnings("unchecked")
    public static <T> Option<T> none() {
        return (Option<T>) NONE;
    }

    // @spec REQ-CORE-004
    public boolean isSome() {
        return present;
    }

    // @spec REQ-CORE-004
    public boolean isNone() {
        return !present;
    }

    // @spec REQ-CORE-004
    public T value() {
        if (!present) {
            throw new NoSuchElementException("Option is none");
        }
        return value;
    }

    // @spec REQ-CORE-004
    public T orElse(T fallback) {
        return present ? value : fallback;
    }

    // @spec REQ-CORE-004
    public T orElseGet(Supplier<? extends T> supplier) {
        Objects.requireNonNull(supplier, "supplier");
        return present ? value : supplier.get();
    }

    // @spec REQ-CORE-004
    public <U> Option<U> map(Function<? super T, ? extends U> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return present ? Option.some(mapper.apply(value)) : Option.none();
    }

    // @spec REQ-CORE-004
    public Optional<T> toOptional() {
        return present ? Optional.ofNullable(value) : Optional.empty();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Option<?> other)) {
            return false;
        }
        return present == other.present && Objects.equals(value, other.value);
    }

    @Override
    public int hashCode() {
        return present ? Objects.hash(true, value) : 0;
    }

    @Override
    public String toString() {
        return present ? "Option.some(" + value + ")" : "Option.none()";
    }
}
