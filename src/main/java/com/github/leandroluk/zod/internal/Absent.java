package com.github.leandroluk.zod.internal;

/**
 * Sentinel representing an absent object key (equivalent to JavaScript {@code undefined}),
 * distinct from an explicit {@code null} value.
 */
// @spec REQ-CORE-001
public final class Absent {
    public static final Absent INSTANCE = new Absent();

    private Absent() {}

    @Override
    public String toString() {
        return "<absent>";
    }
}
