# java-zod

<div align="center">
  <img src="docs/assets/social-preview.svg" alt="java-zod" width="100%" />
</div>

<br/>

Zero-dependency, generics-first runtime schema validation and serialization library for **Java 21 LTS**, ported from **Zod v4** (`golang-zod` sibling).

> **Documentation Site**: Browse full guides and examples in [`docs/`](docs/README.md) (Docsify-ready — run `npx docsify-cli serve docs` locally).

---

## Highlights

- **Pure Zod v4 API**: Top-level validators (`Z.email()`, `Z.uuid()`, `Z.iso().dateTime()`, `Z.integer()`), `.optional()`, `.nullable()`, `.nullish()`, `.defaultValue()`, `.prefault()`, `.catchValue()`, `.readonly()`, `.refine()`, `.superRefine()`, `Z.union()`, `Z.discriminatedUnion()`, `Z.xor()`, `Z.intersection()`, and `Z.lazy()`.
- **Zero Runtime Dependencies & Zero Annotations**: Uses JDK 21 standard library only (`maven.compiler.release=21`, `-parameters`); no Jackson, no Jakarta Validation, no parse-time reflection.
- **Idiomatic Java 21 `Z.struct`**:
  - **Immutable Java `record`s**: `Z.struct(UserRecord.class, s -> s.field(UserRecord::email, Z.email()))` validates method references **fail-fast** at construction (`SerializedLambda` -> exact `RecordComponent`) and binds the canonical constructor via `MethodHandle`.
  - **Mutable POJOs**: `Z.struct(Pojo::new, s -> s.field("email", Z.email(), Pojo::setEmail))` with direct setters and `.parseTo(...)` / `.parseJsonTo(...)` instance reuse.
- **High-Throughput Streaming JSON**: `StructSchema.parseJson` / `parseJsonTo` streams top-level JSON keys directly without allocating intermediate `Map`s, while `JsonDecoder` preserves integers larger than `2^53 - 1` via `JsonNumber`.
- **Zero-Allocation Inline Path Stack**: `ParseContext` tracks shallow object/array paths inside pre-allocated arrays, instantiating `PathSegment`s only when an issue is reported.
- **Built-in i18n (`en`, `pt-BR`, `es`)**: Complete 11-code Zod v4 issue taxonomy, `flatten()`, `treeify()`, HTTP `Accept-Language` resolution, and virtual-thread-safe `ScopedValue` scoping (`Z.withLocale(...)`).
- **Universal Schema Exporters & Importer**: `Z.toJsonSchema` (Draft 2020-12, Draft-07, Draft-04), `Z.toOpenApiSchema` (OpenAPI 3.0 & 3.1), `Z.fromJsonSchema`, and `Z.toGraphQLSDL`.

---

## Quickstart

### Maven

```xml
<dependency>
  <groupId>io.github.leandroluk</groupId>
  <artifactId>java-zod</artifactId>
  <version>0.1.0-SNAPSHOT</version>
</dependency>
```

### Java 21 Record Validation

```java
import io.github.leandroluk.zod.*;

public record User(String id, String email, String name, int age) {}

Schema<User> userSchema = Z.struct(User.class, s -> s
        .field(User::id, Z.uuid())
        .field(User::email, Z.email())
        .field(User::name, Z.string().trim().min(2))
        .field(User::age, Z.integer().gte(18))
).meta(m -> m.id("User").title("User Account"));

User user = userSchema.parseJson("""
        {
          "id": "550e8400-e29b-41d4-a716-446655440000",
          "email": "alice@example.com",
          "name": " Alice ",
          "age": 28
        }
        """);
```

### Export to JSON Schema, OpenAPI & GraphQL SDL

```java
String jsonSchema = Z.toJsonSchema(userSchema);
String openApi31  = Z.toOpenApiSchema(userSchema);
String graphqlSdl = Z.toGraphQLSDL(userSchema);
Schema<?> dynamic = Z.fromJsonSchema(jsonSchema);
```

---

## Benchmarks (Java 21 LTS)

Measured via [`OptimizationBenchmarkIntegrationTest`](src/test/java/com/github/leandroluk/zod/OptimizationBenchmarkIntegrationTest.java) (`warmup=3000`, `iters=20000`):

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

## Development & Tests

```bash
# Run unit tests
./mvnw test "-Dtest=*Test,!*IntegrationTest"

# Run integration & benchmark tests
./mvnw test "-Dtest=*IntegrationTest"
```

Serve docs locally with Docsify:

```bash
npx docsify-cli serve docs
```

## License

[MIT](LICENSE)
