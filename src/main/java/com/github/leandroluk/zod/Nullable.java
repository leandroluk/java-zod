package com.github.leandroluk.zod;

import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Explicit tri-state wrapper distinguishing a non-null value from an explicit JSON {@code null}.
 *
 * @param <T> the contained value type
 */
// @spec REQ-CORE-004
public final class Nullable<T> {
    private static final Nullable<?> NULL = new Nullable<>(null, true);

    private final T value;
    private final boolean isNull;

    private Nullable(T value, boolean isNull) {
        this.value = value;
        this.isNull = isNull;
    }

    // @spec REQ-CORE-004
    public static <T> Nullable<T> of(T value) {
        if (value == null) {
            return ofNull();
        }
        return new Nullable<>(value, false);
    }

    // @spec REQ-CORE-004
    @SuppressWarnings("unchecked")
    public static <T> Nullable<T> ofNull() {
        return (Nullable<T>) NULL;
    }

    // @spec REQ-CORE-004
    public boolean isNull() {
        return isNull;
    }

    // @spec REQ-CORE-004
    public boolean isPresent() {
        return !isNull;
    }

    // @spec REQ-CORE-004
    public T value() {
        if (isNull) {
            throw new NoSuchElementException("Nullable is null");
        }
        return value;
    }

    // @spec REQ-CORE-004
    public T orElse(T fallback) {
        return isNull ? fallback : value;
    }

    // @spec REQ-CORE-004
    public T orElseGet(Supplier<? extends T> supplier) {
        Objects.requireNonNull(supplier, "supplier");
        return isNull ? supplier.get() : value;
    }

    // @spec REQ-CORE-004
    public <U> Nullable<U> map(Function<? super T, ? extends U> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return isNull ? Nullable.ofNull() : Nullable.of(mapper.apply(value));
    }

    // @spec REQ-CORE-004
    public Optional<T> toOptional() {
        return isNull ? Optional.empty() : Optional.ofNullable(value);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Nullable<?> other)) {
            return false;
        }
        return isNull == other.isNull && Objects.equals(value, other.value);
    }

    @Override
    public int hashCode() {
        return isNull ? 0 : Objects.hash(false, value);
    }

    @Override
    public String toString() {
        return isNull ? "Nullable.ofNull()" : "Nullable.of(" + value + ")";
    }
}
