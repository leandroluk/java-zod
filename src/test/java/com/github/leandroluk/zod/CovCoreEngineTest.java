package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.schema.StringSchema;
import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class CovCoreEngineTest {

    @AfterEach
    void cleanup() {
        Thread.interrupted();
        TestRegistrySupport.reset();
    }

    private static final Locale CUSTOM_LOCALE = new Locale() {
        @Override
        public String tag() {
            return "cov-custom";
        }

        @Override
        public String formatMessage(ZodIssue issue) {
            return "custom:" + issue.code().wireValue();
        }
    };

    // ---- ParseOptions ----

    @Test
    void parseOptionsFactoriesAndAccessors() {
        ParseOptions d = ParseOptions.defaults();
        assertSame(d, ParseOptions.defaults());
        assertNull(d.locale());
        assertNull(d.localeTag());
        assertNull(d.abortEarlyValue());
        assertNull(d.errorMapper());
        assertNull(d.cancelled());
        assertNull(d.deadline());
        assertFalse(d.hasCancellationChecks());
        assertFalse(d.isAbortEarly());

        assertSame(CUSTOM_LOCALE, ParseOptions.locale(CUSTOM_LOCALE).locale());
        ParseOptions tagged = ParseOptions.locale("pt-BR");
        assertEquals("pt-BR", tagged.localeTag());
        assertNull(tagged.locale());
        // setting a locale clears a tag and vice versa
        assertNull(tagged.withLocale(CUSTOM_LOCALE).localeTag());
        assertNull(ParseOptions.locale(CUSTOM_LOCALE).withLocale("es").locale());

        assertEquals(Boolean.TRUE, ParseOptions.abortEarly(true).abortEarlyValue());
        assertTrue(ParseOptions.abortEarly(true).isAbortEarly());
        assertFalse(ParseOptions.abortEarly(false).isAbortEarly());

        Z.config().useAbortEarly(true);
        assertTrue(ParseOptions.defaults().isAbortEarly());
        assertFalse(ParseOptions.abortEarly(false).isAbortEarly());

        assertThrows(NullPointerException.class, () -> ParseOptions.timeout(null));
        assertThrows(NullPointerException.class, () -> ParseOptions.defaults().withTimeout(null));
        Instant before = Instant.now();
        ParseOptions timed = ParseOptions.timeout(Duration.ofSeconds(30));
        assertTrue(timed.deadline().isAfter(before.plusSeconds(25)));
        assertTrue(timed.hasCancellationChecks());

        java.util.function.Function<ZodIssue, String> mapper = i -> "m";
        assertSame(mapper, ParseOptions.defaults().withErrorMapper(mapper).errorMapper());
        java.util.function.BooleanSupplier sup = () -> false;
        ParseOptions withCancel = ParseOptions.defaults().withCancelled(sup);
        assertSame(sup, withCancel.cancelled());
        assertTrue(withCancel.hasCancellationChecks());
        Instant dl = Instant.now().plusSeconds(5);
        ParseOptions withDl = ParseOptions.defaults().withDeadline(dl);
        assertEquals(dl, withDl.deadline());
        assertTrue(withDl.hasCancellationChecks());

        // withX preserves other fields
        ParseOptions chain = ParseOptions.locale("es").withAbortEarly(true).withErrorMapper(mapper)
                .withCancelled(sup).withDeadline(dl);
        assertEquals("es", chain.localeTag());
        assertEquals(Boolean.TRUE, chain.abortEarlyValue());
        assertSame(mapper, chain.errorMapper());
        assertSame(sup, chain.cancelled());
        assertEquals(dl, chain.deadline());
    }

    @Test
    void parseOptionsCancellationStates() {
        assertFalse(ParseOptions.defaults().isCancelledNow());
        assertFalse(ParseOptions.defaults().withCancelled(() -> false).isCancelledNow());
        assertFalse(ParseOptions.defaults().withDeadline(Instant.now().plusSeconds(60)).isCancelledNow());

        ParseOptions cancelled = ParseOptions.defaults().withCancelled(() -> true);
        assertTrue(cancelled.isCancelledNow());
        assertEquals("Validation cancelled", cancelled.cancellationReason());
        // a supplier that is false and a deadline still in the future leave only the generic reason
        assertEquals("Validation cancelled", ParseOptions.defaults().withCancelled(() -> false)
                .withDeadline(Instant.now().plusSeconds(60)).cancellationReason());

        ParseOptions expired = ParseOptions.defaults().withDeadline(Instant.now().minusSeconds(1));
        assertTrue(expired.isCancelledNow());
        assertEquals("Validation deadline exceeded", expired.cancellationReason());

        ParseOptions notCancelledDeadlineExpired = ParseOptions.defaults()
                .withCancelled(() -> false).withDeadline(Instant.now().minusSeconds(1));
        assertTrue(notCancelledDeadlineExpired.isCancelledNow());
        assertEquals("Validation deadline exceeded", notCancelledDeadlineExpired.cancellationReason());

        // supplier that flips: reason computed after the state vanished falls back to generic text
        AtomicInteger calls = new AtomicInteger();
        ParseOptions flaky = ParseOptions.defaults().withCancelled(() -> calls.getAndIncrement() == 0);
        assertTrue(flaky.isCancelledNow());
        assertEquals("Validation cancelled", flaky.cancellationReason());

        Thread.currentThread().interrupt();
        try {
            assertTrue(ParseOptions.defaults().isCancelledNow());
            assertEquals("Validation interrupted", ParseOptions.defaults().cancellationReason());
        } finally {
            Thread.interrupted();
        }
    }

    // ---- Locales ----

    @Test
    void localesResolution() {
        assertNull(Locales.resolve(null));
        assertNull(Locales.resolve(""));
        assertNull(Locales.resolve("   "));
        assertNull(Locales.resolve("*"));
        assertNull(Locales.resolve(",, ,"));
        assertNull(Locales.resolve(";q=1"));
        assertNull(Locales.resolve("xx"));
        assertNull(Locales.resolve("xx-YY;q=0.9"));
        assertSame(Locales.EN, Locales.resolve("en"));
        assertSame(Locales.EN, Locales.resolve("EN-us"));
        assertSame(Locales.PT_BR, Locales.resolve("pt-BR"));
        assertSame(Locales.PT_BR, Locales.resolve("pt"));
        assertSame(Locales.PT_BR, Locales.resolve("pt-PT"));
        assertSame(Locales.ES, Locales.resolve("es-MX"));
        assertSame(Locales.ES, Locales.resolve("es-ES"));
        assertSame(Locales.PT_BR, Locales.resolve("pt-BR,en;q=0.5"));
        assertSame(Locales.EN, Locales.resolve("pt-BR;q=0.4, en;q=0.8"));
        assertSame(Locales.ES, Locales.resolve("fr;q=0.9, es;q=0.8"));
        assertSame(Locales.ES, Locales.resolve("en;q=0, es"));
        assertNull(Locales.resolve("en;q=0"));
        assertSame(Locales.EN, Locales.resolve("en;q=abc, es;q=0.9"));
        assertSame(Locales.EN, Locales.resolve("en;foo=1;q=1"));
        assertSame(Locales.EN, Locales.resolve("xx, *, en"));
        // equal quality keeps header order
        assertSame(Locales.ES, Locales.resolve("es;q=0.5, en;q=0.5"));
        assertSame(Locales.EN, Locales.resolve("en;q=0.5, es;q=0.5"));
    }

    @Test
    void localesPrefixScanFallback() {
        assertNull(Locales.resolve("covzz-cd"));
        Locales.register("  COVZZ-AB  ", CUSTOM_LOCALE);
        assertSame(CUSTOM_LOCALE, Locales.resolve("covzz-ab"));
        assertSame(CUSTOM_LOCALE, Locales.resolve("COVZZ-AB"));
        // unrelated region of a registered language resolves through the prefix scan
        assertSame(CUSTOM_LOCALE, Locales.resolve("covzz-cd"));
        assertSame(CUSTOM_LOCALE, Locales.resolve("covzz"));
        // blank tags are ignored without error
        Locales.register("   ", CUSTOM_LOCALE);
        assertNull(Locales.resolve("   "));
        assertThrows(NullPointerException.class, () -> Locales.register(null, CUSTOM_LOCALE));
        assertThrows(NullPointerException.class, () -> Locales.register("x", null));
        Z.registerLocale("covzy", CUSTOM_LOCALE);
        assertSame(CUSTOM_LOCALE, Z.resolveLocale("covzy"));
    }

    @Test
    void globalAndActiveLocale() {
        assertSame(Locales.EN, Locales.getGlobal());
        Locales.setGlobal(Locales.ES);
        assertSame(Locales.ES, Locales.getGlobal());
        assertSame(Locales.ES, Locales.resolveActive(null));
        Locales.setGlobal(null);
        assertSame(Locales.EN, Locales.getGlobal());

        assertSame(CUSTOM_LOCALE, Locales.resolveActive(ParseOptions.locale(CUSTOM_LOCALE)));
        assertSame(Locales.PT_BR, Locales.resolveActive(ParseOptions.locale("pt-BR")));
        // unresolvable / blank tags fall back to scoped, then global
        Locales.setGlobal(Locales.ES);
        assertSame(Locales.ES, Locales.resolveActive(ParseOptions.locale("xx")));
        assertSame(Locales.ES, Locales.resolveActive(ParseOptions.locale("  ")));
        assertSame(Locales.ES, Locales.resolveActive(ParseOptions.defaults()));
        Locales.withLocale(Locales.PT_BR, () -> {
            assertSame(Locales.PT_BR, Locales.resolveActive(ParseOptions.locale("xx")));
            assertSame(Locales.EN, Locales.resolveActive(ParseOptions.locale(Locales.EN)));
            return null;
        });
        assertSame(Locales.ES, Locales.resolveActive(null));
    }

    @Test
    void scopedLocales() {
        assertThrows(NullPointerException.class, () -> Locales.withLocale("en", (java.util.function.Supplier<String>) null));
        assertThrows(NullPointerException.class, () -> Locales.withLocale(Locales.EN, null));
        assertThrows(NullPointerException.class, () -> Locales.withLocale("en", (Runnable) null));

        // unresolvable tag: action runs unchanged
        assertEquals("EN", Locales.withLocale("xx", () -> Locales.resolveActive(null).tag().toUpperCase()));
        assertEquals("pt-BR", Locales.withLocale("pt", () -> Locales.resolveActive(null).tag()));
        assertEquals("pt-BR", Z.withLocale("pt-BR", () -> Locales.resolveActive(null).tag()));
        assertSame(Locales.EN, Z.getLocale());

        // nesting restores the previous scope; exceptions restore as well
        String nested = Locales.withLocale("es", () -> {
            String inner = Locales.withLocale("pt", () -> Locales.resolveActive(null).tag());
            return inner + "/" + Locales.resolveActive(null).tag();
        });
        assertEquals("pt-BR/es", nested);
        assertThrows(IllegalStateException.class, () -> Locales.withLocale(Locales.ES, () -> {
            throw new IllegalStateException("x");
        }));
        assertSame(Locales.EN, Locales.resolveActive(null));

        AtomicReference<Locale> seen = new AtomicReference<>();
        Locales.withLocale("es", () -> seen.set(Locales.resolveActive(null)));
        assertSame(Locales.ES, seen.get());
        Z.withLocale("pt", () -> seen.set(Locales.resolveActive(null)));
        assertSame(Locales.PT_BR, seen.get());
        Locales.withLocale("xx", () -> seen.set(Locales.resolveActive(null)));
        assertSame(Locales.EN, seen.get());

        // scoped locale drives message formatting
        assertEquals("Esperado string", Locales.withLocale("pt", () ->
                Z.string().safeParse(1).error().issues().getFirst().message()));
    }

    // ---- ZodConfig / Z facade ----

    @Test
    void zodConfig() {
        assertSame(ZodConfig.INSTANCE, Z.config());
        assertSame(Z.config(), Z.config().useLocale(Locales.PT_BR));
        assertSame(Locales.PT_BR, Z.getLocale());
        Z.config().useLocale("es");
        assertSame(Locales.ES, Locales.getGlobal());
        Z.config().useLocale("xx-unknown");
        assertSame(Locales.ES, Locales.getGlobal());

        assertFalse(Z.config().isDefaultAbortEarly());
        Z.config().useAbortEarly(true);
        assertTrue(Z.config().isDefaultAbortEarly());

        assertNull(Z.config().globalErrorMapper());
        java.util.function.Function<ZodIssue, String> mapper = i -> "global:" + i.code().wireValue();
        Z.config().useError(mapper);
        assertSame(mapper, Z.config().globalErrorMapper());
        assertEquals("global:invalid_type", Z.string().safeParse(1).error().issues().getFirst().message());

        assertSame(Z.config(), Z.config().reset());
        assertSame(Locales.EN, Z.getLocale());
        assertFalse(Z.config().isDefaultAbortEarly());
        assertNull(Z.config().globalErrorMapper());

        Z.setLocale(Locales.ES);
        assertSame(Locales.ES, Z.getLocale());
        assertEquals("0.1.0-SNAPSHOT", Z.version());
    }

    @Test
    void zFacadeMiscSchemas() {
        assertEquals(Z.nullValue().getClass(), Z.nullSchema().getClass());
        assertNull(Z.nullValue().parse(null));
        assertNull(Z.nullSchema().parse(null));
        assertTrue(Z.nullSchema().safeParse("x").isFailure());
        assertEquals(1.5, Z.float64().parse(1.5));
        assertEquals(1.5f, Z.float32().parse(1.5f));
        assertEquals((short) 7, Z.int16().parse((short) 7));
        assertTrue(Z.int16().safeParse(70000).isFailure());

        var strict = Z.strictObject(o -> o.field("a", Z.string()));
        assertTrue(strict.safeParse(Map.of("a", "x", "b", 1)).isFailure());
        var loose = Z.looseObject(o -> o.field("a", Z.string()));
        Map<?, ?> out = (Map<?, ?>) loose.parse(Map.of("a", "x", "b", 1));
        assertEquals(1, out.get("b"));

        var even = Z.custom(Integer.class, o -> o instanceof Integer i && i % 2 == 0);
        assertEquals(4, even.parse(4));
        assertEquals("Invalid input", even.safeParse(3).error().issues().getFirst().message());
        var even2 = Z.custom(Integer.class, o -> o instanceof Integer i && i % 2 == 0, "must be even");
        assertEquals("must be even", even2.safeParse(3).error().issues().getFirst().message());
    }

    @Test
    void zExporters() {
        StringSchema s = Z.string();
        String plain = Z.toJsonSchema(s);
        assertEquals(Z.toJsonSchema(s, JsonSchemaOptions.defaults()), plain);
        String open31 = Z.toOpenApiSchema(s);
        assertEquals(open31, Z.toJsonSchema(s, JsonSchemaOptions.target(JsonSchemaTarget.OPENAPI_3_1)));
        assertEquals(open31, Z.toOpenApiSchema(s, null));
        assertEquals(open31, Z.toOpenApiSchema(s, JsonSchemaOptions.target(JsonSchemaTarget.OPENAPI_3_1)));
        assertEquals(Z.toJsonSchema(s, JsonSchemaOptions.target(JsonSchemaTarget.OPENAPI_3_0)),
                Z.toOpenApiSchema(s, JsonSchemaOptions.target(JsonSchemaTarget.OPENAPI_3_0)));
        assertEquals(open31, Z.toOpenApiSchema(s, JsonSchemaOptions.target(JsonSchemaTarget.DRAFT_07)));

        Schema<?> imported = Z.fromJsonSchema("{\"type\":\"string\",\"minLength\":2}");
        assertTrue(imported.safeParse("a").isFailure());
        assertEquals("ab", imported.parse("ab"));
        Schema<?> fromBytes = Z.fromJsonSchema("{\"type\":\"string\",\"minLength\":2}".getBytes(StandardCharsets.UTF_8));
        assertTrue(fromBytes.safeParse("a").isFailure());

        var obj = Z.object(o -> o.field("name", Z.string()));
        String sdl = Z.toGraphQLSDL(obj);
        assertEquals(sdl, Z.toGraphQLSDL(obj, GraphQLOptions.defaults()));
        assertTrue(sdl.contains("name: String!"));
    }

    // ---- BaseSchema entry points ----

    @Test
    void baseSchemaParseEntryPoints() {
        StringSchema s = Z.string();
        assertEquals("a", s.parse("a"));
        assertEquals("a", s.parse("a", null));
        assertTrue(s.safeParse("a", null).isSuccess());
        ZodException ex = assertThrows(ZodException.class, () -> s.parse(1));
        assertEquals(IssueCode.INVALID_TYPE, ex.issues().getFirst().code());
        assertThrows(ZodException.class, () -> s.parse(1, ParseOptions.defaults()));

        assertEquals("a", s.parseJson("\"a\""));
        assertEquals("a", s.parseJson("\"a\"", null));
        assertEquals("a", s.parseJson("\"a\"".getBytes(StandardCharsets.UTF_8)));
        assertEquals("a", s.parseJson("\"a\"".getBytes(StandardCharsets.UTF_8), ParseOptions.defaults()));
        assertTrue(s.safeParseJson("\"a\"").isSuccess());
        assertTrue(s.safeParseJson("1").isFailure());
        assertTrue(s.safeParseJson("1".getBytes(StandardCharsets.UTF_8)).isFailure());
        assertTrue(s.safeParseJson("\"a\"".getBytes(StandardCharsets.UTF_8), null).isSuccess());
        assertThrows(ZodException.class, () -> s.parseJson("1"));
        assertThrows(ZodException.class, () -> s.parseJson("1".getBytes(StandardCharsets.UTF_8)));
        assertThrows(ZodJsonException.class, () -> s.parseJson("{bad"));
        assertThrows(ZodJsonException.class, () -> s.safeParseJson("{bad".getBytes(StandardCharsets.UTF_8)));

        assertEquals("a", s.decode(new StringReader("\"a\"")));
        assertEquals("a", s.decode(new StringReader("\"a\""), ParseOptions.defaults()));
        assertEquals("a", s.decode(new ByteArrayInputStream("\"a\"".getBytes(StandardCharsets.UTF_8))));
        assertEquals("a", s.decode(new ByteArrayInputStream("\"a\"".getBytes(StandardCharsets.UTF_8)), ParseOptions.defaults()));
        assertTrue(s.safeDecode(new StringReader("\"a\"")).isSuccess());
        assertTrue(s.safeDecode(new StringReader("1")).isFailure());
        assertTrue(s.safeDecode(new ByteArrayInputStream("1".getBytes(StandardCharsets.UTF_8))).isFailure());
        assertTrue(s.safeDecode(new StringReader("\"a\""), null).isSuccess());
        assertTrue(s.safeDecode(new ByteArrayInputStream("\"a\"".getBytes(StandardCharsets.UTF_8)), null).isSuccess());
        assertThrows(ZodException.class, () -> s.decode(new StringReader("1")));
        assertThrows(ZodException.class, () -> s.decode(new ByteArrayInputStream("1".getBytes(StandardCharsets.UTF_8))));
    }

    @Test
    void baseSchemaCancellationPaths() {
        StringSchema s = Z.string();
        ParseOptions cancelled = ParseOptions.defaults().withCancelled(() -> true);
        ZodCancelledException ex = assertThrows(ZodCancelledException.class, () -> s.safeParse("a", cancelled));
        assertEquals("Validation cancelled", ex.getMessage());
        assertThrows(ZodCancelledException.class, () -> s.parse("a", cancelled));
        assertThrows(ZodCancelledException.class, () -> s.safeParseJson("\"a\"", cancelled));
        assertThrows(ZodCancelledException.class, () -> s.safeParseJson("\"a\"".getBytes(StandardCharsets.UTF_8), cancelled));
        assertThrows(ZodCancelledException.class, () -> s.safeDecode(new StringReader("\"a\""), cancelled));
        assertThrows(ZodCancelledException.class,
                () -> s.safeDecode(new ByteArrayInputStream("\"a\"".getBytes(StandardCharsets.UTF_8)), cancelled));
        ParseOptions expired = ParseOptions.defaults().withDeadline(Instant.now().minusSeconds(1));
        assertThrows(ZodCancelledException.class, () -> s.parseJson("\"a\"", expired));

        // cancellation checks that stay false do not interfere and are threaded into the decoder
        AtomicBoolean flag = new AtomicBoolean(false);
        ParseOptions live = ParseOptions.defaults().withCancelled(flag::get);
        assertEquals("a", s.parseJson("\"a\"", live));
        assertEquals("a", s.decode(new StringReader("\"a\""), live));

        // cancellation arriving mid-decode surfaces from the decoder
        StringBuilder big = new StringBuilder("[");
        for (int i = 0; i < 300; i++) {
            big.append(i == 0 ? "" : ",").append("\"x\"");
        }
        big.append("]");
        AtomicInteger polls = new AtomicInteger();
        ParseOptions late = ParseOptions.defaults().withCancelled(() -> polls.incrementAndGet() > 3);
        assertThrows(ZodCancelledException.class, () -> Z.string().array().parseJson(big.toString(), late));
    }

    @Test
    void baseSchemaErrorOverrideWrapsNode() {
        StringSchema s = Z.string().error("custom boom");
        assertEquals("custom boom", s.safeParse(1).error().issues().getFirst().message());
        assertNotNull(s.getMeta().errorOverride());
        assertTrue(s.zodNode() instanceof com.github.leandroluk.zod.internal.ErrorNode);
        assertFalse(Z.string().zodNode() instanceof com.github.leandroluk.zod.internal.ErrorNode);
        assertSame(Meta.EMPTY, Z.string().getMeta());
    }

    // ---- BaseSchema internals through a bespoke subclass ----

    private static final class Probe extends BaseSchema<String> {
        Probe(com.github.leandroluk.zod.internal.Node node, Meta meta) {
            super(node, meta);
        }

        com.github.leandroluk.zod.internal.Node raw() {
            return rawNode();
        }

        static Meta apply(Meta current, java.util.function.Consumer<MetaBuilder> c) {
            return applyMeta(current, c);
        }

        @Override
        public Probe meta(java.util.function.Consumer<MetaBuilder> configure) {
            return new Probe(rawNode(), applyMeta(getMeta(), configure));
        }
    }

    @Test
    void baseSchemaConstructionAndMetaHelpers() {
        var node = Z.string().zodNode();
        Probe nullMeta = new Probe(node, null);
        assertSame(Meta.EMPTY, nullMeta.getMeta());
        assertSame(node, nullMeta.raw());
        assertThrows(NullPointerException.class, () -> new Probe(null, null));
        assertThrows(NullPointerException.class, () -> Probe.apply(Meta.EMPTY, null));

        // default ids never reach the registry, so the same id can be applied repeatedly
        Meta defaultId = new Meta("cov-default-id", "", "", List.of(), false, false, Map.of(), null, null, true);
        Meta kept = Probe.apply(defaultId, b -> b.title("t"));
        assertTrue(kept.defaultId());
        assertNull(kept.lineage());
        Meta again = Probe.apply(defaultId, b -> b.title("t2"));
        assertEquals("t2", again.title());

        // explicit ids get a lineage and are registered once
        Meta explicit = Probe.apply(null, b -> b.id("cov-explicit-id"));
        assertNotNull(explicit.lineage());
        assertSame(explicit.lineage(), Probe.apply(explicit, b -> b.title("x")).lineage());
        assertThrows(IllegalStateException.class, () -> Probe.apply(null, b -> b.id("cov-explicit-id")));
        assertEquals("cov-probe", nullMeta.meta(b -> b.id("cov-probe")).getMeta().id());
    }

    @Test
    void baseSchemaFailsWhenNodeRecordsIssuesEvenIfItReturnsAValue() {
        com.github.leandroluk.zod.internal.Node leaky = new com.github.leandroluk.zod.internal.Node() {
            @Override
            public Object parse(com.github.leandroluk.zod.internal.ParseContext ctx, Object input) {
                ctx.addIssue(ZodIssue.builder(IssueCode.CUSTOM).message("recorded"));
                return "value";
            }

            @Override
            public com.github.leandroluk.zod.internal.NodeKind kind() {
                return com.github.leandroluk.zod.internal.NodeKind.CUSTOM;
            }
        };
        ParseResult<String> r = new Probe(leaky, null).safeParse("x");
        assertTrue(r.isFailure());
        assertEquals("recorded", r.error().issues().getFirst().message());

        com.github.leandroluk.zod.internal.Node failing = new com.github.leandroluk.zod.internal.Node() {
            @Override
            public Object parse(com.github.leandroluk.zod.internal.ParseContext ctx, Object input) {
                return com.github.leandroluk.zod.internal.ParseContext.FAILED;
            }

            @Override
            public com.github.leandroluk.zod.internal.NodeKind kind() {
                return com.github.leandroluk.zod.internal.NodeKind.CUSTOM;
            }
        };
        ParseResult<String> f = new Probe(failing, null).safeParse("x");
        assertTrue(f.isFailure());
        assertEquals(List.of(), f.error().issues());
    }

    // ---- Schema default methods ----

    @Test
    void schemaDefaultMethods() {
        StringSchema s = Z.string();
        assertEquals(List.of("a", "b"), s.array().parse(List.of("a", "b")));
        assertTrue(s.optional().safeParse(null).isFailure());
        assertEquals("a", s.optional().parse("a"));
        assertNull(s.nullable().parse(null));
        assertTrue(s.optional().safeParse(1).isFailure());
        assertNull(s.nullish().parse(null));
        assertTrue(s.nullable().safeParse("a").isSuccess());
        assertTrue(s.nullish().safeParse("a").isSuccess());
        assertTrue(s.nullish().safeParse(1).isFailure());

        assertEquals("d", s.defaultValue("d").parse(null));
        assertEquals("a", s.defaultValue("d").parse("a"));
        AtomicInteger n = new AtomicInteger();
        var defFn = s.defaultFn(() -> "fn" + n.incrementAndGet());
        assertEquals("fn1", defFn.parse(null));
        assertEquals("fn2", defFn.parse(null));

        assertEquals("p", s.prefault("p").parse(null));
        assertEquals("pf", s.prefaultFn(() -> "pf").parse(null));
        assertEquals("fallback", s.catchValue("fallback").parse(1));
        assertEquals("fn-1", s.catchFn(issues -> "fn-" + issues.size()).parse(1));
        assertEquals("ro", s.readonly().parse("ro"));

        var checked = s.check(v -> v.isEmpty()
                ? List.of(ZodIssue.builder(IssueCode.CUSTOM).message("empty").build()) : List.of());
        assertEquals("empty", checked.safeParse("").error().issues().getFirst().message());
        assertTrue(checked.safeParse("x").isSuccess());

        var refined = s.refine(v -> v.length() > 1, RefineOption.message("short"));
        assertEquals("short", refined.safeParse("x").error().issues().getFirst().message());

        var ctxRefined = s.refineCtx((o, v) -> o != null && v.length() > 1, RefineOption.message("ctx short"));
        assertEquals("ctx short", ctxRefined.safeParse("x").error().issues().getFirst().message());
        assertTrue(ctxRefined.safeParse("xx").isSuccess());

        var superRefined = s.superRefine((v, ctx) -> {
            if (v.length() < 2) {
                ctx.addCustomIssue("sr1");
                ctx.addCustomIssue("sr2");
            }
        });
        List<String> msgs = new ArrayList<>();
        superRefined.safeParse("x").error().issues().forEach(i -> msgs.add(i.message()));
        assertEquals(List.of("sr1", "sr2"), msgs);

        var transformed = s.transform(String::length);
        assertEquals(3, transformed.parse("abc"));
        var piped = s.pipe(Z.string().min(2));
        assertEquals("ab", piped.parse("ab"));
        assertTrue(piped.safeParse("a").isFailure());
        var viaMeta = s.meta(m -> m.title("t"));
        assertEquals("t", viaMeta.getMeta().title());
        assertInstanceOf(Schema.class, viaMeta);
    }

    // ---- SerializableAccessor ----

    record Person(String name, int age) {}

    static final class BadReplace implements SerializableAccessor<Person, String> {
        @SuppressWarnings("unused")
        private Object writeReplace() {
            return "not a lambda";
        }

        @Override
        public String get(Person target) {
            return target.name();
        }
    }

    @Test
    void serializableAccessorExtraction() {
        assertEquals("name", SerializableAccessor.extractMethodName(Person.class, Person::name));
        assertEquals("age", SerializableAccessor.extractMethodName(Person.class, Person::age));
        IllegalArgumentException lambda = assertThrows(IllegalArgumentException.class,
                () -> SerializableAccessor.extractMethodName(Person.class, p -> p.name()));
        assertTrue(lambda.getMessage().contains("direct method reference"));
        IllegalArgumentException wrongOwner = assertThrows(IllegalArgumentException.class,
                () -> SerializableAccessor.extractMethodName(Person.class, (SerializableAccessor<Person, String>) Object::toString));
        assertTrue(wrongOwner.getMessage().contains("java.lang.Object"));
        assertTrue(wrongOwner.getMessage().contains(Person.class.getName()));

        IllegalArgumentException noReplace = assertThrows(IllegalArgumentException.class,
                () -> SerializableAccessor.extractMethodName(Person.class, new SerializableAccessor<Person, String>() {
                    @Override
                    public String get(Person target) {
                        return target.name();
                    }
                }));
        assertEquals("Failed to inspect method reference via SerializedLambda", noReplace.getMessage());
        assertInstanceOf(ReflectiveOperationException.class, noReplace.getCause());

        IllegalArgumentException wrongReplacement = assertThrows(IllegalArgumentException.class,
                () -> SerializableAccessor.extractMethodName(Person.class, new BadReplace()));
        assertTrue(wrongReplacement.getMessage().contains("Expected SerializedLambda"));

        assertThrows(NullPointerException.class, () -> SerializableAccessor.extractMethodName(null, Person::name));
        assertThrows(NullPointerException.class, () -> SerializableAccessor.extractMethodName(Person.class, null));
        assertEquals("Ann", ((SerializableAccessor<Person, String>) Person::name).get(new Person("Ann", 3)));
    }

    @Test
    void zodJsonExceptionConstructors() {
        ZodJsonException plain = new ZodJsonException("m");
        assertEquals("m", plain.getMessage());
        assertNull(plain.getCause());
        Throwable cause = new RuntimeException("c");
        ZodJsonException withCause = new ZodJsonException("m2", cause);
        assertEquals("m2", withCause.getMessage());
        assertSame(cause, withCause.getCause());
    }
}
