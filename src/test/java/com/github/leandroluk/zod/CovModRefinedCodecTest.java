package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.UnwrappingNode;
import com.github.leandroluk.zod.schema.CodecRecipes;
import com.github.leandroluk.zod.schema.CodecSchema;
import com.github.leandroluk.zod.schema.RefinedSchema;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class CovModRefinedCodecTest {

    private static ZodException fail(Schema<?> s, Object input) {
        return assertThrows(ZodException.class, () -> s.parse(input));
    }

    @Test
    void refineAppliesMessageCodePathAndMessageFn() {
        var s = Z.string().refine(v -> v.length() > 3,
                RefineOption.message("too short"),
                RefineOption.code(IssueCode.TOO_SMALL),
                RefineOption.path("a", "b"));
        ZodIssue issue = fail(s, "ab").issues().get(0);
        assertEquals("too short", issue.message());
        assertEquals(IssueCode.TOO_SMALL, issue.code());
        assertEquals(List.of(PathSegment.property("a"), PathSegment.property("b")), issue.path());
        assertEquals("abcd", s.parse("abcd"));
    }

    @Test
    void refineMessageFnOverridesAndNullOrEmptyKeepsOriginal() {
        var dyn = Z.string().refine(v -> false, RefineOption.message("base"),
                RefineOption.messageFn(i -> "dyn:" + i.input()));
        assertEquals("dyn:x", fail(dyn, "x").issues().get(0).message());

        var nullFn = Z.string().refine(v -> false, RefineOption.message("base"),
                RefineOption.messageFn(i -> null));
        assertEquals("base", fail(nullFn, "x").issues().get(0).message());

        var emptyFn = Z.string().refine(v -> false, RefineOption.message("base"),
                RefineOption.messageFn(i -> ""));
        assertEquals("base", fail(emptyFn, "x").issues().get(0).message());
    }

    @Test
    void refineWithoutOptionsAndNullOptsUsesCustomCode() {
        var s = Z.int32().refine(v -> v > 0);
        ZodIssue issue = fail(s, -1).issues().get(0);
        assertEquals(IssueCode.CUSTOM, issue.code());
        assertTrue(issue.path().isEmpty());
        var nullOpts = Z.int32().refine(v -> v > 0, (RefineOption[]) null);
        assertEquals(IssueCode.CUSTOM, fail(nullOpts, -1).issues().get(0).code());
        var abort = Z.int32().refine(v -> v > 0, RefineOption.abort(true));
        assertEquals(1, fail(abort, -1).issues().size());
    }

    @Test
    void refineCtxSeesParseOptions() {
        var s = Z.string().refineCtx((opts, v) -> opts.isAbortEarly() || v.equals("x"));
        assertEquals("y", s.parse("y", ParseOptions.abortEarly(true)));
        fail(s, "y");
    }

    @Test
    void checkAddsIssuesAndPassesWhenEmptyOrNull() {
        var s = Z.string().check(v -> {
            if (v.isEmpty()) {
                return List.of(ZodIssue.builder(IssueCode.CUSTOM).message("empty").build(),
                        ZodIssue.builder(IssueCode.CUSTOM).message("empty2").build());
            }
            if (v.equals("n")) {
                return null;
            }
            return List.of();
        });
        List<ZodIssue> issues = fail(s, "").issues();
        assertEquals(2, issues.size());
        assertEquals("empty", issues.get(0).message());
        assertEquals("n", s.parse("n"));
        assertEquals("ok", s.parse("ok"));
    }

    @Test
    void superRefineCollectsMultipleIssuesAndPassesWhenNone() {
        var s = Z.string().superRefine((v, ctx) -> {
            if (v.length() < 3) {
                ctx.addCustomIssue("short");
                ctx.addIssue(ZodIssue.builder(IssueCode.CUSTOM).message("also"));
                ctx.addIssue(ZodIssue.builder(IssueCode.CUSTOM).message("third").build());
            }
        });
        assertEquals(3, fail(s, "a").issues().size());
        assertEquals("abc", s.parse("abc"));
    }

    @Test
    void chainedStepsRunAllUnlessAbortEarly() {
        var s = Z.string().refine(v -> false, RefineOption.message("one"))
                .refine(v -> false, RefineOption.message("two"));
        assertEquals(2, fail(s, "x").issues().size());
        ZodException e = assertThrows(ZodException.class, () -> s.parse("x", ParseOptions.abortEarly(true)));
        assertEquals(1, e.issues().size());
        assertEquals("one", e.issues().get(0).message());
    }

    @Test
    void innerFailureSkipsRefinements() {
        var called = new AtomicBoolean();
        var s = Z.string().refine(v -> {
            called.set(true);
            return true;
        });
        ZodException e = fail(s, 5);
        assertEquals(IssueCode.INVALID_TYPE, e.issues().get(0).code());
        assertFalse(called.get());
    }

    @Test
    void refinementHonorsCancellation() {
        var s = Z.string().refine(v -> true);
        var opts = ParseOptions.defaults().withCancelled(() -> true);
        assertThrows(ZodCancelledException.class, () -> s.parse("x", opts));
    }

    @Test
    void refinedUnwrapKindMetaAndErrorOverrides() {
        var base = Z.string();
        RefinedSchema<String> r = new RefinedSchema<>(base);
        assertSame(base, r.unwrap());
        assertEquals("x", r.parse("x"));
        assertEquals(NodeKind.CUSTOM, r.zodNode().kind());
        assertSame(base, ((UnwrappingNode) r.zodNode()).unwrap());

        var m = r.meta(b -> b.title("T"));
        assertEquals("T", m.getMeta().title());

        var withMsg = r.refine(v -> false).error("custom msg");
        assertEquals("custom msg", fail(withMsg, "x").issues().get(0).message());
        var withFn = r.refine(v -> false).errorFn(i -> "fn msg");
        assertEquals("fn msg", fail(withFn, "x").issues().get(0).message());
        assertThrows(NullPointerException.class, () -> new RefinedSchema<String>(null));
        assertThrows(NullPointerException.class, () -> r.check(null));
        assertThrows(NullPointerException.class, () -> r.refine(null));
        assertThrows(NullPointerException.class, () -> r.refineCtx(null));
        assertThrows(NullPointerException.class, () -> r.superRefine(null));
    }

    // ---- codecs ----

    @Test
    void codecDecodeFailureBecomesCustomIssue() {
        var c = Z.codec(Z.string(), Z.int32(), Integer::parseInt, i -> Integer.toString(i));
        ZodException e = fail(c, "abc");
        assertEquals(IssueCode.CUSTOM, e.issues().get(0).code());
        assertTrue(e.issues().get(0).message().contains("abc"));
        var nullMsg = Z.codec(Z.string(), Z.int32(), s -> {
            throw new IllegalStateException();
        }, i -> "x");
        assertEquals("Codec decode failed", fail(nullMsg, "a").issues().get(0).message());
        assertEquals(IssueCode.INVALID_TYPE, fail(c, 5).issues().get(0).code());
        var out = Z.codec(Z.string(), Z.int32().positive(), Integer::parseInt, i -> Integer.toString(i));
        assertEquals(IssueCode.TOO_SMALL, fail(out, "-1").issues().get(0).code());
    }

    @Test
    void codecWithoutOutSchemaReturnsDecodedDirectly() {
        var c = Z.<String, Integer>codec(Z.string(), null, s -> s.length(), i -> "x");
        assertEquals(3, c.parse("abc"));
        assertNull(c.outSchema());
        assertTrue(c.inSchema() != null);
    }

    @Test
    void codecEncodeErrorsAndCancellation() {
        var c = Z.codec(Z.string(), Z.int32(), Integer::parseInt, i -> Integer.toString(i));
        assertEquals("5", c.encode(5, null));
        assertEquals(5, c.decodeValue("5"));
        assertEquals(5, c.decodeValue("5", ParseOptions.defaults()));
        assertThrows(ZodCancelledException.class, () -> c.encode(1, ParseOptions.defaults().withCancelled(() -> true)));

        var throwsRt = Z.codec(Z.string(), Z.int32(), Integer::parseInt, i -> {
            throw new IllegalStateException("boom");
        });
        assertEquals("boom", assertThrows(ZodEncodeException.class, () -> throwsRt.encode(1)).getMessage());
        var throwsNoMsg = Z.codec(Z.string(), Z.int32(), Integer::parseInt, i -> {
            throw new IllegalStateException();
        });
        assertEquals("Failed to encode value",
                assertThrows(ZodEncodeException.class, () -> throwsNoMsg.encode(1)).getMessage());
        var throwsEnc = Z.codec(Z.string(), Z.int32(), Integer::parseInt, i -> {
            throw new ZodEncodeException("direct");
        });
        assertEquals("direct", assertThrows(ZodEncodeException.class, () -> throwsEnc.encode(1)).getMessage());

        var badEnc = Z.codec(Z.string().min(3), Z.int32(), Integer::parseInt, i -> Integer.toString(i));
        assertThrows(ZodException.class, () -> badEnc.encode(1));
        var oneWay = Z.codec(Z.string(), Z.int32(), Integer::parseInt, null);
        assertThrows(ZodEncodeException.class, () -> oneWay.encode(1));
    }

    @Test
    void codecInvertBranches() {
        var noOut = Z.<String, Integer>codec(Z.string(), null, s -> s.length(), i -> "x");
        assertThrows(IllegalStateException.class, noOut::invert);

        var oneWay = Z.codec(Z.string(), Z.int32(), Integer::parseInt, null);
        CodecSchema<Integer, String> inv = oneWay.invert();
        assertThrows(ZodException.class, () -> inv.parse("not an int"));
        ZodException e = assertThrows(ZodException.class, () -> inv.parse(3));
        assertEquals("Encode is unsupported for this transformation", e.issues().get(0).message());
    }

    @Test
    void codecMetaAndErrorOverrides() {
        var c = Z.codec(Z.string(), Z.int32(), Integer::parseInt, i -> Integer.toString(i));
        assertEquals("T", c.meta(b -> b.title("T")).getMeta().title());
        assertEquals("custom", fail(c.error("custom"), 5).issues().get(0).message());
        assertEquals("fn", fail(c.errorFn(i -> "fn"), 5).issues().get(0).message());
        assertThrows(NullPointerException.class, () -> Z.<String, Integer>codec(null, Z.int32(), Integer::parseInt, null));
        assertThrows(NullPointerException.class, () -> Z.codec(Z.string(), Z.int32(), null, null));
        assertEquals(NodeKind.CODEC, c.zodNode().kind());
    }

    @Test
    void codecDecodeHonorsCancellation() {
        var c = Z.codec(Z.string(), Z.int32(), Integer::parseInt, i -> Integer.toString(i));
        assertThrows(ZodCancelledException.class,
                () -> c.parse("1", ParseOptions.defaults().withCancelled(() -> true)));
    }

    // ---- recipes ----

    @Test
    void stringBoolBranches() {
        var def = Z.stringBool(null);
        assertEquals(Boolean.TRUE, def.parse("TRUE"));
        assertEquals(Boolean.FALSE, def.parse("0"));
        ZodException e = fail(def, "maybe");
        assertTrue(e.issues().get(0).message().contains("Invalid boolean string"));

        var empty = Z.stringBool(StringBoolOptions.of().withTruthy().withFalsy());
        assertEquals("true", empty.encode(true));
        assertEquals("false", empty.encode(false));
        fail(empty, "true");

        var cs = Z.stringBool(StringBoolOptions.of().withTruthy("Y").withFalsy("N").withCaseSensitive(true));
        assertEquals(Boolean.FALSE, cs.parse("N"));
        fail(cs, "y");
        fail(cs, "n");
    }

    @Test
    void codecRecipesRoundTrips() {
        CodecRecipes r = Z.codecs();
        assertSame(CodecRecipes.INSTANCE, r);

        Object json = r.jsonString().parse("{\"a\":true}");
        assertEquals(Map.of("a", true), json);
        assertEquals("{\"a\":1}", r.jsonString().encode(Map.of("a", 1)));
        fail(r.jsonString(), "{bad");

        byte[] bytes = "hi".getBytes(StandardCharsets.UTF_8);
        assertArrayEquals(bytes, r.base64Bytes().parse("aGk="));
        assertEquals("aGk=", r.base64Bytes().encode(bytes));
        fail(r.base64Bytes(), "!!!");

        assertEquals(12, r.stringInt().parse(" 12 "));
        assertEquals("12", r.stringInt().encode(12));
        fail(r.stringInt(), "1.5");

        assertEquals(1.5, r.stringNumber().parse(" 1.5"));
        assertEquals("1.5", r.stringNumber().encode(1.5));
        fail(r.stringNumber(), "x");

        assertEquals(Instant.ofEpochSecond(100), r.epochDate().parse(100L));
        assertEquals(Instant.ofEpochMilli(200_000_000_000L), r.epochDate().parse(200_000_000_000L));
        assertEquals(Instant.ofEpochSecond(-5), r.epochDate().parse(-5L));
        assertEquals(1000L, r.epochDate().encode(Instant.ofEpochSecond(1)));
    }
}
