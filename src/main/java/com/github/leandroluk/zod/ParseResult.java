package com.github.leandroluk.zod;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Sealed result type returned by {@link Schema#safeParse(Object)} and friends.
 *
 * @param <T> validated output type
 */
// @spec REQ-CORE-002
public sealed interface ParseResult<T> permits ParseResult.Success, ParseResult.Failure {

    boolean isSuccess();

    default boolean isFailure() {
        return !isSuccess();
    }

    T getOrThrow();

    T getOrElse(T fallback);

    Optional<T> toOptional();

    ZodException error();

    default <U> ParseResult<U> map(Function<? super T, ? extends U> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return switch (this) {
            case Success<T> s -> new Success<>(mapper.apply(s.value()));
            case Failure<T> f -> new Failure<>(f.error());
        };
    }

    static <T> ParseResult<T> success(T value) {
        return new Success<>(value);
    }

    static <T> ParseResult<T> failure(ZodException error) {
        return new Failure<>(error);
    }

    record Success<T>(T value) implements ParseResult<T> {
        @Override
        public boolean isSuccess() {
            return true;
        }

        @Override
        public T getOrThrow() {
            return value;
        }

        @Override
        public T getOrElse(T fallback) {
            return value;
        }

        @Override
        public Optional<T> toOptional() {
            return Optional.ofNullable(value);
        }

        @Override
        public ZodException error() {
            return null;
        }
    }

    record Failure<T>(ZodException error) implements ParseResult<T> {
        public Failure {
            Objects.requireNonNull(error, "error");
        }

        @Override
        public boolean isSuccess() {
            return false;
        }

        @Override
        public T getOrThrow() {
            throw error;
        }

        @Override
        public T getOrElse(T fallback) {
            return fallback;
        }

        @Override
        public Optional<T> toOptional() {
            return Optional.empty();
        }
    }
}
