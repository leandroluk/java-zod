# Type Conversion & Binding

`java-zod` bridges untyped external data (JSON, form inputs, dynamic maps) and Java's strong static type system safely.

## Presence Modifiers

Java has no native `undefined` type, and `null` is the only way to represent "nothing" on a plain reference. For that reason `.optional()`, `.nullable()` and `.nullish()` keep the output type `T` and produce `null` when the value is absent. When you need to tell "key omitted" apart from "explicit `null`" in a typed DTO, `java-zod` provides the `Option<T>`, `Nullable<T>` and `java.util.Optional<T>` record components described [below](#record-components-optional-option-and-nullable).

The behaviors below are for a field of an object or struct schema:

| Modifier | Output Type | Missing Key | `null` Value |
| :-- | :-- | :-- | :-- |
| `Z.string()` | `String` | Required error | InvalidType Error |
| `.optional()` | `T` | `null` | InvalidType Error |
| `.nullable()` | `T` | Required error | `null` |
| `.nullish()` | `T` | `null` | `null` |
| `.defaultValue(v)` | `T` | Evaluates fallback | Evaluates fallback |
| `.defaultFn(fn)` | `T` | Calls `fn` on every absent value | Calls `fn` |
| `.prefault(v)` / `.prefaultFn(fn)` | `T` | Replaces input, then validates it | Replaces input, then validates it |
| `.catchValue(v)` / `.catchFn(fn)` | `T` | Fallback | Fallback (also on any failure) |
| `.readonly()` | `T` | Same as inner | Same as inner |

```java
var schema = Z.object(s -> {
    s.field("required", Z.string());
    s.field("opt", Z.string().optional());                // key may be omitted, null is rejected
    s.field("nul", Z.string().nullable());                // key required, null is accepted
    s.field("both", Z.string().nullish());                // key may be omitted or null
    s.field("def", Z.string().defaultValue("d"));         // omitted or null -> "d" (the fallback is NOT re-validated)
    s.field("pre", Z.string().min(2).prefault("ab"));     // omitted or null -> parsed as "ab" (so it IS re-validated)
    s.field("safe", Z.integer().catchValue(0));           // any failure -> 0
});
```

> [!NOTE]
> `.optional()` only accepts an *absent* key. A top-level `Z.string().optional().parse(null)` fails, because `null` is not the same as "absent" (matching Zod, where `optional()` accepts `undefined`, not `null`). Use `.nullish()` to accept both.

### Dynamic defaults

`defaultValue` takes a fixed value; `defaultFn` takes a supplier that runs on every absent input, which is what you want for generated values (Zod's `.default(() => ...)`). `prefault` / `prefaultFn` work the same way but the produced value goes through the inner schema:

```java
Schema<String> id = Z.uuid().defaultFn(() -> UUID.randomUUID().toString());

Schema<Instant> createdAt = Z.date().defaultFn(Instant::now);

Schema<Integer> retries = Z.integer().catchFn(issues -> issues.size());
```

Supplier-based defaults are not exported as a `default` keyword in JSON Schema, since they have no stable value.

### Record components: `Optional`, `Option` and `Nullable`

Java `record` DTOs often distinguish "field omitted from JSON" (for `PATCH` partial updates) from "field explicitly set to `null`". A struct registers such components with `fieldOptional`, `fieldOption` and `fieldNullable`; the schema you pass is the *inner* schema, wrapped with the matching `.optional()` / `.nullable()` / `.nullish()` modifier:

```java
record Patch(Option<String> name, Nullable<String> bio, Optional<Integer> age) {}

var patch = Z.struct(Patch.class, s -> {
    s.fieldOption(Patch::name, Z.string().optional());     // Option<String>: none() when omitted
    s.fieldNullable(Patch::bio, Z.string().nullish());     // Nullable<String>: ofNull() when omitted or null
    s.fieldOptional(Patch::age, Z.integer().optional());   // Optional<Integer>: empty() when omitted
});

Patch p = patch.parseJson("{\"bio\": null}");
// Patch[name=Option.none(), bio=Nullable.ofNull(), age=Optional.empty]
```

| Component Type | Registration | Omitted Key | `null` Value | Value |
| :-- | :-- | :-- | :-- | :-- |
| `Option<T>` | `fieldOption(...)` with `.optional()` / `.nullish()` | `Option.none()` | `Option.some(null)` with `.nullish()` | `Option.some(v)` |
| `Nullable<T>` | `fieldNullable(...)` with `.nullable()` / `.nullish()` | Required (unless `.nullish()`) | `Nullable.ofNull()` | `Nullable.of(v)` |
| `Optional<T>` | `fieldOptional(...)` with `.optional()` / `.nullish()` | `Optional.empty()` | `Optional.empty()` with `.nullish()` | `Optional.of(v)` |

Primitive components (`int`, `boolean`, ...) cannot be absent, so combining one with `.optional()` throws an `IllegalArgumentException` when the struct is built.

> [!NOTE]
> **Java notes:** Go uses pointer fields (`*time.Time`) and `z.Ptr(...)` for "absent or null". Java has no equivalent: a plain reference component (`String bio`) simply receives `null` when the schema is `.optional()` / `.nullable()` / `.nullish()`.

### Unpacking `Option<T>` and `Nullable<T>`

```java
Option<String> opt = Option.some("hello");
if (opt.isSome()) {
    String val = opt.value(); // "hello"
}

// Or with fallback
String val = opt.orElse("fallback");
Optional<String> asOptional = opt.toOptional();

Nullable<String> bio = Nullable.of("hi");
bio.isNull();                 // false
bio.orElse("anonymous");      // "hi"
```

### Readonly

`.readonly()` marks the schema `readOnly` in the exporters and returns unmodifiable copies of the parsed collections. Lists, sets and maps are frozen recursively, including nested ones:

```java
List<String> tags = Z.string().array().readonly().parse(List.of("a"));
tags.add("b"); // throws UnsupportedOperationException
```

Java arrays, records and POJOs cannot be frozen beyond their own immutability and are returned as parsed.

## Input Coercion

Unlike JavaScript truthiness traps, `java-zod` coercion follows explicit, predictable rules through `Z.coerce()`:

```java
Z.coerce().string()    // any value via String.valueOf: 123 -> "123", true -> "true", null -> ""
Z.coerce().bool()      // Boolean; "true"/"1"/"yes"/"on" -> true; "false"/"0"/"no"/"off"/"" -> false; Number: 0 -> false, else true
Z.coerce().number()    // Number or numeric String (trimmed): "3.14" -> 3.14 (Double)
Z.coerce().integer()   // integral Number or integer String: "42" -> 42 (Integer, alias: int32())
Z.coerce().int64()     // integral Number, JsonNumber or String -> Long
Z.coerce().bigInt()    // BigInteger, Number, JsonNumber or numeric String -> BigInteger
Z.coerce().date()      // Instant, java.util.Date, epoch millis (Number or digit String), ISO-8601 String -> Instant
```

Strings are matched case-insensitively and trimmed for `bool()`. Anything that cannot be converted still fails with the usual `invalid_type` issue, and a coerced schema keeps every check of its plain counterpart:

```java
Z.coerce().integer().positive().parse("-3");   // fails: Number must be greater than 0
Z.coerce().integer().parse("4.5");             // fails: Expected number
Z.coerce().date().parse("1700000000000");      // 2023-11-14T22:13:20Z
```

> [!TIP]
> For environment or query-param boolean flags, prefer [`Z.stringBool()`](codecs-and-pipelines.md#built-in-recipes), which has configurable truthy and falsy sets, over `Z.coerce().bool()`.

## Safe 64-Bit Integer & BigInt Precision in JSON

`JsonDecoder` checks integer tokens against the exact IEEE-754 double limit (`2^53 - 1 = 9,007,199,254,740,991`):

- Smaller integers decode to `Double` (fast path).
- Larger integers remain wrapped in `JsonNumber` with their raw decimal digits intact.
- `Z.int64()`, `Z.bigInt()`, and `Z.bigDecimal()` inspect `JsonNumber` natively without precision loss.

```java
long exact = Z.int64().parseJson("9007199254740993");              // 9007199254740993L exact!
BigInteger huge = Z.bigInt().parseJson("123456789012345678901234567890");
BigDecimal money = Z.bigDecimal().parseJson("1.50");               // JSON number, not a String
```

## Combinators

### Union (First Match)

```java
// Matches string first, otherwise integer
var union = Z.union(Z.string(), Z.integer());
```

### XOR (Mutually Exclusive)

```java
// Exactly ONE candidate must succeed
var xor = Z.xor(Z.integer().gte(0), Z.integer().lte(10));
xor.parse(5);   // fails: both match
xor.parse(-5);  // ok: only the second matches
```

### Discriminated Union (O(1) Map Dispatch)

```java
var circle = Z.object(s -> {
    s.field("kind", Z.literal("circle"));
    s.field("radius", Z.float64());
});

var square = Z.object(s -> {
    s.field("kind", Z.literal("square"));
    s.field("side", Z.float64());
});

var shapeUnion = Z.discriminatedUnion("kind", circle, square);
```

### Intersection & Recursive Schemas (`Z.lazy`)

```java
// Intersection merges two object schemas
var both = Z.intersection(partA, partB);

// Recursive tree structures
static final Schema<Map<String, Object>> TREE = Z.lazy(() -> Z.object(s -> {
    s.field("name", Z.string());
    s.field("children", Z.array(TREE).optional());
}));
```
