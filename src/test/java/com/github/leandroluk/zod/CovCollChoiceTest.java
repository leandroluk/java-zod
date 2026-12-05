package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.schema.EnumSchema;
import com.github.leandroluk.zod.schema.IntersectionSchema;
import com.github.leandroluk.zod.schema.LazySchema;
import com.github.leandroluk.zod.schema.UnionSchema;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class CovCollChoiceTest {

    enum Color { RED, GREEN, BLUE }

    enum Empty { }

    private static List<ZodIssue> issues(Schema<?> schema, Object input) {
        ParseResult<?> result = schema.safeParse(input);
        assertTrue(result.isFailure());
        return result.error().issues();
    }

    private static List<String> paths(List<ZodIssue> issues) {
        return issues.stream().map(i -> PathSegment.formatPath(i.path())).toList();
    }

    // ----------------------------------------------------------------- Enum

    @Test
    void enumOfStringsShouldValidateDeduplicateAndExposeValues() {
        EnumSchema<String> schema = Z.enumeration("a", "b", "a");
        assertEquals(List.of("a", "b"), schema.values());
        assertEquals(List.of("a", "b"), schema.stringValues());
        assertEquals("a", schema.parse("a"));
        assertEquals("b", EnumSchema.ofStrings(List.of("b")).parse("b"));

        ZodIssue invalid = issues(schema, "z").getFirst();
        assertEquals(IssueCode.INVALID_VALUE, invalid.code());
        assertEquals(List.of("a", "b"), invalid.values());
    }

    @Test
    void enumShouldRejectNonStringInputsAndHandleEnumInputs() {
        EnumSchema<String> schema = Z.enumeration("RED", "GREEN");
        ZodIssue issue = issues(schema, 5).getFirst();
        assertEquals(IssueCode.INVALID_TYPE, issue.code());
        assertEquals("string", issue.expected());
        assertEquals(IssueCode.INVALID_TYPE, issues(schema, null).getFirst().code());
        assertEquals("RED", schema.parse(Color.RED));
        assertEquals(IssueCode.INVALID_VALUE, issues(schema, Color.BLUE).getFirst().code());
    }

    @Test
    void enumOfJavaEnumShouldMapNamesToConstants() {
        EnumSchema<Color> schema = Z.enumeration(Color.class);
        assertEquals(Color.GREEN, schema.parse("GREEN"));
        assertEquals(Color.BLUE, schema.parse(Color.BLUE));
        assertEquals(List.of(Color.RED, Color.GREEN, Color.BLUE), schema.values());
        assertEquals(List.of("RED", "GREEN", "BLUE"), schema.stringValues());
        assertEquals(IssueCode.INVALID_VALUE, issues(schema, "PINK").getFirst().code());
    }

    @Test
    void enumFactoriesShouldRejectInvalidArguments() {
        assertThrows(IllegalArgumentException.class, EnumSchema::ofStrings);
        assertThrows(IllegalArgumentException.class, () -> EnumSchema.ofStrings(List.of()));
        assertThrows(NullPointerException.class, () -> EnumSchema.ofStrings((String[]) null));
        assertThrows(NullPointerException.class, () -> EnumSchema.ofStrings((List<String>) null));
        assertThrows(NullPointerException.class, () -> EnumSchema.ofStrings(Arrays.asList("a", null)));
        assertThrows(IllegalArgumentException.class, () -> EnumSchema.ofEnum(Empty.class));
        assertThrows(NullPointerException.class, () -> EnumSchema.ofEnum(null));
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void enumOfEnumShouldRejectClassesWithoutConstants() {
        Class notAnEnum = String.class;
        assertThrows(IllegalArgumentException.class, () -> EnumSchema.ofEnum(notAnEnum));
    }

    @Test
    void enumExtractAndExcludeShouldNarrowValues() {
        EnumSchema<String> strings = Z.enumeration("a", "b", "c");
        EnumSchema<String> extracted = strings.extract("a", "c", "zzz");
        assertEquals(List.of("a", "c"), extracted.values());
        assertEquals(IssueCode.INVALID_VALUE, issues(extracted, "b").getFirst().code());
        assertEquals(List.of("b"), strings.exclude("a", "c").values());
        assertEquals("b", strings.exclude("a", "c").parse("b"));

        EnumSchema<Color> colors = Z.enumeration(Color.class);
        assertEquals(List.of(Color.RED), colors.extract(Color.RED).values());
        assertEquals(Color.RED, colors.extract(Color.RED).parse("RED"));
        assertEquals(List.of(Color.GREEN, Color.BLUE), colors.exclude(Color.RED).values());
        assertEquals(IssueCode.INVALID_VALUE, issues(colors.exclude(Color.RED), "RED").getFirst().code());

        assertThrows(IllegalArgumentException.class, () -> strings.extract("nope"));
        assertThrows(IllegalArgumentException.class, () -> strings.exclude("a", "b", "c"));
        assertThrows(NullPointerException.class, () -> strings.extract((String[]) null));
        assertThrows(NullPointerException.class, () -> strings.exclude((String[]) null));
    }

    @Test
    void enumMetaDerivationsShouldKeepValues() {
        EnumSchema<String> schema = Z.enumeration("a", "b");
        assertEquals("E", schema.meta(m -> m.title("E")).getMeta().title());
        assertEquals(List.of("a", "b"), schema.meta(m -> m.title("E")).values());
        assertEquals("boom", issues(schema.error("boom"), "x").getFirst().message());
        assertEquals("F", issues(schema.errorFn(i -> "F"), "x").getFirst().message());
        assertEquals("E2", schema.extract("a").meta(m -> m.title("E2")).extract("a").getMeta().title());
    }

    // ---------------------------------------------------------------- Union

    private static ObjectNode cat() {
        return Z.object(b -> b.field("kind", Z.literal("cat")).field("lives", Z.integer()));
    }

    private static ObjectNode dog() {
        return Z.object(b -> b.field("kind", Z.literal("dog")).field("bark", Z.bool()));
    }

    @Test
    void unionShouldReturnFirstMatchingOption() {
        UnionSchema schema = Z.union(Z.string(), Z.integer());
        assertEquals("a", schema.parse("a"));
        assertEquals(3, schema.parse(3));
        assertEquals(UnionSchema.UnionMode.FIRST, schema.mode());
        assertEquals(2, schema.options().size());
        assertNull(schema.discriminator());

        ZodIssue issue = issues(schema, true).getFirst();
        assertEquals(IssueCode.INVALID_UNION, issue.code());
        assertEquals(2, issue.errors().size());
        assertEquals(IssueCode.INVALID_TYPE, issue.errors().getFirst().getFirst().code());
    }

    @Test
    void unionShouldRejectEmptyAndNullOptions() {
        assertThrows(IllegalArgumentException.class, UnionSchema::union);
        assertThrows(IllegalArgumentException.class, UnionSchema::xor);
        assertThrows(IllegalArgumentException.class, () -> UnionSchema.discriminatedUnion("k"));
        assertThrows(NullPointerException.class, () -> UnionSchema.union((AnySchema[]) null));
        assertThrows(NullPointerException.class, () -> UnionSchema.xor((AnySchema[]) null));
        assertThrows(NullPointerException.class, () -> UnionSchema.discriminatedUnion(null, cat()));
        assertThrows(NullPointerException.class, () -> UnionSchema.discriminatedUnion("kind", (ObjectNode[]) null));
        assertThrows(NullPointerException.class, () -> UnionSchema.discriminatedUnion("kind", cat(), null));
    }

    @Test
    void xorShouldRequireExactlyOneMatch() {
        UnionSchema schema = Z.xor(Z.string(), Z.integer());
        assertEquals(UnionSchema.UnionMode.XOR, schema.mode());
        assertEquals("a", schema.parse("a"));
        assertEquals(4, schema.parse(4));

        ZodIssue none = issues(schema, true).getFirst();
        assertEquals(IssueCode.INVALID_UNION, none.code());
        assertEquals(2, none.errors().size());
        assertTrue(none.inclusive());

        UnionSchema overlap = Z.xor(Z.string(), Z.string().min(1));
        ZodIssue many = issues(overlap, "abc").getFirst();
        assertEquals(IssueCode.INVALID_UNION, many.code());
        assertFalse(many.inclusive());
        assertEquals(List.of(0, 1), many.matches());
        assertEquals("Invalid input: more than one option matched", many.message());
    }

    @Test
    void discriminatedUnionShouldRouteByDiscriminator() {
        UnionSchema schema = Z.discriminatedUnion("kind", cat(), dog());
        assertEquals(UnionSchema.UnionMode.DISCRIMINATED, schema.mode());
        assertEquals("kind", schema.discriminator());
        assertEquals(2, schema.options().size());

        Map<String, Object> out = (Map<String, Object>) schema.parse(Map.of("kind", "cat", "lives", 9));
        assertEquals(9, out.get("lives"));

        List<ZodIssue> inner = issues(schema, Map.of("kind", "dog", "bark", "loud"));
        assertEquals(List.of("bark"), paths(inner));
        assertEquals(IssueCode.INVALID_TYPE, inner.getFirst().code());
    }

    @Test
    void discriminatedUnionShouldReportBadInputs() {
        UnionSchema schema = Z.discriminatedUnion("kind", cat(), dog());

        ZodIssue notMap = issues(schema, "x").getFirst();
        assertEquals(IssueCode.INVALID_TYPE, notMap.code());
        assertEquals("object", notMap.expected());

        ZodIssue missing = issues(schema, Map.of("lives", 1)).getFirst();
        assertEquals(IssueCode.INVALID_UNION, missing.code());
        assertEquals("kind", PathSegment.formatPath(missing.path()));
        assertEquals("kind", missing.discriminator());
        assertEquals(List.<Object>of("cat", "dog"), missing.options());
        assertEquals("No matching discriminator", missing.note());

        ZodIssue unknown = issues(schema, Map.of("kind", "bird")).getFirst();
        assertEquals(IssueCode.INVALID_UNION, unknown.code());
        assertEquals("bird", unknown.input());
        assertEquals("kind", PathSegment.formatPath(unknown.path()));

        Map<String, Object> nullDisc = new HashMap<>();
        nullDisc.put("kind", null);
        assertEquals(IssueCode.INVALID_UNION, issues(schema, nullDisc).getFirst().code());
    }

    @Test
    void discriminatedUnionShouldSupportEnumAndMultiValueLiteralDiscriminators() {
        ObjectNode warm = Z.object(b -> b.field("t", Z.enumeration("red", "orange")));
        ObjectNode cold = Z.object(b -> b.field("t", Z.literal("blue", "cyan")));
        UnionSchema schema = Z.discriminatedUnion("t", warm, cold);
        assertEquals(List.of("red", "orange", "blue", "cyan"),
                issues(schema, Map.of("t", "x")).getFirst().options());
        assertEquals("cyan", ((Map<?, ?>) schema.parse(Map.of("t", "cyan"))).get("t"));
        assertEquals("orange", ((Map<?, ?>) schema.parse(Map.of("t", "orange"))).get("t"));
    }

    @Test
    void discriminatedUnionShouldRejectInvalidDefinitions() {
        ObjectNode noField = Z.object(b -> b.field("other", Z.string()));
        assertThrows(IllegalArgumentException.class, () -> Z.discriminatedUnion("kind", noField));

        ObjectNode dup = Z.object(b -> b.field("kind", Z.literal("cat")));
        assertThrows(IllegalArgumentException.class, () -> Z.discriminatedUnion("kind", cat(), dup));

        ObjectNode notLiteral = Z.object(b -> b.field("kind", Z.string()));
        assertThrows(IllegalArgumentException.class, () -> Z.discriminatedUnion("kind", notLiteral));

        ObjectNode emptyLiteral = Z.object(b -> b.field("kind", Z.literal()));
        assertThrows(IllegalArgumentException.class, () -> Z.discriminatedUnion("kind", emptyLiteral));
    }

    @Test
    void unionMetaDerivationsShouldKeepModeAndOptions() {
        UnionSchema schema = Z.discriminatedUnion("kind", cat(), dog());
        UnionSchema described = schema.meta(m -> m.title("Pet"));
        assertEquals("Pet", described.getMeta().title());
        assertEquals(UnionSchema.UnionMode.DISCRIMINATED, described.mode());
        assertEquals("boom", issues(schema.error("boom"), "x").getFirst().message());
        assertEquals("F", issues(schema.errorFn(i -> "F"), "x").getFirst().message());
        assertEquals("x", Z.union(Z.string()).error("e").parse("x"));
    }

    /** Schema whose node records an issue yet still returns a value (non-fatal diagnostics). */
    private static final class LenientSchema extends BaseSchema<Object> {
        LenientSchema() {
            super(new Node() {
                @Override
                public Object parse(ParseContext ctx, Object input) {
                    ctx.addIssue(ZodIssue.builder(IssueCode.CUSTOM).message("soft"));
                    return "lenient";
                }

                @Override
                public NodeKind kind() {
                    return NodeKind.UNION;
                }
            }, Meta.EMPTY);
        }

        @Override
        public Schema<Object> meta(java.util.function.Consumer<MetaBuilder> configure) {
            return this;
        }
    }

    @Test
    void unionShouldTreatBranchesRecordingIssuesAsFailures() {
        UnionSchema first = Z.union(new LenientSchema(), Z.string());
        assertEquals("ok", first.parse("ok"));

        UnionSchema xor = Z.xor(new LenientSchema(), Z.string());
        assertEquals("ok", xor.parse("ok"));
        assertEquals(IssueCode.INVALID_UNION, issues(Z.union(new LenientSchema()), "x").getFirst().code());
    }

    @Test
    void unionNodesShouldReportTheirKind() {
        assertEquals(NodeKind.UNION, InternalSchemaAccess.nodeOf(Z.union(Z.string())).kind());
        assertEquals(NodeKind.UNION, InternalSchemaAccess.nodeOf(Z.xor(Z.string())).kind());
        assertEquals(NodeKind.DISCRIMINATED_UNION,
                InternalSchemaAccess.nodeOf(Z.discriminatedUnion("kind", cat())).kind());
    }

    // --------------------------------------------------------- Intersection

    private static Schema<Object> asObject(AnySchema s) {
        @SuppressWarnings("unchecked")
        Schema<Object> cast = (Schema<Object>) s;
        return cast;
    }

    @Test
    @SuppressWarnings("unchecked")
    void intersectionShouldMergeObjectsRecursively() {
        var left = Z.object(b -> b
                .field("a", Z.string())
                .field("nested", Z.object(n -> n.field("x", Z.integer()))));
        var right = Z.object(b -> b
                .field("b", Z.integer())
                .field("nested", Z.object(n -> n.field("y", Z.integer()))));
        IntersectionSchema schema = Z.intersection(left, right);
        assertSame(left, schema.left());
        assertSame(right, schema.right());

        Map<String, Object> out = (Map<String, Object>) schema.parse(
                Map.of("a", "A", "b", 2, "nested", Map.of("x", 1, "y", 2)));
        assertEquals("A", out.get("a"));
        assertEquals(2, out.get("b"));
        assertEquals(Map.of("x", 1, "y", 2), out.get("nested"));
        assertThrows(UnsupportedOperationException.class, () -> out.put("z", 1));
    }

    @Test
    void intersectionShouldReturnEqualScalarsAndNulls() {
        assertEquals("a", Z.intersection(Z.string(), Z.string().min(1)).parse("a"));
        assertNull(Z.intersection(Z.string().nullable(), Z.integer().nullable()).parse(null));
    }

    @Test
    void intersectionShouldMergeEqualLengthArrays() {
        IntersectionSchema schema = Z.intersection(Z.array(Z.integer()), Z.array(Z.integer().min(0)));
        assertEquals(List.of(1, 2), schema.parse(List.of(1, 2)));
    }

    @Test
    void intersectionShouldFailWhenEitherSideFails() {
        IntersectionSchema schema = Z.intersection(Z.string(), Z.string().min(3));
        assertEquals(IssueCode.TOO_SMALL, issues(schema, "ab").getFirst().code());
        assertEquals(IssueCode.INVALID_TYPE, issues(schema, 5).getFirst().code());
        assertEquals(1, issues(Z.intersection(Z.integer(), Z.string()), "s").size());
    }

    @Test
    void intersectionShouldThrowOnConflictingScalars() {
        IntersectionSchema schema = Z.intersection(Z.string(), Z.string().transform(String::toUpperCase));
        ZodIntersectionException ex = assertThrows(ZodIntersectionException.class, () -> schema.parse("a"));
        assertEquals("Unmergeable intersection at path \"\": conflicting values (a != A)", ex.getMessage());
    }

    @Test
    void intersectionShouldReportNestedPathsInConflicts() {
        var left = Z.object(b -> b.field("a", Z.object(n -> n.field("b", Z.string()))));
        var right = Z.object(b -> b.field("a", Z.object(n -> n.field("b", Z.string().transform(String::toUpperCase)))));
        ZodIntersectionException ex = assertThrows(ZodIntersectionException.class,
                () -> Z.intersection(left, right).parse(Map.of("a", Map.of("b", "x"))));
        assertEquals("Unmergeable intersection at path \"a.b\": conflicting values (x != X)", ex.getMessage());
    }

    @Test
    void intersectionShouldThrowOnNullVersusNonNull() {
        Schema<Object> nullifier = Z.string().<Object>transform(s -> null);
        IntersectionSchema schema = Z.intersection(Z.string(), nullifier);
        ZodIntersectionException ex = assertThrows(ZodIntersectionException.class, () -> schema.parse("a"));
        assertEquals("Unmergeable intersection at path \"\": null vs non-nil", ex.getMessage());

        IntersectionSchema reversed = Z.intersection(nullifier, Z.string());
        assertThrows(ZodIntersectionException.class, () -> reversed.parse("a"));
    }

    @Test
    void intersectionShouldThrowOnArrayLengthMismatchAndReportIndexPaths() {
        Schema<List<Integer>> dropLast = Z.array(Z.integer()).transform(l -> l.subList(0, l.size() - 1));
        ZodIntersectionException lengths = assertThrows(ZodIntersectionException.class,
                () -> Z.intersection(Z.array(Z.integer()), dropLast).parse(List.of(1, 2)));
        assertEquals("Unmergeable intersection at path \"\": array lengths differ (2 != 1)", lengths.getMessage());

        Schema<List<Integer>> bump = Z.array(Z.integer()).transform(l -> {
            List<Integer> out = new ArrayList<>(l);
            out.set(1, out.get(1) + 1);
            return out;
        });
        ZodIntersectionException conflict = assertThrows(ZodIntersectionException.class,
                () -> Z.intersection(Z.array(Z.integer()), bump).parse(List.of(1, 2)));
        assertEquals("Unmergeable intersection at path \"[1]\": conflicting values (2 != 3)", conflict.getMessage());
    }

    @Test
    void intersectionShouldConflictWhenOnlyOneSideIsAContainer() {
        Schema<Object> asText = Z.array(Z.integer()).transform(l -> (Object) l.toString());
        ZodIntersectionException listVsText = assertThrows(ZodIntersectionException.class,
                () -> Z.intersection(Z.array(Z.integer()), asText).parse(List.of(1)));
        assertEquals("Unmergeable intersection at path \"\": conflicting values ([1] != [1])",
                listVsText.getMessage());
        assertThrows(ZodIntersectionException.class,
                () -> Z.intersection(asText, Z.array(Z.integer())).parse(List.of(1)));

        Schema<Object> mapAsText = Z.map(Z.string(), Z.integer()).transform(m -> (Object) m.toString());
        assertThrows(ZodIntersectionException.class,
                () -> Z.intersection(Z.map(Z.string(), Z.integer()), mapAsText).parse(Map.of("a", 1)));
        assertThrows(ZodIntersectionException.class,
                () -> Z.intersection(mapAsText, Z.map(Z.string(), Z.integer())).parse(Map.of("a", 1)));
    }

    @Test
    void intersectionShouldMergeMapsWithNonStringKeysAndNullKeys() {
        Map<Object, Object> a = new LinkedHashMap<>();
        a.put(1, "x");
        a.put(null, "n");
        Schema<Map<Object, String>> keyed = Z.map(Z.integer().nullable().transform(i -> (Object) i), Z.string());
        Object merged = Z.intersection(keyed, keyed).parse(a);
        assertEquals(Map.of("1", "x", "null", "n"), merged);
    }

    @Test
    void intersectionMetaDerivationsShouldKeepSides() {
        IntersectionSchema schema = Z.intersection(Z.string(), Z.string());
        assertEquals("I", schema.meta(m -> m.title("I")).getMeta().title());
        assertEquals("a", schema.meta(m -> m.title("I")).parse("a"));
        assertEquals("boom", issues(schema.error("boom"), 1).getFirst().message());
        assertEquals("F", issues(schema.errorFn(i -> "F"), 1).getFirst().message());
        assertThrows(NullPointerException.class, () -> new IntersectionSchema(null, Z.string()));
        assertThrows(NullPointerException.class, () -> new IntersectionSchema(Z.string(), null));
    }

    // ----------------------------------------------------------------- Lazy

    @Test
    void lazyShouldSupportRecursiveSchemasAndMemoizeSupplier() {
        AtomicInteger calls = new AtomicInteger();
        LazySchema<Object>[] holder = new LazySchema[1];
        holder[0] = Z.lazy(() -> {
            calls.incrementAndGet();
            return asObject(Z.object(b -> b
                    .field("name", Z.string())
                    .field("children", Z.array(holder[0]).optional())));
        });
        LazySchema<Object> schema = holder[0];

        Map<String, Object> input = Map.of("name", "root", "children",
                List.of(Map.of("name", "leaf"), Map.of("name", "mid", "children", List.of(Map.of("name", "deep")))));
        assertNotNull(schema.parse(input));
        assertNotNull(schema.parse(input));
        assertEquals(1, calls.get());
        assertSame(schema.resolve(), schema.resolve());

        List<ZodIssue> bad = issues(schema, Map.of("name", "root", "children", List.of(Map.of("name", 1))));
        assertEquals(List.of("children[0].name"), paths(bad));
    }

    @Test
    void lazyShouldFallBackToResolvedMetaUnlessOwnMetaIsSet() {
        Schema<String> target = Z.string().meta(m -> m.title("Target"));
        LazySchema<String> lazy = Z.lazy(() -> target);
        assertEquals("Target", lazy.getMeta().title());

        LazySchema<String> own = lazy.meta(m -> m.title("Own"));
        assertEquals("Own", own.getMeta().title());
        assertSame(lazy.cycleIdentity(), own.cycleIdentity());
        assertSame(target, own.resolve());
        assertEquals("abc", own.parse("abc"));
    }

    @Test
    void lazyErrorOverridesShouldApply() {
        LazySchema<String> lazy = Z.lazy(Z::string);
        assertEquals("boom", issues(lazy.error("boom"), 5).getFirst().message());
        assertEquals("F", issues(lazy.errorFn(i -> "F"), 5).getFirst().message());
    }

    @Test
    void lazyShouldRejectNullSupplierAndNullResult() {
        assertThrows(NullPointerException.class, () -> new LazySchema<String>(null));
        Supplier<Schema<String>> nullSupplier = () -> null;
        LazySchema<String> lazy = Z.lazy(nullSupplier);
        NullPointerException ex = assertThrows(NullPointerException.class, lazy::resolve);
        assertEquals("Z.lazy supplier returned null", ex.getMessage());
        assertThrows(NullPointerException.class, () -> lazy.parse("x"));
    }

    @Test
    void lazyShouldResolveOnceWhenRacingThreadsWaitOnTheLock() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger calls = new AtomicInteger();
        LazySchema<String> lazy = Z.lazy(() -> {
            calls.incrementAndGet();
            entered.countDown();
            try {
                release.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return Z.string();
        });

        Thread first = new Thread(lazy::resolve);
        first.start();
        assertTrue(entered.await(10, TimeUnit.SECONDS));
        Thread second = new Thread(lazy::resolve);
        second.start();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (second.getState() != Thread.State.BLOCKED && System.nanoTime() < deadline) {
            Thread.onSpinWait();
        }
        assertEquals(Thread.State.BLOCKED, second.getState());
        release.countDown();
        first.join(10_000);
        second.join(10_000);
        assertEquals(1, calls.get());
        assertEquals("ok", lazy.parse("ok"));
    }
}
