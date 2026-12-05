package com.github.leandroluk.zod.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.AnySchema;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Locales;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.ParseOptions;
import com.github.leandroluk.zod.PathSegment;
import com.github.leandroluk.zod.TestRegistrySupport;
import com.github.leandroluk.zod.Z;
import com.github.leandroluk.zod.ZodCancelledException;
import com.github.leandroluk.zod.ZodIssue;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class CovCoreInternalTest {

    @AfterEach
    void cleanup() {
        TestRegistrySupport.reset();
    }

    private static ZodIssue raw(IssueCode code) {
        return ZodIssue.builder(code).build();
    }

    // ---- Absent ----

    @Test
    void absentSentinel() {
        assertSame(Absent.INSTANCE, Absent.INSTANCE);
        assertEquals("<absent>", Absent.INSTANCE.toString());
    }

    // ---- ErrorOverride ----

    @Test
    void errorOverrideResolution() {
        ZodIssue issue = ZodIssue.builder(IssueCode.CUSTOM).message("orig").build();
        assertEquals("m", ErrorOverride.ofMessage("m").resolve(issue));
        assertEquals("", ErrorOverride.ofMessage(null).resolve(issue));
        assertEquals("", ErrorOverride.ofMessage("").resolve(issue));
        assertFalse(ErrorOverride.ofMessage("m").abort());
        assertNull(ErrorOverride.ofMessage("m").messageFn());
        assertEquals("fn:orig", ErrorOverride.ofFunction(i -> "fn:" + i.message()).resolve(issue));
        assertThrows(NullPointerException.class, () -> ErrorOverride.ofFunction(null));
        // function returning null or empty falls through to the static message
        assertEquals("static", new ErrorOverride("static", i -> null, false).resolve(issue));
        assertEquals("static", new ErrorOverride("static", i -> "", false).resolve(issue));
        assertEquals("", new ErrorOverride(null, i -> "", true).resolve(issue));
        assertEquals("fn", new ErrorOverride("static", i -> "fn", true).resolve(issue));
    }

    // ---- InternalSchemaAccess ----

    @Test
    void internalSchemaAccess() {
        var s = Z.string();
        assertSame(s.zodNode(), InternalSchemaAccess.nodeOf(s));
        assertEquals(NodeKind.STRING, InternalSchemaAccess.nodeOf(s).kind());
        IllegalArgumentException anon = assertThrows(IllegalArgumentException.class,
                () -> InternalSchemaAccess.nodeOf((AnySchema) () -> Meta.EMPTY));
        assertTrue(anon.getMessage().startsWith("Unsupported schema implementation: "));
        IllegalArgumentException nul = assertThrows(IllegalArgumentException.class,
                () -> InternalSchemaAccess.nodeOf(null));
        assertEquals("Unsupported schema implementation: null", nul.getMessage());
    }

    // ---- ErrorNode ----

    @Test
    void errorNodeAppliesAndRestoresSchemaOverride() {
        ErrorOverride outer = ErrorOverride.ofMessage("outer");
        ErrorOverride inner = ErrorOverride.ofMessage("inner");
        ParseContext ctx = ParseContextPool.acquire(ParseOptions.defaults());
        try {
            ctx.setSchemaError(outer, 7);
            Node probe = new Node() {
                @Override
                public Object parse(ParseContext c, Object input) {
                    assertSame(inner, c.getSchemaError());
                    assertEquals(c.pathLength(), c.getSchemaErrorDepth());
                    return "probe:" + input;
                }

                @Override
                public NodeKind kind() {
                    return NodeKind.CUSTOM;
                }
            };
            ErrorNode node = new ErrorNode(probe, inner);
            assertSame(probe, node.inner());
            assertSame(inner, node.override());
            assertEquals(NodeKind.CUSTOM, node.kind());
            ctx.pushKey("k");
            assertEquals("probe:1", node.parse(ctx, 1));
            assertSame(outer, ctx.getSchemaError());
            assertEquals(7, ctx.getSchemaErrorDepth());

            Node boom = new Node() {
                @Override
                public Object parse(ParseContext c, Object input) {
                    throw new IllegalStateException("x");
                }

                @Override
                public NodeKind kind() {
                    return NodeKind.UNKNOWN;
                }
            };
            assertThrows(IllegalStateException.class, () -> new ErrorNode(boom, inner).parse(ctx, 1));
            assertSame(outer, ctx.getSchemaError());
            assertEquals(7, ctx.getSchemaErrorDepth());
        } finally {
            ParseContextPool.release(ctx);
        }
    }

    // ---- ParseContextPool ----

    @Test
    void poolReusesContextsAndBoundsItsSize() {
        ParseContextPool.release(null);
        ParseContext a = ParseContextPool.acquire(null);
        assertTrue(a.options() == ParseOptions.defaults());
        a.pushKey("x");
        a.addIssue(raw(IssueCode.CUSTOM));
        ParseContextPool.release(a);
        assertNull(a.options());
        assertEquals(0, a.pathLength());
        assertFalse(a.hasIssues());

        ParseContext b = ParseContextPool.acquire(ParseOptions.abortEarly(true));
        assertSame(a, b);
        assertTrue(b.isAbortEarly());
        ParseContextPool.release(b);

        // release far more than the cap; excess instances are dropped
        List<ParseContext> held = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            held.add(ParseContextPool.acquire(ParseOptions.defaults()));
        }
        for (ParseContext c : held) {
            ParseContextPool.release(c);
        }
        int reused = 0;
        List<ParseContext> again = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            ParseContext c = ParseContextPool.acquire(ParseOptions.defaults());
            again.add(c);
            if (held.contains(c)) {
                reused++;
            }
        }
        assertEquals(128, reused);
        again.forEach(ParseContextPool::release);
    }

    // ---- ParseContext ----

    @Test
    void parseContextInitUsesOptions() {
        ParseContext ctx = ParseContextPool.acquire(ParseOptions.locale("pt-BR").withAbortEarly(true));
        try {
            assertSame(Locales.PT_BR, ctx.locale());
            assertTrue(ctx.isAbortEarly());
            assertEquals(ParseDirection.PARSE, ctx.direction());
            ctx.setDirection(ParseDirection.ENCODE);
            assertEquals(ParseDirection.ENCODE, ctx.direction());
        } finally {
            ParseContextPool.release(ctx);
        }
        ParseContext fresh = ParseContextPool.acquire(ParseOptions.defaults());
        try {
            assertEquals(ParseDirection.PARSE, fresh.direction());
            assertSame(Locales.EN, fresh.locale());
        } finally {
            ParseContextPool.release(fresh);
        }
    }

    @Test
    void pathStackInlineAndSpill() {
        ParseContext ctx = ParseContextPool.acquire(ParseOptions.defaults());
        try {
            ctx.popPath(); // underflow is a no-op
            assertEquals(0, ctx.pathLength());
            assertEquals(List.of(), ctx.currentPath());

            // mix of key / index / segment pushes crossing the inline boundary
            ctx.pushKey("a");
            ctx.pushIndex(1);
            ctx.pushSegment(PathSegment.property("b"));
            ctx.pushSegment(PathSegment.index(2));
            ctx.pushKey("c");
            ctx.pushIndex(3);
            ctx.pushSegment(PathSegment.property("d"));
            ctx.pushSegment(PathSegment.index(4));
            assertEquals(8, ctx.pathLength());
            ctx.pushKey("spillKey");
            ctx.pushIndex(9);
            ctx.pushSegment(PathSegment.property("spillSeg"));
            ctx.pushSegment(PathSegment.index(10));
            assertEquals(12, ctx.pathLength());
            assertEquals("a[1].b[2].c[3].d[4].spillKey[9].spillSeg[10]", PathSegment.formatPath(ctx.currentPath()));

            ctx.popPath();
            ctx.popPath();
            ctx.popPath();
            ctx.popPath();
            assertEquals(8, ctx.pathLength());
            ctx.popPath();
            assertEquals("a[1].b[2].c[3].d", PathSegment.formatPath(ctx.currentPath()));
            // a popped inline slot that is reused as a different segment kind reads back correctly
            ctx.pushIndex(7);
            assertEquals("a[1].b[2].c[3].d[7]", PathSegment.formatPath(ctx.currentPath()));
        } finally {
            ParseContextPool.release(ctx);
        }
    }

    @Test
    void addIssueResolvesPathAndMessage() {
        ParseContext ctx = ParseContextPool.acquire(ParseOptions.defaults());
        try {
            ctx.pushKey("field");
            ctx.addIssue(raw(IssueCode.INVALID_VALUE));
            ZodIssue first = ctx.issues().getFirst();
            assertEquals(List.of(PathSegment.property("field")), first.path());
            assertEquals("Invalid value", first.message());

            // an issue that already has a path keeps it; an explicit message is not replaced
            ctx.addIssue(ZodIssue.builder(IssueCode.CUSTOM).path(List.of(PathSegment.index(0))).message("keep"));
            ZodIssue second = ctx.issues().get(1);
            assertEquals(List.of(PathSegment.index(0)), second.path());
            assertEquals("keep", second.message());

            ctx.popPath();
            ctx.addIssue(raw(IssueCode.INVALID_VALUE));
            assertEquals(List.of(), ctx.issues().get(2).path());
            assertEquals(3, ctx.issueCount());
            assertTrue(ctx.hasIssues());
        } finally {
            ParseContextPool.release(ctx);
        }
    }

    @Test
    void customMessagePrecedence() {
        ZodIssue custom = raw(IssueCode.CUSTOM);

        // 1. check override wins over everything
        ParseContext ctx = ParseContextPool.acquire(ParseOptions.defaults().withErrorMapper(i -> "options"));
        try {
            Z.config().useError(i -> "global");
            ctx.setSchemaError(ErrorOverride.ofMessage("schema"), 0);
            ctx.setCheckError(ErrorOverride.ofMessage("check"));
            assertEquals(ErrorOverride.ofMessage("check"), ctx.getCheckError());
            ctx.addIssue(custom);
            assertEquals("check", ctx.issues().getLast().message());

            // 2. check override producing nothing falls through to the schema override at matching depth
            ctx.setCheckError(ErrorOverride.ofMessage(null));
            ctx.addIssue(custom);
            assertEquals("schema", ctx.issues().getLast().message());

            // 3. schema override at another depth is skipped -> options mapper
            ctx.pushKey("deeper");
            ctx.addIssue(custom);
            assertEquals("options", ctx.issues().getLast().message());
            ctx.popPath();

            // schema override resolving to empty falls through as well
            ctx.setSchemaError(ErrorOverride.ofMessage(""), 0);
            ctx.addIssue(custom);
            assertEquals("options", ctx.issues().getLast().message());
        } finally {
            ParseContextPool.release(ctx);
        }

        // 4. options mapper returning null/empty falls through to the global mapper
        ParseContext c2 = ParseContextPool.acquire(ParseOptions.defaults().withErrorMapper(i -> null));
        try {
            c2.addIssue(custom);
            assertEquals("global", c2.issues().getLast().message());
        } finally {
            ParseContextPool.release(c2);
        }
        ParseContext c2b = ParseContextPool.acquire(ParseOptions.defaults().withErrorMapper(i -> ""));
        try {
            c2b.addIssue(custom);
            assertEquals("global", c2b.issues().getLast().message());
        } finally {
            ParseContextPool.release(c2b);
        }

        // 5. global mapper returning empty/null falls back to the locale text
        Z.config().useError(i -> "");
        ParseContext c3 = ParseContextPool.acquire(ParseOptions.defaults());
        try {
            c3.addIssue(custom);
            assertEquals("Invalid input", c3.issues().getLast().message());
        } finally {
            ParseContextPool.release(c3);
        }
        Z.config().useError(i -> null);
        ParseContext c4 = ParseContextPool.acquire(ParseOptions.defaults());
        try {
            c4.addIssue(custom);
            assertEquals("Invalid input", c4.issues().getLast().message());
        } finally {
            ParseContextPool.release(c4);
        }
        Z.config().useError(null);
        ParseContext c5 = ParseContextPool.acquire(ParseOptions.defaults());
        try {
            c5.addIssue(custom);
            assertEquals("Invalid input", c5.issues().getLast().message());
        } finally {
            ParseContextPool.release(c5);
        }
    }

    @Test
    void issueListHelpers() {
        ParseContext ctx = ParseContextPool.acquire(ParseOptions.abortEarly(true));
        try {
            assertFalse(ctx.shouldAbort());
            assertEquals(List.of(), ctx.copyIssuesFrom(0));
            ctx.addIssue(ZodIssue.builder(IssueCode.CUSTOM).message("a"));
            ctx.addIssue(ZodIssue.builder(IssueCode.CUSTOM).message("b"));
            ctx.addIssue(ZodIssue.builder(IssueCode.CUSTOM).message("c"));
            assertTrue(ctx.shouldAbort());
            assertEquals(3, ctx.copyIssuesFrom(0).size());
            assertEquals(List.of("b", "c"), ctx.copyIssuesFrom(1).stream().map(ZodIssue::message).toList());
            assertEquals(List.of(), ctx.copyIssuesFrom(3));
            assertEquals(List.of(), ctx.copyIssuesFrom(10));
            ctx.truncateIssues(1);
            assertEquals(1, ctx.issueCount());
            ctx.truncateIssues(5);
            assertEquals(1, ctx.issueCount());
            ctx.truncateIssues(0);
            assertFalse(ctx.hasIssues());
            assertFalse(ctx.shouldAbort());
        } finally {
            ParseContextPool.release(ctx);
        }
        ParseContext lenient = ParseContextPool.acquire(ParseOptions.abortEarly(false));
        try {
            lenient.addIssue(raw(IssueCode.CUSTOM));
            assertFalse(lenient.shouldAbort());
        } finally {
            ParseContextPool.release(lenient);
        }
    }

    @Test
    void checkBookkeeping() {
        ParseContext ctx = ParseContextPool.acquire(ParseOptions.defaults());
        try {
            ErrorOverride abort = new ErrorOverride("m", null, true);
            ErrorOverride noAbort = ErrorOverride.ofMessage("m");
            int start = ctx.beginCheck(abort);
            assertEquals(0, start);
            assertSame(abort, ctx.getCheckError());
            assertFalse(ctx.endCheck(start, abort));
            assertNull(ctx.getCheckError());

            start = ctx.beginCheck(abort);
            ctx.addIssue(raw(IssueCode.CUSTOM));
            assertTrue(ctx.endCheck(start, abort));

            start = ctx.beginCheck(noAbort);
            ctx.addIssue(raw(IssueCode.CUSTOM));
            assertFalse(ctx.endCheck(start, noAbort));

            start = ctx.beginCheck(null);
            ctx.addIssue(raw(IssueCode.CUSTOM));
            assertFalse(ctx.endCheck(start, null));
        } finally {
            ParseContextPool.release(ctx);
        }
    }

    @Test
    void checkCancelledStates() {
        // a context that is not initialised has no options and never cancels
        ParseContext bare = new ParseContext();
        bare.checkCancelled();
        // without options the global mapper alone still resolves a message
        Z.config().useError(i -> "bare-global");
        bare.addIssue(raw(IssueCode.CUSTOM));
        assertEquals("bare-global", bare.issues().getFirst().message());

        ParseContext cancelled = ParseContextPool.acquire(ParseOptions.defaults().withCancelled(() -> true));
        try {
            ZodCancelledException ex = assertThrows(ZodCancelledException.class, cancelled::checkCancelled);
            assertEquals("Validation cancelled", ex.getMessage());
        } finally {
            ParseContextPool.release(cancelled);
        }
        ParseContext plain = ParseContextPool.acquire(ParseOptions.defaults());
        try {
            plain.checkCancelled();
        } finally {
            ParseContextPool.release(plain);
        }
    }
}
