# Example: Bidirectional Codecs

This recipe demonstrates using `Z.codec` to convert complex data structures back and forth with symmetry guarantees: the wire side is validated before decoding, and the domain side is validated again before encoding.

## Complete Example

```java
import io.github.leandroluk.zod.ParseResult;
import io.github.leandroluk.zod.Z;
import io.github.leandroluk.zod.ZodException;
import io.github.leandroluk.zod.schema.CodecSchema;

public class CoordinatesCodec {

    // Define target domain type
    record Coordinates(double latitude, double longitude) {}

    public static void main(String[] args) {
        // String to Coordinates Codec ("lat,lng" <-> Coordinates)
        CodecSchema<String, Coordinates> coordCodec = Z.codec(
                // Wire side: only well-formed "lat,lng" strings are decoded
                Z.string().regex("^-?\\d+(\\.\\d+)?,-?\\d+(\\.\\d+)?$"),
                // Domain side: only plausible coordinates are encoded
                Z.custom(Coordinates.class, v -> v instanceof Coordinates c
                        && Math.abs(c.latitude()) <= 90 && Math.abs(c.longitude()) <= 180),
                // Decode: parse "40.7128,-74.0060" into Coordinates
                raw -> {
                    String[] parts = raw.split(",");
                    return new Coordinates(Double.parseDouble(parts[0]), Double.parseDouble(parts[1]));
                },
                // Encode: format Coordinates back into a "lat,lng" string
                c -> String.format(java.util.Locale.ROOT, "%.4f,%.4f", c.latitude(), c.longitude())
        );

        // 1. Decoding
        Coordinates coords = coordCodec.decodeValue("37.7749,-122.4194");
        System.out.println("Decoded: " + coords);

        // 2. Encoding
        String encoded = coordCodec.encode(coords);
        System.out.println("Encoded: " + encoded);

        // 3. Invalid input is reported through the usual error channel
        ParseResult<Coordinates> bad = coordCodec.safeParse("not-a-pair");
        System.out.println("Bad input ok? " + bad.isSuccess());

        try {
            coordCodec.encode(new Coordinates(123.0, 0.0));
        } catch (ZodException e) {
            System.out.println("Encode rejected: " + e.issues().getFirst().message());
        }

        // 4. Inversion: Coordinates -> String
        CodecSchema<Coordinates, String> inverse = Z.invertCodec(coordCodec);
        System.out.println("Inverse decode: " + inverse.decodeValue(new Coordinates(1.5, 2.5)));
    }
}
```

Output:

```text
Decoded: Coordinates[latitude=37.7749, longitude=-122.4194]
Encoded: 37.7749,-122.4194
Bad input ok? false
Encode rejected: Invalid input
Inverse decode: 1.5000,2.5000
```

## Built-in Codec Recipes

Common conversions ship ready to use through `Z.stringBool()` and `Z.codecs()`:

```java
CodecSchema<String, Boolean> flag = Z.stringBool();
flag.decodeValue("yes");  // true
flag.encode(false);       // "false"

CodecSchema<String, Integer> port = Z.codecs().stringInt();
port.decodeValue(" 8080 "); // 8080
port.encode(443);           // "443"
```

`Z.codecs()` also offers `stringNumber()`, `base64Bytes()`, `epochDate()` and `jsonString()`.

> [!NOTE]
> Java notes: `decodeValue(Object)` runs the wire-to-domain direction, `encode(B)` the reverse, and `Z.invertCodec(codec)` swaps the two. A thrown `RuntimeException` inside your `encode` function surfaces as `ZodEncodeException`, while a failing validation on either side raises `ZodException`. A codec built with a `null` domain schema skips the domain-side check on encode.
