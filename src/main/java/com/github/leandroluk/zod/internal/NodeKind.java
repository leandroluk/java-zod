package com.github.leandroluk.zod.internal;

/**
 * First-class internal node kinds used by the validation engine and schema exporters.
 */
// @spec REQ-CORE-001
public enum NodeKind {
    UNKNOWN,
    STRING,
    NUMBER,
    BOOLEAN,
    DATE,
    BYTES,
    BIG_INT,
    LITERAL,
    ENUM,
    ARRAY,
    TUPLE,
    SET,
    MAP,
    OBJECT,
    STRUCT,
    RECORD,
    UNION,
    DISCRIMINATED_UNION,
    INTERSECTION,
    LAZY,
    OPTIONAL,
    NULLABLE,
    NULLISH,
    DEFAULT,
    PREFAULT,
    CATCH,
    READONLY,
    TRANSFORM,
    PIPE,
    CODEC,
    CUSTOM
}
