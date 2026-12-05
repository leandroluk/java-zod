# java-zod

Idiomatic, generics-based, zero-dependency runtime schema validation and serialization library for **Java 21+**, faithfully ported from [Zod v4](https://zod.dev) and [`leandroluk/golang-zod`](https://github.com/leandroluk/golang-zod).

## Design Principles

- **Pure Zod v4 API:** Top-level format constructors (`Z.email()`, `Z.uuid()`, `Z.iso().dateTime()`, `Z.int32()`), fluent chaining (`.optional()`, `.nullable()`, `.nullish()`, `.defaultValue(...)`, `.meta(...)`), and zero v3 legacy.
- **Three Distinct Builders (`Z.object`, `Z.record`, `Z.struct`):**
  - `Z.object(s -> s.field("email", Z.email()))` for dynamic `Map<String, Object>` payloads.
  - `Z.record(keySchema, valueSchema)` for typed `Map<K, V>` dictionaries (matching Zod `z.record`).
  - `Z.struct(UserRecord.class, s -> s.field(UserRecord::email, Z.email()))` for immutable Java `record` targets (`SerializedLambda` + cached `MethodHandle`, zero reflection at parse time), and `Z.struct(User::new, s -> s.field("email", Z.email(), User::setEmail))` for mutable classes.
- **Zero Validation Annotations:** No `jakarta.validation` or custom struct annotations — rules live purely in Java code.
- **Errors & i18n:** Typed `ZodException` / `ParseResult<T>` (`safeParse`), 11 Zod v4 issue codes, formatters (`flatten`, `treeify`, `prettify`), and built-in i18n catalogs (`en`, `pt-BR`, `es`).
- **Bidirectional Codecs & Universal Exporters:** `Z.codec(...)`, JSON Schema (Draft 2020-12 / 07 / 04), OpenAPI 3.0 / 3.1, GraphQL SDL, and reverse `Z.fromJsonSchema(...)`.
- **Zero Runtime Third-Party Dependencies:** JDK 21 standard library only.

## Build & Hooks

```bash
./mvnw test "-Dtest=*Test,!*IntegrationTest"
./mvnw test "-Dtest=*IntegrationTest"
lefthook install
```
