package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.StringBoolOptions;
import com.github.leandroluk.zod.json.JsonDecoder;
import com.github.leandroluk.zod.json.JsonWriter;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;

/**
 * Built-in bidirectional recipe codecs accessed via {@code Z.codecs()} and {@code Z.stringBool(...)}.
 */
// @spec REQ-PIPE-006
// @spec REQ-PIPE-008
public final class CodecRecipes {
    public static final CodecRecipes INSTANCE = new CodecRecipes();

    private CodecRecipes() {}

    // @spec REQ-PIPE-006
    public static CodecSchema<String, Boolean> stringBool(StringBoolOptions options) {
        StringBoolOptions cfg = options == null ? StringBoolOptions.DEFAULT : options;
        return new CodecSchema<>(
                new StringSchema(),
                new BooleanSchema(),
                s -> {
                    String cmp = cfg.caseSensitive() ? s : s.toLowerCase(Locale.ROOT);
                    for (String t : cfg.truthy()) {
                        String cand = cfg.caseSensitive() ? t : t.toLowerCase(Locale.ROOT);
                        if (cmp.equals(cand)) {
                            return Boolean.TRUE;
                        }
                    }
                    for (String f : cfg.falsy()) {
                        String cand = cfg.caseSensitive() ? f : f.toLowerCase(Locale.ROOT);
                        if (cmp.equals(cand)) {
                            return Boolean.FALSE;
                        }
                    }
                    throw new IllegalArgumentException("Invalid boolean string \"" + s + "\"");
                },
                b -> Boolean.TRUE.equals(b)
                        ? (cfg.truthy().isEmpty() ? "true" : cfg.truthy().getFirst())
                        : (cfg.falsy().isEmpty() ? "false" : cfg.falsy().getFirst())
        );
    }

    // @spec REQ-PIPE-008
    public CodecSchema<String, Object> jsonString() {
        return new CodecSchema<>(
                new StringSchema(),
                null,
                JsonDecoder::decode,
                JsonWriter::stringify
        );
    }

    // @spec REQ-PIPE-008
    public CodecSchema<String, byte[]> base64Bytes() {
        return new CodecSchema<>(
                new StringSchema(),
                new BytesSchema(),
                s -> Base64.getDecoder().decode(s),
                bytes -> Base64.getEncoder().encodeToString(bytes)
        );
    }

    // @spec REQ-PIPE-008
    public CodecSchema<String, Integer> stringInt() {
        return new CodecSchema<>(
                new StringSchema(),
                NumberSchema.int32(),
                s -> Integer.parseInt(s.trim()),
                i -> Integer.toString(i)
        );
    }

    // @spec REQ-PIPE-008
    public CodecSchema<String, Double> stringNumber() {
        return new CodecSchema<>(
                new StringSchema(),
                NumberSchema.float64(),
                s -> Double.parseDouble(s.trim()),
                d -> Double.toString(d)
        );
    }

    // @spec REQ-PIPE-008
    public CodecSchema<Long, Instant> epochDate() {
        return new CodecSchema<>(
                NumberSchema.int64(),
                new DateSchema(),
                ts -> Math.abs(ts) < 100_000_000_000L ? Instant.ofEpochSecond(ts) : Instant.ofEpochMilli(ts),
                Instant::toEpochMilli
        );
    }
}
