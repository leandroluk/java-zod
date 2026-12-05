package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.internal.Absent;
import com.github.leandroluk.zod.internal.AbsentHandler;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.internal.ParseContextPool;
import com.github.leandroluk.zod.internal.UnwrappingNode;
import com.github.leandroluk.zod.schema.CatchSchema;
import com.github.leandroluk.zod.schema.DefaultSchema;
import com.github.leandroluk.zod.schema.NullableSchema;
import com.github.leandroluk.zod.schema.NullishSchema;
import com.github.leandroluk.zod.schema.OptionalSchema;
import com.github.leandroluk.zod.schema.PipeSchema;
import com.github.leandroluk.zod.schema.PrefaultSchema;
import com.github.leandroluk.zod.schema.PreprocessSchema;
import com.github.leandroluk.zod.schema.ReadonlySchema;
import com.github.leandroluk.zod.schema.TransformSchema;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class CovModWrappersTest {

    private static ZodException fail(Schema<?> s, Object input) {
        return assertThrows(ZodException.class, () -> s.parse(input));
    }

    /** Runs the schema's node directly with the given raw input (e.g. {@link Absent#INSTANCE}). */
    private static Object raw(Schema<?> s, Object input, List<ZodIssue> issuesOut) {
        ParseContext ctx = ParseContextPool.acquire(ParseOptions.defaults());
        try {
            Object out = InternalSchemaAccess.nodeOf(s).parse(ctx, input);
            issuesOut.addAll(ctx.issues());
            return out;
        } finally {
            ParseContextPool.release(ctx);
        }
    }

    private static Object rawAbsent(Schema<?> s, List<ZodIssue> issuesOut) {
        ParseContext ctx = ParseContextPool.acquire(ParseOptions.defaults());
        try {
            Node n = InternalSchemaAccess.nodeOf(s);
            Object out = ((AbsentHandler) n).parseAbsent(ctx);
            issuesOut.addAll(ctx.issues());
            return out;
        } finally {
            ParseContextPool.release(ctx);
        }
    }

    // ---- optional / nullable / nullish ----

    @Test
    void optionalSemantics() {
        OptionalSchema<String> s = Z.string().optional();
        assertEquals("a", s.parse("a"));
        assertThrows(ZodException.class, () -> s.parse(null));
        assertNull(raw(s, Absent.INSTANCE, new ArrayList<>()));
        assertNull(rawAbsent(s, new ArrayList<>()));
        assertEquals(NodeKind.OPTIONAL, s.zodNode().kind());
        assertEquals(Z.string().getClass(), s.unwrap().getClass());
        assertSame(s.unwrap(), ((UnwrappingNode) s.zodNode()).unwrap());
        assertEquals("T", s.meta(b -> b.title("T")).getMeta().title());
        assertEquals("m", fail(s.error("m"), 1).issues().get(0).message());
        assertEquals("f", fail(s.errorFn(i -> "f"), 1).issues().get(0).message());
        assertThrows(NullPointerException.class, () -> new OptionalSchema<String>(null));
    }

    @Test
    void nullableSemantics() {
        NullableSchema<String> s = Z.string().nullable();
        assertNull(s.parse(null));
        assertEquals("a", s.parse("a"));
        fail(s, 1);
        assertEquals(NodeKind.NULLABLE, s.zodNode().kind());
        assertSame(s.unwrap(), ((UnwrappingNode) s.zodNode()).unwrap());
        assertEquals("T", s.meta(b -> b.title("T")).getMeta().title());
        assertEquals("m", fail(s.error("m"), 1).issues().get(0).message());
        assertEquals("f", fail(s.errorFn(i -> "f"), 1).issues().get(0).message());
        assertThrows(NullPointerException.class, () -> new NullableSchema<String>(null));
    }

    @Test
    void nullishSemantics() {
        NullishSchema<String> s = Z.string().nullish();
        assertNull(s.parse(null));
        assertEquals("a", s.parse("a"));
        assertNull(raw(s, Absent.INSTANCE, new ArrayList<>()));
        assertNull(rawAbsent(s, new ArrayList<>()));
        fail(s, 1);
        assertEquals(NodeKind.NULLISH, s.zodNode().kind());
        assertSame(s.unwrap(), ((UnwrappingNode) s.zodNode()).unwrap());
        assertEquals("T", s.meta(b -> b.title("T")).getMeta().title());
        assertEquals("m", fail(s.error("m"), 1).issues().get(0).message());
        assertEquals("f", fail(s.errorFn(i -> "f"), 1).issues().get(0).message());
        assertThrows(NullPointerException.class, () -> new NullishSchema<String>(null));
    }

    // ---- default / prefault / catch ----

    @Test
    void defaultReplacesNullAndAbsentWithoutValidatingDefault() {
        DefaultSchema<String> s = Z.string().min(5).defaultValue("x");
        assertEquals("x", s.parse(null));
        assertEquals("x", raw(s, Absent.INSTANCE, new ArrayList<>()));
        assertEquals("x", rawAbsent(s, new ArrayList<>()));
        assertEquals("hello", s.parse("hello"));
        fail(s, "abc");
        assertFalse(s.isDynamic());
        assertEquals("x", s.staticDefault());
        assertEquals(NodeKind.DEFAULT, s.zodNode().kind());
        assertSame(s.unwrap(), ((UnwrappingNode) s.zodNode()).unwrap());
        assertEquals("T", s.meta(b -> b.title("T")).getMeta().title());
        assertEquals("m", fail(s.error("m"), "abc").issues().get(0).message());
        assertEquals("f", fail(s.errorFn(i -> "f"), "abc").issues().get(0).message());
        assertThrows(NullPointerException.class, () -> new DefaultSchema<String>(null, "x"));
    }

    @Test
    void defaultSupplierIsDynamicAndEvaluatedPerParse() {
        AtomicInteger n = new AtomicInteger();
        DefaultSchema<Integer> s = Z.int32().defaultFn(n::incrementAndGet);
        assertTrue(s.isDynamic());
        assertNull(s.staticDefault());
        assertEquals(1, s.parse(null));
        assertEquals(2, s.parse(null));
        assertEquals(3, rawAbsent(s, new ArrayList<>()));
        assertThrows(NullPointerException.class, () -> new DefaultSchema<Integer>(Z.int32(), (java.util.function.Supplier<Integer>) null));
    }

    @Test
    void prefaultFeedsFallbackThroughInnerSchema() {
        PrefaultSchema<String> s = Z.string().min(2).prefault("ok");
        assertEquals("ok", s.parse(null));
        assertEquals("ok", raw(s, Absent.INSTANCE, new ArrayList<>()));
        assertEquals("ok", rawAbsent(s, new ArrayList<>()));
        assertEquals("given", s.parse("given"));
        fail(s, "a");

        // an invalid prefault value is validated and rejected (unlike default)
        PrefaultSchema<String> bad = Z.string().min(5).prefault("x");
        assertEquals(IssueCode.TOO_SMALL, fail(bad, null).issues().get(0).code());
        List<ZodIssue> issues = new ArrayList<>();
        assertSame(ParseContext.FAILED, rawAbsent(bad, issues));
        assertEquals(1, issues.size());

    }

    @Test
    void prefaultSupplierAndWrapperApi() {
        AtomicInteger n = new AtomicInteger();
        PrefaultSchema<Integer> s = Z.int32().prefaultFn(n::incrementAndGet);
        assertEquals(1, s.parse(null));
        assertEquals(2, s.parse(null));
        assertEquals(NodeKind.PREFAULT, s.zodNode().kind());
        assertSame(s.unwrap(), ((UnwrappingNode) s.zodNode()).unwrap());
        assertEquals("T", s.meta(b -> b.title("T")).getMeta().title());
        assertEquals("m", fail(s.error("m"), "a").issues().get(0).message());
        assertEquals("f", fail(s.errorFn(i -> "f"), "a").issues().get(0).message());
        assertThrows(NullPointerException.class, () -> new PrefaultSchema<Integer>(null, 1));
        assertThrows(NullPointerException.class,
                () -> new PrefaultSchema<Integer>(Z.int32(), (java.util.function.Supplier<Integer>) null));
    }

    @Test
    void catchReturnsFallbackAndDropsIssues() {
        CatchSchema<Integer> s = Z.int32().positive().catchValue(-1);
        assertEquals(5, s.parse(5));
        assertEquals(-1, s.parse("nope"));
        assertEquals(-1, s.parse(0));
        assertEquals(-1, s.safeParse("nope").getOrThrow());
        // null is validated by inner (not treated as absent)
        assertEquals(-1, s.parse(null));
    }

    @Test
    void catchFnReceivesCapturedIssuesAndAbsentRequiredIssue() {
        List<List<ZodIssue>> seen = new ArrayList<>();
        CatchSchema<Integer> s = Z.int32().catchFn(issues -> {
            seen.add(issues);
            return issues.size();
        });
        assertEquals(1, s.parse("x"));
        assertEquals(IssueCode.INVALID_TYPE, seen.get(0).get(0).code());

        List<ZodIssue> after = new ArrayList<>();
        assertEquals(1, raw(s, Absent.INSTANCE, after));
        assertTrue(after.isEmpty());
        ZodIssue req = seen.get(1).get(0);
        assertEquals(IssueCode.INVALID_TYPE, req.code());
        assertEquals("required", req.expected());
        assertFalse(req.message().isEmpty());
        assertEquals(1, rawAbsent(s, new ArrayList<>()));
    }

    @Test
    void catchWithinObjectHandlesMissingAndInvalidKeys() {
        var obj = Z.object(b -> {
            b.field("a", Z.int32().catchValue(7));
            b.field("b", Z.int32().defaultValue(8));
            b.field("c", Z.int32().prefault(9));
        });
        Map<String, Object> in = new LinkedHashMap<>();
        in.put("b", null);
        Map<String, Object> out = obj.parse(in);
        assertEquals(7, out.get("a"));
        assertEquals(8, out.get("b"));
        assertEquals(9, out.get("c"));
    }

    @Test
    void catchWrapperApi() {
        CatchSchema<Integer> s = Z.int32().catchValue(0);
        assertEquals(NodeKind.CATCH, s.zodNode().kind());
        assertSame(s.unwrap(), ((UnwrappingNode) s.zodNode()).unwrap());
        assertEquals("T", s.meta(b -> b.title("T")).getMeta().title());
        assertEquals(0, s.error("m").parse("a"));
        assertEquals(0, s.errorFn(i -> "f").parse("a"));
        assertThrows(NullPointerException.class, () -> new CatchSchema<Integer>(null, 1));
        assertThrows(NullPointerException.class,
                () -> new CatchSchema<Integer>(Z.int32(), (java.util.function.Function<List<ZodIssue>, Integer>) null));
    }

    // ---- readonly ----

    @Test
    void readonlyMarksMetaAndDelegatesParsing() {
        ReadonlySchema<String> s = Z.string().readonly();
        assertTrue(s.getMeta().readOnly());
        assertEquals("a", s.parse("a"));
        fail(s, 1);
        assertEquals(NodeKind.READONLY, s.zodNode().kind());
        assertSame(s.unwrap(), ((UnwrappingNode) s.zodNode()).unwrap());
        ReadonlySchema<String> m = s.meta(b -> b.title("T").readOnly(false));
        assertEquals("T", m.getMeta().title());
        assertTrue(m.getMeta().readOnly());
        assertEquals("m", fail(s.error("m"), 1).issues().get(0).message());
        assertEquals("f", fail(s.errorFn(i -> "f"), 1).issues().get(0).message());
        assertThrows(NullPointerException.class, () -> new ReadonlySchema<String>(null));
        List<String> list = Z.string().array().readonly().parse(List.of("a", "b"));
        assertEquals(List.of("a", "b"), list);
    }

    // ---- transform / pipe / preprocess ----

    @Test
    void transformMapsAndReportsThrownErrors() {
        TransformSchema<String, Integer> s = Z.string().transform(Integer::parseInt);
        assertEquals(12, s.parse("12"));
        ZodException e = fail(s, "zz");
        assertEquals(IssueCode.CUSTOM, e.issues().get(0).code());
        assertTrue(e.issues().get(0).message().contains("zz"));
        assertEquals("zz", e.issues().get(0).input());
        assertEquals(IssueCode.INVALID_TYPE, fail(s, 5).issues().get(0).code());

        var noMsg = Z.string().transform(v -> {
            throw new IllegalStateException();
        });
        assertEquals("IllegalStateException", fail(noMsg, "a").issues().get(0).message());
    }

    @Test
    void transformWrapperApi() {
        TransformSchema<String, Integer> s = Z.string().transform(String::length);
        assertEquals(NodeKind.TRANSFORM, s.zodNode().kind());
        assertSame(s.input(), ((UnwrappingNode) s.zodNode()).unwrap());
        assertEquals("T", s.meta(b -> b.title("T")).getMeta().title());
        assertEquals("m", fail(s.error("m"), 1).issues().get(0).message());
        assertEquals("f", fail(s.errorFn(i -> "f"), 1).issues().get(0).message());
        assertThrows(NullPointerException.class, () -> new TransformSchema<String, Integer>(null, String::length));
        assertThrows(NullPointerException.class, () -> new TransformSchema<String, Integer>(Z.string(), null));
    }

    @Test
    void pipePassesLeftOutputToRightAndStopsOnLeftFailure() {
        PipeSchema<Integer, Integer> s = Z.string().transform(Integer::parseInt).pipe(Z.int32().positive());
        assertEquals(5, s.parse("5"));
        assertEquals(IssueCode.TOO_SMALL, fail(s, "-5").issues().get(0).code());
        ZodException leftFail = fail(s, 3);
        assertEquals(1, leftFail.issues().size());
        assertEquals(IssueCode.INVALID_TYPE, leftFail.issues().get(0).code());
        assertEquals(NodeKind.PIPE, s.zodNode().kind());
        assertTrue(s.input() != null);
        assertTrue(s.output() != null);
        assertEquals("T", s.meta(b -> b.title("T")).getMeta().title());
        assertEquals("m", fail(s.error("m"), "-5").issues().get(0).message());
        assertEquals("f", fail(s.errorFn(i -> "f"), "-5").issues().get(0).message());
        assertThrows(NullPointerException.class, () -> new PipeSchema<String, String>(null, Z.string()));
        assertThrows(NullPointerException.class, () -> new PipeSchema<String, String>(Z.string(), null));
    }

    @Test
    void preprocessRunsBeforeInnerSchema() {
        PreprocessSchema<Integer> s = Z.preprocess(v -> v instanceof String str ? Integer.parseInt(str.trim()) : v, Z.int32());
        assertEquals(4, s.parse(" 4 "));
        assertEquals(4, s.parse(4));
        fail(s, true);
        assertEquals(NodeKind.CUSTOM, s.zodNode().kind());
        assertSame(s.unwrap(), ((UnwrappingNode) s.zodNode()).unwrap());
        assertEquals("T", s.meta(b -> b.title("T")).getMeta().title());
        assertEquals("m", fail(s.error("m"), true).issues().get(0).message());
        assertEquals("f", fail(s.errorFn(i -> "f"), true).issues().get(0).message());
        assertThrows(NullPointerException.class, () -> new PreprocessSchema<Integer>(null, Z.int32()));
        assertThrows(NullPointerException.class, () -> new PreprocessSchema<Integer>(v -> v, null));
    }
}
