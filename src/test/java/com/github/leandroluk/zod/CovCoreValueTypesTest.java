package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.internal.ParseContextPool;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class CovCoreValueTypesTest {

    @AfterEach
    void cleanup() {
        TestRegistrySupport.reset();
    }

    // ---- Nullable ----

    @Test
    void nullableBehaviour() {
        Nullable<String> present = Nullable.of("x");
        Nullable<String> nul = Nullable.of(null);
        assertSame(Nullable.ofNull(), nul);
        assertTrue(nul.isNull());
        assertFalse(nul.isPresent());
        assertTrue(present.isPresent());
        assertFalse(present.isNull());
        assertEquals("x", present.value());
        assertThrows(NoSuchElementException.class, nul::value);
        assertEquals("x", present.orElse("y"));
        assertEquals("y", nul.orElse("y"));
        assertEquals("x", present.orElseGet(() -> "z"));
        assertEquals("z", nul.orElseGet(() -> "z"));
        assertThrows(NullPointerException.class, () -> present.orElseGet(null));
        assertEquals(Nullable.of(1), present.map(String::length));
        assertTrue(nul.map(String::length).isNull());
        assertTrue(present.map(s -> (Integer) null).isNull());
        assertThrows(NullPointerException.class, () -> present.map(null));
        assertEquals(Optional.of("x"), present.toOptional());
        assertEquals(Optional.empty(), nul.toOptional());
        assertEquals(present, present);
        assertEquals(present, Nullable.of("x"));
        assertNotEquals(present, Nullable.of("y"));
        assertNotEquals(present, nul);
        assertNotEquals(present, "x");
        assertEquals(Nullable.of("x").hashCode(), present.hashCode());
        assertEquals(0, nul.hashCode());
        assertEquals("Nullable.of(x)", present.toString());
        assertEquals("Nullable.ofNull()", nul.toString());
    }

    // ---- Option ----

    @Test
    void optionBehaviour() {
        Option<String> some = Option.some("x");
        Option<String> none = Option.none();
        assertSame(Option.none(), none);
        assertTrue(some.isSome());
        assertFalse(some.isNone());
        assertTrue(none.isNone());
        assertFalse(none.isSome());
        assertEquals("x", some.value());
        assertThrows(NoSuchElementException.class, none::value);
        assertEquals("x", some.orElse("y"));
        assertEquals("y", none.orElse("y"));
        assertEquals("x", some.orElseGet(() -> "z"));
        assertEquals("z", none.orElseGet(() -> "z"));
        assertThrows(NullPointerException.class, () -> some.orElseGet(null));
        assertEquals(Option.some(1), some.map(String::length));
        assertTrue(none.map(String::length).isNone());
        assertThrows(NullPointerException.class, () -> some.map(null));
        assertEquals(Optional.of("x"), some.toOptional());
        assertEquals(Optional.empty(), Option.some(null).toOptional());
        assertEquals(Optional.empty(), none.toOptional());
        assertEquals(some, some);
        assertEquals(some, Option.some("x"));
        assertNotEquals(some, Option.some("y"));
        assertNotEquals(some, none);
        assertNotEquals(some, "x");
        assertEquals(Option.some("x").hashCode(), some.hashCode());
        assertEquals(0, none.hashCode());
        assertEquals("Option.some(x)", some.toString());
        assertEquals("Option.none()", none.toString());
    }

    // ---- Meta / MetaBuilder ----

    @Test
    void metaRecordNormalisationAndWithers() {
        Meta m = new Meta(null, null, null, null, false, false, null);
        assertEquals("", m.id());
        assertEquals("", m.title());
        assertEquals("", m.description());
        assertEquals(List.of(), m.examples());
        assertEquals(Map.of(), m.custom());
        assertTrue(m.isEmpty());
        assertTrue(Meta.EMPTY.isEmpty());

        assertFalse(new Meta("i", "", "", List.of(), false, false, Map.of()).isEmpty());
        assertFalse(new Meta("", "t", "", List.of(), false, false, Map.of()).isEmpty());
        assertFalse(new Meta("", "", "d", List.of(), false, false, Map.of()).isEmpty());
        assertFalse(new Meta("", "", "", List.of(1), false, false, Map.of()).isEmpty());
        assertFalse(new Meta("", "", "", List.of(), true, false, Map.of()).isEmpty());
        assertFalse(new Meta("", "", "", List.of(), false, true, Map.of()).isEmpty());
        assertFalse(new Meta("", "", "", List.of(), false, false, Map.of("k", 1)).isEmpty());

        ErrorOverride eo = ErrorOverride.ofMessage("boom");
        Object lineage = new Object();
        Meta ro = Meta.EMPTY.withReadOnly(true);
        assertTrue(ro.readOnly());
        Meta withEo = ro.withErrorOverride(eo);
        assertSame(eo, withEo.errorOverride());
        assertTrue(withEo.readOnly());
        Meta withLineage = withEo.withLineage(lineage);
        assertSame(lineage, withLineage.lineage());
        assertSame(eo, withLineage.errorOverride());
        assertFalse(withLineage.defaultId());
    }

    @Test
    void metaBuilderFluentApi() {
        MetaBuilder b = new MetaBuilder(null);
        Meta built = b.id("cov-id-a")
                .title("T")
                .describe("D")
                .examples(1, "two")
                .examples((Object[]) null)
                .deprecated(true)
                .readOnly(true)
                .custom("k", "v")
                .build();
        assertEquals("cov-id-a", built.id());
        assertEquals("T", built.title());
        assertEquals("D", built.description());
        assertEquals(List.of(1, "two"), built.examples());
        assertTrue(built.deprecated());
        assertTrue(built.readOnly());
        assertEquals(Map.of("k", "v"), built.custom());
        assertThrows(NullPointerException.class, () -> new MetaBuilder(null).custom(null, 1));

        Meta d2 = new MetaBuilder(built).description("D2").build();
        assertEquals("D2", d2.description());
        assertEquals("T", d2.title());
        assertEquals(List.of(1, "two"), d2.examples());

        assertEquals("", new MetaBuilder(built).title(null).build().title());
        assertEquals("", new MetaBuilder(built).describe(null).build().description());
        assertEquals("", new MetaBuilder(built).id(null).build().id());

        Meta reset = new MetaBuilder(built).reset().build();
        assertTrue(reset.isEmpty());
        assertNull(reset.errorOverride());
        assertNull(reset.lineage());
        assertFalse(reset.defaultId());
    }

    @Test
    void metaBuilderIdClearsLineageOnlyWhenIdChanges() {
        Object lineage = new Object();
        Meta base = new Meta("same", "", "", List.of(), false, false, Map.of(), null, lineage, true);
        Meta same = new MetaBuilder(base).id("same").build();
        assertSame(lineage, same.lineage());
        assertFalse(same.defaultId());
        Meta changed = new MetaBuilder(base).id("other").build();
        assertNull(changed.lineage());
        assertEquals("other", changed.id());
    }

    // ---- BaseSchema.applyMeta via a real schema, SchemaIdRegistry ----

    @Test
    void schemaIdRegistryRejectsDuplicatesAcrossLineages() {
        Object a = new Object();
        SchemaIdRegistry.register("cov-reg", a);
        SchemaIdRegistry.register("cov-reg", a);
        SchemaIdRegistry.register(null, a);
        SchemaIdRegistry.register("", a);
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> SchemaIdRegistry.register("cov-reg", new Object()));
        assertTrue(ex.getMessage().contains("cov-reg"));
        SchemaIdRegistry.clearForTest();
        SchemaIdRegistry.register("cov-reg", new Object());
    }

    @Test
    void schemaMetaIdsRegisterThroughApplyMeta() {
        var s1 = Z.string().meta(m -> m.id("cov-meta-id"));
        assertEquals("cov-meta-id", s1.getMeta().id());
        assertNotNull(s1.getMeta().lineage());
        // same lineage re-registers fine
        var s1b = s1.meta(m -> m.title("again"));
        assertEquals("cov-meta-id", s1b.getMeta().id());
        assertThrows(IllegalStateException.class, () -> Z.string().meta(m -> m.id("cov-meta-id")));
        assertThrows(NullPointerException.class, () -> Z.string().meta(null));
        // empty id never registers
        var anon = Z.string().meta(m -> m.title("t"));
        assertNull(anon.getMeta().lineage());
    }

    private static void assertNotNull(Object o) {
        assertTrue(o != null);
    }

    // ---- PathSegment ----

    @Test
    void pathSegments() {
        PathSegment p = PathSegment.property("a");
        PathSegment i = PathSegment.index(3);
        assertFalse(p.isIndex());
        assertTrue(i.isIndex());
        assertEquals("a", p.key());
        assertEquals("", i.key());
        assertEquals(0, p.indexValue());
        assertEquals(3, i.indexValue());
        assertEquals("a", p.toString());
        assertEquals("3", i.toString());
        assertThrows(NullPointerException.class, () -> PathSegment.property(null));
        assertEquals("", PathSegment.formatPath(null));
        assertEquals("", PathSegment.formatPath(List.of()));
        assertEquals("a[3].b[0][1]", PathSegment.formatPath(List.of(
                PathSegment.property("a"), PathSegment.index(3), PathSegment.property("b"),
                PathSegment.index(0), PathSegment.index(1))));
        assertEquals("[0].x", PathSegment.formatPath(List.of(PathSegment.index(0), PathSegment.property("x"))));
        assertEquals(new PathSegment.Index(2), PathSegment.index(2));
        assertEquals(new PathSegment.Property("k"), PathSegment.property("k"));
    }

    // ---- ErrorTreeNode / FlattenedErrors ----

    @Test
    void errorTreeNodeAndFlattenedErrorsNormalizeNulls() {
        ErrorTreeNode n = new ErrorTreeNode(null, null, null);
        assertEquals(List.of(), n.errors());
        assertEquals(Map.of(), n.properties());
        assertEquals(Map.of(), n.items());
        ErrorTreeNode full = new ErrorTreeNode(List.of("e"), Map.of("p", n), Map.of(1, n));
        assertEquals(List.of("e"), full.errors());
        assertSame(n, full.properties().get("p"));
        assertSame(n, full.items().get(1));

        FlattenedErrors f = new FlattenedErrors(null, null);
        assertEquals(List.of(), f.formErrors());
        assertEquals(Map.of(), f.fieldErrors());
        FlattenedErrors f2 = new FlattenedErrors(List.of("x"), Map.of("a", List.of("y")));
        assertEquals(List.of("x"), f2.formErrors());
        assertEquals(List.of("y"), f2.fieldErrors().get("a"));
    }

    // ---- Options records ----

    @Test
    void stringBoolOptions() {
        assertSame(StringBoolOptions.DEFAULT, StringBoolOptions.of());
        StringBoolOptions nulls = new StringBoolOptions(null, null, true);
        assertEquals(StringBoolOptions.DEFAULT.truthy(), nulls.truthy());
        assertEquals(StringBoolOptions.DEFAULT.falsy(), nulls.falsy());
        assertTrue(nulls.caseSensitive());
        StringBoolOptions t = StringBoolOptions.DEFAULT.withTruthy("si", "sim");
        assertEquals(List.of("si", "sim"), t.truthy());
        assertEquals(StringBoolOptions.DEFAULT.falsy(), t.falsy());
        StringBoolOptions f = StringBoolOptions.DEFAULT.withFalsy("nao");
        assertEquals(List.of("nao"), f.falsy());
        assertTrue(StringBoolOptions.DEFAULT.withCaseSensitive(true).caseSensitive());
        assertThrows(NullPointerException.class, () -> StringBoolOptions.DEFAULT.withTruthy((String[]) null));
        assertThrows(NullPointerException.class, () -> StringBoolOptions.DEFAULT.withFalsy((String[]) null));
    }

    @Test
    void isoDateTimeOptions() {
        assertSame(IsoDateTimeOptions.DEFAULT, IsoDateTimeOptions.of());
        assertTrue(IsoDateTimeOptions.DEFAULT.offset());
        assertFalse(IsoDateTimeOptions.DEFAULT.local());
        assertEquals(-1, IsoDateTimeOptions.DEFAULT.precision());
        assertEquals(new IsoDateTimeOptions(false, false, -1), IsoDateTimeOptions.DEFAULT.withOffset(false));
        assertEquals(new IsoDateTimeOptions(true, true, -1), IsoDateTimeOptions.DEFAULT.withLocal(true));
        assertEquals(new IsoDateTimeOptions(true, false, 3), IsoDateTimeOptions.DEFAULT.withPrecision(3));
    }

    @Test
    void issueCodeWireValues() {
        assertEquals(11, IssueCode.values().length);
        for (IssueCode c : IssueCode.values()) {
            assertEquals(c.wireValue(), c.toString());
        }
        assertEquals("invalid_type", IssueCode.INVALID_TYPE.wireValue());
        assertEquals("too_big", IssueCode.TOO_BIG.wireValue());
        assertEquals("too_small", IssueCode.TOO_SMALL.wireValue());
        assertEquals("invalid_format", IssueCode.INVALID_FORMAT.wireValue());
        assertEquals("not_multiple_of", IssueCode.NOT_MULTIPLE_OF.wireValue());
        assertEquals("unrecognized_keys", IssueCode.UNRECOGNIZED_KEYS.wireValue());
        assertEquals("invalid_union", IssueCode.INVALID_UNION.wireValue());
        assertEquals("invalid_key", IssueCode.INVALID_KEY.wireValue());
        assertEquals("invalid_element", IssueCode.INVALID_ELEMENT.wireValue());
        assertEquals("invalid_value", IssueCode.INVALID_VALUE.wireValue());
        assertEquals("custom", IssueCode.CUSTOM.wireValue());
    }

    // ---- ParseResult ----

    @Test
    void parseResultSuccessAndFailure() {
        ParseResult<Integer> ok = ParseResult.success(5);
        ZodException err = new ZodException(List.of(ZodIssue.builder(IssueCode.CUSTOM).message("bad").build()));
        ParseResult<Integer> ko = ParseResult.failure(err);

        assertTrue(ok.isSuccess());
        assertFalse(ok.isFailure());
        assertEquals(5, ok.getOrThrow());
        assertEquals(5, ok.getOrElse(9));
        assertEquals(Optional.of(5), ok.toOptional());
        assertNull(ok.error());
        assertEquals(Optional.empty(), ParseResult.success((Integer) null).toOptional());

        assertFalse(ko.isSuccess());
        assertTrue(ko.isFailure());
        assertSame(err, assertThrows(ZodException.class, ko::getOrThrow));
        assertEquals(9, ko.getOrElse(9));
        assertEquals(Optional.empty(), ko.toOptional());
        assertSame(err, ko.error());
        assertThrows(NullPointerException.class, () -> ParseResult.failure(null));

        assertEquals(10, ok.map(v -> v * 2).getOrThrow());
        assertSame(err, ko.map(v -> v * 2).error());
        assertThrows(NullPointerException.class, () -> ok.map(null));
        assertInstanceOf(ParseResult.Success.class, ok);
        assertInstanceOf(ParseResult.Failure.class, ko);
    }

    // ---- CheckOption / RefineOption ----

    @Test
    void checkOptionCombine() {
        assertNull(CheckOption.combine());
        assertNull(CheckOption.combine((CheckOption[]) null));
        ErrorOverride msg = CheckOption.combine(CheckOption.message("m"));
        assertEquals("m", msg.message());
        assertFalse(msg.abort());
        assertNull(msg.messageFn());
        ErrorOverride all = CheckOption.combine(
                CheckOption.message("first"), CheckOption.message("second"),
                CheckOption.messageFn(i -> "fn"), CheckOption.abort(true));
        assertEquals("second", all.message());
        assertTrue(all.abort());
        assertEquals("fn", all.messageFn().apply(null));
        assertThrows(NullPointerException.class, () -> CheckOption.message(null));
        assertThrows(NullPointerException.class, () -> CheckOption.messageFn(null));
        assertEquals(new CheckOption.AbortOption(false), CheckOption.abort(false));
        assertEquals(new CheckOption.MessageOption("x"), CheckOption.message("x"));
        assertInstanceOf(CheckOption.MessageFnOption.class, Z.messageFn(i -> "z"));
        assertEquals(new CheckOption.MessageOption("zz"), Z.message("zz"));
        assertEquals(new CheckOption.AbortOption(true), Z.abort(true));
    }

    @Test
    void refineOptionFactories() {
        assertEquals(new RefineOption.Message("m"), RefineOption.message("m"));
        assertThrows(NullPointerException.class, () -> RefineOption.message(null));
        assertThrows(NullPointerException.class, () -> RefineOption.messageFn(null));
        assertThrows(NullPointerException.class, () -> RefineOption.code(null));
        assertThrows(NullPointerException.class, () -> RefineOption.path((PathSegment[]) null));
        assertThrows(NullPointerException.class, () -> RefineOption.path((String[]) null));
        assertEquals(new RefineOption.Code(IssueCode.CUSTOM), RefineOption.code(IssueCode.CUSTOM));
        assertEquals(new RefineOption.Abort(true), RefineOption.abort(true));
        RefineOption.MessageFn mf = assertInstanceOf(RefineOption.MessageFn.class, RefineOption.messageFn(i -> "q"));
        assertEquals("q", mf.fn().apply(null));
        RefineOption.Path p1 = assertInstanceOf(RefineOption.Path.class,
                RefineOption.path(PathSegment.property("a"), PathSegment.index(1)));
        assertEquals(List.of(PathSegment.property("a"), PathSegment.index(1)), p1.path());
        RefineOption.Path p2 = assertInstanceOf(RefineOption.Path.class, RefineOption.path("a", "b"));
        assertEquals(List.of(PathSegment.property("a"), PathSegment.property("b")), p2.path());

        assertEquals(new RefineOption.Message("zm"), Z.refineMessage("zm"));
        assertInstanceOf(RefineOption.MessageFn.class, Z.refineMessageFn(i -> "x"));
        assertEquals(new RefineOption.Code(IssueCode.TOO_BIG), Z.refineCode(IssueCode.TOO_BIG));
        assertEquals(new RefineOption.Path(List.of(PathSegment.index(2))), Z.refinePath(PathSegment.index(2)));
        assertEquals(new RefineOption.Path(List.of(PathSegment.property("k"))), Z.refinePath("k"));
        assertEquals(new RefineOption.Abort(false), Z.refineAbort(false));
    }

    // ---- RefineContext ----

    @Test
    void refineContext() {
        ParseContext pc = ParseContextPool.acquire(ParseOptions.abortEarly(true));
        try {
            assertThrows(NullPointerException.class, () -> new RefineContext(null));
            RefineContext rc = new RefineContext(pc);
            assertSame(pc.options(), rc.options());
            assertFalse(rc.hasFailed());
            assertThrows(NullPointerException.class, () -> rc.addIssue((ZodIssue) null));
            assertThrows(NullPointerException.class, () -> rc.addIssue((ZodIssue.Builder) null));
            assertFalse(rc.hasFailed());

            rc.addIssue(ZodIssue.builder(IssueCode.CUSTOM).message("one").build());
            assertTrue(rc.hasFailed());
            rc.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL).origin("string").minimum(3).inclusive(true));
            rc.addCustomIssue("three");
            assertEquals(3, pc.issueCount());
            assertEquals("one", pc.issues().get(0).message());
            assertEquals("String must contain at least 3 character(s)", pc.issues().get(1).message());
            assertEquals("three", pc.issues().get(2).message());
            assertEquals(IssueCode.CUSTOM, pc.issues().get(2).code());
        } finally {
            ParseContextPool.release(pc);
        }
    }

    // ---- ZodIssue ----

    @Test
    void zodIssueBuilderAndCopies() {
        assertThrows(NullPointerException.class, () -> ZodIssue.builder(null));
        assertThrows(NullPointerException.class, () -> new ZodIssue(null, null, null, null, null, null, null, null,
                false, false, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null));
        ZodIssue minimal = ZodIssue.builder(IssueCode.CUSTOM).path(null).message(null).keys(null).errors(null)
                .options(null).matches(null).issues(null).values(null).params(null).build();
        assertEquals(List.of(), minimal.path());
        assertEquals("", minimal.message());
        assertEquals(List.of(), minimal.keys());
        assertEquals(List.of(), minimal.errors());
        assertEquals(List.of(), minimal.options());
        assertEquals(List.of(), minimal.matches());
        assertEquals(List.of(), minimal.issues());
        assertEquals(List.of(), minimal.values());
        assertEquals(Map.of(), minimal.params());

        ZodIssue inner = ZodIssue.builder(IssueCode.CUSTOM).message("inner").build();
        ZodIssue full = ZodIssue.builder(IssueCode.INVALID_UNION)
                .path(List.of(PathSegment.property("a")))
                .message("msg")
                .input(7)
                .expected("exp")
                .origin("number")
                .maximum(10)
                .minimum(1)
                .inclusive(true)
                .exact(true)
                .format("fmt")
                .pattern("pat")
                .prefix("pre")
                .suffix("suf")
                .includes("inc")
                .algorithm("alg")
                .divisor(3)
                .keys(List.of("k1"))
                .errors(List.of(List.of(inner)))
                .discriminator("kind")
                .options(List.of("o"))
                .matches(List.of(1, 2))
                .note("note")
                .key("kk")
                .issues(List.of(inner))
                .values(List.of("v"))
                .params(Map.of("p", 1))
                .build();
        assertEquals(IssueCode.INVALID_UNION, full.code());
        assertEquals(List.of(List.of(inner)), full.errors());
        assertEquals(full, full.toBuilder().build());
        ZodIssue moved = full.withPath(List.of(PathSegment.index(0)));
        assertEquals(List.of(PathSegment.index(0)), moved.path());
        assertEquals("msg", moved.message());
        ZodIssue renamed = full.withMessage("other");
        assertEquals("other", renamed.message());
        assertEquals(full.path(), renamed.path());
        assertEquals(7, renamed.input());
        assertEquals(Arrays.asList(1, 2), renamed.matches());
    }

    // ---- ZodException ----

    private static ZodIssue issue(String msg, PathSegment... path) {
        return ZodIssue.builder(IssueCode.CUSTOM).message(msg).path(Arrays.asList(path)).build();
    }

    @Test
    void zodExceptionFlattenTreeifyPrettify() {
        List<ZodIssue> issues = new ArrayList<>();
        issues.add(issue("form"));
        issues.add(issue("a1", PathSegment.property("a")));
        issues.add(issue("a2", PathSegment.property("a"), PathSegment.index(1), PathSegment.property("b")));
        issues.add(issue("arr", PathSegment.index(0)));
        issues.add(ZodIssue.builder(IssueCode.TOO_BIG).build());

        ZodException ex = new ZodException(issues);
        assertEquals(5, ex.issues().size());

        FlattenedErrors flat = ex.flatten();
        assertEquals(List.of("form", ""), flat.formErrors());
        assertEquals(List.of("a1", "a2"), flat.fieldErrors().get("a"));
        assertEquals(List.of("arr"), flat.fieldErrors().get("0"));

        ErrorTreeNode tree = ex.treeify();
        assertEquals(List.of("form", ""), tree.errors());
        assertEquals(List.of("a1"), tree.properties().get("a").errors());
        assertEquals(List.of("a2"), tree.properties().get("a").items().get(1).properties().get("b").errors());
        assertEquals(List.of("arr"), tree.items().get(0).errors());

        String pretty = ex.prettify();
        assertEquals(pretty, ex.getMessage());
        assertEquals("✖ form\n✖ too_big\n✖ a1\n  → at a\n✖ arr\n  → at [0]\n✖ a2\n  → at a[1].b", pretty);

        assertEquals("", new ZodException(null).getMessage());
        assertEquals(List.of(), new ZodException(null).issues());
        assertEquals(List.of(), ZodException.flatten(null).formErrors());
        assertEquals(List.of(), ZodException.treeify(null).errors());
        assertEquals("", ZodException.prettify(null));
        assertEquals("", ZodException.prettify(List.of()));
    }
}
