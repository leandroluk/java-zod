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

StructSchema<UserDto> schema = Z.struct(UserDto.class, s -> s
        .field("user_id", UserDto::id, Z.uuid())            // custom JSON key override
        .field(UserDto::email, Z.email())
        .fieldOptional(UserDto::nickname, Z.string().min(2))
        .fieldOption(UserDto::referralCode, Z.string())
        .fieldNullable(UserDto::deletedAt, Z.string())
).strict();
```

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
