package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PipelinesIntegrationTest {

    record Settings(boolean enabled, int retries) {}

    // @spec REQ-PIPE-003
    // @spec REQ-PIPE-005
    // @spec REQ-PIPE-006
    @Test
    void codecsAndRefinementsShouldComposeInsideStructSchemas() {
        var settingsSchema = Z.struct(Settings.class, s -> {
            s.field(Settings::enabled, Z.stringBool());
            s.field(Settings::retries, Z.codecs().stringInt().refine(r -> r >= 0 && r <= 5));
        });

        Settings parsed = settingsSchema.parseJson("{\"enabled\":\"yes\",\"retries\":\"3\"}");
        assertTrue(parsed.enabled());
        assertEquals(3, parsed.retries());
    }
}
