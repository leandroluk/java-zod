package com.github.leandroluk.zod;

public final class TestRegistrySupport {
    private TestRegistrySupport() {}

    public static void reset() {
        Z.config().reset();
        SchemaIdRegistry.clearForTest();
    }
}
