package com.github.leandroluk.zod;

/**
 * Textual digest encoding supported by {@link Z#hash(HashAlgorithm, HashEncoding...)}.
 */
// @spec REQ-PRIM-005
public enum HashEncoding {
    HEX("hex"),
    BASE64("base64"),
    BASE64_URL("base64url");

    private final String id;

    HashEncoding(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }
}
