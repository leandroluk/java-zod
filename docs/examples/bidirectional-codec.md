# Bidirectional Codec

Using `Z.codec`, `Z.codecs().jsonString(...)`, and `Z.stringBool()` to decode typed Java values from wire strings and re-encode them back into validated serialized strings.

```java
import com.github.leandroluk.zod.*;
import com.github.leandroluk.zod.schema.CodecSchema;
import java.time.Instant;
import java.util.Map;

public class BidirectionalCodecExample {

    public static void main(String[] args) {
        // 1. ISO-8601 String <-> java.time.Instant
        CodecSchema<String, Instant> timestampCodec = Z.codec(
                Z.iso().dateTime(),
                Z.date(),
                Instant::parse,
                Instant::toString
        );

        Instant parsed = timestampCodec.decode("2026-12-05T15:30:00Z");
        String wireIso = timestampCodec.encode(parsed); // "2026-12-05T15:30:00Z"

        // 2. JSON string <-> validated Map<String, Object>
        Schema<Map<String, Object>> configObject = Z.object(b -> b
                .field("featureX", Z.bool())
                .field("maxRetries", Z.integer().min(0).max(10))
        ).strict();

        CodecSchema<String, Map<String, Object>> jsonConfigCodec = Z.codecs().jsonString(configObject);

        Map<String, Object> config = jsonConfigCodec.decode("{\"featureX\":true,\"maxRetries\":3}");
        String encodedJson = jsonConfigCodec.encode(config);

        // 3. StringBool flag codec
        CodecSchema<String, Boolean> flagCodec = Z.stringBool();
        boolean enabled = flagCodec.decode("yes");   // true
        String serialized = flagCodec.encode(false); // "false"

        System.out.println(wireIso + " | " + encodedJson + " | " + enabled + " | " + serialized);
    }
}
```
