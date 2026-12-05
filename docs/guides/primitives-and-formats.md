# Primitives & Formats

`java-zod` adheres strictly to Zod v4 specifications, providing both general scalar schemas and specialized top-level format schemas. Everything is created through the `Z` facade.

## Core Primitives

```java
Z.string()      // StringSchema, outputs String
Z.bool()        // BooleanSchema, outputs Boolean
Z.integer()     // NumberSchema<Integer>, outputs int (alias of Z.int32())
Z.int8()        // NumberSchema<Byte>, outputs byte
Z.int16()       // NumberSchema<Short>, outputs short
Z.int32()       // NumberSchema<Integer>, outputs int
Z.int64()       // NumberSchema<Long>, outputs long
Z.float32()     // NumberSchema<Float>, outputs float
Z.float64()     // NumberSchema<Double>, outputs double (alias: Z.number())
Z.bigInt()      // BigIntSchema, outputs BigInteger
Z.bigDecimal()  // BigDecimalSchema, outputs BigDecimal
Z.date()        // DateSchema, outputs java.time.Instant
Z.bytes()       // BytesSchema, outputs byte[] (also decodes Base64 strings)
Z.any()         // AnyPrimitiveSchema, outputs Object (alias: Z.unknown())
Z.Null()        // NullSchema, outputs Void: matches only null
Z.never()       // NeverSchema, outputs Object: always fails with invalid_type "never"
Z.literal("a", "b")  // LiteralSchema<String>, one or more constant values
Z.enumeration("free", "pro")  // EnumSchema<String> (also Z.enumeration(Role.class) for a Java enum)
```

> [!NOTE]
> **Java notes:** `Z.Null()` is PascalCase because `null` is a reserved word in Java. Java has no unsigned primitives, so there are no `Uint*` schemas; use `Z.int64()` with `.nonNegative()`, or `Z.bigInt()` for larger ranges. `Z.int64()`, `Z.bigInt()` and `Z.bigDecimal()` keep full precision for JSON numbers above `2^53 - 1` (see [Type Conversion](type-conversion.md#safe-64-bit-integer--bigint-precision-in-json)).

## String Formats & Constraints

```java
Z.string()
    .min(3)
    .max(100)
    .length(10)
    .nonEmpty()
    .trim()
    .toLowerCase()
    .toUpperCase()
    .regex("^[A-Z0-9]+$")   // also accepts a java.util.regex.Pattern
    .includes("guide")
    .startsWith("prefix:")
    .endsWith(".md")
    .lowercase()            // fails unless already lowercase
    .uppercase()            // fails unless already uppercase
    .slugify()              // "Hello World!" -> "hello-world"
    .normalize(Normalizer.Form.NFC)  // Unicode normalization (JDK built-in)
```

### Top-Level String Formats (Zod v4 Standard)

In Zod v4, specialized string formats are first-class constructors. Each one returns a `StringSchema`, so all the string checks above can be chained after it.

#### Identifiers

```java
Z.uuid()    // Any valid UUID
Z.uuidv4()  // UUID version 4
Z.uuidv6()  // UUID version 6
Z.uuidv7()  // UUID version 7
Z.guid()    // GUID format (any 8-4-4-4-12 hex)
Z.nanoid()  // NanoID (21 URL-safe chars)
Z.cuid()    // CUID (v1)
Z.cuid2()   // CUID2
Z.ulid()    // 26-char Crockford Base32 ULID
Z.xid()     // 20-char XID
Z.ksuid()   // 27-char KSUID
```

#### Network & Web

```java
Z.email()     // Valid email address
Z.url()       // RFC-compliant URL
Z.httpUrl()   // Strictly http / https URLs
Z.hostname()  // RFC 1123 hostname
Z.ipv4()      // IPv4 dotted address
Z.ipv6()      // IPv6 address
Z.mac()       // MAC address
Z.cidrv4()    // IPv4 CIDR block, e.g. "10.0.0.0/24"
Z.cidrv6()    // IPv6 CIDR block, e.g. "2001:db8::/32"
```

#### Coding & Tokens

```java
Z.base64()        // Standard Base64 string
Z.base64Url()     // URL-safe Base64 string
Z.hex()           // Hexadecimal string
Z.jwt()           // Three-part JSON Web Token
Z.emoji()         // Unicode emoji sequence
Z.e164()          // E.164 phone number, e.g. "+14155552671"
Z.creditCard()    // Number with a valid Luhn checksum
Z.iban()          // International Bank Account Number
Z.currencyCode()  // ISO-4217 code, e.g. "USD", "BRL"
Z.hash(HashAlgorithm.SHA256)                       // Hex digest (also MD5, SHA1, SHA384, SHA512)
Z.hash(HashAlgorithm.SHA256, HashEncoding.BASE64)  // Base64-encoded digest (see HashEncoding for the other encodings)
Z.stringFormat("sku", s -> s.startsWith("SKU-"))   // Custom named format (Zod's z.stringFormat)
```

### ISO Date & Time Formats

```java
Z.iso().dateTime()  // Full ISO-8601 UTC timestamp, e.g. "2026-01-01T00:00:00Z"
Z.iso().dateTime(IsoDateTimeOptions.of().withOffset(true).withPrecision(3))  // allow offsets, fixed 3-digit fraction
Z.iso().date()      // YYYY-MM-DD
Z.iso().time()      // HH:MM:SS or HH:MM:SS.sss
Z.iso().duration()  // P3Y6M4DT12H30M5S
```

## Number Constraints

Number schemas support strict sizing and comparison checks:

```java
Z.integer()
    .gte(0)          // Greater than or equal to 0 (alias: min)
    .lte(100)        // Less than or equal to 100 (alias: max)
    .gt(0)           // Greater than 0
    .lt(100)         // Less than 100
    .multipleOf(5)   // Must be divisible by 5 (alias: step)
    .positive()      // > 0
    .nonNegative()   // >= 0
    .negative()      // < 0
    .nonPositive()   // <= 0
```

```java
Z.number().finite()   // No-op: number schemas already reject NaN and +-Infinity
Z.int64().safe()      // Within +-(2^53 - 1)
Z.bigInt().positive() // BigIntSchema and BigDecimalSchema share the same checks, taking BigInteger / BigDecimal bounds
```

The bound arguments use the schema's Java type, so `Z.number().gte(0.5)` takes a `double`, `Z.int64().gte(10L)` takes a `long`, and so on.

## Dates

`Z.date()` outputs `java.time.Instant` and accepts an `Instant` or an ISO-8601 instant string. Epoch milliseconds and `java.util.Date` need [`Z.coerce().date()`](#type-coercion).

```java
Z.date()
    .min(Instant.parse("2020-01-01T00:00:00Z"))
    .max(Instant.now())
```

## Type Coercion

Convert incoming string or numeric representations into their target types automatically:

```java
Z.coerce().string()      // 123 -> "123"
Z.coerce().integer()     // "42" -> 42 (alias: int32())
Z.coerce().int64()       // "9007199254740993" -> 9007199254740993L
Z.coerce().number()      // "3.14" -> 3.14 (alias: float64(); also float32())
Z.coerce().bool()        // "true", "1", "yes", "on", 1 -> true
Z.coerce().date()        // "2026-01-01T00:00:00Z", epoch millis, java.util.Date -> Instant
Z.coerce().bigInt()      // "999999999999999999999" -> BigInteger
```

Coercion returns the same schema classes as the plain factories, so every check above still applies, for example `Z.coerce().integer().positive()`. See [Type Conversion](type-conversion.md#input-coercion) for the exact accepted inputs.

## Additional Zod Parity Schemas

```java
Z.nan()                                        // NanSchema, only NaN (outputs Double)
Z.json()                                       // JsonValueSchema, any JSON-compatible value (outputs Object)
Z.custom(String.class, v -> v instanceof String s && s.startsWith("a"))  // predicate-based schema (z.custom)
Z.success(Z.integer())                         // outputs true/false instead of failing
Z.templateLiteral("user-", Z.integer(), "@", Z.enumeration("a", "b"))    // String matching the template
Z.integer().step(5)                            // alias of multipleOf
Z.int64().safe()                               // within +-(2^53 - 1)
```

`templateLiteral` accepts string literals, `Z.string()`, `Z.bool()`, any `Z.int*()` / `Z.number()` family schema, `Z.enumeration(...)` and `Z.literal(...)`, and outputs a `String`.
