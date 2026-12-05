package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class CombinatorsTest {

    // @spec REQ-COMB-001
    // @spec REQ-COMB-002
    // @spec REQ-COMB-003
    @Test
    void unionDiscriminatedUnionAndXorShouldValidateProperly() {
        var union = Z.union(Z.string().min(3), Z.int32().positive());
        assertEquals("abc", union.parse("abc"));
        assertEquals(10, union.parse(10));
        ZodException unionErr = assertThrows(ZodException.class, () -> union.parse(false));
        assertEquals(IssueCode.INVALID_UNION, unionErr.issues().getFirst().code());
        assertEquals(2, unionErr.issues().getFirst().errors().size());

        var cat = Z.object(s -> {
            s.field("type", Z.literal("cat"));
            s.field("meows", Z.int32());
        });
        var dog = Z.object(s -> {
            s.field("type", Z.literal("dog"));
            s.field("barks", Z.int32());
        });
        var pet = Z.discriminatedUnion("type", cat, dog);
        assertEquals(Map.of("type", "cat", "meows", 3), pet.parse(Map.of("type", "cat", "meows", 3)));

        ZodException discErr = assertThrows(ZodException.class, () -> pet.parse(Map.of("type", "bird")));
        assertEquals("type", PathSegment.formatPath(discErr.issues().getFirst().path()));
        assertEquals("No matching discriminator", discErr.issues().getFirst().note());

        var xor = Z.xor(Z.string().min(2), Z.string().max(5));
        assertEquals("abcdef", xor.parse("abcdef"));
        ZodException manyErr = assertThrows(ZodException.class, () -> xor.parse("abc"));
        assertFalse(manyErr.issues().getFirst().inclusive());
        assertEquals(List.of(0, 1), manyErr.issues().getFirst().matches());
    }

    // @spec REQ-COMB-004
    @Test
    void intersectionShouldMergeMapsAndThrowOnConflict() {
        var a = Z.object(s -> {
            s.field("id", Z.string());
            s.field("meta", Z.object(m -> m.field("a", Z.int32())));
        });
        var b = Z.object(s -> {
            s.field("role", Z.string());
            s.field("meta", Z.object(m -> m.field("b", Z.int32())));
        });
        var combined = Z.intersection(a, b);
        @SuppressWarnings("unchecked")
        Map<String, Object> out = (Map<String, Object>) combined.parse(Map.of(
                "id", "1",
                "role", "admin",
                "meta", Map.of("a", 1, "b", 2)
        ));
        assertEquals("1", out.get("id"));
        assertEquals("admin", out.get("role"));
        assertEquals(Map.of("a", 1, "b", 2), out.get("meta"));

        var conflict = Z.intersection(
                Z.object(s -> s.field("x", Z.string())),
                Z.object(s -> s.field("x", Z.coerce().int32()))
        );
        assertThrows(ZodIntersectionException.class, () -> conflict.parse(Map.of("x", "42")));
    }

    // @spec REQ-COMB-005
    // @spec REQ-COMB-007
    @Test
    void lazyShouldSupportThreeLevelRecursiveCategoryTree() {
        AtomicReference<Schema<Map<String, Object>>> ref = new AtomicReference<>();
        Schema<Map<String, Object>> category = Z.object(s -> {
            s.field("name", Z.string().nonEmpty());
            s.field("children", Z.array(Z.lazy(ref::get)).defaultValue(List.of()));
        });
        ref.set(category);

        String json = """
                {
                  "name": "Root",
                  "children": [
                    {
                      "name": "Child",
                      "children": [{"name": "Grandchild"}]
                    }
                  ]
                }
                """;
        Map<String, Object> parsed = category.parseJson(json);
        assertEquals("Root", parsed.get("name"));
        assertTrue(parsed.get("children") instanceof List<?>);
    }
}
