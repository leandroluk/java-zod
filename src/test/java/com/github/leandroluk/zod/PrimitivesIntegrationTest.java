package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class PrimitivesIntegrationTest {

    @AfterEach
    void tearDown() {
        Z.config().reset();
        SchemaIdRegistry.clearForTest();
    }

    // @spec REQ-PRIM-002
    // @spec REQ-PRIM-004
    // @spec REQ-PRIM-007
    // @spec REQ-PRIM-009
    @Test
    void primitivesShouldIntegrateWithJsonDecoderI18nAndMeta() {
        var emailSchema = Z.email()
                .min(6)
                .meta(m -> m.id("Email").describe("Primary email"));
        assertEquals("Email", emailSchema.getMeta().id());
        assertEquals("alice@example.com", emailSchema.parseJson("\"alice@example.com\""));

        ParseResult<String> ptFail = emailSchema.safeParseJson("\"bad\"", ParseOptions.locale("pt-BR"));
        assertTrue(ptFail.isFailure());
        assertTrue(ptFail.error().issues().getFirst().message().contains("Formato inválido"));

        var int64Schema = Z.int64().positive();
        assertEquals(9007199254740995L, int64Schema.parseJson("9007199254740995"));
    }
}
