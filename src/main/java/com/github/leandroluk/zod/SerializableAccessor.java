package com.github.leandroluk.zod;

import java.io.Serializable;
import java.lang.invoke.SerializedLambda;
import java.lang.reflect.Method;
import java.util.Objects;

/**
 * Serializable property accessor used by {@code Z.struct(Record.class, ...)} to bind
 * direct method references such as {@code User::email} at schema construction time.
 *
 * @param <T> target record/class type
 * @param <F> property type
 */
// @spec REQ-OBJ-004
@FunctionalInterface
public interface SerializableAccessor<T, F> extends Serializable {
    F get(T target);

    /**
     * Extracts the referenced method name via {@link SerializedLambda}, failing fast if a
     * synthetic lambda expression (e.g. {@code u -> u.email()}) was passed instead of a
     * direct method reference ({@code User::email}).
     */
    static <T, F> String extractMethodName(Class<T> expectedOwner, SerializableAccessor<T, F> accessor) {
        Objects.requireNonNull(expectedOwner, "expectedOwner");
        Objects.requireNonNull(accessor, "accessor");
        SerializedLambda lambda = resolveSerializedLambda(accessor);
        String implName = lambda.getImplMethodName();
        if (implName == null || implName.startsWith("lambda$")) {
            throw new IllegalArgumentException(
                    "Z.struct requires a direct method reference (e.g. "
                            + expectedOwner.getSimpleName()
                            + "::field), got synthetic lambda: "
                            + implName
            );
        }
        String expectedInternal = expectedOwner.getName().replace('.', '/');
        String implClass = lambda.getImplClass();
        if (implClass != null && !implClass.equals(expectedInternal)) {
            throw new IllegalArgumentException(
                    "Accessor method reference belongs to "
                            + implClass.replace('/', '.')
                            + ", expected "
                            + expectedOwner.getName()
            );
        }
        return implName;
    }

    private static SerializedLambda resolveSerializedLambda(Serializable lambda) {
        try {
            Method writeReplace = lambda.getClass().getDeclaredMethod("writeReplace");
            writeReplace.setAccessible(true);
            Object replacement = writeReplace.invoke(lambda);
            if (replacement instanceof SerializedLambda sl) {
                return sl;
            }
            throw new IllegalArgumentException("Expected SerializedLambda from writeReplace, got: " + replacement);
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("Failed to inspect method reference via SerializedLambda", e);
        }
    }
}
