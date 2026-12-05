package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.schema.StructSchema;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Coverage-oriented behavioural tests for the POJO backend of {@link StructSchema}. */
class CovStructPojoTest {

    static final class Person {
        String name;
        Integer age;
        String role;

        void name(String v) {
            name = v;
        }

        void age(Integer v) {
            age = v;
        }

        void role(String v) {
            role = v;
        }
    }

    private static StructSchema<Person> person() {
        return Z.struct(Person::new, s -> {
            s.field("name", Z.string().min(2), Person::name);
            s.field("age", Z.int32().gte(0), Person::age);
        });
    }

    private static String path(ZodIssue issue) {
        return PathSegment.formatPath(issue.path());
    }

    private static ZodException failure(ParseResult<?> r) {
        return ((ParseResult.Failure<?>) r).error();
    }

    private static final String OK = "{\"name\":\"ana\",\"age\":3}";

    @Test
    void builderShouldRejectNullsAndDuplicates() {
        assertThrows(NullPointerException.class, () -> Z.struct((java.util.function.Supplier<Person>) null, s -> {}));
        assertThrows(NullPointerException.class, () -> Z.struct(Person::new, null));
        assertThrows(NullPointerException.class,
                () -> Z.struct(Person::new, s -> s.field(null, Z.string(), Person::name)));
        assertThrows(NullPointerException.class,
                () -> Z.struct(Person::new, s -> s.field("name", (Schema<String>) null, Person::name)));
        assertThrows(NullPointerException.class,
                () -> Z.struct(Person::new, s -> s.field("name", Z.string(), null)));
        IllegalArgumentException dup = assertThrows(IllegalArgumentException.class,
                () -> Z.struct(Person::new, s -> s.field("name", Z.string(), Person::name)
                        .field("name", Z.string(), Person::role)));
        assertTrue(dup.getMessage().contains("Duplicate JSON key"));
    }

    @Test
    void parseShouldPopulateFreshInstancesAndRejectBadInput() {
        Person p = person().parse(Map.of("name", "ana", "age", 3, "ignored", true));
        assertEquals("ana", p.name);
        assertEquals(3, p.age);

        ZodException nonObject = failure(person().safeParse(List.of()));
        assertEquals("object", nonObject.issues().getFirst().expected());

        ZodException missing = failure(person().safeParse(Map.of("age", 1)));
        assertEquals("name", path(missing.issues().getFirst()));
        assertEquals("required", missing.issues().getFirst().expected());
        assertEquals(2, failure(person().safeParse(Map.of())).issues().size());
        assertEquals(1, failure(person().safeParse(Map.of(), ParseOptions.abortEarly(true))).issues().size());

        Map<String, Object> bad = new HashMap<>();
        bad.put("name", "x");
        bad.put("age", -2);
        assertEquals(2, failure(person().safeParse(bad)).issues().size());
        ZodException aborted = failure(person().safeParse(bad, ParseOptions.abortEarly(true)));
        assertEquals(1, aborted.issues().size());
        assertEquals("name", path(aborted.issues().getFirst()));
    }

    @Test
    void strictShouldCollectSortedUnrecognizedKeys() {
        var strict = person().strict();
        ZodException e = failure(strict.safeParse(Map.of("name", "ana", "age", 1, "z", 1, "b", 2)));
        assertEquals(List.of("b", "z"), e.issues().getFirst().keys());
        ZodException combined = failure(strict.safeParse(Map.of("name", "a", "age", 1, "extra", 1)));
        assertEquals(2, combined.issues().size());
        assertEquals("ana", strict.parse(Map.of("name", "ana", "age", 1)).name);
        assertEquals("ana", strict.strip().parse(Map.of("name", "ana", "age", 1, "extra", 1)).name);
        assertEquals(UnknownKeysMode.STRICT, strict.unknownKeysMode());
    }

    @Test
    void absentHandlersShouldApplyDefaultsOrReportFailures() {
        var schema = Z.struct(Person::new, s -> {
            s.field("name", Z.string().optional(), Person::name);
            s.field("role", Z.string().defaultValue("member"), Person::role);
            s.field("age", Z.int32().nullish(), Person::age);
        });
        Person p = schema.parse(Map.of());
        assertNull(p.name);
        assertNull(p.age);
        assertEquals("member", p.role);
        assertEquals("member", schema.parseJson("{}").role);

        var failing = Z.struct(Person::new, s -> s.field("role", Z.string().min(3).prefault("x"), Person::role));
        ZodException e = failure(failing.safeParse(Map.of()));
        assertEquals(IssueCode.TOO_SMALL, e.issues().getFirst().code());
        assertEquals("role", path(e.issues().getFirst()));
        assertEquals(IssueCode.TOO_SMALL, failure(failing.safeParseJson("{}")).issues().getFirst().code());

        var two = Z.struct(Person::new, s -> {
            s.field("name", Z.string().min(3).prefault("x"), Person::name);
            s.field("role", Z.string().min(3).prefault("y"), Person::role);
        });
        assertEquals(2, failure(two.safeParse(Map.of())).issues().size());
        assertEquals(2, failure(two.safeParseJson("{}")).issues().size());
        assertEquals(1, failure(two.safeParseJson("{}", ParseOptions.abortEarly(true))).issues().size());
    }

    @Test
    void parseToShouldFillDestinationAndHandleOptions() {
        Person dest = new Person();
        assertSame(dest, person().parseTo(Map.of("name", "ana", "age", 4), dest, null));
        assertEquals("ana", dest.name);

        assertThrows(NullPointerException.class, () -> person().parseTo(Map.of(), null));
        ZodException e = assertThrows(ZodException.class, () -> person().parseTo(Map.of("name", "a"), new Person()));
        assertEquals(2, e.issues().size());
        assertThrows(ZodException.class, () -> person().parseTo("nope", new Person()));
        assertThrows(ZodCancelledException.class,
                () -> person().parseTo(Map.of(), new Person(), ParseOptions.defaults().withCancelled(() -> true)));
    }

    @Test
    void parseJsonToShouldReuseDestinationInAllOverloads() {
        Person a = new Person();
        assertSame(a, person().parseJsonTo(OK, a));
        assertEquals("ana", a.name);

        Person b = new Person();
        assertSame(b, person().parseJsonTo(OK, b, ParseOptions.defaults()));

        Person c = new Person();
        assertSame(c, person().parseJsonTo(OK.getBytes(StandardCharsets.UTF_8), c));
        assertEquals(3, c.age);

        Person d = new Person();
        assertSame(d, person().parseJsonTo(OK.getBytes(StandardCharsets.UTF_8), d, ParseOptions.defaults()));

        Person e = new Person();
        assertTrue(person().safeParseJsonTo(OK, e) instanceof ParseResult.Success<Person>);
        assertTrue(person().safeParseJsonTo(OK.getBytes(StandardCharsets.UTF_8), e) instanceof ParseResult.Success<Person>);

        assertThrows(ZodException.class, () -> person().parseJsonTo("{}", new Person()));
        assertThrows(ZodException.class, () -> person().parseJsonTo("{}".getBytes(StandardCharsets.UTF_8), new Person()));
        assertThrows(NullPointerException.class, () -> person().safeParseJsonTo(OK, null));
        assertThrows(NullPointerException.class, () -> person().safeParseJsonTo((byte[]) null, new Person()));
    }

    @Test
    void parseJsonShouldCoverStreamingEdgeCases() {
        Person p = person().parseJson("{\"skip\":{\"a\":[1,2]},\"name\":\"ana\",\"age\":3}");
        assertEquals("ana", p.name);
        assertEquals("ana", person().parseJson(OK.getBytes(StandardCharsets.UTF_8)).name);

        for (String json : List.of("[1]", "7", "null")) {
            assertEquals("object", failure(person().safeParseJson(json)).issues().getFirst().expected());
        }

        ZodException strict = failure(person().strict().safeParseJson("{\"z\":1,\"a\":[1],\"name\":\"ana\",\"age\":1}"));
        assertEquals(List.of("a", "z"), strict.issues().getFirst().keys());
        assertEquals("ana", person().strict().parseJson(OK).name);

        String bad = "{\"name\":1,\"age\":\"x\",\"more\":1}";
        assertEquals(2, failure(person().safeParseJson(bad)).issues().size());
        assertEquals(1, failure(person().safeParseJson(bad, ParseOptions.abortEarly(true))).issues().size());
        assertEquals(3, failure(person().strict().safeParseJson(bad)).issues().size());
        assertEquals(1, failure(person().strict().safeParseJson(bad, ParseOptions.abortEarly(true))).issues().size());

        assertEquals(2, failure(person().safeParseJson("{}")).issues().size());
        assertEquals(1, failure(person().safeParseJson("{}", ParseOptions.abortEarly(true))).issues().size());
    }

    @Test
    void cancellationShouldInterruptStreamingAndMapParsing() {
        assertThrows(ZodCancelledException.class,
                () -> person().safeParseJson(OK, ParseOptions.defaults().withCancelled(() -> true)));
        AtomicInteger calls = new AtomicInteger();
        ParseOptions flip = ParseOptions.defaults().withCancelled(() -> calls.incrementAndGet() > 1);
        assertThrows(ZodCancelledException.class, () -> person().safeParseJson(OK, flip));
        AtomicInteger mapCalls = new AtomicInteger();
        ParseOptions mapFlip = ParseOptions.defaults().withCancelled(() -> mapCalls.incrementAndGet() > 1);
        assertThrows(ZodCancelledException.class, () -> person().safeParse(Map.of("name", "ana", "age", 1), mapFlip));
        AtomicInteger absent = new AtomicInteger();
        ParseOptions late = ParseOptions.defaults().withCancelled(() -> absent.incrementAndGet() > 2);
        assertThrows(ZodCancelledException.class, () -> person().safeParseJson("{\"zzz\":1}", late));
        assertEquals("ana", person().parseJson(OK, ParseOptions.defaults().withCancelled(() -> false)).name);
    }

    @Test
    void pickOmitKeyofAndOverridesShouldWork() {
        var schema = person();
        assertEquals(List.of("name", "age"), schema.fieldNames());
        assertTrue(schema.fieldSchema("age") != null);
        assertNull(schema.fieldSchema("zzz"));
        assertNull(schema.catchallSchema());
        assertEquals(List.of("name", "age"), schema.keyof().values());

        assertEquals(List.of("age"), schema.pick("age").fieldNames());
        assertEquals(4, schema.pick("age").parse(Map.of("age", 4)).age);
        assertEquals(List.of("name"), schema.omit("age").fieldNames());
        assertEquals("ana", schema.omit("age").parse(Map.of("name", "ana")).name);
        assertEquals(List.of("name", "age"), schema.omit().fieldNames());
        assertThrows(IllegalArgumentException.class, () -> schema.pick("nope"));
        assertThrows(IllegalArgumentException.class, () -> schema.omit("nope"));
        assertThrows(NullPointerException.class, () -> schema.pick((String[]) null));
        assertThrows(NullPointerException.class, () -> schema.omit((String[]) null));

        assertEquals("boom", failure(schema.error("boom").safeParseJson("5")).issues().getFirst().message());
        assertEquals("fn", failure(schema.errorFn(i -> "fn").safeParseJson("5")).issues().getFirst().message());
        assertEquals("T", schema.meta(m -> m.title("T")).getMeta().title());
        assertEquals("ana", schema.meta(m -> m.title("T")).parseJson(OK).name);
    }
}
