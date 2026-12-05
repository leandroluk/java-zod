package com.github.leandroluk.zod.exporter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.ZodExportException;
import org.junit.jupiter.api.Test;

class CovExporterZodExportExceptionTest {

    @Test
    void messageOnlyConstructorHasNoCause() {
        ZodExportException ex = new ZodExportException("boom");
        assertEquals("boom", ex.getMessage());
        assertNull(ex.getCause());
        assertTrue(ex instanceof RuntimeException);
    }

    @Test
    void messageAndCauseConstructorKeepsCause() {
        IllegalStateException cause = new IllegalStateException("root");
        ZodExportException ex = new ZodExportException("boom", cause);
        assertEquals("boom", ex.getMessage());
        assertSame(cause, ex.getCause());
    }
}
