package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

class ZSmokeIntegrationTest {

    @Test
    void shouldExposeNonBlankVersionAcrossPackageBoundary() {
        // Arrange & Act
        String version = Z.version();

        // Assert
        assertFalse(version.isBlank());
    }
}
