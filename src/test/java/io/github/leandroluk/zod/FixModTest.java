package io.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

@SuppressWarnings("unchecked")
class FixModTest {

    private static List<ZodIssue> issues(Schema<?> s, Object in) {
        return s.safeParse(in).error().issues();
    }

    @Test
    void refineAbortStopsRemainingRefinements() {
        Schema<String> s = Z.string()
                .refine(v -> v.length() > 5, RefineOption.message("first"), RefineOption.abort(true))
                .refine(v -> v.startsWith("x"), RefineOption.message("second"));
        assertEquals(List.of("first"), issues(s, "ab").stream().map(ZodIssue::message).toList());
    }

    @Test
    void refineWithoutAbortRunsAll() {
        Schema<String> s = Z.string()
                .refine(v -> v.length() > 5, RefineOption.message("first"), RefineOption.abort(false))
                .refine(v -> v.startsWith("x"), RefineOption.message("second"));
        assertEquals(List.of("first", "second"), issues(s, "ab").stream().map(ZodIssue::message).toList());
    }

    @Test
    void checkChainAbortStillWorks() {
        Schema<String> s = Z.string().min(5, CheckOption.abort(true)).startsWith("x");
        assertEquals(1, issues(s, "ab").size());
        assertEquals(2, issues(Z.string().min(5).startsWith("x"), "ab").size());
    }

    @Test
    void customSchemaErrorOverrideApplies() {
        Schema<String> s = Z.custom(String.class, o -> false).error("schema-level");
        assertEquals("schema-level", issues(s, "a").get(0).message());
        Schema<String> fn = Z.custom(String.class, o -> false).errorFn(i -> "fn-level");
        assertEquals("fn-level", issues(fn, "a").get(0).message());
    }

    @Test
    void customSchemaPrecedence() {
        Schema<String> explicit = Z.custom(String.class, o -> false, "explicit").error("schema-level");
        assertEquals("explicit", issues(explicit, "a").get(0).message());
        Schema<String> none = Z.custom(String.class, o -> false);
        assertEquals("Invalid input", issues(none, "a").get(0).message());
        Schema<String> nullMsg = Z.custom(String.class, o -> false, null);
        assertEquals("Invalid input", issues(nullMsg, "a").get(0).message());
    }

    @Test
    void readonlyFreezesNestedCollections() {
        Schema<List<Object>> ro = Z.array(Z.any()).readonly();
        List<Object> nested = new ArrayList<>(Arrays.asList(1, null));
        Set<Object> set = new LinkedHashSet<>(List.of("a"));
        Map<Object, Object> map = new LinkedHashMap<>();
        map.put("k", new ArrayList<>(List.of(1)));
        map.put("n", null);
        List<Object> out = ro.parse(List.of(nested, set, map, "plain"));
        assertThrows(UnsupportedOperationException.class, () -> out.add(1));
        assertThrows(UnsupportedOperationException.class, () -> ((List<Object>) out.get(0)).add(1));
        assertThrows(UnsupportedOperationException.class, () -> ((Set<Object>) out.get(1)).add(1));
        Map<Object, Object> m = (Map<Object, Object>) out.get(2);
        assertThrows(UnsupportedOperationException.class, () -> m.put("z", 1));
        assertThrows(UnsupportedOperationException.class, () -> ((List<Object>) m.get("k")).add(2));
        assertNull(m.get("n"));
        assertEquals("plain", out.get(3));
        assertNull(((List<Object>) out.get(0)).get(1));
    }

    @Test
    void readonlyStillReportsFailuresAndMeta() {
        Schema<String> ro = Z.string().readonly();
        assertTrue(ro.safeParse(1).isFailure());
        assertEquals("a", ro.parse("a"));
        assertTrue(ro.getMeta().readOnly());
    }

    @Test
    void arrayAllowsNullElements() {
        List<String> out = Z.array(Z.string().nullable()).parse(Arrays.asList("a", null));
        assertEquals(Arrays.asList("a", null), out);
        assertThrows(UnsupportedOperationException.class, () -> out.add("x"));
        assertEquals(2, Z.array(Z.string().nullish()).parse(Arrays.asList(null, null)).size());
        assertTrue(Z.array(Z.string()).safeParse(Arrays.asList("a", null)).isFailure());
    }

    @Test
    void otherCollectionsAllowNulls() {
        Set<String> set = Z.set(Z.string().nullable()).parse(new LinkedHashSet<>(Arrays.asList("a", null)));
        assertTrue(set.contains(null));
        List<Object> tuple = Z.tuple(Z.string().nullable(), Z.string()).parse(Arrays.asList(null, "b"));
        assertNull(tuple.get(0));
        Map<String, String> map = new LinkedHashMap<>();
        map.put("a", null);
        assertTrue(Z.map(Z.string(), Z.string().nullable()).parse(map).containsKey("a"));
        assertTrue(Z.record(Z.string(), Z.string().nullable()).parse(map).containsKey("a"));
    }
}
