package com.github.leandroluk.zod;

/**
 * Output dialect target for {@link Z#toJsonSchema}.
 */
// @spec REQ-EXP-001
public enum JsonSchemaTarget {
    DRAFT_2020_12,
    DRAFT_07,
    DRAFT_04,
    OPENAPI_3_0,
    OPENAPI_3_1
}
