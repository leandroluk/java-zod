<div align="center">
  <img src="docs/assets/social-preview.svg" alt="java-zod" width="100%" />
</div>

<br/>

<div align="center">
  <h1>java-zod</h1>
  <p><strong>Idiomatic, generics-based, zero-dependency, zero-reflect-at-parse-time schema validation and serialization library for Java 21, faithfully ported from pure Zod v4.</strong></p>
</div>

<br/>

<div align="center">
  <a href="https://github.com/leandroluk/java-zod/actions">
    <img src="https://github.com/leandroluk/java-zod/actions/workflows/ci.yml/badge.svg?branch=main" alt="CI Build Status" />
  </a>
  <a href="https://central.sonatype.com/artifact/io.github.leandroluk/java-zod">
    <img src="https://img.shields.io/maven-central/v/io.github.leandroluk/java-zod.svg" alt="Maven Central" />
  </a>
  <a href="https://github.com/leandroluk/java-zod/blob/main/LICENSE">
    <img src="https://img.shields.io/badge/license-MIT-blue.svg" alt="License: MIT" />
  </a>
</div>

<br/>

📖 **[Read the Documentation](https://leandroluk.github.io/java-zod)**

`java-zod` brings the developer experience (DX) of TypeScript's [Zod v4](https://github.com/colinhacks/zod) to the Java ecosystem: **no validation annotations** (`Z.struct` binds records and POJOs through method references, `Z.object` needs no class at all), **zero third-party runtime dependencies**, **zero reflection at parse time**, **first-class i18n out of the box**, and an introspectable runtime schema model that exports effortlessly to **JSON Schema**, **OpenAPI 3.1**, and **GraphQL SDL**.

---

## Key Features

- 🎯 **Pure Zod v4 API**: Top-level format constructors (`Z.email()`, `Z.uuid()`, `Z.iso().dateTime()`, `Z.integer()`), `.meta(m -> ...)` closure builders, and zero v3 deprecation baggage.
- ⚡ **Zero-Reflect Runtime**: `Z.struct` resolves method references (`SerializedLambda`) and binds the canonical constructor or setters (`MethodHandle`) exactly once, at schema construction; parsing never touches `java.lang.reflect`.
- 🚀 **High-Throughput Single-Pass Streaming**: `parseJson` and `decode` read the input token by token and feed struct fields directly, with no intermediate `Map`; integers a `double` cannot hold exactly (`int64`, `bigInt`) keep full precision through `JsonNumber`.
- 🧩 **Zero-Allocation Inline Path Stack**: `ParseContext` keeps shallow paths in pre-allocated inline arrays, creating `PathSegment` objects only when an issue is reported.
- 🌍 **Built-in i18n Error Catalog**: Full 11-variant Zod v4 issue taxonomy with pre-translated messages in English (`en`), Brazilian Portuguese (`pt-BR`), and Spanish (`es`), with `Accept-Language` negotiation and per-call, thread-scoped locale via `Z.withLocale` (safe on virtual threads; use `ParseOptions.locale(...)` to carry a locale across threads).
- 🔀 **Bidirectional Codecs**: `Z.codec(in, out, decode, encode)` and presets (`Z.stringBool()`, `Z.codecs()`) for reverse encoding and deserialization pipelines.
- 📐 **Universal Schema Exporters**: Generate JSON Schema (Draft 2020-12, Draft-07, Draft-04), OpenAPI 3.0/3.1, and GraphQL SDL with inverted nullability (`!`).
- 🔄 **Reverse JSON Schema Importer**: `Z.fromJsonSchema(json)` builds dynamic runtime validation schemas from external schema specs.

---

## Quickstart

Add `java-zod` to your `pom.xml` (Java 21 or newer):

```xml
<dependency>
  <groupId>io.github.leandroluk</groupId>
  <artifactId>java-zod</artifactId>
  <version>0.1.1</version>
</dependency>
```

### 1. Declaring Schemas with Dynamic Objects (`Z.object`)

```java
import io.github.leandroluk.zod.*;
import java.util.Map;

public class Main {
    public static void main(String[] args) {
        var userSchema = Z.object(b -> b
                .field("id", Z.uuid())
                .field("email", Z.email())
                .field("name", Z.string().trim().min(2))
                .field("age", Z.integer().gte(18).optional())
                .field("role", Z.enumeration("admin", "member", "guest"))
        ).meta(m -> m
                .id("User")
                .title("User Profile")
                .description("Registered system user entity"));

        Map<String, Object> input = Map.of(
                "id", "123e4567-e89b-12d3-a456-426614174000",
                "email", "alice@example.com",
                "name", " Alice ",
                "age", 28,
                "role", "admin");

        Map<String, Object> user = userSchema.parse(input);

        System.out.println("Validated: " + user.get("name")); // "Alice" (trimmed)
    }
}
```

### 2. Concrete Records with Zero-Reflect Runtime (`Z.struct`)

```java
public record User(String id, String email, String name, int age) {}

static final Schema<User> USER_SCHEMA = Z.struct(User.class, s -> {
    s.field(User::id, Z.uuid());
    s.field(User::email, Z.email());
    s.field(User::name, Z.string().trim().min(2));
    s.field(User::age, Z.integer().gte(18));
});

static User parseUser(String rawJson) {
    return USER_SCHEMA.parseJson(rawJson);
}
```

### 3. Context & Per-Request Locale Negotiation

```java
static void handleRequest(Object payload, String acceptLanguage) {
    // Scope the negotiated language to this call (thread-scoped, applies to the current thread only)
    Z.withLocale(acceptLanguage, () -> {
        ParseResult<Map<String, Object>> result = userSchema.safeParse(payload);
        if (result.isFailure()) {
            // Issues are translated automatically into pt-BR, es, or en
            for (ZodIssue issue : result.error().issues()) {
                System.out.printf("%s %s: %s%n", issue.path(), issue.code(), issue.message());
            }
        }
    });
}
```

> **Java notes:** the schema's output type is `Map<String, Object>` for `Z.object` and the record itself for `Z.struct`. `.optional()` yields `null` when the key is absent; for record components declared as `Optional<T>` use `fieldOptional`, and `.key("wire_name")` on a field handle renames the JSON key (see [Objects & Structs](docs/guides/objects-and-structs.md)).

---

## Why java-zod?

In traditional Java validation, Jakarta Bean Validation and similar libraries rely on annotations and a reflection-heavy runtime. This creates friction:

1. **Validation After Instantiation**: With annotations, Jackson must first instantiate an invalid object before validation even runs. If the JSON is malformed or a type is wrong, deserialization fails with a generic error before your rules and i18n logic ever execute. With `java-zod`, a schema validates the raw input and builds the typed object only once it is valid.
2. **Duplicated DTO Classes**: Different rules for Create, Update, and Patch endpoints force several nearly identical classes. With `java-zod`, you derive schemas with `.pick(...)`, `.omit(...)`, `.partial()`, and `.extend(...)`.
3. **IDE Autocomplete (No Annotation Strings)**: Instead of encoding rules in annotation attributes (`@Pattern(regexp = "...")`), every rule is a plain, typed method call with full compiler and IDE support.

---

## Pure Zod v4 Mapping

`java-zod` mirrors the Zod v4 construct set one-to-one wherever Java allows it. Names that collide with Java reserved words are adjusted (`Z.Null()`, `Z.enumeration(...)`, `Z.bool()`).

| Zod v4 construct                      | java-zod construct                                         |
| :------------------------------------ | :--------------------------------------------------------- |
| `z.string()`, `z.boolean()`, `z.null()` | `Z.string()`, `Z.bool()`, `Z.Null()`                     |
| `z.int32()`, `z.int64()`, `z.bigint()`  | `Z.int32()` (alias `Z.integer()`), `Z.int64()`, `Z.bigInt()` |
| `z.email()`, `z.uuid()`, `z.url()`      | `Z.email()`, `Z.uuid()`, `Z.url()`                       |
| `z.iso.datetime()`                    | `Z.iso().dateTime()`                                       |
| `z.object({ ... })`                   | `Z.object(b -> b.field(...))`                              |
| `z.strictObject()`, `z.looseObject()` | `Z.strictObject(...)`, `Z.looseObject(...)`                |
| `z.infer<typeof schema>`              | `Z.struct(Record.class, ...)` / `Z.struct(Pojo::new, ...)` |
| `z.array()`, `z.tuple()`, `z.record()`  | `Z.array()`, `Z.tuple()`, `Z.record()`                   |
| `z.enum([...])`                       | `Z.enumeration(...)`                                       |
| `z.union()`, `z.discriminatedUnion()`   | `Z.union()`, `Z.discriminatedUnion()`                    |
| `z.intersection()`, `z.xor()`           | `Z.intersection()`, `Z.xor()`                            |
| `z.lazy(() => schema)`                | `Z.lazy(() -> schema)`                                     |
| `z.never()`                           | `Z.never()` (Java output type `Object`)                    |
| `.optional()`, `.nullable()`, `.nullish()` | `.optional()`, `.nullable()`, `.nullish()`            |
| `.default()`, `.prefault()`, `.catch()` | `.defaultValue()`, `.prefault()`, `.catchValue()`        |
| `.refine()`, `.superRefine()`         | `.refine()`, `.superRefine()`                              |
| `.meta({ ... })`                      | `.meta(m -> m.id(...).title(...))`                         |
| `z.codec(in, out, { decode, encode })`  | `Z.codec(in, out, decode, encode)`                       |
| `z.toJSONSchema()`, `z.fromJSONSchema()` | `Z.toJsonSchema()`, `Z.fromJsonSchema()`                |

---

## Zero-Reflect Runtime

`java-zod` introduces a hybrid architecture for Java records and POJOs:
1. **Construction Bootstrap**: During `Z.struct(...)`, each method reference (`User::email`) is serialized as a `SerializedLambda` to find the exact record component, and the canonical constructor (or the setter) is bound as a `MethodHandle`. Mistakes (a method that is not a component accessor) fail fast, right when the schema is built.
2. **Runtime Zero-Reflect Execution**: All parse and validation calls invoke pre-bound `MethodHandle`s and direct setters. `java.lang.reflect` is never used while parsing.
3. **Streaming JSON**: `parseJson` / `parseJsonTo` route root-object tokens straight into the struct fields without allocating intermediate `Map`s.

Measured with [`OptimizationBenchmarkIntegrationTest`](https://github.com/leandroluk/java-zod/blob/main/src/test/java/io/github/leandroluk/zod/OptimizationBenchmarkIntegrationTest.java) on Java 21 LTS (`warmup=3000`, `iters=20000`):

| Operation                         | Time (`ns/op`) |   Throughput | Allocations |
| --------------------------------- | -------------: | -----------: | ----------: |
| `PrimitiveString.parse`           |        ~526 ns | ~1.90M ops/s |    104 B/op |
| `Email.parse`                     |      ~1,449 ns |  ~690K ops/s |    561 B/op |
| `Object6Fields.parse(Map)`        |      ~2,468 ns |  ~405K ops/s |  1,800 B/op |
| `Object6Fields.parseJson(bytes)`  |      ~4,216 ns |  ~237K ops/s |  2,903 B/op |
| `StructRecord6.parseJson(bytes)`  |      ~2,884 ns |  ~347K ops/s |  1,805 B/op |
| `StructPojo6.parseJson(bytes)`    |      ~2,816 ns |  ~355K ops/s |  1,658 B/op |
| `StructPojo6.parseJsonTo(reused)` |      ~2,478 ns |  ~404K ops/s |  1,640 B/op |

---

## Zod v4 vs java-zod

| TypeScript Zod v4                     | java-zod                                                  | Notes                                 |
| :------------------------------------ | :-------------------------------------------------------- | :------------------------------------ |
| `z.string().min(3)`                   | `Z.string().min(3)`                                       | Chained validation methods            |
| `z.email()`, `z.uuid()`               | `Z.email()`, `Z.uuid()`                                   | First-class top-level formats         |
| `z.object({ name: z.string() })`      | `Z.object(b -> b.field("name", Z.string()))`              | Dynamic `Map<String, Object>` output  |
| `z.infer<typeof schema>`              | `Z.struct(User.class, s -> ...)`                          | Direct typed record/POJO binding      |
| `.describe("...")`                    | `.meta(m -> m.description("..."))`                        | Fluent immutable metadata builder     |
| `schema.meta()`                       | `schema.getMeta()`                                        | Metadata accessor                     |
| `z.enum(["a", "b"])`                  | `Z.enumeration("a", "b")`                                 | Avoids the Java keyword `enum`        |
| `z.null()`                            | `Z.Null()`                                                | Avoids the Java keyword `null`        |
| `z.union([a, b])`                     | `Z.union(a, b)`                                           | First-matching candidate              |
| `z.discriminatedUnion("type", [...])` | `Z.discriminatedUnion("type", a, b)`                      | Discriminator-keyed dispatch          |
| `z.lazy(() => schema)`                | `Z.lazy(() -> schema)`                                    | Memoized recursive data structures    |
| `schema.safeParse(v)`                 | `schema.safeParse(v)`                                     | Sealed `ParseResult` instead of a `{ success }` object |
| `z.codec(in, out, dec, enc)`          | `Z.codec(in, out, dec, enc)`                              | Bidirectional serialization pipelines |

---

## Development & Tests

```bash
# Run unit tests
./mvnw test "-Dtest=*Test,!*IntegrationTest"

# Run integration & benchmark tests
./mvnw test "-Dtest=*IntegrationTest"
```

Serve the docs locally with Docsify:

```bash
npx docsify-cli serve docs
```

## License

[MIT](LICENSE)
