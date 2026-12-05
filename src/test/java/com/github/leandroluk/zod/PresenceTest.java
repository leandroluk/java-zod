package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.NoSuchElementException;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PresenceTest {

    // @spec REQ-CORE-004
    @Test
    void optionSomeAndNoneShouldBehaveAsExpected() {
        Option<String> some = Option.some("hello");
        Option<String> none = Option.none();

        assertTrue(some.isSome());
        assertFalse(some.isNone());
        assertEquals("hello", some.value());
        assertEquals("hello", some.orElse("fallback"));
        assertEquals(Optional.of("hello"), some.toOptional());
        assertEquals(Option.some(5), some.map(String::length));

        assertFalse(none.isSome());
        assertTrue(none.isNone());
        assertThrows(NoSuchElementException.class, none::value);
        assertEquals("fallback", none.orElse("fallback"));
        assertEquals("lazy", none.orElseGet(() -> "lazy"));
        assertEquals(Optional.empty(), none.toOptional());
        assertEquals(Option.none(), none.map(String::length));
        assertNotEquals(some, none);
    }

    // @spec REQ-CORE-004
    @Test
    void nullableOfAndOfNullShouldDistinguishExplicitNull() {
        Nullable<Integer> present = Nullable.of(42);
        Nullable<Integer> explicitNull = Nullable.ofNull();
        Nullable<Integer> fromNull = Nullable.of(null);

        assertTrue(present.isPresent());
        assertFalse(present.isNull());
        assertEquals(42, present.value());
        assertEquals(42, present.orElse(0));
        assertEquals(Optional.of(42), present.toOptional());

        assertTrue(explicitNull.isNull());
        assertFalse(explicitNull.isPresent());
        assertEquals(explicitNull, fromNull);
        assertThrows(NoSuchElementException.class, explicitNull::value);
        assertEquals(99, explicitNull.orElse(99));
        assertEquals(Optional.empty(), explicitNull.toOptional());
        assertEquals(Nullable.ofNull(), explicitNull.map(Object::toString));
    }
}
