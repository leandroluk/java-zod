package com.github.leandroluk.zod;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Global registry ensuring non-empty {@link Meta#id()} values are unique across distinct schema lineages.
 */
// @spec REQ-CORE-010
public final class SchemaIdRegistry {
    private static final ConcurrentHashMap<String, Object> REGISTRY = new ConcurrentHashMap<>();

    private SchemaIdRegistry() {}

    // @spec REQ-CORE-010
    public static void register(String id, Object ownerLineage) {
        if (id == null || id.isEmpty()) {
            return;
        }
        Object existing = REGISTRY.putIfAbsent(id, ownerLineage);
        if (existing != null && existing != ownerLineage) {
            throw new IllegalStateException(
                    "Duplicate schema ID \"" + id + "\": already registered by another schema"
            );
        }
    }

    /**
     * Package/test helper to clear registered IDs in isolated tests if needed.
     */
    static void clearForTest() {
        REGISTRY.clear();
    }
}
