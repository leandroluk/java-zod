package com.github.leandroluk.zod;

/**
 * Digest algorithm supported by {@link Z#hash(HashAlgorithm, HashEncoding...)}.
 */
// @spec REQ-PRIM-005
public enum HashAlgorithm {
    MD5("md5", 16),
    SHA1("sha1", 20),
    SHA256("sha256", 32),
    SHA384("sha384", 48),
    SHA512("sha512", 64);

    private final String id;
    private final int byteLength;

    HashAlgorithm(String id, int byteLength) {
        this.id = id;
        this.byteLength = byteLength;
    }

    public String id() {
        return id;
    }

    public int byteLength() {
        return byteLength;
    }
}
