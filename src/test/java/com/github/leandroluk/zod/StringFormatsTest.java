package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.leandroluk.zod.schema.StringSchema;
import java.util.List;
import org.junit.jupiter.api.Test;

class StringFormatsTest {

    private static void assertFormat(StringSchema schema, String expectedFormat, List<String> valid, List<String> invalid) {
        for (String ok : valid) {
            assertEquals(ok, schema.parse(ok), "Expected valid for " + expectedFormat + ": " + ok);
        }
        for (String bad : invalid) {
            ZodException ex = assertThrows(ZodException.class, () -> schema.parse(bad),
                    "Expected invalid for " + expectedFormat + ": " + bad);
            ZodIssue issue = ex.issues().getFirst();
            assertEquals(IssueCode.INVALID_FORMAT, issue.code());
            assertEquals(expectedFormat, issue.format());
        }
    }

    // @spec REQ-PRIM-003
    @Test
    void identifierFormatsShouldValidateCorrectly() {
        String v4 = "123e4567-e89b-42d3-a456-426614174000";
        String v6 = "1ef21d2f-1234-6abc-8def-123456789abc";
        String v7 = "018f2d9a-1234-7abc-8def-123456789abc";

        assertFormat(Z.uuid(), "uuid", List.of(v4, v6, v7), List.of("", "not-a-uuid", v4 + "0"));
        assertFormat(Z.uuidv4(), "uuid_v4", List.of(v4), List.of(v6, v7, "x"));
        assertFormat(Z.uuidv6(), "uuid_v6", List.of(v6), List.of(v4, v7, "x"));
        assertFormat(Z.uuidv7(), "uuid_v7", List.of(v7), List.of(v4, v6, "x"));
        assertFormat(Z.guid(), "guid", List.of(v4, "00000000-0000-0000-0000-000000000000"), List.of("0000"));
        assertFormat(Z.ulid(), "ulid", List.of("01ARZ3NDEKTSV4RRFFQ69G5FAV"), List.of("01ARZ3NDEKTSV4RRFFQ69G5FAU", "short"));
        assertFormat(Z.nanoid(), "nanoid", List.of("V1StGXR8_Z5jdHi6B-myT"), List.of("short", "V1StGXR8_Z5jdHi6B-my!"));
        assertFormat(Z.cuid(), "cuid", List.of("cjld2cjxh0000qzrmn831i7rn"), List.of("abc", "1jld2cjxh0000"));
        assertFormat(Z.cuid2(), "cuid2", List.of("tz4a98xxat96iws9zmbrgj3a"), List.of("Tz4a98xxat96iws9zmbrgj3a", "abc"));
        assertFormat(Z.xid(), "xid", List.of("9m4e2mr0ui3e8a215n4g"), List.of("9m4e2mr0ui3e8a215n4w", "short"));
        assertFormat(Z.ksuid(), "ksuid", List.of("0ujsswThIGTUYm2K8FjOOfXtY1K"), List.of("0ujsswThIGTUYm2K8FjOOfXtY1"));
    }

    // @spec REQ-PRIM-004
    @Test
    void networkAndWebFormatsShouldValidateCorrectly() {
        assertFormat(Z.email(), "email", List.of("a.b+c@example.com", "USER@Sub.Example.org"),
                List.of("plain", "a@b", "@example.com", "a@-bad.com"));
        assertFormat(Z.url(), "url", List.of("https://example.com/path?q=1", "ftp://host/file"),
                List.of("example.com", "/relative", "https://", ""));
        assertFormat(Z.httpUrl(), "http_url", List.of("http://example.com", "https://example.com/x"),
                List.of("ftp://example.com", "https://", "nope"));
        assertFormat(Z.hostname(), "hostname", List.of("localhost", "a.b-c.example.com"),
                List.of("-bad.com", "bad_host", "", "a".repeat(254)));
        assertFormat(Z.ipv4(), "ipv4", List.of("127.0.0.1", "255.255.255.255"),
                List.of("256.0.0.1", "::1", "1.2.3", "01.1.1.1"));
        assertFormat(Z.ipv6(), "ipv6", List.of("::1", "2001:db8::ff00:42:8329"),
                List.of("127.0.0.1", "gggg::1", ""));
        assertFormat(Z.mac(), "mac", List.of("00:1A:2b:3C:4d:5E", "00-11-22-33-44-55"),
                List.of("00:11:22:33:44", "00:11:22:33:44:5G", "001122334455"));
        assertFormat(Z.cidrv4(), "cidrv4", List.of("10.0.0.0/8", "192.168.1.0/24"),
                List.of("10.0.0.0/33", "::1/64", "10.0.0.0"));
        assertFormat(Z.cidrv6(), "cidrv6", List.of("2001:db8::/32", "::1/128"),
                List.of("2001:db8::/129", "10.0.0.0/8", "::1"));
    }

    // @spec REQ-PRIM-005
    // @spec REQ-PRIM-006
    @Test
    void encodingTokensHashAndIsoFormatsShouldValidateCorrectly() {
        assertFormat(Z.base64(), "base64", List.of("aGVsbG8=", ""), List.of("***"));
        assertFormat(Z.base64Url(), "base64url", List.of("aGVsbG8", "_-8"), List.of("aGVsbG8=", "a+b/"));
        assertFormat(Z.hex(), "hex", List.of("deadBEEF", ""), List.of("abc", "zz"));
        assertFormat(Z.jwt(), "jwt", List.of("eyJhbGciOiJIUzI1NiJ9.e30.sig"),
                List.of("only.two", "!!!.e30.sig", "eHl6.e30.sig", "eyJhIjoxfQ.e30.sig", "eyJhbGciOiIifQ.e30.sig"));
        assertFormat(Z.emoji(), "emoji", List.of("\uD83D\uDE00", "hi \uD83D\uDE80", "★"), List.of("abc", ""));
        assertFormat(Z.e164(), "e164", List.of("+14155552671", "+55"), List.of("14155552671", "+0123", "+1"));
        assertFormat(Z.creditCard(), "credit_card", List.of("4111111111111111", "4111-1111 1111-1111"),
                List.of("4111111111111112", "411111", "41111111111111ab"));
        assertFormat(Z.iban(), "iban", List.of("GB82WEST12345698765432", "gb82 west 1234 5698 7654 32"),
                List.of("GB82WEST12345698765433", "GB82", "GB82-WEST12345698765432"));
        assertFormat(Z.currencyCode(), "currency_code", List.of("USD", "BRL"), List.of("usd", "US", "USDD"));
        assertFormat(Z.hash(HashAlgorithm.SHA256), "sha256_hex",
                List.of("a".repeat(64)), List.of("a".repeat(63), "z".repeat(64)));
        assertFormat(Z.stringFormat("even_len", s -> s.length() % 2 == 0), "even_len",
                List.of("ab"), List.of("abc"));

        assertFormat(Z.iso().date(), "iso_date", List.of("2024-02-29", "1999-12-31"),
                List.of("2023-02-29", "2024-13-01", "2024-1-1"));
        assertFormat(Z.iso().time(), "iso_time", List.of("23:59:59", "00:00:00.123", "12:30:00Z", "12:30:00+05:30"),
                List.of("24:00:00", "12:60:00", "12:30"));
        assertFormat(Z.iso().dateTime(), "iso_datetime",
                List.of("2024-01-02T03:04:05Z", "2024-01-02T03:04:05.123+01:00"),
                List.of("2024-01-02", "2024-01-02 03:04:05", "garbage"));
        assertFormat(Z.iso().dateTime(IsoDateTimeOptions.of().withLocal(true).withPrecision(3)), "iso_datetime",
                List.of("2024-01-02T03:04:05.123"), List.of("2024-01-02T03:04:05"));
        assertFormat(Z.iso().duration(), "iso_duration", List.of("P1Y2M3DT4H5M6S", "PT1.5S", "P3D"),
                List.of("P", "PT", "", "1Y"));
    }
}
