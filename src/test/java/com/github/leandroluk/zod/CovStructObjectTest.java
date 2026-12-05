package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.internal.UnwrappingNode;
import com.github.leandroluk.zod.schema.ObjectSchema;
import com.github.leandroluk.zod.schema.RecordSchema;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Coverage-oriented behavioural tests for {@link ObjectSchema} and {@link RecordSchema}. */
class CovStructObjectTest {

    private static String path(ZodIssue issue) {
        return PathSegment.formatPath(issue.path());
    }

    private static ZodException failure(ParseResult<?> r) {
        return ((ParseResult.Failure<?>) r).error();
    }

    /** Minimal non-{@link Schema} schema backed by an arbitrary node. */
    private record RawSchema(Node node) implements AnySchema, InternalSchemaAccess.NodeHolder {
        @Override
        public Node zodNode() {
            return node;
        }

        @Override
        public Meta getMeta() {
            return Meta.EMPTY;
        }
    }

    private record RawNode(NodeKind kind, AnySchema inner) implements UnwrappingNode {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            return input;
        }

        @Override
        public AnySchema unwrap() {
            return inner;
        }
    }

    private record PlainNode(NodeKind kind) implements Node {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            return input;
        }
    }

    // ---------------- ObjectSchema ----------------

    @Test
    void objectBuilderShouldRejectNullsAndDuplicates() {
        assertThrows(NullPointerException.class, () -> Z.object(null));
        assertThrows(NullPointerException.class, () -> Z.object(s -> s.field(null, Z.string())));
        NullPointerException npe = assertThrows(NullPointerException.class, () -> Z.object(s -> s.field("a", null)));
        assertTrue(npe.getMessage().contains("\"a\""));
        assertThrows(NullPointerException.class, () -> ObjectSchema.create(s -> {}, null));
    }

    @Test
    void objectModesShouldBehaveAsDocumented() {
        var base = Z.object(s -> s.field("a", Z.string()));
        assertEquals(UnknownKeysMode.STRIP, base.unknownKeysMode());
        assertEquals(UnknownKeysMode.STRICT, base.strict().unknownKeysMode());
        assertEquals(UnknownKeysMode.LOOSE, base.loose().unknownKeysMode());
        assertEquals(UnknownKeysMode.STRIP, base.loose().strip().unknownKeysMode());
        assertNull(base.catchallSchema());
        assertNotNullCatchall(base.catchall(Z.int32()));

        assertEquals(Map.of("a", "x"), base.parse(Map.of("a", "x", "b", 1)));
        assertEquals(Map.of("a", "x", "b", 1), base.loose().parse(Map.of("a", "x", "b", 1)));

        Map<Object, Object> nullKey = new HashMap<>();
        nullKey.put("a", "x");
        nullKey.put(null, 1);
        ZodException strict = failure(base.strict().safeParse(nullKey));
        assertEquals(List.of("null"), strict.issues().getFirst().keys());

        ZodException sorted = failure(base.strict().safeParse(Map.of("a", "x", "z", 1, "b", 1)));
        assertEquals(List.of("b", "z"), sorted.issues().getFirst().keys());

        var create = ObjectSchema.create(s -> s.field("a", Z.string()), UnknownKeysMode.STRICT);
        assertEquals(UnknownKeysMode.STRICT, create.unknownKeysMode());

        // CATCHALL mode without a catchall schema silently drops unknown keys
        var bareCatchall = ObjectSchema.create(s -> s.field("a", Z.string()), UnknownKeysMode.CATCHALL);
        assertEquals(Map.of("a", "x"), bareCatchall.parse(Map.of("a", "x", "extra", 1)));

        assertThrows(NullPointerException.class, () -> base.catchall(null));
    }

    private static void assertNotNullCatchall(ObjectSchema s) {
        assertTrue(s.catchallSchema() != null);
        assertEquals(UnknownKeysMode.CATCHALL, s.unknownKeysMode());
    }

    @Test
    void catchallShouldValidateExtraKeysAndHonourAbort() {
        var schema = Z.object(s -> s.field("a", Z.string())).catchall(Z.int32().positive());
        assertEquals(Map.of("a", "x", "n", 2), schema.parse(Map.of("a", "x", "n", 2)));

        Map<String, Object> bad = new LinkedHashMap<>();
        bad.put("a", "x");
        bad.put("n", -1);
        bad.put("m", -2);
        ZodException all = failure(schema.safeParse(bad));
        assertEquals(2, all.issues().size());
        assertEquals("n", path(all.issues().get(0)));
        ZodException aborted = failure(schema.safeParse(bad, ParseOptions.abortEarly(true)));
        assertEquals(1, aborted.issues().size());
    }

    @Test
    void objectParseShouldReportTypeMissingAndFieldIssues() {
        var schema = Z.object(s -> {
            s.field("a", Z.string().min(2));
            s.field("b", Z.int32());
        });
        ZodException type = failure(schema.safeParse(5));
        assertEquals("object", type.issues().getFirst().expected());

        ZodException missing = failure(schema.safeParse(Map.of("b", 1)));
        assertEquals("a", path(missing.issues().getFirst()));
        assertEquals("required", missing.issues().getFirst().expected());
        assertEquals(2, failure(schema.safeParse(Map.of())).issues().size());
        assertEquals(1, failure(schema.safeParse(Map.of(), ParseOptions.abortEarly(true))).issues().size());

        Map<String, Object> bad = new HashMap<>();
        bad.put("a", "x");
        bad.put("b", "no");
        assertEquals(2, failure(schema.safeParse(bad)).issues().size());
        assertEquals(1, failure(schema.safeParse(bad, ParseOptions.abortEarly(true))).issues().size());

        // failure before strict check: unrecognised keys not reported when aborting
        ZodException strictAbort = failure(schema.strict().safeParse(Map.of("a", "x", "extra", 1), ParseOptions.abortEarly(true)));
        assertEquals(1, strictAbort.issues().size());
        assertEquals(IssueCode.TOO_SMALL, strictAbort.issues().getFirst().code());
    }

    @Test
    void objectAbsentHandlersShouldFillOrFail() {
        var ok = Z.object(s -> {
            s.field("d", Z.string().defaultValue("D"));
            s.field("o", Z.string().optional());
            s.field("n", Z.string().nullish());
        });
        assertEquals(Map.of("d", "D"), ok.parse(Map.of()));

        var bad = Z.object(s -> {
            s.field("x", Z.string().min(3).prefault("a"));
            s.field("y", Z.string().min(3).prefault("b"));
        });
        assertEquals(2, failure(bad.safeParse(Map.of())).issues().size());
        assertEquals(1, failure(bad.safeParse(Map.of(), ParseOptions.abortEarly(true))).issues().size());
    }

    @Test
    void objectShouldHonourCancellation() {
        var schema = Z.object(s -> s.field("a", Z.string()));
        AtomicInteger calls = new AtomicInteger();
        ParseOptions flip = ParseOptions.defaults().withCancelled(() -> calls.incrementAndGet() > 1);
        assertThrows(ZodCancelledException.class, () -> schema.safeParse(Map.of("a", "x"), flip));
    }

    @Test
    void shapeOperationsShouldComposeAndValidateKeys() {
        var base = Z.object(s -> {
            s.field("a", Z.string());
            s.field("b", Z.int32());
        });
        var extended = base.extend(s -> {
            s.field("b", Z.string());
            s.field("c", Z.bool());
        });
        assertEquals(List.of("a", "b", "c"), extended.fieldNames());
        assertEquals(Map.of("a", "x", "b", "y", "c", true), extended.parse(Map.of("a", "x", "b", "y", "c", true)));
        assertThrows(NullPointerException.class, () -> base.extend(null));

        assertEquals(List.of("b", "a"), base.pick("b", "a").fieldNames());
        assertEquals(List.of("b"), base.omit("a").fieldNames());
        assertEquals(List.of("a", "b"), base.omit().fieldNames());
        assertThrows(NullPointerException.class, () -> base.pick((String[]) null));
        assertThrows(NullPointerException.class, () -> base.omit((String[]) null));
        assertThrows(IllegalArgumentException.class, () -> base.pick("zz"));
        assertThrows(IllegalArgumentException.class, () -> base.omit("zz"));

        assertNull(base.fieldSchema("nope"));
        assertTrue(base.fieldSchema("a") != null);
        assertEquals(List.of("a", "b"), base.keyof().values());

        // partial: all, selected, unknown, null/empty
        assertEquals(Map.of(), base.partial().parse(Map.of()));
        assertEquals(Map.of(), base.partial((String[]) null).parse(Map.of()));
        var partialA = base.partial("a");
        assertEquals(Map.of("b", 1), partialA.parse(Map.of("b", 1)));
        assertThrows(ZodException.class, () -> partialA.parse(Map.of("a", "x")));
        assertThrows(IllegalArgumentException.class, () -> base.partial("zz"));
        // partial is idempotent for already optional fields
        assertEquals(Map.of(), base.partial().partial().parse(Map.of()));
        assertEquals(Map.of("a", "x", "b", 1), partialA.partial("a").parse(Map.of("a", "x", "b", 1)));

        // required: unwraps optional, nullish -> nullable, leaves others alone
        var mixed = Z.object(s -> {
            s.field("opt", Z.string().optional());
            s.field("nsh", Z.string().nullish());
            s.field("plain", Z.string());
        });
        var req = mixed.required();
        assertEquals(3, failure(req.safeParse(Map.of())).issues().size());
        Map<String, Object> nullish = new HashMap<>();
        nullish.put("opt", "o");
        nullish.put("nsh", null);
        nullish.put("plain", "p");
        assertEquals("o", req.parse(nullish).get("opt"));
        assertNull(req.parse(nullish).get("nsh"));
        var reqOpt = mixed.required("opt");
        assertEquals(1, failure(reqOpt.safeParse(Map.of("plain", "p"))).issues().size());
        assertThrows(IllegalArgumentException.class, () -> mixed.required("zz"));
        assertSame(mixed.fieldSchema("plain"), req.fieldSchema("plain"));
    }

    @Test
    void partialAndRequiredShouldTolerateForeignSchemas() {
        AnySchema rawPlain = new RawSchema(new PlainNode(NodeKind.STRING));
        AnySchema rawOptionalNoUnwrap = new RawSchema(new PlainNode(NodeKind.OPTIONAL));
        AnySchema rawNullishWithRawInner = new RawSchema(new RawNode(NodeKind.NULLISH, rawPlain));
        AnySchema rawNullishNoUnwrap = new RawSchema(new PlainNode(NodeKind.NULLISH));
        AnySchema rawOptionalUnwrap = new RawSchema(new RawNode(NodeKind.OPTIONAL, rawPlain));
        var schema = ObjectSchema.create(s -> {
            s.field("plain", rawPlain);
            s.field("opt", rawOptionalNoUnwrap);
            s.field("nsh", rawNullishWithRawInner);
            s.field("unw", rawOptionalUnwrap);
            s.field("nshPlain", rawNullishNoUnwrap);
        });

        var partial = schema.partial();
        // non-Schema implementations cannot be wrapped and stay unchanged; optional/nullish stay as-is
        assertSame(rawPlain, partial.fieldSchema("plain"));
        assertSame(rawOptionalNoUnwrap, partial.fieldSchema("opt"));
        assertSame(rawNullishWithRawInner, partial.fieldSchema("nsh"));

        var required = schema.required();
        assertSame(rawPlain, required.fieldSchema("plain"));
        assertSame(rawOptionalNoUnwrap, required.fieldSchema("opt"));
        assertSame(rawNullishWithRawInner, required.fieldSchema("nsh"));
        assertSame(rawPlain, required.fieldSchema("unw"));
        assertSame(rawNullishNoUnwrap, required.fieldSchema("nshPlain"));

        // an unwrapping NULLISH node whose inner is a real Schema becomes nullable
        var nullishReal = new RawSchema(new RawNode(NodeKind.NULLISH, Z.string()));
        var s2 = ObjectSchema.create(s -> s.field("k", nullishReal)).required();
        assertEquals(NodeKind.NULLABLE, InternalSchemaAccess.nodeOf(s2.fieldSchema("k")).kind());
    }

    @Test
    void objectMetaAndErrorOverridesShouldApply() {
        var schema = Z.object(s -> s.field("a", Z.string()));
        assertEquals("T", schema.meta(m -> m.title("T")).getMeta().title());
        assertEquals("boom", failure(schema.error("boom").safeParse(1)).issues().getFirst().message());
        assertEquals("fn", failure(schema.errorFn(i -> "fn").safeParse(1)).issues().getFirst().message());
        assertEquals(Map.of("a", "x"), schema.meta(m -> m.title("T")).parse(Map.of("a", "x")));
        assertFalse(schema.fieldNames().isEmpty());
    }

    // ---------------- RecordSchema ----------------

    @Test
    void recordFactoriesShouldExposeConfiguration() {
        var key = Z.string();
        var value = Z.int32();
        var def = RecordSchema.create(key, value);
        assertSame(key, def.keySchema());
        assertSame(value, def.valueSchema());
        assertEquals(RecordSchema.RecordMode.DEFAULT, def.mode());
        assertEquals(RecordSchema.RecordMode.PARTIAL, RecordSchema.partial(key, value).mode());
        assertEquals(RecordSchema.RecordMode.LOOSE, RecordSchema.loose(key, value).mode());
        assertThrows(NullPointerException.class, () -> RecordSchema.create(null, value));
        assertThrows(NullPointerException.class, () -> RecordSchema.create(key, null));

        assertEquals("T", def.meta(m -> m.title("T")).getMeta().title());
        assertEquals(RecordSchema.RecordMode.DEFAULT, def.meta(m -> m.title("T")).mode());
        assertEquals("boom", failure(def.error("boom").safeParse(1)).issues().getFirst().message());
        assertEquals("fn", failure(def.errorFn(i -> "fn").safeParse(1)).issues().getFirst().message());
    }

    @Test
    void recordShouldRejectNonMapsAndInvalidKeysAndValues() {
        var schema = Z.record(Z.string().min(2), Z.int32().positive());
        ZodException type = failure(schema.safeParse("x"));
        assertEquals("record", type.issues().getFirst().expected());

        assertEquals(Map.of("ab", 1), schema.parse(Map.of("ab", 1)));

        Map<String, Object> badKeys = new LinkedHashMap<>();
        badKeys.put("a", 1);
        badKeys.put("b", 1);
        ZodException keys = failure(schema.safeParse(badKeys));
        assertEquals(2, keys.issues().size());
        assertEquals(IssueCode.INVALID_KEY, keys.issues().getFirst().code());
        assertEquals("a", path(keys.issues().getFirst()));
        assertEquals(1, failure(schema.safeParse(badKeys, ParseOptions.abortEarly(true))).issues().size());

        Map<String, Object> badVals = new LinkedHashMap<>();
        badVals.put("aa", -1);
        badVals.put("bb", -2);
        ZodException vals = failure(schema.safeParse(badVals));
        assertEquals(2, vals.issues().size());
        assertEquals("aa", path(vals.issues().getFirst()));
        assertEquals(1, failure(schema.safeParse(badVals, ParseOptions.abortEarly(true))).issues().size());

        Map<Object, Object> nullKey = new HashMap<>();
        nullKey.put(null, 1);
        assertEquals(Map.of("null", 1), Z.record(Z.string(), Z.int32()).parse(nullKey));
    }

    @Test
    void looseRecordShouldDropInvalidKeysSilently() {
        var loose = Z.looseRecord(Z.string().min(2), Z.int32());
        assertEquals(Map.of("ab", 1), loose.parse(Map.of("ab", 1, "c", 2)));
        var looseEnum = Z.looseRecord(Z.enumeration("x", "y"), Z.int32());
        assertEquals(Map.of("x", 1), looseEnum.parse(Map.of("x", 1, "other", 2)));
    }

    @Test
    void enumKeyedRecordShouldEnforceExhaustiveness() {
        var keys = Z.enumeration("r", "w");

        var strictRec = Z.record(keys, Z.int32());
        ZodException unknown = failure(strictRec.safeParse(Map.of("r", 1, "w", 2, "zz", 3, "aa", 4)));
        assertEquals(IssueCode.UNRECOGNIZED_KEYS, unknown.issues().getFirst().code());
        assertEquals(List.of("aa", "zz"), unknown.issues().getFirst().keys());

        ZodException missing = failure(strictRec.safeParse(Map.of("r", 1)));
        assertEquals("w", path(missing.issues().getFirst()));
        assertEquals("required", missing.issues().getFirst().expected());

        // optional / nullish values may be absent
        assertEquals(Map.of("r", 1), Z.record(keys, Z.int32().optional()).parse(Map.of("r", 1)));
        assertEquals(Map.of(), Z.record(keys, Z.int32().nullish()).parse(Map.of()));

        // default values are materialised for absent keys
        Map<String, Integer> filled = Z.record(keys, Z.int32().defaultValue(9)).parse(Map.of("r", 1));
        assertEquals(Map.of("r", 1, "w", 9), filled);

        // absent handler that fails falls through to a required issue
        var failingDefault = Z.record(keys, Z.string().min(3).prefault("x"));
        ZodException fd = failure(failingDefault.safeParse(Map.of("r", "abcd")));
        assertEquals(2, fd.issues().size());
        assertEquals(IssueCode.TOO_SMALL, fd.issues().getFirst().code());
        assertEquals("required", fd.issues().get(1).expected());

        // partial mode skips exhaustiveness entirely
        assertEquals(Map.of("r", 1), Z.partialRecord(keys, Z.int32()).parse(Map.of("r", 1)));
        assertEquals(Map.of(), Z.partialRecord(keys, Z.int32()).parse(Map.of()));

        // value failures under enum keys, with and without abort
        Map<String, Object> badVals = new LinkedHashMap<>();
        badVals.put("r", "x");
        badVals.put("w", "y");
        assertEquals(2, failure(strictRec.safeParse(badVals)).issues().size());
        assertEquals(1, failure(strictRec.safeParse(badVals, ParseOptions.abortEarly(true))).issues().size());
    }

    @Test
    void recordShouldHonourCancellation() {
        var schema = Z.record(Z.string(), Z.int32());
        AtomicInteger calls = new AtomicInteger();
        ParseOptions flip = ParseOptions.defaults().withCancelled(() -> calls.incrementAndGet() > 1);
        assertThrows(ZodCancelledException.class, () -> schema.safeParse(Map.of("a", 1), flip));
    }
}
