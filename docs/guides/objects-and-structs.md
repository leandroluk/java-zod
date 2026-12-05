# Objects & Structs

Choose between dynamic `Map<String, Object>` schemas (`Z.object`) and strongly-typed Java `record` / POJO schemas (`Z.struct`).

---

## Dynamic Objects (`Z.object`)

```java
ObjectSchema userMap = Z.object(b -> b
        .field("id", Z.uuid())
        .field("name", Z.string().min(2))
        .field("bio", Z.string().optional())
);
```

### Unknown Keys Policy

- **Default (`STRIP` / `.strip()`)**: unknown keys are silently removed from the output map.
- **`Z.strictObject(...)` / `.strict()`**: unknown keys trigger an `UNRECOGNIZED_KEYS` issue.
- **`Z.looseObject(...)` / `.loose()`**: unknown keys pass through untouched.
- **`.catchall(schema)`**: validates every unknown key value against `schema`.

### Shape Composition

```java
ObjectSchema createPayload = userMap.omit("id");
ObjectSchema patchPayload = userMap.partial(); // all fields wrapped in .optional()
ObjectSchema subset = userMap.pick("id", "name").strict();
EnumSchema<String> keys = userMap.keyof();
```

---

## Strongly-Typed Java 21 `record` (`Z.struct`)

`Z.struct(Class<T>, ...)` uses `SerializedLambda` method references to resolve record component names **fail-fast** at schema construction and binds the canonical constructor via `java.lang.invoke.MethodHandle`.

```java
public record UserDto(
        String id,
        String email,
        Optional<String> nickname,
        Option<String> referralCode,
        Nullable<String> deletedAt
) {}

StructSchema<UserDto> schema = Z.struct(UserDto.class, s -> {
    s.field(UserDto::id, Z.uuid()).key("user_id");           // JSON key override
    s.field(UserDto::email, Z.email());
    s.fieldOptional(UserDto::nickname, Z.string().min(2));
    s.fieldOption(UserDto::referralCode, Z.string()).key("referral_code");
    s.fieldNullable(UserDto::deletedAt, Z.string());
}).strict();
```

### Renaming JSON keys with `.key(...)`

Every record field registration (`field`, `fieldOptional`, `fieldOption`, `fieldNullable`) returns a field handle whose `.key("wire_name")` sets the JSON key. The wire key is used everywhere: `parse` / `parseJson`, `strict()` unknown-key detection (the original component name is **no longer accepted**), issue paths, `pick` / `omit` / `keyof`, and the JSON Schema / OpenAPI / GraphQL exporters.

`.key()` fails fast with `IllegalArgumentException` when the name is null/blank, when it is called twice on the same field, or when two fields end up with the same JSON key (including a clash with another field's default component name).

The classic chained style still works, because the handle forwards the builder's `field*` methods:

```java
Z.struct(UserDto.class, s -> s
        .field(UserDto::id, Z.uuid())
        .field(UserDto::email, Z.email()));
```

The older overload with an explicit key (`s.field("user_id", UserDto::id, Z.uuid())`) keeps working, but `.key()` is the preferred way. Precedence: explicit string argument > `.key()` > component name. Combining an explicit string key with a different `.key(...)` value is rejected.

> [!IMPORTANT]
> Always pass direct method references (`UserDto::email`), never inline lambdas (`u -> u.email()`). Synthetic lambdas are rejected eagerly at schema creation time (`IllegalArgumentException`).

---

## Mutable POJOs & Zero-Map `parseJsonTo` Reuse

For mutable Java classes, supply a constructor reference and setter method references — zero reflection, zero `SerializedLambda`:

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

OrderFilter reusable = new OrderFilter();
filterSchema.parseJsonTo("{\"query\":\"zod\",\"limit\":50}", reusable);
```

---

## Absent vs Explicit `null` Semantics

`java-zod` preserves Zod v4 presence rules across `ObjectSchema` and `StructSchema`:

| Modifier | Key Absent | Key Present with `null` | Output on Valid Value |
|---|---|---|---|
| `field(schema)` | Rejected (`required`) | Rejected (unless inner accepts `null`) | `T` |
| `.optional()` | Accepted (`null` / absent skipped) | Rejected (unless inner is nullable) | `T` |
| `.nullable()` | Rejected (`required`) | Accepted (`null`) | `T` |
| `.nullish()` | Accepted (`null`) | Accepted (`null`) | `T` |
| `.defaultValue(v)` | Short-circuits to `v` (skips validation) | Only triggers if `null` accepted | `v` |
| `.prefault(raw)` | Re-runs inner schema on `raw` | Validation error | validated `T` |
| `.catchValue(v)` | Falls back to `v` on any validation failure | Falls back to `v` | `v` |

---

## Unions, Discriminated Unions, XOR & Lazy Recursion

```java
Schema<Object> eventSchema = Z.discriminatedUnion("type",
        Z.object(b -> b.field("type", Z.literal("created")).field("id", Z.uuid())),
        Z.object(b -> b.field("type", Z.literal("deleted")).field("reason", Z.string()))
);

// Recursive trees via Z.lazy
class TreeRef { Schema<Map<String, Object>> node; }
TreeRef ref = new TreeRef();
ref.node = Z.object(b -> b
        .field("name", Z.string())
        .field("children", Z.array(Z.lazy(() -> ref.node)).optional())
);
```
