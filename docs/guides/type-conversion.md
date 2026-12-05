# Type Conversion & Binding

`java-zod` provides explicit coercion namespaces (`Z.coerce()`), large-integer precision guards (`JsonNumber`), and Java presence adapters (`Optional`, `Option`, `Nullable`).

---

## Input Coercion (`Z.coerce()`)

Unlike JavaScript truthiness traps, `java-zod` coercion follows explicit, predictable rules:

| Method | Input Accepted | Output |
|---|---|---|
| `Z.coerce().string()` | Any non-null scalar via `String.valueOf` | `String` |
| `Z.coerce().bool()` | `Boolean`, `"true"/"false"`, `"1"/"0"`, numeric `1`/`0` | `Boolean` |
| `Z.coerce().number()` | `Number` or numeric `String` (`Double.parseDouble`) | `Double` |
| `Z.coerce().int32()` | Exact integral `Number` or integer `String` | `Integer` |
| `Z.coerce().int64()` | Exact integral `Number`, `JsonNumber`, or `String` | `Long` |
| `Z.coerce().bigInt()` | `BigInteger`, `Number`, `JsonNumber`, numeric `String` | `BigInteger` |
| `Z.coerce().bigDecimal()` | `BigDecimal`, `Number`, `JsonNumber`, numeric `String` | `BigDecimal` |
| `Z.coerce().date()` | `Instant`, `Date`, epoch millis (`Number`), ISO-8601 `String` | `Instant` |

> [!TIP]
> For rich environment/query-param boolean flags (`"yes"`, `"on"`, `"disabled"`, `"0"`), prefer [`Z.stringBool()`](codecs-and-pipelines.md#built-in-recipes) over `Z.coerce().bool()`.

---

## Safe 64-Bit Integer & BigInt Precision in JSON

`JsonDecoder` checks integer tokens against the exact IEEE-754 double limit (`2^53 - 1 = 9,007,199,254,740,991`):
- Smaller integers decode to `Double` (fast path).
- Larger integers remain wrapped in `JsonNumber` with their raw decimal digits intact.
- `Z.int64()`, `Z.bigInt()`, and `Z.bigDecimal()` inspect `JsonNumber` natively without precision loss:

```java
long exact = Z.int64().parseJson("9007199254740993"); // 9007199254740993L exact!
```

---

## Tri-State Presence Containers

Java `record` DTOs often distinguish "field omitted from JSON" (for `PATCH` partial updates) from "field explicitly set to `null`":

- `Option<T>` (`Option.some(v)` vs `Option.none()`): distinguishes key omitted vs present.
- `Nullable<T>` (`Nullable.of(v)` vs `Nullable.ofNull()`): distinguishes non-null vs explicit JSON `null`.
- `java.util.Optional<T>`: standard optional adapter for absent/null values.
