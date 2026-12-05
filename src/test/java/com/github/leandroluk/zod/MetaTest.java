package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class MetaTest {

    @AfterEach
    void tearDown() {
        SchemaIdRegistry.clearForTest();
    }

    // @spec REQ-CORE-010
    @Test
    void metaBuilderShouldMergeAndResetCleanly() {
        Meta first = BaseSchema.applyMeta(Meta.EMPTY, m -> m
                .id("User")
                .title("User")
                .describe("User entity")
                .examples("alice", "bob")
                .custom("scope", "public"));

        Meta merged = BaseSchema.applyMeta(first, m -> m.title("Updated User").deprecated(true));
        assertEquals("User", merged.id());
        assertEquals("Updated User", merged.title());
        assertEquals("User entity", merged.description());
        assertEquals(2, merged.examples().size());
        assertTrue(merged.deprecated());
        assertEquals("public", merged.custom().get("scope"));

        Meta reset = BaseSchema.applyMeta(merged, MetaBuilder::reset);
        assertTrue(reset.isEmpty());
    }

    // @spec REQ-CORE-010
    @Test
    void duplicateNonEmptySchemaIdAcrossDistinctLineagesShouldThrow() {
        BaseSchema.applyMeta(Meta.EMPTY, m -> m.id("Order"));
        assertThrows(IllegalStateException.class, () -> BaseSchema.applyMeta(Meta.EMPTY, m -> m.id("Order")));
    }
}
