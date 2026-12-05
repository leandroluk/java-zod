package io.github.leandroluk.zod.json;

import io.github.leandroluk.zod.ZodCancelledException;
import io.github.leandroluk.zod.ZodJsonException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Zero-dependency RFC 8259 JSON decoder supporting {@link String}, {@code byte[]},
 * {@link Reader}, and {@link InputStream}. Preserves exact integer precision beyond
 * IEEE-754 {@code double} via {@link JsonNumber}.
 */
// @spec REQ-CORE-003
// @spec REQ-OPT-002
// @spec REQ-OPT-003
public final class JsonDecoder {
    private static final int MAX_DEPTH = 1024;
    private static final long MAX_EXACT_DOUBLE_INT = (1L << 53) - 1;

    private final CharSource source;
    private final BooleanSupplier cancelCheck;
    private final StringBuilder scratch = new StringBuilder(64);
    private int depth;
    private int opsSinceCheck;

    public interface CharSource {
        int peek() throws IOException;
        int read() throws IOException;
    }

    public interface StreamValueReader {
        Object readValue() throws IOException;
        void skipValue() throws IOException;
    }

    public interface ObjectStreamHandler {
        void onField(String key, StreamValueReader reader) throws IOException;
        void onNonObject(Object value);
    }

    private JsonDecoder(CharSource source, BooleanSupplier cancelCheck) {
        this.source = source;
        this.cancelCheck = cancelCheck;
    }

    // @spec REQ-CORE-003
    public static Object decode(String json) {
        return decode(json, null);
    }

    // @spec REQ-CORE-003
    public static Object decode(String json, BooleanSupplier cancelCheck) {
        if (json == null) {
            throw new ZodJsonException("JSON input cannot be null");
        }
        return new JsonDecoder(new StringSource(json), cancelCheck).parseRoot();
    }

    // @spec REQ-CORE-003
    public static Object decode(byte[] utf8Json) {
        return decode(utf8Json, null);
    }

    // @spec REQ-CORE-003
    public static Object decode(byte[] utf8Json, BooleanSupplier cancelCheck) {
        if (utf8Json == null) {
            throw new ZodJsonException("JSON byte[] input cannot be null");
        }
        return decode(new String(utf8Json, StandardCharsets.UTF_8), cancelCheck);
    }

    // @spec REQ-CORE-003
    public static Object decode(Reader reader) {
        return decode(reader, null);
    }

    // @spec REQ-CORE-003
    public static Object decode(Reader reader, BooleanSupplier cancelCheck) {
        if (reader == null) {
            throw new ZodJsonException("JSON Reader cannot be null");
        }
        return new JsonDecoder(new ReaderSource(reader), cancelCheck).parseRoot();
    }

    // @spec REQ-CORE-003
    public static Object decode(InputStream inputStream) {
        return decode(inputStream, null);
    }

    // @spec REQ-CORE-003
    public static Object decode(InputStream inputStream, BooleanSupplier cancelCheck) {
        if (inputStream == null) {
            throw new ZodJsonException("JSON InputStream cannot be null");
        }
        return decode(new InputStreamReader(inputStream, StandardCharsets.UTF_8), cancelCheck);
    }

    // @spec REQ-OPT-002
    public static void decodeObjectStream(
            String json,
            BooleanSupplier cancelCheck,
            ObjectStreamHandler handler
    ) {
        if (json == null) {
            throw new ZodJsonException("JSON input cannot be null");
        }
        new JsonDecoder(new StringSource(json), cancelCheck).parseObjectStreamRoot(handler);
    }

    // @spec REQ-OPT-002
    public static void decodeObjectStream(
            byte[] utf8Json,
            BooleanSupplier cancelCheck,
            ObjectStreamHandler handler
    ) {
        if (utf8Json == null) {
            throw new ZodJsonException("JSON byte[] input cannot be null");
        }
        decodeObjectStream(new String(utf8Json, StandardCharsets.UTF_8), cancelCheck, handler);
    }

    private void parseObjectStreamRoot(ObjectStreamHandler handler) {
        try {
            skipWhitespace();
            int first = source.peek();
            if (first == -1) {
                throw new ZodJsonException("Unexpected end of JSON input");
            }
            if (first != '{') {
                Object val = parseValue();
                skipWhitespace();
                if (source.peek() != -1) {
                    throw new ZodJsonException("Unexpected trailing JSON token: '" + (char) source.peek() + "'");
                }
                handler.onNonObject(val);
                return;
            }
            enterContainer();
            source.read(); // '{'
            skipWhitespace();
            if (source.peek() == '}') {
                source.read();
                depth--;
                skipWhitespace();
                if (source.peek() != -1) {
                    throw new ZodJsonException("Unexpected trailing JSON token: '" + (char) source.peek() + "'");
                }
                return;
            }
            StreamValueReader reader = new StreamValueReader() {
                @Override
                public Object readValue() throws IOException {
                    return parseValue();
                }

                @Override
                public void skipValue() throws IOException {
                    JsonDecoder.this.skipValue();
                }
            };
            while (true) {
                skipWhitespace();
                if (source.peek() != '"') {
                    throw new ZodJsonException("Expected string key in JSON object");
                }
                String key = parseString();
                skipWhitespace();
                if (source.read() != ':') {
                    throw new ZodJsonException("Expected ':' after object key \"" + key + "\"");
                }
                skipWhitespace();
                handler.onField(key, reader);
                skipWhitespace();
                int next = source.read();
                if (next == '}') {
                    depth--;
                    break;
                }
                if (next != ',') {
                    throw new ZodJsonException("Expected ',' or '}' in JSON object");
                }
            }
            skipWhitespace();
            if (source.peek() != -1) {
                throw new ZodJsonException("Unexpected trailing JSON token: '" + (char) source.peek() + "'");
            }
        } catch (IOException e) {
            throw new ZodJsonException("Failed to read JSON input", e);
        }
    }

    private void skipValue() throws IOException {
        checkCancelled();
        skipWhitespace();
        int ch = source.peek();
        switch (ch) {
            case -1 -> throw new ZodJsonException("Unexpected end of JSON input");
            case '{' -> {
                enterContainer();
                source.read();
                skipWhitespace();
                if (source.peek() == '}') {
                    source.read();
                    depth--;
                    return;
                }
                while (true) {
                    skipWhitespace();
                    if (source.peek() != '"') {
                        throw new ZodJsonException("Expected string key in JSON object");
                    }
                    skipString();
                    skipWhitespace();
                    if (source.read() != ':') {
                        throw new ZodJsonException("Expected ':' after object key");
                    }
                    skipValue();
                    skipWhitespace();
                    int next = source.read();
                    if (next == '}') {
                        depth--;
                        return;
                    }
                    if (next != ',') {
                        throw new ZodJsonException("Expected ',' or '}' in JSON object");
                    }
                }
            }
            case '[' -> {
                enterContainer();
                source.read();
                skipWhitespace();
                if (source.peek() == ']') {
                    source.read();
                    depth--;
                    return;
                }
                while (true) {
                    skipValue();
                    skipWhitespace();
                    int next = source.read();
                    if (next == ']') {
                        depth--;
                        return;
                    }
                    if (next != ',') {
                        throw new ZodJsonException("Expected ',' or ']' in JSON array");
                    }
                }
            }
            case '"' -> skipString();
            case 't' -> parseLiteral("true", Boolean.TRUE);
            case 'f' -> parseLiteral("false", Boolean.FALSE);
            case 'n' -> parseLiteral("null", null);
            default -> {
                if (ch == '-' || (ch >= '0' && ch <= '9')) {
                    parseNumber();
                    return;
                }
                throw new ZodJsonException("Unexpected character in JSON: '" + (char) ch + "'");
            }
        }
    }

    private void skipString() throws IOException {
        if (source instanceof StringSource ss && ss.skipFastUnescapedString()) {
            return;
        }
        source.read(); // opening '"' (guaranteed by callers)
        while (true) {
            int ch = source.read();
            if (ch == -1) {
                throw new ZodJsonException("Unterminated JSON string");
            }
            if (ch == '"') {
                return;
            }
            if (ch < 0x20) {
                throw new ZodJsonException("Unescaped control character in JSON string");
            }
            if (ch == '\\') {
                int esc = source.read();
                if (esc == -1) {
                    throw new ZodJsonException("Unterminated escape sequence in JSON string");
                }
                if (esc == 'u') {
                    readUnicodeEscape();
                } else if (esc != '"' && esc != '\\' && esc != '/' && esc != 'b'
                        && esc != 'f' && esc != 'n' && esc != 'r' && esc != 't') {
                    throw new ZodJsonException("Invalid escape sequence '\\" + (char) esc + "'");
                }
            }
        }
    }

    private Object parseRoot() {
        try {
            skipWhitespace();
            if (source.peek() == -1) {
                throw new ZodJsonException("Unexpected end of JSON input");
            }
            Object value = parseValue();
            skipWhitespace();
            if (source.peek() != -1) {
                throw new ZodJsonException("Unexpected trailing JSON token: '" + (char) source.peek() + "'");
            }
            return value;
        } catch (IOException e) {
            throw new ZodJsonException("Failed to read JSON input", e);
        }
    }

    private Object parseValue() throws IOException {
        checkCancelled();
        skipWhitespace();
        int ch = source.peek();
        return switch (ch) {
            case -1 -> throw new ZodJsonException("Unexpected end of JSON input");
            case '{' -> parseObject();
            case '[' -> parseArray();
            case '"' -> parseString();
            case 't' -> parseLiteral("true", Boolean.TRUE);
            case 'f' -> parseLiteral("false", Boolean.FALSE);
            case 'n' -> parseLiteral("null", null);
            default -> {
                if (ch == '-' || (ch >= '0' && ch <= '9')) {
                    yield parseNumber();
                }
                throw new ZodJsonException("Unexpected character in JSON: '" + (char) ch + "'");
            }
        };
    }

    private Map<String, Object> parseObject() throws IOException {
        enterContainer();
        source.read(); // '{'
        skipWhitespace();
        Map<String, Object> map = new LinkedHashMap<>();
        if (source.peek() == '}') {
            source.read();
            depth--;
            return map;
        }
        while (true) {
            skipWhitespace();
            if (source.peek() != '"') {
                throw new ZodJsonException("Expected string key in JSON object");
            }
            String key = parseString();
            skipWhitespace();
            if (source.read() != ':') {
                throw new ZodJsonException("Expected ':' after object key \"" + key + "\"");
            }
            Object value = parseValue();
            map.put(key, value);
            skipWhitespace();
            int next = source.read();
            if (next == '}') {
                depth--;
                return map;
            }
            if (next != ',') {
                throw new ZodJsonException("Expected ',' or '}' in JSON object");
            }
        }
    }

    private List<Object> parseArray() throws IOException {
        enterContainer();
        source.read(); // '['
        skipWhitespace();
        List<Object> list = new ArrayList<>();
        if (source.peek() == ']') {
            source.read();
            depth--;
            return list;
        }
        while (true) {
            list.add(parseValue());
            skipWhitespace();
            int next = source.read();
            if (next == ']') {
                depth--;
                return list;
            }
            if (next != ',') {
                throw new ZodJsonException("Expected ',' or ']' in JSON array");
            }
        }
    }

    private String parseString() throws IOException {
        if (source instanceof StringSource ss) {
            String fast = ss.tryReadFastUnescapedString();
            if (fast != null) {
                return fast;
            }
        }
        source.read(); // opening '"' (guaranteed by callers)
        scratch.setLength(0);
        while (true) {
            int ch = source.read();
            if (ch == -1) {
                throw new ZodJsonException("Unterminated JSON string");
            }
            if (ch == '"') {
                return scratch.toString();
            }
            if (ch < 0x20) {
                throw new ZodJsonException("Unescaped control character in JSON string");
            }
            if (ch == '\\') {
                int esc = source.read();
                if (esc == -1) {
                    throw new ZodJsonException("Unterminated escape sequence in JSON string");
                }
                switch (esc) {
                    case '"' -> scratch.append('"');
                    case '\\' -> scratch.append('\\');
                    case '/' -> scratch.append('/');
                    case 'b' -> scratch.append('\b');
                    case 'f' -> scratch.append('\f');
                    case 'n' -> scratch.append('\n');
                    case 'r' -> scratch.append('\r');
                    case 't' -> scratch.append('\t');
                    case 'u' -> scratch.append(readUnicodeEscape());
                    default -> throw new ZodJsonException("Invalid escape sequence '\\" + (char) esc + "'");
                }
            } else {
                scratch.append((char) ch);
            }
        }
    }

    private char readUnicodeEscape() throws IOException {
        int code = 0;
        for (int i = 0; i < 4; i++) {
            int hex = source.read();
            int digit = Character.digit(hex, 16);
            if (digit < 0) {
                throw new ZodJsonException("Invalid \\uXXXX unicode escape in JSON string");
            }
            code = (code << 4) | digit;
        }
        return (char) code;
    }

    private Object parseLiteral(String expected, Object result) throws IOException {
        for (int i = 0; i < expected.length(); i++) {
            int ch = source.read();
            if (ch != expected.charAt(i)) {
                throw new ZodJsonException("Invalid JSON literal, expected " + expected);
            }
        }
        return result;
    }

    private Object parseNumber() throws IOException {
        scratch.setLength(0);
        boolean negative = false;
        if (source.peek() == '-') {
            negative = true;
            scratch.append((char) source.read());
        }

        int firstDigit = source.peek();
        if (firstDigit < '0' || firstDigit > '9') {
            throw new ZodJsonException("Invalid JSON number");
        }
        if (firstDigit == '0') {
            scratch.append((char) source.read());
            int afterZero = source.peek();
            if (afterZero >= '0' && afterZero <= '9') {
                throw new ZodJsonException("Leading zero is not allowed in JSON number");
            }
        } else {
            readDigits();
        }

        boolean isFloat = false;
        if (source.peek() == '.') {
            isFloat = true;
            scratch.append((char) source.read());
            if (!isDigit(source.peek())) {
                throw new ZodJsonException("Expected digit after decimal point in JSON number");
            }
            readDigits();
        }

        int exp = source.peek();
        if (exp == 'e' || exp == 'E') {
            isFloat = true;
            scratch.append((char) source.read());
            int sign = source.peek();
            if (sign == '+' || sign == '-') {
                scratch.append((char) source.read());
            }
            if (!isDigit(source.peek())) {
                throw new ZodJsonException("Expected digit in JSON number exponent");
            }
            readDigits();
        }

        String text = scratch.toString();
        if (!isFloat) {
            if (text.length() <= (negative ? 17 : 16)) {
                long parsed = Long.parseLong(text);
                if (Math.abs(parsed) <= MAX_EXACT_DOUBLE_INT) {
                    return (double) parsed;
                }
            }
            return new JsonNumber(text);
        }

        double value = Double.parseDouble(text);
        if (Double.isInfinite(value) || (text.length() > 15 && significantDigits(text) > 15)) {
            return new JsonNumber(text);
        }
        return value;
    }

    /** Counts mantissa digits excluding leading zeros; more than 15 may not survive a double round-trip. */
    private static int significantDigits(String text) {
        int count = 0;
        boolean leading = true;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == 'e' || c == 'E') {
                break;
            }
            if (c >= '0' && c <= '9') {
                if (leading && c == '0') {
                    continue;
                }
                leading = false;
                count++;
            }
        }
        return count;
    }

    private void readDigits() throws IOException {
        while (isDigit(source.peek())) {
            scratch.append((char) source.read());
        }
    }

    private static boolean isDigit(int ch) {
        return ch >= '0' && ch <= '9';
    }

    private void skipWhitespace() throws IOException {
        while (true) {
            int ch = source.peek();
            if (ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r') {
                source.read();
            } else {
                return;
            }
        }
    }

    private void enterContainer() {
        depth++;
        if (depth > MAX_DEPTH) {
            throw new ZodJsonException("JSON nesting depth exceeded maximum of " + MAX_DEPTH);
        }
    }

    private void checkCancelled() {
        if (cancelCheck != null && (++opsSinceCheck & 63) == 0 && cancelCheck.getAsBoolean()) {
            throw new ZodCancelledException("JSON decoding cancelled");
        }
    }

    private static final class StringSource implements CharSource {
        private final String s;
        private int pos;

        StringSource(String s) {
            this.s = s;
        }

        @Override
        public int peek() {
            return pos < s.length() ? s.charAt(pos) : -1;
        }

        @Override
        public int read() {
            return pos < s.length() ? s.charAt(pos++) : -1;
        }

        String tryReadFastUnescapedString() {
            int start = pos + 1;
            int len = s.length();
            for (int i = start; i < len; i++) {
                char c = s.charAt(i);
                if (c == '"') {
                    pos = i + 1;
                    return s.substring(start, i);
                }
                if (c == '\\' || c < 0x20) {
                    return null;
                }
            }
            return null;
        }

        boolean skipFastUnescapedString() {
            int len = s.length();
            for (int i = pos + 1; i < len; i++) {
                char c = s.charAt(i);
                if (c == '"') {
                    pos = i + 1;
                    return true;
                }
                if (c == '\\' || c < 0x20) {
                    return false;
                }
            }
            return false;
        }
    }

    private static final class ReaderSource implements CharSource {
        private final Reader reader;
        private final char[] buf = new char[4096];
        private int pos;
        private int len;

        ReaderSource(Reader reader) {
            this.reader = reader;
        }

        @Override
        public int peek() throws IOException {
            if (pos >= len && !fill()) {
                return -1;
            }
            return buf[pos];
        }

        @Override
        public int read() throws IOException {
            if (pos >= len && !fill()) {
                return -1;
            }
            return buf[pos++];
        }

        private boolean fill() throws IOException {
            len = reader.read(buf);
            pos = 0;
            return len > 0;
        }
    }
}
