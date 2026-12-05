# Primitives & Formats

`java-zod` ships all Zod v4 scalar schemas, string formats, numeric constraints, ISO-8601 validators, enums, and collections via the `Z` factory class.

---

## Scalar Types

| Factory | Output Java Type | Notes |
|---|---|---|
| `Z.string()` | `String` | Text validation & transforms |
| `Z.number()` / `Z.float64()` | `Double` | IEEE-754 finite checks |
| `Z.float32()` | `Float` | Range-checked float |
| `Z.int8()` / `Z.int16()` | `Byte` / `Short` | Exact integer bounds |
| `Z.int32()` / `Z.integer()` | `Integer` | 32-bit exact integer |
| `Z.int64()` | `Long` | Preserves 64-bit JSON integers via `JsonNumber` |
| `Z.bigInt()` | `BigInteger` | Arbitrary-precision integers |
| `Z.bigDecimal()` | `BigDecimal` | Arbitrary-precision decimals |
| `Z.bool()` | `Boolean` | Strict `true`/`false` |
| `Z.date()` | `Instant` | Instant / epoch / ISO date |
| `Z.bytes()` | `byte[]` | Byte arrays |
| `Z.literal(values...)` | `T` | Single or union of constant literals |
| `Z.Null()` | `Void` | Exact `null` (PascalCase because `null` is a reserved word in Java; same name as `z.Null()` in golang-zod) |
| `Z.any()` / `Z.unknown()` | `Object` | Pass-through any value |
| `Z.never()` | `Void` | Always fails |

---

## String Constraints & Transforms

```java
Schema<String> username = Z.string()
        .trim()
        .toLowerCase()
        .min(3)
        .max(24)
        .regex("^[a-z0-9_]+$");

Schema<String> slug = Z.string().slugify(); // "Hello World!" -> "hello-world"
```

Chainable operations:
- Validators: `.min(n)`, `.max(n)`, `.length(n)`, `.nonEmpty()`, `.regex(pattern)`, `.includes(sub)`, `.startsWith(p)`, `.endsWith(s)`, `.lowercase()`, `.uppercase()`
- Normalizers: `.trim()`, `.toLowerCase()`, `.toUpperCase()`, `.slugify()`, `.normalize(Normalizer.Form)`

---

## Top-Level String Formats (Zod v4)

All format schemas return a customizable `StringSchema`:

- **Identifiers**: `Z.uuid()`, `Z.uuidv4()`, `Z.uuidv6()`, `Z.uuidv7()`, `Z.guid()`, `Z.ulid()`, `Z.nanoid()`, `Z.cuid()`, `Z.cuid2()`, `Z.xid()`, `Z.ksuid()`
- **Web & Network**: `Z.email()`, `Z.url()`, `Z.httpUrl()`, `Z.hostname()`, `Z.ipv4()`, `Z.ipv6()`, `Z.mac()`, `Z.cidrv4()`, `Z.cidrv6()`
- **Encoding & Crypto**: `Z.base64()`, `Z.base64Url()`, `Z.hex()`, `Z.jwt()`, `Z.hash(HashAlgorithm.SHA256)`
- **Domain Formats**: `Z.emoji()`, `Z.e164()`, `Z.creditCard()` (Luhn check), `Z.iban()`, `Z.currencyCode()` (ISO-4217), `Z.stringFormat("sku", s -> s.startsWith("SKU-"))`
- **ISO-8601 (`Z.iso()`)**: `Z.iso().date()`, `Z.iso().time()`, `Z.iso().dateTime()`, `Z.iso().duration()`

```java
Schema<String> publishedAt = Z.iso().dateTime(IsoDateTimeOptions.of()
        .withOffset(true)
        .withPrecision(3));
```

---

## Numeric Constraints

```java
Schema<Integer> quantity = Z.integer().positive().lte(100);
Schema<Double> price = Z.number().nonNegative().finite().multipleOf(0.01);
Schema<Long> snowflakeId = Z.int64().positive();
```

Available numeric checks: `.gt(v)`, `.gte(v)` / `.min(v)`, `.lt(v)`, `.lte(v)` / `.max(v)`, `.positive()`, `.nonNegative()`, `.negative()`, `.nonPositive()`, `.multipleOf(step)` / `.step(step)`, `.safe()`, `.finite()`.

---

## Enums & Collections

```java
public enum Role { ADMIN, MEMBER, GUEST }

Schema<Role> roleSchema = Z.enumeration(Role.class);
Schema<String> tierSchema = Z.enumeration("free", "pro", "enterprise");
Schema<String> paidTiers = tierSchema.exclude("free");

Schema<List<String>> tags = Z.string().min(1).array().min(1).max(5);
Schema<List<Object>> tuple = Z.tuple(Z.string(), Z.integer()).rest(Z.bool());
Schema<Set<String>> uniqueIds = Z.set(Z.uuid()).nonEmpty();
Schema<Map<String, Integer>> counters = Z.map(Z.string(), Z.integer().nonNegative());
```
