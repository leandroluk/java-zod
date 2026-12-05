package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.schema.StructSchema;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Coverage-oriented behavioural tests for the record backend of {@link StructSchema}. */
class CovStructRecordTest {

    record Basic(String name, int age) {}

    record Empty() {}

    record Flags(boolean z, byte b, short s, int i, long l, float f, double d, char c) {}

    record Wrappers(String x, Optional<String> o, Option<Integer> op, Nullable<String> nl) {}

    record Guard(String v) {
        Guard {
            if ("boom".equals(v)) {
                throw new IllegalArgumentException("boom");
            }
        }
    }

    record Wide(String a, Optional<String> b, Option<Integer> c, Nullable<String> d, String e, String f) {}

    record Defaults(String a, String b, String c) {}

    record BadPrefault(String d) {}

    record Prim(int n) {}

    private static StructSchema<Basic> basic() {
        return Z.struct(Basic.class, s -> {
            s.field(Basic::name, Z.string().min(2));
            s.field(Basic::age, Z.int32().gte(0));
        });
    }

    private static String path(ZodIssue issue) {
        return PathSegment.formatPath(issue.path());
    }

    private static ZodException failure(ParseResult<?> r) {
        return ((ParseResult.Failure<?>) r).error();
    }

    // ---- builder / construction ----

    @Test
    void builderOverloadsShouldBindPlainAndRenamedKeys() {
        var plain = Z.struct(Wide.class, s -> {
            s.field(Wide::a, Z.string());
            s.fieldOptional(Wide::b, Z.string());
            s.fieldOption(Wide::c, Z.int32());
            s.fieldNullable(Wide::d, Z.string().nullable());
            s.field("e", Z.string());
            s.field("f_key", "f", Z.string());
        });
        Map<String, Object> in = new HashMap<>();
        in.put("a", "A");
        in.put("b", "B");
        in.put("c", 3);
        in.put("d", null);
        in.put("e", "E");
        in.put("f_key", "F");
        Wide w = plain.parse(in);
        assertEquals(new Wide("A", Optional.of("B"), Option.some(3), Nullable.ofNull(), "E", "F"), w);
        assertEquals(List.of("a", "b", "c", "d", "e", "f_key"), plain.fieldNames());

        var keyed = Z.struct(Wide.class, s -> {
            s.field("A", Wide::a, Z.string());
            s.fieldOptional("B", Wide::b, Z.string().optional());
            s.fieldOption("C", Wide::c, Z.int32().optional());
            s.fieldNullable("D", Wide::d, Z.string().optional());
        });
        Wide k = keyed.parse(Map.of("A", "x", "B", "y", "C", 9, "D", "z"));
        assertEquals(new Wide("x", Optional.of("y"), Option.some(9), Nullable.of("z"), null, null), k);
        Wide absent = keyed.parse(Map.of("A", "x"));
        assertEquals(Optional.empty(), absent.b());
        assertEquals(Option.none(), absent.c());
        assertEquals(Nullable.ofNull(), absent.d());
    }

    @Test
    void absentWrapperFieldsShouldUseEmptyWrappers() {
        var schema = Z.struct(Wide.class, s -> {
            s.fieldOptional(Wide::b, Z.string().optional());
            s.fieldOption(Wide::c, Z.int32().optional());
            s.fieldNullable(Wide::d, Z.string().optional());
        });
        Wide w = schema.parse(Map.of());
        assertEquals(Optional.empty(), w.b());
        assertEquals(Option.none(), w.c());
        assertEquals(Nullable.ofNull(), w.d());
        assertNull(w.a());
    }

    @Test
    void registrationShouldFailFast() {
        IllegalArgumentException unknown = assertThrows(IllegalArgumentException.class,
                () -> Z.struct(Basic.class, s -> s.field("nope", Z.string())));
        assertTrue(unknown.getMessage().contains("No record component named \"nope\""));

        IllegalArgumentException dupKey = assertThrows(IllegalArgumentException.class,
                () -> Z.struct(Basic.class, s -> s.field("name", Z.string()).field("name", "age", Z.int32())));
        assertTrue(dupKey.getMessage().contains("Duplicate JSON key"));

        IllegalArgumentException dupComp = assertThrows(IllegalArgumentException.class,
                () -> Z.struct(Basic.class, s -> s.field("name", Z.string()).field("alias", "name", Z.string())));
        assertTrue(dupComp.getMessage().contains("registered more than once"));

        assertThrows(NullPointerException.class,
                () -> Z.struct(Basic.class, s -> s.field(null, "name", Z.string())));
        assertThrows(NullPointerException.class,
                () -> Z.struct(Basic.class, s -> s.field("name", (String) null, Z.string())));
        assertThrows(NullPointerException.class,
                () -> Z.struct(Basic.class, s -> s.field("name", (AnySchema) null)));
        assertThrows(NullPointerException.class, () -> Z.struct((Class<Basic>) null, s -> {}));
        assertThrows(NullPointerException.class, () -> Z.struct(Basic.class, null));
    }

    @Test
    void primitiveComponentsRejectOptionalNullableAndNullishSchemas() {
        for (AnySchema bad : List.of(Z.int32().optional(), Z.int32().nullable(), Z.int32().nullish())) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                    () -> Z.struct(Prim.class, s -> s.field("n", bad)));
            assertTrue(e.getMessage().contains("cannot be optional/nullable"));
        }
        // a defaulted primitive is fine
        var ok = Z.struct(Prim.class, s -> s.field(Prim::n, Z.int32().defaultValue(7)));
        assertEquals(7, ok.parse(Map.of()).n());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void nonRecordClassShouldBeRejected() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> StructSchema.forRecord((Class) String.class, b -> {}));
        assertTrue(e.getMessage().contains("is not a Java record"));
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void inaccessibleCanonicalConstructorShouldFailToBind() throws Exception {
        // Needs a non-public record in a closed JDK module; skipped if this JDK does not ship one.
        Class<?> hidden;
        try {
            hidden = Class.forName("java.security.SecureClassLoader$CodeSourceKey");
        } catch (ClassNotFoundException e) {
            hidden = null;
        }
        org.junit.jupiter.api.Assumptions.assumeTrue(hidden != null && hidden.isRecord());
        final Class<?> target = hidden;
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> StructSchema.forRecord((Class) target, b -> {}));
        assertTrue(e.getMessage().contains("Failed to bind canonical constructor"));
    }

    @Test
    void unregisteredComponentsShouldReceiveTypeDefaults() {
        var flags = Z.struct(Flags.class, s -> {});
        assertEquals(new Flags(false, (byte) 0, (short) 0, 0, 0L, 0.0f, 0.0d, '\0'), flags.parse(Map.of()));

        var wrappers = Z.struct(Wrappers.class, s -> {});
        assertEquals(new Wrappers(null, Optional.empty(), Option.none(), Nullable.ofNull()), wrappers.parse(Map.of()));

        var empty = Z.struct(Empty.class, s -> {});
        assertEquals(new Empty(), empty.parse(Map.of()));
        assertEquals(new Empty(), empty.parseJson("{}"));
        assertEquals(new Empty(), empty.parseJson("{\"x\":1}"));
    }

    @Test
    void constructorFailureShouldBeWrapped() {
        var schema = Z.struct(Guard.class, s -> s.field(Guard::v, Z.string()));
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> schema.parse(Map.of("v", "boom")));
        assertTrue(e.getMessage().contains("Failed to instantiate record"));
        assertEquals("boom", e.getCause().getMessage());
        assertEquals("ok", schema.parse(Map.of("v", "ok")).v());
    }

    // ---- parse(Object) ----

    @Test
    void parseShouldRejectNonObjects() {
        ZodException e = assertThrows(ZodException.class, () -> basic().parse("nope"));
        ZodIssue issue = e.issues().getFirst();
        assertEquals(IssueCode.INVALID_TYPE, issue.code());
        assertEquals("object", issue.expected());
        assertEquals("nope", issue.input());
    }

    @Test
    void parseShouldReportMissingAndInvalidFieldsWithPaths() {
        ZodException missing = failure(basic().safeParse(Map.of("age", 3)));
        assertEquals(1, missing.issues().size());
        assertEquals("name", path(missing.issues().getFirst()));
        assertEquals("required", missing.issues().getFirst().expected());

        ZodException both = failure(basic().safeParse(Map.of()));
        assertEquals(2, both.issues().size());

        Map<String, Object> bad = new HashMap<>();
        bad.put("name", "x");
        bad.put("age", -1);
        ZodException invalid = failure(basic().safeParse(bad));
        assertEquals(2, invalid.issues().size());
        assertEquals("name", path(invalid.issues().get(0)));
        assertEquals("age", path(invalid.issues().get(1)));
    }

    @Test
    void abortEarlyShouldStopAtFirstFailure() {
        ParseOptions abort = ParseOptions.abortEarly(true);
        ZodException missing = failure(basic().safeParse(Map.of(), abort));
        assertEquals(1, missing.issues().size());

        Map<String, Object> bad = new HashMap<>();
        bad.put("name", "x");
        bad.put("age", -1);
        ZodException invalid = failure(basic().safeParse(bad, abort));
        assertEquals(1, invalid.issues().size());
        assertEquals("name", path(invalid.issues().getFirst()));

        ZodException strictAbort = failure(basic().strict().safeParse(Map.of("name", "x", "extra", 1), abort));
        assertEquals(1, strictAbort.issues().size());
        assertEquals("name", path(strictAbort.issues().getFirst()));
    }

    @Test
    void strictShouldListSortedUnrecognizedKeysAlongsideFieldIssues() {
        var strict = basic().strict();
        assertEquals(UnknownKeysMode.STRICT, strict.unknownKeysMode());
        ZodException e = failure(strict.safeParse(Map.of("name", "ok", "age", 1, "zeta", 1, "alpha", 2)));
        assertEquals(IssueCode.UNRECOGNIZED_KEYS, e.issues().getFirst().code());
        assertEquals(List.of("alpha", "zeta"), e.issues().getFirst().keys());

        ZodException combined = failure(strict.safeParse(Map.of("name", "o", "age", 1, "extra", 1)));
        assertEquals(2, combined.issues().size());
        assertEquals(IssueCode.UNRECOGNIZED_KEYS, combined.issues().get(1).code());

        Map<Object, Object> nullKey = new HashMap<>();
        nullKey.put("name", "ok");
        nullKey.put("age", 1);
        nullKey.put(null, 1);
        assertEquals(List.of("null"), failure(strict.safeParse(nullKey)).issues().getFirst().keys());

        assertEquals(new Basic("ok", 1), strict.parse(Map.of("name", "ok", "age", 1)));
        assertEquals(UnknownKeysMode.STRIP, strict.strip().unknownKeysMode());
        assertEquals(new Basic("ok", 1), strict.strip().parse(Map.of("name", "ok", "age", 1, "x", 2)));
    }

    @Test
    void defaultsPrefaultAndCatchShouldFillAbsentFields() {
        var schema = Z.struct(Defaults.class, s -> {
            s.field(Defaults::a, Z.string().defaultValue("A"));
            s.field(Defaults::b, Z.string().min(1).prefault("B"));
            s.field(Defaults::c, Z.string().catchValue("C"));
        });
        assertEquals(new Defaults("A", "B", "C"), schema.parse(Map.of()));
        assertEquals(new Defaults("A", "B", "C"), schema.parseJson("{}"));
        assertEquals(new Defaults("1", "2", "C"), schema.parse(Map.of("a", "1", "b", "2", "c", 5)));
    }

    @Test
    void failingAbsentHandlerShouldReportInnerIssueOnly() {
        var schema = Z.struct(BadPrefault.class, s -> s.field(BadPrefault::d, Z.string().min(3).prefault("x")));
        ZodException e = failure(schema.safeParse(Map.of()));
        assertEquals(1, e.issues().size());
        assertEquals(IssueCode.TOO_SMALL, e.issues().getFirst().code());
        assertEquals("d", path(e.issues().getFirst()));

        ZodException json = failure(schema.safeParseJson("{}"));
        assertEquals(IssueCode.TOO_SMALL, json.issues().getFirst().code());

        var two = Z.struct(Wide.class, s -> {
            s.field(Wide::a, Z.string().min(3).prefault("x"));
            s.field(Wide::e, Z.string().min(3).prefault("y"));
        });
        assertEquals(2, failure(two.safeParse(Map.of())).issues().size());
        assertEquals(1, failure(two.safeParse(Map.of(), ParseOptions.abortEarly(true))).issues().size());
        assertEquals(2, failure(two.safeParseJson("{}")).issues().size());
        assertEquals(1, failure(two.safeParseJson("{}", ParseOptions.abortEarly(true))).issues().size());
    }

    @Test
    void optionalAndNullishAbsentFieldsShouldBeSkipped() {
        var schema = Z.struct(Wide.class, s -> {
            s.field(Wide::a, Z.string().optional());
            s.field(Wide::e, Z.string().nullish());
        });
        Wide w = schema.parse(Map.of());
        assertNull(w.a());
        assertNull(w.e());
        assertNull(schema.parseJson("{}").a());
    }

    // ---- pick / omit / keyof / introspection ----

    @Test
    void pickOmitKeyofAndIntrospectionShouldWork() {
        var schema = basic();
        assertEquals(List.of("name", "age"), schema.fieldNames());
        assertTrue(schema.fieldSchema("name") != null);
        assertNull(schema.fieldSchema("missing"));
        assertNull(schema.catchallSchema());
        assertEquals(List.of("name", "age"), schema.keyof().values());

        var picked = schema.pick("age");
        assertEquals(List.of("age"), picked.fieldNames());
        assertEquals(new Basic(null, 4), picked.parse(Map.of("age", 4)));

        var omitted = schema.omit("age");
        assertEquals(List.of("name"), omitted.fieldNames());
        assertEquals(new Basic("zz", 0), omitted.parse(Map.of("name", "zz")));

        assertEquals(List.of("name", "age"), schema.omit().fieldNames());

        assertThrows(IllegalArgumentException.class, () -> schema.pick("nope"));
        assertThrows(IllegalArgumentException.class, () -> schema.omit("nope"));
        assertThrows(NullPointerException.class, () -> schema.pick((String[]) null));
        assertThrows(NullPointerException.class, () -> schema.omit((String[]) null));
    }

    // ---- JSON streaming ----

    @Test
    void jsonStreamShouldParseStringAndBytesAndSkipUnknown() {
        String json = "{\"extra\":{\"deep\":[1,2,{\"x\":null}]},\"name\":\"ana\",\"age\":30,\"tail\":\"t\"}";
        assertEquals(new Basic("ana", 30), basic().parseJson(json));
        assertEquals(new Basic("ana", 30), basic().parseJson(json.getBytes(StandardCharsets.UTF_8)));
        assertEquals(new Basic("ana", 30),
                basic().safeParseJson(json.getBytes(StandardCharsets.UTF_8), ParseOptions.defaults()) instanceof ParseResult.Success<Basic> s
                        ? s.value() : null);
        assertThrows(NullPointerException.class, () -> basic().safeParseJson((byte[]) null, ParseOptions.defaults()));
    }

    @Test
    void jsonStreamShouldRejectNonObjectRoots() {
        for (String json : List.of("[1,2]", "5", "null", "\"s\"")) {
            ZodException e = failure(basic().safeParseJson(json));
            assertEquals(IssueCode.INVALID_TYPE, e.issues().getFirst().code());
            assertEquals("object", e.issues().getFirst().expected());
        }
    }

    @Test
    void jsonStreamShouldHandleStrictUnknownKeysSorted() {
        String json = "{\"zeta\":1,\"alpha\":[1,2],\"name\":\"ana\",\"age\":1}";
        ZodException e = failure(basic().strict().safeParseJson(json));
        assertEquals(1, e.issues().size());
        assertEquals(IssueCode.UNRECOGNIZED_KEYS, e.issues().getFirst().code());
        assertEquals(List.of("alpha", "zeta"), e.issues().getFirst().keys());
        assertEquals(new Basic("ana", 1), basic().strict().parseJson("{\"name\":\"ana\",\"age\":1}"));
        assertEquals(new Basic("ana", 1), basic().strict().strip().parseJson(json));
    }

    @Test
    void jsonStreamShouldAccumulateOrAbortOnFieldFailures() {
        String json = "{\"name\":1,\"age\":\"x\"}";
        assertEquals(2, failure(basic().safeParseJson(json)).issues().size());
        assertEquals(1, failure(basic().safeParseJson(json, ParseOptions.abortEarly(true))).issues().size());

        String withTail = "{\"name\":1,\"age\":\"x\",\"more\":{\"a\":1}}";
        assertEquals(1, failure(basic().strict().safeParseJson(withTail, ParseOptions.abortEarly(true))).issues().size());
        // non-abort: field issues + strict unrecognized keys
        ZodException all = failure(basic().strict().safeParseJson(withTail));
        assertEquals(3, all.issues().size());
        assertEquals(IssueCode.UNRECOGNIZED_KEYS, all.issues().get(2).code());
    }

    @Test
    void jsonStreamShouldReportAbsentFieldsAndHonourAbort() {
        assertEquals(2, failure(basic().safeParseJson("{}")).issues().size());
        assertEquals(1, failure(basic().safeParseJson("{}", ParseOptions.abortEarly(true))).issues().size());
        ZodException partial = failure(basic().safeParseJson("{\"age\":1}"));
        assertEquals("name", path(partial.issues().getFirst()));
    }

    @Test
    void jsonStreamShouldHonourCancellation() {
        assertThrows(ZodCancelledException.class,
                () -> basic().safeParseJson("{\"name\":\"ana\",\"age\":1}", ParseOptions.defaults().withCancelled(() -> true)));

        AtomicInteger calls = new AtomicInteger();
        ParseOptions flip = ParseOptions.defaults().withCancelled(() -> calls.incrementAndGet() > 1);
        assertThrows(ZodCancelledException.class,
                () -> basic().safeParseJson("{\"name\":\"ana\",\"age\":1}", flip));

        ParseOptions never = ParseOptions.defaults().withCancelled(() -> false);
        assertEquals(new Basic("ana", 1), basic().parseJson("{\"name\":\"ana\",\"age\":1}", never));

        AtomicInteger absentCalls = new AtomicInteger();
        // entry check + one check per absent field before the failing one
        ParseOptions late = ParseOptions.defaults().withCancelled(() -> absentCalls.incrementAndGet() > 2);
        assertThrows(ZodCancelledException.class, () -> basic().safeParseJson("{\"zzz\":1}", late));

        AtomicInteger mapCalls = new AtomicInteger();
        ParseOptions mapFlip = ParseOptions.defaults().withCancelled(() -> mapCalls.incrementAndGet() > 1);
        assertThrows(ZodCancelledException.class, () -> basic().safeParse(Map.of("name", "ana", "age", 1), mapFlip));
    }

    // ---- meta / error overrides ----

    @Test
    void errorOverridesAndMetaShouldApplyToStructFailures() {
        ZodException e = failure(basic().error("custom msg").safeParseJson("5"));
        assertEquals("custom msg", e.issues().getFirst().message());

        ZodException f = failure(basic().errorFn(i -> "fn:" + i.code()).safeParseJson("5"));
        assertEquals("fn:" + IssueCode.INVALID_TYPE, f.issues().getFirst().message());

        ZodException g = failure(basic().error("custom msg").safeParse("5"));
        assertEquals("custom msg", g.issues().getFirst().message());

        var withMeta = basic().meta(m -> m.title("Basic"));
        assertEquals("Basic", withMeta.getMeta().title());
        assertEquals(new Basic("ana", 1), withMeta.parseJson("{\"name\":\"ana\",\"age\":1}"));
        assertSame(UnknownKeysMode.STRIP, withMeta.unknownKeysMode());
    }

    // ---- restricted POJO-only APIs ----

    @Test
    void pojoOnlyApisShouldRejectRecordSchemas() {
        var schema = basic();
        assertThrows(UnsupportedOperationException.class, () -> schema.parseTo(Map.of(), new Basic("a", 1)));
        assertThrows(UnsupportedOperationException.class, () -> schema.parseJsonTo("{}", new Basic("a", 1)));
        assertThrows(UnsupportedOperationException.class,
                () -> schema.safeParseJsonTo("{}".getBytes(StandardCharsets.UTF_8), new Basic("a", 1)));
        assertFalse(schema.fieldNames().isEmpty());
    }
}
