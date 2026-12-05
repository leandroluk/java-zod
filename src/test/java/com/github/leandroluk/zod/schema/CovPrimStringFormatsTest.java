package com.github.leandroluk.zod.schema;

import static com.github.leandroluk.zod.schema.CovPrimSupport.first;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.leandroluk.zod.HashAlgorithm;
import com.github.leandroluk.zod.HashEncoding;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.Z;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;

class CovPrimStringFormatsTest {

    private static void check(Schema<String> schema, String format, List<String> valid, List<String> invalid) {
        for (String v : valid) {
            assertEquals(v, schema.parse(v), "should accept '" + v + "' for " + format);
        }
        for (String v : invalid) {
            var issue = first(schema, v);
            assertEquals(IssueCode.INVALID_FORMAT, issue.code(), "should reject '" + v + "' for " + format);
            assertEquals(format, issue.format());
            assertEquals(v, issue.input());
        }
        assertEquals(IssueCode.INVALID_TYPE, first(schema, 1).code());
    }

    private static String cp(int codePoint) {
        return new String(Character.toChars(codePoint));
    }

    private static String b64url(String s) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void uuidFamilyShouldValidateShapeAndVersion() {
        String v1 = "123e4567-e89b-12d3-a456-426614174000";
        String v4 = "550e8400-e29b-41d4-a716-446655440000";
        String v6 = "1ec9414c-232a-6b00-b3c8-9e6bdeced846";
        String v7 = "018f2d9e-5f3a-7b3c-8a1d-123456789abc";
        List<String> shape = List.of("", "not-a-uuid", "123e4567e89b12d3a456426614174000", "123e4567-e89b-12d3-a456-42661417400g");
        check(Z.uuid(), "uuid", List.of(v1, v4, v6, v7, v4.toUpperCase()), shape);
        check(Z.guid(), "guid", List.of(v1, v4), shape);
        check(Z.uuidv4(), "uuid_v4", List.of(v4), List.of(v1, v6, v7, "x"));
        check(Z.uuidv6(), "uuid_v6", List.of(v6), List.of(v1, v4, v7, "x"));
        check(Z.uuidv7(), "uuid_v7", List.of(v7), List.of(v1, v4, v6, "x"));
    }

    @Test
    void shortIdFormatsShouldValidateAlphabetAndLength() {
        check(Z.ulid(), "ulid", List.of("01ARZ3NDEKTSV4RRFFQ69G5FAV"),
                List.of("", "01ARZ3NDEKTSV4RRFFQ69G5FA", "01ARZ3NDEKTSV4RRFFQ69G5FAU", "01arz3ndektsv4rrffq69g5fav"));
        check(Z.nanoid(), "nanoid", List.of("V1StGXR8_Z5jdHi6B-myT"),
                List.of("", "V1StGXR8_Z5jdHi6B-my", "V1StGXR8_Z5jdHi6B-myT!"));
        check(Z.cuid(), "cuid", List.of("cjld2cjxh0000qzrmn831i7rn", "Cabcdefgh"),
                List.of("", "xjld2cjxh0000qzrmn831i7rn", "cshort", "cjld2cjxh0000 qzrmn831i7rn", "c-jld2cjxh0000qzrmn"));
        check(Z.cuid2(), "cuid2", List.of("tz4a98xxat96iws9zmbrgj3a"),
                List.of("", "Tz4a98xxat96iws9zmbrgj3a", "tz4a98xxat96iws9zmbrgj3", "1z4a98xxat96iws9zmbrgj3a",
                        "tz4a98xxat96iws9zmbrgj3aaaaaaaaaaaa"));
        check(Z.xid(), "xid", List.of("9m4e2mr0ui3e8a215n4g"),
                List.of("", "9m4e2mr0ui3e8a215n4", "9m4e2mr0ui3e8a215n4z", "9M4E2MR0UI3E8A215N4G"));
        check(Z.ksuid(), "ksuid", List.of("0ujsswThIGTUYm2K8FjOOfXtY1K"),
                List.of("", "0ujsswThIGTUYm2K8FjOOfXtY1", "0ujsswThIGTUYm2K8FjOOfXtY1-"));
    }

    @Test
    void emailShouldValidateLocalAndDomainParts() {
        check(Z.email(), "email",
                List.of("a@example.com", "a.b+c@sub.example.co", "USER@EXAMPLE.COM", "x_y@a-b.io"),
                List.of("", "a@b", "@example.com", "a b@example.com", "a@-bad.com", "a@bad-.com", "a@@example.com",
                        "plain"));
    }

    @Test
    void urlFormatsShouldRequireSchemeAndAuthority() {
        check(Z.url(), "url",
                List.of("https://example.com", "ftp://host/path?q=1", "http://localhost:8080", "custom://host"),
                List.of("", "example.com", "mailto:a@b.com", "http:///nohost", "ht tp://x.com", "/relative/path"));
        check(Z.httpUrl(), "http_url",
                List.of("http://example.com", "https://example.com/a?b=c", "HTTP://EXAMPLE.COM", "HtTpS://x.io"),
                List.of("", "ftp://example.com", "custom://host", "example.com", "http://a b.com", "mailto:a@b.com"));
    }

    @Test
    void hostnameShouldEnforceLabelRulesAndLength() {
        check(Z.hostname(), "hostname",
                List.of("example.com", "a", "localhost", "a-b.c-d.example", "123.456", "x".repeat(63) + ".com"),
                List.of("", "-bad.com", "bad-.com", "a..b", "bad_host", "a b", ".leading", "trailing.",
                        "x".repeat(64) + ".com", ("a".repeat(60) + ".").repeat(5) + "com"));
    }

    @Test
    void ipv4ShouldRejectMalformedOctets() {
        check(Z.ipv4(), "ipv4",
                List.of("0.0.0.0", "192.168.0.1", "255.255.255.255", "1.2.3.4"),
                List.of("", "256.1.1.1", "1.2.3", "01.2.3.4", "1.2.3.4.5", "1.2.3.a", "1234.1.1.1", "1..2.3", ".1.2.3",
                        "1.2.3.", "1.2.3.-4", "١.٢.٣.٤", "1.2.3.٤"));
    }

    @Test
    void ipv6ShouldHandleCompressionAndEmbeddedIpv4() {
        check(Z.ipv6(), "ipv6",
                List.of("2001:db8::1", "::1", "::", "1:2:3:4:5:6:7:8", "::ffff:192.168.0.1", "1::", "1:2:3:4:5:6:1.2.3.4",
                        "FE80::ABCD", "1:2:3:4:5:6:7::", "::2:3:4:5:6:7:8"),
                List.of("", "1.2.3.4", "1::2::3", "12345::1", "1:2:3:4:5:6:7", "1:2:3:4:5:6:7:8:9", "g::1",
                        "1:2:3:4:5:6:7:8::", "::1:2:3:4:5:6:7:8", ":1:2:3:4:5:6:7", "1::2:", "::1.2.3.256", "1.2.3.4::1",
                        "::1.2.3.4:5", "1:::2", "1:2:3:4:5:6:7:1.2.3.4", "abc"));
    }

    @Test
    void macShouldAcceptColonAndDashSeparators() {
        check(Z.mac(), "mac",
                List.of("00:1A:2B:3C:4D:5E", "00-1a-2b-3c-4d-5e"),
                List.of("", "00:1A:2B:3C:4D", "00:1A:2B:3C:4D:5E:6F", "zz:1A:2B:3C:4D:5E", "001A2B3C4D5E"));
    }

    @Test
    void cidrShouldValidateAddressAndPrefix() {
        check(Z.cidrv4(), "cidrv4",
                List.of("10.0.0.0/8", "0.0.0.0/0", "10.0.0.0/32", "192.168.1.0/24"),
                List.of("", "10.0.0.0/33", "10.0.0.0", "/8", "10.0.0.0/8/8", "10.0.0.0/", "10.0.0.0/abc", "10.0.0.0/1234",
                        "300.0.0.0/8", "10.0.0.0/٨", "10.0.0.0/-1"));
        check(Z.cidrv6(), "cidrv6",
                List.of("2001:db8::/32", "::/0", "::1/128"),
                List.of("", "::1/129", "::1", "/8", "::1/8/8", "::1/", "zz::/8", "::1/abc"));
    }

    @Test
    void base64FormatsShouldValidateAlphabetAndPadding() {
        check(Z.base64(), "base64", List.of("aGVsbG8=", "", "aGVsbG8h", "aGVsbG8"), List.of("!!!", "a", "aGVs bG8"));
        check(Z.base64Url(), "base64url", List.of("aGVsbG8", "", "a-_b"), List.of("aGVs+G8", "a", "aGVs bG8", "a=="));
    }

    @Test
    void hexShouldRequireEvenLengthAndHexDigits() {
        check(Z.hex(), "hex", List.of("deadBEEF", "", "00"), List.of("abc", "zz", "0g", "dead beef"));
    }

    @Test
    void jwtShouldValidateStructureAndHeader() {
        String header = b64url("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
        String payload = b64url("{\"sub\":\"1\"}");
        check(Z.jwt(), "jwt",
                List.of(header + "." + payload + ".sig", header + "." + payload + "."),
                List.of("", "a.b", "a.b.c.d", "!!." + payload + ".s", "a." + payload + ".s",
                        b64url("not json") + ".x.y", b64url("[1]") + ".x.y", b64url("{\"typ\":\"JWT\"}") + ".x.y",
                        b64url("{\"alg\":\"\"}") + ".x.y", b64url("{\"alg\":1}") + ".x.y"));
    }

    @Test
    void emojiShouldDetectSymbolsAndEmojiBlocks() {
        check(Z.emoji(), "emoji",
                List.of(cp(0x1F600), "a" + cp(0x1F600), cp(0xA9), cp(0x1F3FB), cp(0x1F680), cp(0x1F6D8)), 
                List.of("", "abc", "123", cp(0x1FFFE), cp(0x1F2FF)));
    }

    @Test
    void e164ShouldRequirePlusAndLeadingNonZero() {
        check(Z.e164(), "e164", List.of("+14155552671", "+12", "+123456789012345"),
                List.of("", "14155552671", "+0123", "+1", "+1234567890123456", "+1a23"));
    }

    @Test
    void creditCardShouldApplyLuhnAndLengthRules() {
        check(Z.creditCard(), "credit_card",
                List.of("4242 4242 4242 4242", "4242-4242-4242-4242", "5555555555554444", "378282246310005"),
                List.of("", "4242/4242/4242/4242", "4242 4242 4242 4241", "4242", "42424242424242424242", "4242 4242 4242 424a",
                        "4242 4242 4242 4243"));
    }

    @Test
    void ibanShouldApplyMod97AndLengthRules() {
        check(Z.iban(), "iban",
                List.of("GB82 WEST 1234 5698 7654 32", "DE89370400440532013000", "gb82west12345698765432"),
                List.of("", "GB82WEST12345698765433", "GB82", "GB82WEST1234569876543!", "A".repeat(35),
                        "GB82WEST1234569876543$", "GB82WEST1234569876543["));
    }

    @Test
    void currencyCodeShouldRequireThreeUppercaseLetters() {
        check(Z.currencyCode(), "currency_code", List.of("USD", "BRL"), List.of("", "usd", "US", "USDD", "U5D"));
    }

    @Test
    void hashShouldValidateEachAlgorithmAndEncoding() {
        for (HashAlgorithm alg : HashAlgorithm.values()) {
            byte[] bytes = new byte[alg.byteLength()];
            java.util.Arrays.fill(bytes, (byte) 0xAB);
            String hex = java.util.HexFormat.of().formatHex(bytes);
            String b64 = Base64.getEncoder().encodeToString(bytes);
            String b64u = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            check(Z.hash(alg), alg.id() + "_hex", List.of(hex), List.of("", hex + "00", "zz" + hex.substring(2), hex.substring(2)));
            check(Z.hash(alg, HashEncoding.HEX), alg.id() + "_hex", List.of(hex), List.of("", "ab"));
            check(Z.hash(alg, HashEncoding.BASE64), alg.id() + "_base64", List.of(b64), List.of("", "!!!!", "QUJD"));
            check(Z.hash(alg, HashEncoding.BASE64_URL), alg.id() + "_base64url", List.of(b64u),
                    List.of("", "QUJD", "+" + b64u.substring(1), "a"));
        }
        // null / empty / null-first encoding options fall back to hex
        check(Z.hash(HashAlgorithm.MD5, (HashEncoding[]) null), "md5_hex", List.of("00".repeat(16)), List.of("00"));
        check(Z.hash(HashAlgorithm.MD5, new HashEncoding[] {null}), "md5_hex", List.of("ff".repeat(16)), List.of("ff"));
        assertThrows(NullPointerException.class, () -> Z.hash(null));
    }

    @Test
    void stringFormatShouldRejectNullPredicate() {
        assertThrows(NullPointerException.class, () -> Z.stringFormat("x", null));
        check(Z.stringFormat("starts_x", s -> s.startsWith("x")), "starts_x", List.of("xa"), List.of("ya"));
    }
}
