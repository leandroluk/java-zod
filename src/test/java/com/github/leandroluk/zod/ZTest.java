package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ZTest {

    @Test
    void shouldExposeLibraryVersion() {
        // Arrange & Act
        String version = Z.version();

        // Assert
        assertEquals("0.1.0-SNAPSHOT", version);
    }
}
