package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.schema.ExtraSchemas;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CovModExtraSchemasTest {

    private static ZodException fail(Schema<?> s, Object input) {
        return assertThrows(ZodException.class, () -> s.parse(input));
    }

    @Test
    void customChecksTypeAndPredicate() {
        var s = Z.custom(String.class, v -> ((String) v).startsWith("x"), "must start with x");
        assertEquals("xa", s.parse("xa"));
        ZodIssue wrongPred = fail(s, "a").issues().get(0);
        assertEquals(IssueCode.CUSTOM, wrongPred.code());
        assertEquals("must start with x", wrongPred.message());
        assertEquals("a", wrongPred.input());
        assertEquals("must start with x", fail(s, 5).issues().get(0).message());

        var def = Z.custom(Integer.class, v -> (Integer) v > 0);
        assertEquals(3, def.parse(3));
        assertEquals("Invalid input", fail(def, -1).issues().get(0).message());
        var nullMsg = Z.custom(Integer.class, v -> false, null);
        assertEquals("Invalid input", fail(nullMsg, 1).issues().get(0).message());
        assertThrows(NullPointerException.class, () -> new ExtraSchemas.CustomSchema<>(null, v -> true, "m"));
        assertThrows(NullPointerException.class, () -> new ExtraSchemas.CustomSchema<>(String.class, null, "m"));
    }

    @Test
    void customMetaAndErrorOverrides() {
        var s = Z.custom(String.class, v -> false, "base");
        assertEquals("T", s.meta(b -> b.title("T")).getMeta().title());
        assertTrue(s.error("over").getMeta().errorOverride() != null);
        assertTrue(s.errorFn(i -> "fn").getMeta().errorOverride() != null);
        assertEquals("base", fail(s.error("over"), "a").issues().get(0).message());
    }

    @Test
    void allExtraNodesReportUnknownKind() {
        var kind = com.github.leandroluk.zod.internal.NodeKind.UNKNOWN;
        assertEquals(kind, Z.custom(String.class, v -> true).zodNode().kind());
        assertEquals(kind, Z.nan().zodNode().kind());
        assertEquals(kind, Z.json().zodNode().kind());
        assertEquals(kind, Z.success(Z.string()).zodNode().kind());
    }

    @Test
    void nanAcceptsOnlyNaN() {
        var s = Z.nan();
        assertTrue(Double.isNaN(s.parse(Double.NaN)));
        assertTrue(Double.isNaN(s.parse(Float.NaN)));
        assertEquals("nan", fail(s, 1.0).issues().get(0).expected());
        fail(s, 1.0f);
        fail(s, "NaN");
        assertEquals("T", s.meta(b -> b.title("T")).getMeta().title());
    }

    @Test
    void jsonAcceptsOnlyJsonValues() {
        var s = Z.json();
        assertNull(s.parse(null));
        assertEquals(true, s.parse(true));
        assertEquals("s", s.parse("s"));
        assertEquals((byte) 1, s.parse((byte) 1));
        assertEquals((short) 1, s.parse((short) 1));
        assertEquals(1, s.parse(1));
        assertEquals(1L, s.parse(1L));
        assertEquals(1.5, s.parse(1.5));
        assertEquals(1.5f, s.parse(1.5f));
        assertEquals(new java.math.BigDecimal("1.5"), s.parse(new java.math.BigDecimal("1.5")));
        assertEquals(List.of(1, "a", List.of(true)), s.parse(List.of(1, "a", List.of(true))));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("k", List.of(1));
        m.put("n", null);
        assertEquals(m, s.parse(m));

        assertEquals("json", fail(s, Double.NaN).issues().get(0).expected());
        fail(s, Double.POSITIVE_INFINITY);
        fail(s, Float.NaN);
        fail(s, Float.NEGATIVE_INFINITY);
        fail(s, new Object());
        fail(s, List.of(1, new Object()));
        fail(s, Map.of("k", new Object()));
        fail(s, Map.of("k", List.of(Double.NaN)));
        assertEquals("T", s.meta(b -> b.title("T")).getMeta().title());
    }

    @Test
    void successReportsInnerOutcomeWithoutLeakingIssues() {
        var s = Z.success(Z.int32().positive());
        assertEquals(true, s.parse(5));
        assertEquals(false, s.parse(-5));
        assertEquals(false, s.parse("x"));
        assertEquals("T", s.meta(b -> b.title("T")).getMeta().title());
        assertThrows(NullPointerException.class, () -> new ExtraSchemas.SuccessSchema(null));

        var obj = Z.object(b -> {
            b.field("ok", Z.success(Z.string()));
            b.field("other", Z.string());
        });
        Map<String, Object> in = new LinkedHashMap<>();
        in.put("ok", 1);
        in.put("other", "z");
        Map<String, Object> out = obj.parse(in);
        assertEquals(false, out.get("ok"));
        assertEquals("z", out.get("other"));
    }

    @Test
    void templateLiteralBuildsRegexFromParts() {
        var s = ExtraSchemas.templateLiteral("id-", Z.int32(), "/", Z.float64(), "/", Z.bool(), "/", Z.string());
        assertEquals("id-12/1.5/true/anything", s.parse("id-12/1.5/true/anything"));
        fail(s, "id-x/1.5/true/a");
        fail(s, "id-12/1.5/maybe/a");

        var en = ExtraSchemas.templateLiteral(Z.enumeration("a", "b"), Z.literal("!"));
        assertEquals("a!", en.parse("a!"));
        fail(en, "c!");
        assertThrows(IllegalArgumentException.class, () -> ExtraSchemas.templateLiteral(42));
        assertThrows(NullPointerException.class, () -> ExtraSchemas.templateLiteral((Object[]) null));
    }
}
