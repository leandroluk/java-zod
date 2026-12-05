# Codecs & Pipelines

`java-zod` features first-class support for transformations, custom refinements, and bidirectional codecs.

## Refinements

Refinements attach domain validation predicates while preserving the schema's underlying Java type `T`.

```java
// Boolean predicate
Schema<Integer> evenNumber = Z.integer().refine(
        n -> n % 2 == 0,
        Z.refineMessage("must be an even number")
);

// Imperative multi-issue refinement
Schema<String> passwordSchema = Z.string().superRefine((pwd, ctx) -> {
    if (pwd.length() < 8) {
        ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL).message("password must be at least 8 characters"));
    }
    if (!pwd.matches(".*[!@#$%^&*].*")) {
        ctx.addCustomIssue("password must contain a symbol");
    }
});

// Context-aware refinement (receives the ParseOptions of the current parse)
Schema<String> uniqueUser = Z.string().refineCtx((options, email) -> emailNotInDb(email));

// Raw check: return the list of issues yourself (empty list means valid)
Schema<String> notBlank = Z.string().check(v -> v.isBlank()
        ? List.of(ZodIssue.builder(IssueCode.CUSTOM).message("blank").build())
        : List.of());
```

```java
evenNumber.safeParse(3);          // Failure: "must be an even number"
passwordSchema.safeParse("abc");  // Failure: 2 issues (too_small + custom)
```

Cross-field validation on an object attaches the issue to a specific key:

```java
Schema<Map<String, Object>> passwordForm = Z.object(b -> b
        .field("password", Z.string().min(8))
        .field("confirm", Z.string())
).superRefine((data, ctx) -> {
    if (!Objects.equals(data.get("password"), data.get("confirm"))) {
        ctx.addIssue(ZodIssue.builder(IssueCode.CUSTOM)
                .path(List.of(PathSegment.property("confirm")))
                .message("Passwords do not match"));
    }
});
```

### Refinement Options

`refine` and `refineCtx` accept trailing `RefineOption`s:

```java
Z.refineMessage("must be positive")             // fixed message
Z.refineMessageFn(issue -> "bad value")         // computed message
Z.refineCode(IssueCode.TOO_SMALL)               // issue code (default: CUSTOM)
Z.refinePath("n")                               // issue path (also refinePath(PathSegment...))
Z.refineAbort(true)                             // stop evaluating later refinements when this one fails
```

```java
Z.integer().refine(n -> n > 0, Z.refinePath("n"), Z.refineCode(IssueCode.TOO_SMALL), Z.refineMessage("positive")).safeParse(-1);
// Failure: too_small "positive" at "n"

Z.string()
        .refine(v -> v.startsWith("a"), Z.refineAbort(true), Z.refineMessage("first"))
        .refine(v -> v.length() > 5, Z.refineMessage("second"))
        .safeParse("b");
// Failure: only "first", the second refinement never runs
```

Built-in checks take `CheckOption`s instead (`Z.message`, `Z.messageFn`, `Z.abort`), see [Custom Error Messages](error-handling-and-i18n.md):

```java
Z.string().min(5, Z.abort(true)).regex(Pattern.compile("^a")).safeParse("b");
// Failure: only the min(5) issue, abort skipped the regex check
```

---

## Pipelines & Transforms

```java
// Transform converts type T -> U
Schema<String> toUpper = Z.string().transform(String::toUpperCase).pipe(Z.string());
toUpper.parse("abc");                                // "ABC"

// Preprocess mutates raw input before validation
Schema<String> normalized = Z.preprocess(
        raw -> raw == null ? "" : raw.toString().trim().toLowerCase(),
        Z.string().min(2)
);
normalized.parse("  HeLLo ");                        // "hello"
normalized.safeParse(null);                          // Failure: too_small

// Pipe chains two schemas: the output of the first is the input of the second
Schema<Integer> trimmedLength = Z.string().trim().pipe(
        Z.string().transform(String::length).pipe(Z.integer().positive())
);
trimmedLength.parse("  hello ");                     // 5
```

---

## Bidirectional Codecs (`Z.codec`)

Unlike `.transform()` (forward-only), a `CodecSchema<A, B>` preserves direction. It supports both decoding (`A -> B`) and encoding (`B -> A`):

```java
CodecSchema<String, Integer> codec = Z.codec(
        Z.string(),
        Z.integer(),
        Integer::parseInt,      // Decode: String -> Integer
        String::valueOf         // Encode: Integer -> String
);

// Decode
Integer num = codec.parse("42");          // 42 (decodeValue("42") is equivalent)

// Encode
String str = codec.encode(42);            // "42"
```

- `parse(input)` / `safeParse(input)` / `decodeValue(input)`: `inSchema -> decode function -> outSchema`.
- `encode(value)`: `outSchema -> encode function -> inSchema`; throws `ZodException` when the value does not match `outSchema`.
- `invert()` / `Z.invertCodec(codec)`: returns `CodecSchema<B, A>`.
- `inSchema()` / `outSchema()`: the two sides of the codec.

> [!NOTE]
> `decode(...)` on a schema (the `Schema` interface) reads from a `Reader` or `InputStream`. For a codec's forward direction use `parse` or `decodeValue`.

A codec can be nested anywhere in a shape and runs on every decode:

```java
Z.object(b -> b.field("n", codec)).parse(Map.of("n", "5"));   // {n=5}
```

An ISO timestamp codec built on the date schema:

```java
CodecSchema<String, Instant> isoDate = Z.codec(
        Z.iso().dateTime(),
        Z.date(),
        Instant::parse,
        Instant::toString
);

Instant at = isoDate.parse("2026-12-05T12:00:00Z");   // 2026-12-05T12:00:00Z
String wire = isoDate.encode(at);                     // "2026-12-05T12:00:00Z"
```

### Pre-packaged Recipe Codecs (`Z.codecs()`)

- `Z.codecs().stringInt()`: Converts `String` <-> `Integer`.
- `Z.codecs().stringNumber()`: Converts `String` <-> `Double`.
- `Z.codecs().base64Bytes()`: Converts Base64 `String` <-> `byte[]`.
- `Z.codecs().epochDate()`: Converts Unix epoch milliseconds (`Long`) <-> `Instant`.
- `Z.codecs().jsonString()`: Converts a JSON `String` <-> parsed value (`Object`), re-serializing on encode.

```java
Z.codecs().stringInt().parse("12");                   // 12
Z.codecs().stringNumber().parse("1.5");               // 1.5
Z.codecs().base64Bytes().parse("aGk=");               // [104, 105]
Z.codecs().epochDate().parse(0L);                     // 1970-01-01T00:00:00Z
Z.codecs().jsonString().encode(Map.of("a", 1));       // "{\"a\":1}"
```

### Configurable String Boolean Codec (`Z.stringBool`)

`Z.stringBool()` decodes `"true"`, `"1"`, `"yes"`, `"y"`, `"on"` to `true` and `"false"`, `"0"`, `"no"`, `"n"`, `"off"` to `false` (case-insensitive). Anything else fails validation. Customize the accepted words with `StringBoolOptions`:

```java
CodecSchema<String, Boolean> sb = Z.stringBool(StringBoolOptions.of()
        .withTruthy("yes", "true", "1", "sim")
        .withFalsy("no", "false", "0", "nao")
        .withCaseSensitive(false));

Boolean val = sb.parse("SIM");       // true
String str = sb.encode(true);        // "yes" (first truthy item)
Z.stringBool().safeParse("maybe");   // Failure
```

## Inverting a codec

`Z.invertCodec(c)` (or `c.invert()`) swaps the directions of a codec: the output schema becomes the input and `encode` / `parse` trade places.

```java
CodecSchema<Integer, String> inv = Z.invertCodec(codec);   // CodecSchema<Integer, String>
String s = inv.parse(5);                                   // "5"
```
