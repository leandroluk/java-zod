<div align="center">
  <img src="assets/social-preview.svg" alt="java-zod" width="100%" />
</div>

<br/>

`java-zod` brings TypeScript's **Zod v4** ergonomics to **Java 21 LTS**: **zero third-party runtime dependencies**, **no validation annotations** (`@NotNull`, `@Email`, `jakarta.validation`), **zero parse-time reflection**, **built-in i18n (`en`, `pt-BR`, `es`)**, **streaming JSON decoding**, and **JSON Schema / OpenAPI / GraphQL SDL exporters**.

---

## Key Features

- **Pure Zod v4 API**: Top-level format constructors (`Z.email()`, `Z.uuid()`, `Z.iso().dateTime()`, `Z.integer()`), closure-configured `MetaBuilder`, combinators (`Z.union`, `Z.discriminatedUnion`, `Z.xor`, `Z.intersection`, `Z.lazy`), and zero legacy v3 baggage.
- **Idiomatic Java 21 Binding (`Z.struct`)**:
  - **Immutable Java `record`s**: `Z.struct(UserRecord.class, s -> s.field(UserRecord::email, Z.email()))` extracts component names via `SerializedLambda` **fail-fast** at schema construction and invokes the canonical constructor via a pre-bound `MethodHandle`.
  - **Mutable POJOs**: `Z.struct(User::new, s -> s.field("email", Z.email(), User::setEmail))` with direct setters (`BiConsumer`) and `parseTo` / `parseJsonTo` instance reuse.
- **High-Throughput Streaming JSON**: `StructSchema.parseJson` / `parseJsonTo` streams root object tokens straight into fields without intermediate `Map` allocations, while `JsonDecoder` preserves exact precision for integers beyond IEEE-754 `2^53 - 1` via `JsonNumber`.
- **Zero-Allocation Inline Path Stack**: `ParseContext` tracks up to 8 path segments in primitive/inline arrays with automatic spill, avoiding `PathSegment` allocations on valid parses.
- **Built-in i18n Error Catalog**: All 11 Zod v4 `IssueCode` variants pre-translated in `en`, `pt-BR`, and `es` with `Accept-Language` resolution and `Z.withLocale(...)` virtual-thread-safe scoping.
- **Bidirectional Codecs**: `Z.codec(...)`, `.encode(...)`, `.decode(...)`, `.invert()`, `Z.stringBool()`, and `Z.codecs()` recipes.
- **Universal Schema Exporters & Importer**: JSON Schema (Draft 2020-12, Draft-07, Draft-04), OpenAPI 3.0/3.1, GraphQL SDL (with `!` nullability inversion), and `Z.fromJsonSchema(...)`.

---

## Quickstart

### Maven Coordinates

```xml
<dependency>
  <groupId>io.github.leandroluk</groupId>
  <artifactId>java-zod</artifactId>
  <version>0.1.0-SNAPSHOT</version>
</dependency>
```

### 1. Java 21 `record` Binding (`Z.struct`)

```java
import io.github.leandroluk.zod.*;

public record CreateUser(String id, String email, String name, int age) {}

Schema<CreateUser> schema = Z.struct(CreateUser.class, s -> s
        .field(CreateUser::id, Z.uuid())
        .field(CreateUser::email, Z.email())
        .field(CreateUser::name, Z.string().trim().min(2))
        .field(CreateUser::age, Z.integer().gte(18))
).meta(m -> m.id("CreateUser").title("Create User Command"));

CreateUser cmd = schema.parseJson("""
        {
          "id": "550e8400-e29b-41d4-a716-446655440000",
          "email": "alice@example.com",
          "name": "  Alice  ",
          "age": 28
        }
        """);
```

### 2. Dynamic Objects (`Z.object`)

```java
var payloadSchema = Z.object(b -> b
        .field("id", Z.uuid())
        .field("tags", Z.array(Z.string()).min(1))
        .field("role", Z.enumeration("admin", "member", "guest").defaultValue("member"))
).strict();

Map<String, Object> parsed = payloadSchema.parse(Map.of(
        "id", "550e8400-e29b-41d4-a716-446655440000",
        "tags", List.of("java", "zod")
));
```

---

## Zero-Reflect Runtime & Benchmarks {#zero-reflect-runtime}

Measured with `OptimizationBenchmarkIntegrationTest` on Java 21 LTS (20,000 iterations after 3,000 warmup iterations):

| Benchmark                         | Latency (`ns/op`) | Throughput (`ops/s`) | Allocation (`B/op`) |
| --------------------------------- | ----------------- | -------------------- | ------------------- |
| `PrimitiveString.parse`           | ~526              | ~1.90M               | 104 B               |
| `Email.parse`                     | ~1,449            | ~690K                | 561 B               |
| `Object6Fields.parse(Map)`        | ~2,468            | ~405K                | 1,800 B             |
| `Object6Fields.parseJson(bytes)`  | ~4,216            | ~237K                | 2,903 B             |
| `StructRecord6.parseJson(bytes)`  | ~2,884            | ~347K                | 1,805 B             |
| `StructPojo6.parseJsonTo(reused)` | ~2,478            | ~404K                | 1,640 B             |

See the [Getting Started](guides/getting-started.md) guide to explore all schemas and exporters.
