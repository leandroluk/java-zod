package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class RefinementsPipelinesTest {

    @AfterEach
    void tearDown() {
        Z.config().reset();
    }

    // @spec REQ-PIPE-003
    @Test
    void checkRefineSuperRefineAndRefineCtxShouldValidateAndPreservePaths() {
        var passwordForm = Z.object(s -> {
            s.field("password", Z.string().min(6));
            s.field("confirm", Z.string());
        }).refine(
                m -> m.get("password").equals(m.get("confirm")),
                Z.refineMessage("Passwords do not match"),
                Z.refinePath("confirm")
        );

        ZodException mismatch = assertThrows(ZodException.class,
                () -> passwordForm.parse(Map.of("password", "secret1", "confirm", "other")));
        assertEquals("confirm", PathSegment.formatPath(mismatch.issues().getFirst().path()));
        assertEquals("Passwords do not match", mismatch.issues().getFirst().message());

        var multiIssue = Z.int32().superRefine((val, ctx) -> {
            if (val % 2 != 0) {
                ctx.addCustomIssue("must be even");
            }
            if (val < 10) {
                ctx.addCustomIssue("must be >= 10");
            }
        });
        ZodException two = assertThrows(ZodException.class, () -> multiIssue.parse(3));
        assertEquals(2, two.issues().size());

        var ctxChecked = Z.string().refineCtx((opts, val) -> "pt-BR".equals(opts.localeTag()));
        assertEquals("ok", ctxChecked.parse("ok", ParseOptions.locale("pt-BR")));
        assertThrows(ZodException.class, () -> ctxChecked.parse("ok", ParseOptions.locale("en")));
    }

    // @spec REQ-PIPE-004
    // @spec REQ-PIPE-007
    // @spec REQ-PIPE-009
    @Test
    void transformPipePreprocessExtrasAndErrorPrecedenceShouldWork() {
        var lenSchema = Z.string().trim().transform(String::length);
        assertEquals(5, lenSchema.parse(" hello "));

        var piped = Z.string().pipe(Z.coerce().int32().positive());
        assertEquals(42, piped.parse("42"));
        assertThrows(ZodException.class, () -> piped.parse("-5"));

        var preprocessed = Z.preprocess(v -> v == null ? "0" : v.toString().trim(), Z.coerce().int32());
        assertEquals(7, preprocessed.parse("  7 "));

        // 5-level error precedence: check > schema > parseOptions > global > locale
        Z.config().useError(issue -> "GLOBAL");
        var checkMsg = Z.string().min(5, Z.message("CHECK")).error("SCHEMA");
        assertEquals("CHECK", assertThrows(ZodException.class,
                () -> checkMsg.parse("ab", ParseOptions.defaults().withErrorMapper(i -> "PARSE"))).issues().getFirst().message());
        var schemaMsg = Z.string().min(5).error("SCHEMA");
        assertEquals("SCHEMA", assertThrows(ZodException.class,
                () -> schemaMsg.parse("ab", ParseOptions.defaults().withErrorMapper(i -> "PARSE"))).issues().getFirst().message());

        assertTrue(Z.success(Z.int32()).parse("bad").equals(Boolean.FALSE));
        assertTrue(Double.isNaN(Z.nan().parse(Double.NaN)));
        assertTrue(Z.json().parse(Map.of("a", List.of(1, true))) instanceof Map<?, ?>);
        assertEquals("v2-ok", Z.templateLiteral("v", Z.int32(), "-", Z.enumeration("ok", "err")).parse("v2-ok"));
        assertFalse(Z.templateLiteral("v", Z.int32()).safeParse("vx").isSuccess());
        assertEquals(10, Z.int64().step(5L).safe().parse(10L).intValue());
    }
}
