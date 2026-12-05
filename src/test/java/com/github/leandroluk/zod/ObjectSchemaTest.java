package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ObjectSchemaTest {

    // @spec REQ-OBJ-001
    // @spec REQ-OBJ-002
    @Test
    void objectShouldSupportStripStrictLooseCatchallAndShapeOps() {
        var base = Z.object(s -> {
            s.field("name", Z.string().min(2).trim());
            s.field("age", Z.int32().gte(18).optional());
        });

        Map<String, Object> stripped = base.parse(Map.of("name", " Ana ", "extra", 123));
        assertEquals("Ana", stripped.get("name"));
        assertFalse(stripped.containsKey("age"));
        assertFalse(stripped.containsKey("extra"));

        ZodException strictErr = assertThrows(ZodException.class,
                () -> base.strict().parse(Map.of("name", "Ana", "extra", 1)));
        assertEquals(IssueCode.UNRECOGNIZED_KEYS, strictErr.issues().getFirst().code());
        assertEquals(List.of("extra"), strictErr.issues().getFirst().keys());

        Map<String, Object> loose = base.loose().parse(Map.of("name", "Ana", "extra", 1));
        assertEquals(1, loose.get("extra"));

        Map<String, Object> catchall = base.catchall(Z.int32().positive()).parse(Map.of("name", "Ana", "k", 5));
        assertEquals(5, catchall.get("k"));
        assertThrows(ZodException.class, () -> base.catchall(Z.int32().positive()).parse(Map.of("name", "Ana", "k", -1)));

        var extended = base.extend(s -> s.field("role", Z.string().defaultValue("member")));
        assertEquals("member", extended.parse(Map.of("name", "Ana")).get("role"));
        assertEquals(List.of("name"), extended.pick("name").fieldNames());
        assertEquals(List.of("name", "age"), extended.omit("role").fieldNames());
        assertEquals("Ana", extended.partial().parse(Map.of("name", "Ana")).get("name"));
        assertFalse(extended.partial().parse(Map.of()).containsKey("name"));
        assertEquals("member", extended.partial("name").parse(Map.of()).get("role"));
        assertThrows(ZodException.class, () -> extended.partial().required("age").parse(Map.of("name", "Ana")));
        assertEquals(List.of("name", "age", "role"), extended.keyof().values());

        assertThrows(IllegalArgumentException.class, () -> base.pick("missing"));
        assertThrows(IllegalArgumentException.class, () -> base.omit("missing"));
        assertThrows(IllegalArgumentException.class, () -> Z.object(s -> s.field("a", Z.string()).field("a", Z.string())));
    }

    // @spec REQ-OBJ-003
    @Test
    void presenceRulesShouldDistinguishOptionalNullableNullishAndFallbacks() {
        var schema = Z.object(s -> {
            s.field("opt", Z.string().optional());
            s.field("nul", Z.string().nullable());
            s.field("nsh", Z.string().nullish());
            s.field("def", Z.string().min(5).defaultValue("x"));
            s.field("pre", Z.string().min(2).prefault("ok"));
            s.field("cat", Z.string().catchValue("fallback"));
        });

        Map<String, Object> input = new LinkedHashMap<>();
        input.put("nul", null);
        input.put("cat", 123);

        Map<String, Object> out = schema.parse(input);
        assertFalse(out.containsKey("opt"));
        assertTrue(out.containsKey("nul"));
        assertNull(out.get("nul"));
        assertFalse(out.containsKey("nsh"));
        assertEquals("x", out.get("def"));
        assertEquals("ok", out.get("pre"));
        assertEquals("fallback", out.get("cat"));

        Map<String, Object> optNull = new LinkedHashMap<>();
        optNull.put("opt", null);
        optNull.put("nul", "ok");
        assertThrows(ZodException.class, () -> schema.parse(optNull));
    }
}
