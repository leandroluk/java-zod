# Objects & Structs

`java-zod` offers two distinct constructors for composite data types:
1. `Z.object`: Dynamic object validation returning `Map<String, Object>`.
2. `Z.struct`: Concrete Java validation bound to a `record` (through method references) or to a mutable POJO (through setters).

## Dynamic Objects (`Z.object`)

`Z.object` builds schemas using string keys:

```java
ObjectSchema schema = Z.object(s -> s
        .field("username", Z.string().min(3))
        .field("score", Z.integer().defaultValue(0))
);

schema.parse(Map.of("username", "ann")); // {username=ann, score=0}
```

### Unknown Key Modes

- **Strip (Default)**: Unrecognized keys are omitted from the output map.
- **Strict**: Unrecognized keys cause a validation error (`UNRECOGNIZED_KEYS`).
- **Loose**: Unrecognized keys are preserved in the output map.
- **Catchall**: Unrecognized keys are validated against a catchall schema.

```java
ObjectSchema strictSchema = schema.strict();             // Z.strictObject(...) is the same at construction
ObjectSchema looseSchema = schema.loose();               // Z.looseObject(...) is the same at construction
ObjectSchema stripSchema = schema.strip();               // back to the default mode
ObjectSchema catchallSchema = schema.catchall(Z.string());
```

Given the input `Map.of("username", "ann", "extra", 1)`:

```java
schema.parse(input);                // {username=ann, score=0}
strictSchema.safeParse(input);      // Failure: unrecognized_keys "extra"
looseSchema.parse(input);           // {username=ann, score=0, extra=1}
catchallSchema.safeParse(input);    // Failure: invalid_type at "extra" (expected string)
```

### Schema Manipulation

```java
// Extend with additional fields
ObjectSchema extended = schema.extend(s -> s.field("role", Z.string()));    // [username, score, role]

// Pick / Omit fields
ObjectSchema picked = schema.pick("username");                              // [username]
ObjectSchema omitted = schema.omit("score");                                // [username]

// Partial & Required
ObjectSchema allOptional = schema.partial();                                // every key may be absent
ObjectSchema onlyUsername = schema.partial("username");                     // only the named keys
ObjectSchema allRequired = allOptional.required();

// Keyof
EnumSchema<String> keyEnum = schema.keyof();                                // Enum("username", "score")
```

`partial` and `required` accept optional key names; without arguments they apply to every field. `fieldNames()`, `fieldSchema(name)`, `unknownKeysMode()` and `catchallSchema()` expose the shape for introspection.

---

## Concrete Java Structs (`Z.struct`)

`Z.struct` binds a schema directly to a Java type. There are two flavours: **records** (read through method references) and **POJOs** (written through setters).

### Records

`Z.struct(Class<T>, ...)` resolves the record component behind each method reference **fail-fast** at schema construction and binds the canonical constructor through `java.lang.invoke.MethodHandle`.

```java
public record UserDto(
        String id,
        String email,
        Optional<String> nickname,
        Option<String> referralCode,
        Nullable<String> deletedAt
) {}

StructSchema<UserDto> userSchema = Z.struct(UserDto.class, s -> {
    s.field(UserDto::id, Z.uuid()).key("user_id");
    s.field(UserDto::email, Z.email());
    s.fieldOptional(UserDto::nickname, Z.string().min(2).optional());
    s.fieldOption(UserDto::referralCode, Z.string().optional()).key("referral_code");
    s.fieldNullable(UserDto::deletedAt, Z.string().nullable());
}).strict();

UserDto user = userSchema.parseJson("""
        {"user_id":"0b9d5a4e-6f0c-4c7a-9a5e-1f3c2d4e5f60","email":"a@b.co","deletedAt":null}
        """);
// UserDto[id=0b9d5a4e-..., email=a@b.co, nickname=Optional.empty, referralCode=Option.none(), deletedAt=Nullable.ofNull()]
```

> [!IMPORTANT]
> Always pass direct method references (`UserDto::email`), never inline lambdas (`u -> u.email()`). Synthetic lambdas are rejected eagerly at schema creation time with an `IllegalArgumentException`.

Which `field*` method to use depends on the component type:

- `field(UserDto::id, schema)`: plain component (`String`, `int`, a nested record, ...).
- `fieldOptional(UserDto::nickname, schema)`: component of type `java.util.Optional<T>`.
- `fieldOption(UserDto::referralCode, schema)`: component of type `io.github.leandroluk.zod.Option<T>` (`Option.some(v)` / `Option.none()`).
- `fieldNullable(UserDto::deletedAt, schema)`: component of type `io.github.leandroluk.zod.Nullable<T>` (`Nullable.of(v)` / `Nullable.ofNull()`).

The `field*` methods only choose how the value is wrapped into the component. Whether a key may be missing or `null` is still decided by the schema you pass: use `.optional()` for `Optional`/`Option` components and `.nullable()` for `Nullable` components (see Absent vs Explicit `null` below).

### Renaming JSON Keys (`.key`)

Every record field registration (`field`, `fieldOptional`, `fieldOption`, `fieldNullable`) returns a field handle whose `.key("wire_name")` sets the JSON key:

```java
s.field(UserDto::id, Z.uuid()).key("user_id");
```

The wire key is used everywhere: `parse` / `parseJson`, `strict()` unknown-key detection (the original component name is **no longer accepted**), issue paths, `pick` / `omit` / `keyof`, and the JSON Schema / OpenAPI / GraphQL exporters.

```java
userSchema.fieldNames();                      // [user_id, email, nickname, referral_code, deletedAt]
userSchema.pick("email").fieldNames();        // [email]
userSchema.omit("user_id").keyof();           // Enum("email", "nickname", "referral_code", "deletedAt")
userSchema.safeParseJson("{\"id\":\"...\"}"); // Failure: unrecognized_keys "id" (strict mode)
```

`.key()` fails fast with `IllegalArgumentException`:

```java
s.field(UserDto::id, Z.uuid()).key(" ");                      // Key passed to .key() must not be null or blank
s.field(UserDto::id, Z.uuid()).key("a").key("b");             // Field "a" already renamed; .key() can only be called once per field
s.field(UserDto::id, Z.uuid()).key("email");                  // Duplicate JSON key "email" in Z.struct (clashes with the email field)
s.field("user_id", UserDto::id, Z.uuid()).key("x");           // Conflicting JSON keys: explicit key "user_id" and .key("x")
```

The key of a field is resolved with this precedence: **explicit string argument** (`s.field("user_id", UserDto::id, ...)`) > **`.key(...)`** > **record component name**. Repeating the same value is accepted (`s.field("user_id", UserDto::id, ...).key("user_id")`), a different value is rejected. After all renames are applied, two fields ending up with the same JSON key are rejected, including a clash with another field's default component name.

The classic chained style still works, because the handle forwards the builder's `field*` methods:

```java
StructSchema<UserDto> chained = Z.struct(UserDto.class, s -> s
        .field(UserDto::id, Z.uuid())
        .field(UserDto::email, Z.email()));
```

### Mutable POJOs (`parseTo` / `parseJsonTo`)

For mutable Java classes, supply a constructor reference and setter method references. There is no reflection and no `SerializedLambda`, and the JSON key is always given explicitly:

```java
public final class OrderFilter {
    private String query;
    private int limit;
    public void setQuery(String query) { this.query = query; }
    public void setLimit(int limit) { this.limit = limit; }
}

StructSchema<OrderFilter> filterSchema = Z.struct(OrderFilter::new, s -> s
        .field("query", Z.string().defaultValue(""), OrderFilter::setQuery)
        .field("limit", Z.integer().min(1).max(100).defaultValue(20), OrderFilter::setLimit)
);
```

### In-Place Destination Reuse (`parseTo`)

To avoid allocating a new object per payload (for example in a high-throughput HTTP handler or worker pool), parse into an instance you already own:

```java
OrderFilter reusable = new OrderFilter();
filterSchema.parseJsonTo("{\"query\":\"zod\",\"limit\":50}", reusable); // query=zod, limit=50
filterSchema.parseTo(Map.of("query", "m"), reusable);                   // query=m, limit=20 (default)
filterSchema.safeParseJsonTo(json, reusable);                           // ParseResult<OrderFilter>
```

`parseJsonTo` also accepts `byte[]` input and `ParseOptions`. Struct schemas share `strict()`, `strip()`, `pick()`, `omit()` and `keyof()`; they do not offer `loose()` or `catchall()`.

> [!NOTE]
> **Java notes (differences from `golang-zod`):** there are no embedded structs and no `Embed`: compose records with `Z.intersection(...)` or by repeating the fields. There are no pointer fields: use `Optional<T>`, `Option<T>` or `Nullable<T>` components with `fieldOptional` / `fieldOption` / `fieldNullable`.

---

## Absent vs Explicit `null`

The modifiers below work the same in `Z.object` and `Z.struct`. All of them produce a schema whose Java output type is `T` (the value is `null` when absent).

```java
Z.object(s -> s.field("bio", Z.string().optional())).parse(Map.of());   // {}
Z.string().optional();   // key absent: accepted
Z.string().nullable();   // key absent: rejected (required); explicit null: accepted
Z.string().nullish();    // key absent: accepted; explicit null: accepted
Z.string().defaultValue("x");   // key absent: short-circuits to "x" (skips validation)
Z.string().prefault("x");       // key absent: re-runs the inner schema on "x"
Z.string().catchValue("x");     // any validation failure: falls back to "x"
```

Without a modifier a field is required: a missing key fails with `invalid_type` ("Expected required") and an explicit `null` is rejected unless the inner schema accepts it.

---

## Records (`Z.record`)

For dictionary mappings where keys and values share uniform types:

```java
// Map<String, Integer>
RecordSchema<String, Integer> scores = Z.record(Z.string(), Z.integer());

// Exhaustive enum keys
EnumSchema<String> colorEnum = Z.enumeration("red", "green", "blue");
RecordSchema<String, String> colorPalette = Z.record(colorEnum, Z.string()); // Requires red, green and blue keys

// Partial enum record
RecordSchema<String, String> partialPalette = Z.partialRecord(colorEnum, Z.string());

// Loose record
RecordSchema<String, Integer> looseScores = Z.looseRecord(Z.string(), Z.integer());
```

```java
colorPalette.safeParse(Map.of("red", "r"));   // Failure: required at "green" and "blue"
partialPalette.parse(Map.of("red", "r"));     // {red=r}
```

A key rejected by the key schema fails with `invalid_key` at that key's path.

---

## Unions, Intersections & Recursion

```java
// Plain union: first matching branch wins
UnionSchema value = Z.union(Z.string(), Z.integer(), Z.Null());
value.parse(5);                                  // 5
value.safeParse(true);                           // Failure: invalid_union

// Exclusive union: exactly one branch may match
UnionSchema exclusive = Z.xor(Z.string().min(1), Z.string().max(5));
exclusive.safeParse("abc");                      // Failure: more than one option matched
exclusive.parse("abcdefgh");                     // "abcdefgh"

// Discriminated union: branches are selected by a literal key
Schema<Object> event = Z.discriminatedUnion("type",
        Z.object(b -> b.field("type", Z.literal("created")).field("id", Z.uuid())),
        Z.object(b -> b.field("type", Z.literal("deleted")).field("reason", Z.string()))
);
event.parse(Map.of("type", "deleted", "reason", "x"));   // {type=deleted, reason=x}
event.safeParse(Map.of("type", "other"));                // Failure: invalid_union at "type"

// Intersection: the input must satisfy both sides
IntersectionSchema both = Z.intersection(
        Z.object(b -> b.field("a", Z.string())).loose(),
        Z.object(b -> b.field("b", Z.integer())).loose()
);
both.parse(Map.of("a", "x", "b", 1));            // {a=x, b=1}
```

Union, xor, discriminated union and intersection schemas have the Java output type `Object`, because the branch is only known at runtime.

### Recursion (`Z.lazy`)

`Z.lazy` defers the schema lookup, so a schema can refer to itself. Java cannot reference a local variable before it is assigned, so hold the schema in a field or a small holder:

```java
class Ref { Schema<Map<String, Object>> node; }
Ref ref = new Ref();
ref.node = Z.object(b -> b
        .field("name", Z.string())
        .field("children", Z.array(Z.lazy(() -> ref.node)).optional())
);

ref.node.parse(Map.of("name", "r", "children", List.of(Map.of("name", "c"))));  // {name=r, children=[{name=c}]}
ref.node.safeParse(Map.of("name", "r", "children", List.of(Map.of("name", 1)))); // Failure at children[0].name
```

---

## Field Metadata

`.meta(...)` can be chained on any schema you pass to a field, including after `optional()`, `nullable()`, `defaultValue()`, `defaultFn()`, `prefault()`, `catchValue()` and `readonly()`:

```java
s.field("id", Z.uuid().meta(m -> m
        .description("Entity identifier")
        .examples("0b9d5a4e-6f0c-4c7a-9a5e-1f3c2d4e5f60")));
```

`MetaBuilder` offers `id`, `title`, `describe` / `description`, `examples`, `deprecated`, `readOnly`, `custom(key, value)` and `reset`. The metadata is picked up by the JSON Schema and GraphQL exporters:

```java
Z.toJsonSchema(Z.object(b -> b.field("id", idSchema)));
// {"$schema":"...","additionalProperties":false,"properties":{"id":{"description":"Entity identifier","examples":["0b9d..."],"format":"uuid","type":"string"}},"required":["id"],"type":"object"}
```

`examples(Object...)` takes varargs, so a list of values can be spread with `.examples(values.toArray())`.

## Declaring Fields

The schema is the mandatory last argument of `field` in both `Z.object` and `Z.struct`; there are no chained type helpers such as `s.field("name").string()`. Pass any schema, including one defined elsewhere:

```java
s.field("name", Z.string().min(2));
s.field(UserDto::role, RoleEnumSchema);
```
