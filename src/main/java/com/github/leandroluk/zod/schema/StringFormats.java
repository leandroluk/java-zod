package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.HashAlgorithm;
import com.github.leandroluk.zod.HashEncoding;
import com.github.leandroluk.zod.ZodJsonException;
import com.github.leandroluk.zod.json.JsonDecoder;
import java.math.BigInteger;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Factory methods for top-level Zod v4 string format validators.
 */
// @spec REQ-PRIM-003
// @spec REQ-PRIM-004
// @spec REQ-PRIM-005
public final class StringFormats {
    private static final Pattern EMAIL_REGEX = Pattern.compile(
            "^(?i)[a-z0-9.!#$%&'*+/=?^_`{|}~-]+@[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+$"
    );
    private static final Pattern UUID_REGEX = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
    );
    private static final Pattern ULID_REGEX = Pattern.compile("^[0-9A-HJ-KM-NP-TV-Z]{26}$");
    private static final Pattern NANOID_REGEX = Pattern.compile("^[A-Za-z0-9_-]{21}$");
    private static final Pattern CUID_REGEX = Pattern.compile("^[cC][^\\s-]{8,}$");
    private static final Pattern CUID2_REGEX = Pattern.compile("^[a-z][a-z0-9]{23,31}$");
    private static final Pattern XID_REGEX = Pattern.compile("^[0-9a-v]{20}$");
    private static final Pattern KSUID_REGEX = Pattern.compile("^[0-9A-Za-z]{27}$");
    private static final Pattern E164_REGEX = Pattern.compile("^\\+[1-9]\\d{1,14}$");
    private static final Pattern MAC_REGEX = Pattern.compile("^([0-9A-Fa-f]{2}[:-]){5}([0-9A-Fa-f]{2})$");
    private static final Pattern HOST_REGEX = Pattern.compile(
            "^([a-zA-Z0-9]|[a-zA-Z0-9][a-zA-Z0-9\\-]{0,61}[a-zA-Z0-9])(\\.([a-zA-Z0-9]|[a-zA-Z0-9][a-zA-Z0-9\\-]{0,61}[a-zA-Z0-9]))*$"
    );
    private static final Pattern CURRENCY_REGEX = Pattern.compile("^[A-Z]{3}$");
    private static final Pattern BASE64URL_REGEX = Pattern.compile("^[A-Za-z0-9_-]*$");

    private StringFormats() {}

    // @spec REQ-PRIM-003
    public static StringSchema uuid() {
        return new StringSchema().withCustomCheck("uuid", s -> UUID_REGEX.matcher(s).matches());
    }

    // @spec REQ-PRIM-003
    public static StringSchema uuidv4() {
        return new StringSchema().withCustomCheck("uuid_v4", s ->
                UUID_REGEX.matcher(s).matches() && s.length() == 36 && s.charAt(14) == '4');
    }

    // @spec REQ-PRIM-003
    public static StringSchema uuidv6() {
        return new StringSchema().withCustomCheck("uuid_v6", s ->
                UUID_REGEX.matcher(s).matches() && s.length() == 36 && s.charAt(14) == '6');
    }

    // @spec REQ-PRIM-003
    public static StringSchema uuidv7() {
        return new StringSchema().withCustomCheck("uuid_v7", s ->
                UUID_REGEX.matcher(s).matches() && s.length() == 36 && s.charAt(14) == '7');
    }

    // @spec REQ-PRIM-003
    public static StringSchema guid() {
        return new StringSchema().withCustomCheck("guid", s -> UUID_REGEX.matcher(s).matches());
    }

    // @spec REQ-PRIM-003
    public static StringSchema ulid() {
        return new StringSchema().withCustomCheck("ulid", s -> ULID_REGEX.matcher(s).matches());
    }

    // @spec REQ-PRIM-003
    public static StringSchema nanoid() {
        return new StringSchema().withCustomCheck("nanoid", s -> NANOID_REGEX.matcher(s).matches());
    }

    // @spec REQ-PRIM-003
    public static StringSchema cuid() {
        return new StringSchema().withCustomCheck("cuid", s -> CUID_REGEX.matcher(s).matches());
    }

    // @spec REQ-PRIM-003
    public static StringSchema cuid2() {
        return new StringSchema().withCustomCheck("cuid2", s -> CUID2_REGEX.matcher(s).matches());
    }

    // @spec REQ-PRIM-003
    public static StringSchema xid() {
        return new StringSchema().withCustomCheck("xid", s -> XID_REGEX.matcher(s).matches());
    }

    // @spec REQ-PRIM-003
    public static StringSchema ksuid() {
        return new StringSchema().withCustomCheck("ksuid", s -> KSUID_REGEX.matcher(s).matches());
    }

    // @spec REQ-PRIM-004
    public static StringSchema email() {
        return new StringSchema().withCustomCheck("email", s -> EMAIL_REGEX.matcher(s).matches());
    }

    // @spec REQ-PRIM-004
    public static StringSchema url() {
        return new StringSchema().withCustomCheck("url", StringFormats::isValidUri);
    }

    // @spec REQ-PRIM-004
    public static StringSchema httpUrl() {
        return new StringSchema().withCustomCheck("http_url", s -> {
            if (!isValidUri(s)) {
                return false;
            }
            try {
                String scheme = new URI(s).getScheme();
                return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
            } catch (URISyntaxException e) {
                return false;
            }
        });
    }

    private static boolean isValidUri(String s) {
        if (s == null || s.isEmpty()) {
            return false;
        }
        try {
            URI uri = new URI(s);
            return uri.getScheme() != null && !uri.getScheme().isEmpty()
                    && uri.getRawAuthority() != null && !uri.getRawAuthority().isEmpty();
        } catch (URISyntaxException e) {
            return false;
        }
    }

    // @spec REQ-PRIM-004
    public static StringSchema hostname() {
        return new StringSchema().withCustomCheck("hostname", s ->
                s.length() <= 253 && HOST_REGEX.matcher(s).matches());
    }

    // @spec REQ-PRIM-004
    public static StringSchema ipv4() {
        return new StringSchema().withCustomCheck("ipv4", StringFormats::isValidIPv4);
    }

    // @spec REQ-PRIM-004
    public static StringSchema ipv6() {
        return new StringSchema().withCustomCheck("ipv6", StringFormats::isValidIPv6);
    }

    // @spec REQ-PRIM-004
    public static StringSchema mac() {
        return new StringSchema().withCustomCheck("mac", s -> MAC_REGEX.matcher(s).matches());
    }

    // @spec REQ-PRIM-004
    public static StringSchema cidrv4() {
        return new StringSchema().withCustomCheck("cidrv4", s -> {
            int slash = s.indexOf('/');
            if (slash <= 0 || slash != s.lastIndexOf('/')) {
                return false;
            }
            String addr = s.substring(0, slash);
            String prefixStr = s.substring(slash + 1);
            if (!isValidIPv4(addr)) {
                return false;
            }
            return parsePrefixLen(prefixStr, 32);
        });
    }

    // @spec REQ-PRIM-004
    public static StringSchema cidrv6() {
        return new StringSchema().withCustomCheck("cidrv6", s -> {
            int slash = s.indexOf('/');
            if (slash <= 0 || slash != s.lastIndexOf('/')) {
                return false;
            }
            String addr = s.substring(0, slash);
            String prefixStr = s.substring(slash + 1);
            if (!isValidIPv6(addr)) {
                return false;
            }
            return parsePrefixLen(prefixStr, 128);
        });
    }

    private static boolean parsePrefixLen(String s, int max) {
        if (s.isEmpty() || s.length() > 3) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isDigit(s.charAt(i))) {
                return false;
            }
        }
        int val = Integer.parseInt(s);
        return val >= 0 && val <= max;
    }

    static boolean isValidIPv4(String s) {
        if (s == null || s.isEmpty()) {
            return false;
        }
        String[] parts = s.split("\\.", -1);
        if (parts.length != 4) {
            return false;
        }
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3) {
                return false;
            }
            if (part.length() > 1 && part.charAt(0) == '0') {
                return false;
            }
            for (int i = 0; i < part.length(); i++) {
                if (!Character.isDigit(part.charAt(i))) {
                    return false;
                }
            }
            int val = Integer.parseInt(part);
            if (val < 0 || val > 255) {
                return false;
            }
        }
        return true;
    }

    static boolean isValidIPv6(String s) {
        if (s == null || s.isEmpty() || isValidIPv4(s)) {
            return false;
        }
        int doubleColon = s.indexOf("::");
        if (doubleColon != s.lastIndexOf("::")) {
            return false;
        }
        boolean hasDoubleColon = doubleColon >= 0;
        String[] parts;
        int groupCount = 0;
        if (hasDoubleColon) {
            String left = s.substring(0, doubleColon);
            String right = s.substring(doubleColon + 2);
            String[] leftParts = left.isEmpty() ? new String[0] : left.split(":", -1);
            String[] rightParts = right.isEmpty() ? new String[0] : right.split(":", -1);
            if (!validateIPv6Groups(leftParts, false) || !validateIPv6Groups(rightParts, true)) {
                return false;
            }
            groupCount = countIPv6Groups(leftParts) + countIPv6Groups(rightParts);
            return groupCount < 8;
        } else {
            parts = s.split(":", -1);
            if (!validateIPv6Groups(parts, true)) {
                return false;
            }
            return countIPv6Groups(parts) == 8;
        }
    }

    private static boolean validateIPv6Groups(String[] groups, boolean allowTrailingIPv4) {
        for (int i = 0; i < groups.length; i++) {
            String g = groups[i];
            if (g.isEmpty()) {
                return false;
            }
            if (allowTrailingIPv4 && i == groups.length - 1 && g.contains(".")) {
                if (!isValidIPv4(g)) {
                    return false;
                }
                continue;
            }
            if (g.length() > 4) {
                return false;
            }
            for (int j = 0; j < g.length(); j++) {
                char c = g.charAt(j);
                if (Character.digit(c, 16) < 0) {
                    return false;
                }
            }
        }
        return true;
    }

    private static int countIPv6Groups(String[] groups) {
        int count = 0;
        for (String g : groups) {
            count += g.contains(".") ? 2 : 1;
        }
        return count;
    }

    // @spec REQ-PRIM-005
    public static StringSchema base64() {
        return new StringSchema().withCustomCheck("base64", s -> {
            try {
                Base64.getDecoder().decode(s);
                return true;
            } catch (IllegalArgumentException e) {
                return false;
            }
        });
    }

    // @spec REQ-PRIM-005
    public static StringSchema base64Url() {
        return new StringSchema().withCustomCheck("base64url", s -> {
            if (!BASE64URL_REGEX.matcher(s).matches()) {
                return false;
            }
            try {
                Base64.getUrlDecoder().decode(s);
                return true;
            } catch (IllegalArgumentException e) {
                return false;
            }
        });
    }

    // @spec REQ-PRIM-005
    public static StringSchema hex() {
        return new StringSchema().withCustomCheck("hex", s -> {
            if (s.length() % 2 != 0) {
                return false;
            }
            try {
                HexFormat.of().parseHex(s);
                return true;
            } catch (IllegalArgumentException e) {
                return false;
            }
        });
    }

    // @spec REQ-PRIM-005
    public static StringSchema jwt() {
        return new StringSchema().withCustomCheck("jwt", s -> {
            String[] parts = s.split("\\.", -1);
            if (parts.length != 3 || !BASE64URL_REGEX.matcher(parts[0]).matches()) {
                return false;
            }
            byte[] headerBytes;
            try {
                headerBytes = Base64.getUrlDecoder().decode(parts[0]);
            } catch (IllegalArgumentException e) {
                return false;
            }
            try {
                Object parsed = JsonDecoder.decode(new String(headerBytes, StandardCharsets.UTF_8));
                if (!(parsed instanceof Map<?, ?> map)) {
                    return false;
                }
                return map.get("alg") instanceof String alg && !alg.isEmpty();
            } catch (ZodJsonException e) {
                return false;
            }
        });
    }

    // @spec REQ-PRIM-005
    public static StringSchema emoji() {
        return new StringSchema().withCustomCheck("emoji", s -> {
            for (int i = 0; i < s.length(); ) {
                int cp = s.codePointAt(i);
                i += Character.charCount(cp);
                if (Character.getType(cp) == Character.OTHER_SYMBOL
                        || (cp >= 0x1F600 && cp <= 0x1F64F)
                        || (cp >= 0x1F300 && cp <= 0x1F5FF)
                        || (cp >= 0x1F680 && cp <= 0x1F6FF)
                        || (cp >= 0x1F900 && cp <= 0x1F9FF)) {
                    return true;
                }
            }
            return false;
        });
    }

    // @spec REQ-PRIM-005
    public static StringSchema e164() {
        return new StringSchema().withCustomCheck("e164", s -> E164_REGEX.matcher(s).matches());
    }

    // @spec REQ-PRIM-005
    public static StringSchema creditCard() {
        return new StringSchema().withCustomCheck("credit_card", s -> {
            String digits = s.replace("-", "").replace(" ", "");
            if (digits.length() < 13 || digits.length() > 19) {
                return false;
            }
            int sum = 0;
            boolean alternate = false;
            for (int i = digits.length() - 1; i >= 0; i--) {
                char c = digits.charAt(i);
                if (c < '0' || c > '9') {
                    return false;
                }
                int n = c - '0';
                if (alternate) {
                    n *= 2;
                    if (n > 9) {
                        n -= 9;
                    }
                }
                sum += n;
                alternate = !alternate;
            }
            return sum % 10 == 0;
        });
    }

    // @spec REQ-PRIM-005
    public static StringSchema iban() {
        return new StringSchema().withCustomCheck("iban", s -> {
            String cleaned = s.replace(" ", "").toUpperCase(java.util.Locale.ROOT);
            if (cleaned.length() < 15 || cleaned.length() > 34) {
                return false;
            }
            String rearranged = cleaned.substring(4) + cleaned.substring(0, 4);
            StringBuilder numeric = new StringBuilder(rearranged.length() * 2);
            for (int i = 0; i < rearranged.length(); i++) {
                char c = rearranged.charAt(i);
                if (c >= '0' && c <= '9') {
                    numeric.append(c);
                } else if (c >= 'A' && c <= 'Z') {
                    numeric.append(c - 'A' + 10);
                } else {
                    return false;
                }
            }
            BigInteger bi = new BigInteger(numeric.toString(), 10);
            return bi.mod(BigInteger.valueOf(97)).intValue() == 1;
        });
    }

    // @spec REQ-PRIM-005
    public static StringSchema currencyCode() {
        return new StringSchema().withCustomCheck("currency_code", s -> CURRENCY_REGEX.matcher(s).matches());
    }

    // @spec REQ-PRIM-005
    public static StringSchema hash(HashAlgorithm alg, HashEncoding... enc) {
        Objects.requireNonNull(alg, "alg");
        HashEncoding encoding = (enc != null && enc.length > 0 && enc[0] != null) ? enc[0] : HashEncoding.HEX;
        int size = alg.byteLength();
        String name = alg.id() + "_" + encoding.id();
        return new StringSchema().withCustomCheck(name, s -> switch (encoding) {
            case HEX -> {
                if (s.length() != size * 2) {
                    yield false;
                }
                try {
                    HexFormat.of().parseHex(s);
                    yield true;
                } catch (IllegalArgumentException e) {
                    yield false;
                }
            }
            case BASE64 -> {
                try {
                    yield Base64.getDecoder().decode(s).length == size;
                } catch (IllegalArgumentException e) {
                    yield false;
                }
            }
            case BASE64_URL -> {
                if (!BASE64URL_REGEX.matcher(s).matches()) {
                    yield false;
                }
                try {
                    yield Base64.getUrlDecoder().decode(s).length == size;
                } catch (IllegalArgumentException e) {
                    yield false;
                }
            }
        });
    }

    // @spec REQ-PRIM-005
    public static StringSchema stringFormat(String name, Predicate<String> check) {
        Objects.requireNonNull(check, "check");
        return new StringSchema().withCustomCheck(name == null ? "" : name, check);
    }
}
