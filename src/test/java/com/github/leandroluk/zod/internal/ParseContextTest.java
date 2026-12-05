package com.github.leandroluk.zod.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.ParseOptions;
import com.github.leandroluk.zod.PathSegment;
import com.github.leandroluk.zod.ZodCancelledException;
import com.github.leandroluk.zod.ZodIssue;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class ParseContextTest {

    // @spec REQ-CORE-012
    @Test
    void pathStackShouldSpillCleanlyPastEightSegmentsAndResetOnRelease() {
        ParseContext ctx = ParseContextPool.acquire(ParseOptions.defaults());
        try {
            for (int i = 0; i < 12; i++) {
                ctx.pushKey("k" + i);
            }
            assertEquals(12, ctx.pathLength());
            ctx.addIssue(ZodIssue.builder(IssueCode.CUSTOM));
            assertEquals("k0.k1.k2.k3.k4.k5.k6.k7.k8.k9.k10.k11", PathSegment.formatPath(ctx.issues().getFirst().path()));

            for (int i = 0; i < 12; i++) {
                ctx.popPath();
            }
            assertEquals(0, ctx.pathLength());
        } finally {
            ParseContextPool.release(ctx);
        }

        ParseContext recycled = ParseContextPool.acquire(ParseOptions.defaults());
        try {
            assertEquals(0, recycled.pathLength());
            assertFalse(recycled.hasIssues());
        } finally {
            ParseContextPool.release(recycled);
        }
    }

    // @spec REQ-CORE-017
    @Test
    void checkCancelledShouldThrowWhenCancellationBecomesTrue() {
        AtomicBoolean cancelled = new AtomicBoolean(false);
        ParseContext ctx = ParseContextPool.acquire(ParseOptions.defaults().withCancelled(cancelled::get));
        try {
            ctx.checkCancelled();
            cancelled.set(true);
            ZodCancelledException ex = assertThrows(ZodCancelledException.class, ctx::checkCancelled);
            assertTrue(ex.getMessage().contains("cancelled"));
        } finally {
            ParseContextPool.release(ctx);
        }
    }
}
