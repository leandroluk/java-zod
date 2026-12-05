package com.github.leandroluk.zod;

/**
 * The 11 Zod v4 validation issue codes.
 */
// @spec REQ-CORE-005
public enum IssueCode {
    INVALID_TYPE("invalid_type"),
    TOO_BIG("too_big"),
    TOO_SMALL("too_small"),
    INVALID_FORMAT("invalid_format"),
    NOT_MULTIPLE_OF("not_multiple_of"),
    UNRECOGNIZED_KEYS("unrecognized_keys"),
    INVALID_UNION("invalid_union"),
    INVALID_KEY("invalid_key"),
    INVALID_ELEMENT("invalid_element"),
    INVALID_VALUE("invalid_value"),
    CUSTOM("custom");

    private final String wireValue;

    IssueCode(String wireValue) {
        this.wireValue = wireValue;
    }

    public String wireValue() {
        return wireValue;
    }

    @Override
    public String toString() {
        return wireValue;
    }
}
