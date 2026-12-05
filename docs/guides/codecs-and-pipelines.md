# Codecs & Pipelines

`java-zod` separates **custom refinements**, **unidirectional pipelines** (`.transform`, `.pipe`, `Z.preprocess`), and **bidirectional codecs** (`Z.codec`, `.encode`, `.decode`, `.invert`).

---

## Refinements (`.refine`, `.superRefine`, `.check`)

```java
Schema<Map<String, Object>> passwordForm = Z.object(b -> b
        .field("password", Z.string().min(8))
        .field("confirm", Z.string())
).superRefine((data, ctx) -> {
    if (!Objects.equals(data.get("password"), data.get("confirm"))) {
        ctx.addIssue(ZodIssue.builder(IssueCode.CUSTOM)
                .path(PathSegment.property("confirm"))
                .message("Passwords do not match"));
    }
});
```

Available refinement options: `Z.refineMessage(msg)`, `Z.refineMessageFn(fn)`, `Z.refineCode(code)`, `Z.refinePath(...)`, `Z.refineAbort(true)`.

---

## Unidirectional Pipelines

```java
Schema<Integer> trimmedLength = Z.string().trim().pipe(
        Z.string().transform(String::length).pipe(Z.integer().positive())
);

Schema<String> coercedTag = Z.preprocess(
        raw -> raw == null ? "" : raw.toString().trim().toLowerCase(),
        Z.string().min(2)
);
```

---

## Bidirectional Codecs (`Z.codec`)

Unlike `.transform()` (forward-only), a `CodecSchema<A, B>` preserves direction:
- **`decode(input)` / `parse(input)`**: `A -> B` (`inSchema -> decodeFn -> outSchema`)
- **`encode(output)` / `safeEncode(output)`**: `B -> A` (`outSchema -> encodeFn -> inSchema`)
- **`invert()`**: returns `CodecSchema<B, A>`

```java
CodecSchema<String, Instant> isoDateCodec = Z.codec(
        Z.iso().dateTime(),
        Z.date(),
        Instant::parse,
        Instant::toString
);

Instant decoded = isoDateCodec.decode("2026-12-05T12:00:00Z");
String encoded = isoDateCodec.encode(decoded); // "2026-12-05T12:00:00Z"
```

---

## Built-in Recipes (`Z.stringBool()` & `Z.codecs()`) {#zstringbool}

- `Z.stringBool()` / `Z.stringBool(StringBoolOptions)`: parses `"true"/"yes"/"on"/"y"/"1"` -> `true` and `"false"/"no"/"off"/"n"/"0"` -> `false`, encoding booleans cleanly back to strings.
- `Z.codecs().stringInt()` / `Z.codecs().stringNumber()`
- `Z.codecs().base64Bytes()`: Base64 `String <-> byte[]`
- `Z.codecs().epochDate()`: numeric epoch milliseconds `Double <-> Instant`
- `Z.codecs().jsonString(innerSchema)`: parses & validates JSON strings `String <-> T`, re-serializing via `JsonWriter.stringify` on encode!
