package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.schema.ArraySchema;
import com.github.leandroluk.zod.schema.MapSchema;
import com.github.leandroluk.zod.schema.SetSchema;
import com.github.leandroluk.zod.schema.TupleSchema;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CovCollSequenceTest {

    private static List<ZodIssue> issues(Schema<?> schema, Object input) {
        return issues(schema, input, ParseOptions.defaults());
    }

    private static List<ZodIssue> issues(Schema<?> schema, Object input, ParseOptions options) {
        ParseResult<?> result = schema.safeParse(input, options);
        assertTrue(result.isFailure());
        return result.error().issues();
    }

    private static List<String> paths(List<ZodIssue> issues) {
        return issues.stream().map(i -> PathSegment.formatPath(i.path())).toList();
    }

    // ---------------------------------------------------------------- Array

    @Test
    void arrayShouldParseListsCollectionsAndNativeArrays() {
        ArraySchema<Integer> schema = Z.array(Z.integer());
        assertEquals(List.of(1, 2), schema.parse(List.of(1, 2)));
        assertEquals(List.of(1, 2), schema.parse(new LinkedHashSet<>(List.of(1, 2))));
        assertEquals(List.of(1, 2, 3), schema.parse(new int[] {1, 2, 3}));
        assertEquals(List.of(), schema.parse(new Object[0]));
        assertThrows(UnsupportedOperationException.class, () -> schema.parse(List.of(1)).add(2));
    }

    @Test
    void arrayShouldRejectNonArrayInputs() {
        ArraySchema<Integer> schema = Z.array(Z.integer());
        for (Object bad : new Object[] {null, "abc", 5, Map.of()}) {
            List<ZodIssue> found = issues(schema, bad);
            assertEquals(1, found.size());
            assertEquals(IssueCode.INVALID_TYPE, found.getFirst().code());
            assertEquals("array", found.getFirst().expected());
        }
    }

    @Test
    void arraySizeConstraintsShouldReportIssues() {
        ArraySchema<Integer> schema = Z.array(Z.integer());

        ZodIssue exact = issues(schema.length(2), List.of(1)).getFirst();
        assertEquals(IssueCode.TOO_SMALL, exact.code());
        assertTrue(exact.exact());
        assertEquals(2, exact.minimum());
        assertEquals("array", exact.origin());
        assertEquals(2, schema.length(2).exactSize());
        assertEquals(List.of(1, 2), schema.length(2).parse(List.of(1, 2)));

        ZodIssue min = issues(schema.min(2), List.of(1)).getFirst();
        assertEquals(IssueCode.TOO_SMALL, min.code());
        assertFalse(min.exact());
        assertEquals(2, min.minimum());
        assertEquals(2, schema.min(2).minSize());

        ZodIssue max = issues(schema.max(1), List.of(1, 2)).getFirst();
        assertEquals(IssueCode.TOO_BIG, max.code());
        assertEquals(1, max.maximum());
        assertEquals(1, schema.max(1).maxSize());

        assertEquals(IssueCode.TOO_SMALL, issues(schema.nonEmpty(), List.of()).getFirst().code());
        assertEquals(List.of(1), schema.nonEmpty().parse(List.of(1)));
        assertNull(schema.minSize());
        assertNull(schema.maxSize());
        assertNull(schema.exactSize());
    }

    @Test
    void arrayShouldCombineSizeAndElementIssuesWithPaths() {
        ArraySchema<Integer> schema = Z.array(Z.integer()).min(5);
        List<ZodIssue> found = issues(schema, List.of(1, "x", 3, "y"));
        assertEquals(3, found.size());
        assertEquals(IssueCode.TOO_SMALL, found.get(0).code());
        assertEquals(List.of("", "[1]", "[3]"), paths(found));
        assertEquals(IssueCode.INVALID_TYPE, found.get(1).code());
    }

    @Test
    void arrayShouldStopAtFirstElementWhenAbortEarly() {
        List<ZodIssue> found = issues(Z.array(Z.integer()), List.of("a", "b", "c"), ParseOptions.abortEarly(true));
        assertEquals(1, found.size());
        assertEquals("[0]", PathSegment.formatPath(found.getFirst().path()));
        assertEquals(3, issues(Z.array(Z.integer()), List.of("a", "b", "c")).size());
    }

    @Test
    void arrayAccessorsAndMetaDerivationsShouldPreserveConstraints() {
        Schema<Integer> element = Z.integer();
        ArraySchema<Integer> schema = Z.array(element).min(1).max(3);
        assertSame(element, schema.element());
        assertSame(element, schema.unwrap());

        ArraySchema<Integer> described = schema.meta(m -> m.title("Numbers"));
        assertEquals("Numbers", described.getMeta().title());
        assertEquals(1, described.minSize());
        assertEquals(3, described.maxSize());

        assertEquals("custom msg", issues(schema.error("custom msg"), "x").getFirst().message());
        assertEquals("F", issues(schema.errorFn(i -> "F"), "x").getFirst().message());
        assertThrows(NullPointerException.class, () -> new ArraySchema<Integer>(null));
    }

    // ------------------------------------------------------------------ Set

    @Test
    void setShouldDeduplicateAndAcceptAnyCollection() {
        SetSchema<Integer> schema = Z.set(Z.integer());
        assertEquals(Set.of(1, 2), schema.parse(List.of(1, 2, 2, 1)));
        assertEquals(Set.of(3), schema.parse(Set.of(3)));
        assertThrows(UnsupportedOperationException.class, () -> schema.parse(List.of(1)).add(5));
    }

    @Test
    void setShouldRejectNonCollections() {
        for (Object bad : new Object[] {null, "abc", 1, Map.of(), new int[] {1}}) {
            ZodIssue issue = issues(Z.set(Z.integer()), bad).getFirst();
            assertEquals(IssueCode.INVALID_TYPE, issue.code());
            assertEquals("set", issue.expected());
        }
    }

    @Test
    void setShouldReportElementIssuesWithIndexPaths() {
        SetSchema<Integer> schema = Z.set(Z.integer());
        List<ZodIssue> found = issues(schema, List.of(1, "a", 2, "b"));
        assertEquals(List.of("[1]", "[3]"), paths(found));

        List<ZodIssue> aborted = issues(schema, List.of(1, "a", 2, "b"), ParseOptions.abortEarly(true));
        assertEquals(List.of("[1]"), paths(aborted));
    }

    @Test
    void setSizeConstraintsApplyAfterDeduplication() {
        SetSchema<Integer> schema = Z.set(Z.integer());

        ZodIssue exact = issues(schema.size(2), List.of(1, 1)).getFirst();
        assertEquals(IssueCode.TOO_SMALL, exact.code());
        assertTrue(exact.exact());
        assertEquals("set", exact.origin());
        assertEquals(Set.of(1, 2), schema.size(2).parse(List.of(1, 2, 2)));
        assertEquals(2, schema.size(2).exactSize());

        ZodIssue min = issues(schema.min(2), List.of(7, 7)).getFirst();
        assertEquals(IssueCode.TOO_SMALL, min.code());
        assertFalse(min.exact());
        assertEquals(2, schema.min(2).minSize());

        ZodIssue max = issues(schema.max(1), List.of(1, 2)).getFirst();
        assertEquals(IssueCode.TOO_BIG, max.code());
        assertEquals(1, schema.max(1).maxSize());

        assertEquals(Set.of(1), schema.min(1).max(2).parse(List.of(1)));
        assertEquals(IssueCode.TOO_SMALL, issues(schema.nonEmpty(), List.of()).getFirst().code());
        assertNull(schema.minSize());
        assertNull(schema.maxSize());
        assertNull(schema.exactSize());
    }

    @Test
    void setAccessorsAndMetaDerivationsShouldWork() {
        Schema<Integer> element = Z.integer();
        SetSchema<Integer> schema = Z.set(element).min(1);
        assertSame(element, schema.element());
        assertEquals("S", schema.meta(m -> m.title("S")).getMeta().title());
        assertEquals("boom", issues(schema.error("boom"), "x").getFirst().message());
        assertEquals("F", issues(schema.errorFn(i -> "F"), "x").getFirst().message());
        assertThrows(NullPointerException.class, () -> new SetSchema<Integer>(null));
    }

    // ------------------------------------------------------------------ Map

    @Test
    void mapShouldParseEntriesPreservingOrderAndBeUnmodifiable() {
        Map<String, Integer> input = new LinkedHashMap<>();
        input.put("b", 2);
        input.put("a", 1);
        MapSchema<String, Integer> schema = Z.map(Z.string(), Z.integer());
        Map<String, Integer> out = schema.parse(input);
        assertEquals(List.of("b", "a"), List.copyOf(out.keySet()));
        assertThrows(UnsupportedOperationException.class, () -> out.put("c", 3));
    }

    @Test
    void mapShouldRejectNonMaps() {
        for (Object bad : new Object[] {null, "x", List.of(), 3}) {
            ZodIssue issue = issues(Z.map(Z.string(), Z.integer()), bad).getFirst();
            assertEquals(IssueCode.INVALID_TYPE, issue.code());
            assertEquals("map", issue.expected());
        }
    }

    @Test
    void mapSizeConstraintsShouldShortCircuitBeforeEntries() {
        MapSchema<String, Integer> schema = Z.map(Z.string(), Z.integer());
        Map<String, Object> one = Map.of("a", "not-an-int");

        ZodIssue exact = issues(schema.size(2), one).getFirst();
        assertEquals(IssueCode.TOO_SMALL, exact.code());
        assertTrue(exact.exact());
        assertEquals("map", exact.origin());
        assertEquals(1, issues(schema.size(2), one).size());
        assertEquals(Map.of("a", 1, "b", 2), schema.size(2).parse(Map.of("a", 1, "b", 2)));

        ZodIssue min = issues(schema.min(2), one).getFirst();
        assertEquals(IssueCode.TOO_SMALL, min.code());
        assertFalse(min.exact());

        ZodIssue max = issues(schema.max(1), Map.of("a", 1, "b", 2)).getFirst();
        assertEquals(IssueCode.TOO_BIG, max.code());
        assertEquals(1, max.maximum());

        assertEquals(IssueCode.TOO_SMALL, issues(schema.nonEmpty(), Map.of()).getFirst().code());
        assertEquals(Map.of("a", 1), schema.min(1).max(2).parse(Map.of("a", 1)));
    }

    @Test
    void mapShouldReportInvalidKeysAndValuePaths() {
        MapSchema<String, Integer> schema = Z.map(Z.string().min(2), Z.integer());
        Map<Object, Object> input = new LinkedHashMap<>();
        input.put("a", 1);
        input.put("good", "bad-value");
        input.put("ok", 5);
        List<ZodIssue> found = issues(schema, input);
        assertEquals(2, found.size());
        ZodIssue keyIssue = found.get(0);
        assertEquals(IssueCode.INVALID_KEY, keyIssue.code());
        assertEquals("map", keyIssue.origin());
        assertEquals("a", keyIssue.key());
        assertFalse(keyIssue.issues().isEmpty());
        assertEquals("good", PathSegment.formatPath(found.get(1).path()));
        assertEquals(IssueCode.INVALID_TYPE, found.get(1).code());
    }

    @Test
    void mapShouldAbortEarlyOnKeyOrValueFailure() {
        MapSchema<String, Integer> schema = Z.map(Z.string().min(2), Z.integer());
        Map<Object, Object> badKeys = new LinkedHashMap<>();
        badKeys.put("a", 1);
        badKeys.put("b", 2);
        assertEquals(2, issues(schema, badKeys).size());
        assertEquals(1, issues(schema, badKeys, ParseOptions.abortEarly(true)).size());

        Map<Object, Object> badValues = new LinkedHashMap<>();
        badValues.put("aa", "x");
        badValues.put("bb", "y");
        assertEquals(2, issues(schema, badValues).size());
        List<ZodIssue> aborted = issues(schema, badValues, ParseOptions.abortEarly(true));
        assertEquals(List.of("aa"), paths(aborted));
    }

    @Test
    void mapShouldRenderNullKeysAsNullPathSegment() {
        MapSchema<String, Integer> schema = Z.map(Z.string().nullable().transform(s -> s), Z.integer());
        Map<String, Object> input = new HashMap<>();
        input.put(null, "bad");
        List<ZodIssue> found = issues(schema, input);
        assertEquals(List.of("null"), paths(found));
    }

    @Test
    void mapAccessorsAndMetaDerivationsShouldWork() {
        Schema<String> keys = Z.string();
        Schema<Integer> values = Z.integer();
        MapSchema<String, Integer> schema = Z.map(keys, values).min(1);
        assertSame(keys, schema.keySchema());
        assertSame(values, schema.valueSchema());
        assertEquals("M", schema.meta(m -> m.title("M")).getMeta().title());
        assertEquals("boom", issues(schema.error("boom"), 1).getFirst().message());
        assertEquals("F", issues(schema.errorFn(i -> "F"), 1).getFirst().message());
        assertThrows(NullPointerException.class, () -> new MapSchema<String, Integer>(null, values));
        assertThrows(NullPointerException.class, () -> new MapSchema<String, Integer>(keys, null));
    }

    // ---------------------------------------------------------------- Tuple

    @Test
    void tupleShouldParsePositionalItems() {
        TupleSchema schema = Z.tuple(Z.string(), Z.integer());
        List<Object> out = schema.parse(List.of("a", 1));
        assertEquals(List.of("a", 1), out);
        assertThrows(UnsupportedOperationException.class, () -> out.add("x"));
        assertEquals(2, schema.items().size());
        assertNull(schema.restSchema());
    }

    @Test
    void tupleShouldRejectNullAndNonLists() {
        TupleSchema schema = Z.tuple(Z.string());
        ZodIssue nul = issues(schema, null).getFirst();
        assertEquals(IssueCode.INVALID_TYPE, nul.code());
        assertEquals("tuple", nul.expected());
        ZodIssue notList = issues(schema, "abc").getFirst();
        assertEquals("array", notList.expected());
        assertEquals("array", issues(schema, Set.of("a")).getFirst().expected());
    }

    @Test
    void tupleWithoutRestShouldEnforceExactLength() {
        TupleSchema schema = Z.tuple(Z.string(), Z.integer());
        ZodIssue small = issues(schema, List.of("a")).getFirst();
        assertEquals(IssueCode.TOO_SMALL, small.code());
        assertTrue(small.exact());
        assertEquals(2, small.minimum());
        ZodIssue big = issues(schema, List.of("a", 1, 2)).getFirst();
        assertEquals(IssueCode.TOO_BIG, big.code());
        assertTrue(big.exact());
        assertEquals(2, big.maximum());
    }

    @Test
    void tupleWithRestShouldValidateTrailingItems() {
        AnySchema restSchema = Z.integer();
        TupleSchema schema = Z.tuple(Z.string()).rest(restSchema);
        assertSame(restSchema, schema.restSchema());
        assertEquals(List.of("a"), schema.parse(List.of("a")));
        assertEquals(List.of("a", 1, 2), schema.parse(List.of("a", 1, 2)));

        ZodIssue small = issues(schema, List.of()).getFirst();
        assertEquals(IssueCode.TOO_SMALL, small.code());
        assertFalse(small.exact());

        assertEquals(List.of("[2]"), paths(issues(schema, List.of("a", 1, "x"))));
        assertThrows(NullPointerException.class, () -> schema.rest(null));
    }

    @Test
    void tupleShouldReportItemIssuesWithIndexPaths() {
        TupleSchema schema = Z.tuple(Z.string(), Z.integer(), Z.bool());
        List<Object> input = new ArrayList<>(List.of(1, "x", "y"));
        assertEquals(List.of("[0]", "[1]", "[2]"), paths(issues(schema, input)));
        assertEquals(List.of("[0]"), paths(issues(schema, input, ParseOptions.abortEarly(true))));
    }

    @Test
    void tupleMetaDerivationsShouldWork() {
        TupleSchema schema = Z.tuple(Z.string()).rest(Z.integer());
        assertEquals("T", schema.meta(m -> m.title("T")).getMeta().title());
        assertEquals("boom", issues(schema.error("boom"), "x").getFirst().message());
        assertEquals("F", issues(schema.errorFn(i -> "F"), "x").getFirst().message());
        assertThrows(NullPointerException.class, () -> new TupleSchema((AnySchema[]) null));
    }
}
