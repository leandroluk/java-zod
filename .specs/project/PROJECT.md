# Project: java-zod

Traceability: on

## Vision
A complete, idiomatic Java 21+ port of **Zod v4** modeled faithfully after `leandroluk/golang-zod`. Validation rules live purely in fluent Java code (`Z.*`), never in reflection-driven validation annotations. Two object builders mirror `golang-zod`: `Z.object(s -> ...)` (output `Map<String, Object>`) and `Z.struct(Target.class, s -> ...)` (strongly-typed `T` using `RecordComponent`/`MethodHandle` bound once at schema construction with zero runtime reflection). Target toolchain: **Java 21 LTS**.

## Core Principles
1. **Zod v4 pure API:** Top-level format and numeric constructors (`Z.email()`, `Z.uuid()`, `Z.iso().dateTime()`, `Z.int32()`), no v3 legacy.
2. **Compatibility first:** Unknown-key default is **strip** (with `.strict()` / `.loose()` modes). `.optional()` = key may be absent; `.nullable()` = key required, accepts null; `.nullish()` = both.
3. **No validation annotations:** Never read `jakarta.validation.*` or custom validation annotations.
4. **Zero reflection at parse time:** `Z.struct(...)` resolves `MethodHandle` / constructors once at construction; `parse`, `safeParse`, and `parseJson` never reflect.
5. **Typed & safe results:** `parse(...)` throws `ZodException`; `safeParse(...)` returns `ParseResult<T>` (`Success` | `Failure`); 11 issue codes; formatters `flatten`, `treeify`, `prettify`; i18n (`en`, `pt-BR`, `es`).
6. **Concurrency-safe & streaming:** Immutable schemas shared safely across virtual threads; single-pass JSON tokenizer without third-party JSON dependencies.
7. **Exporters:** JSON Schema (2020-12, Draft-07, Draft-04), OpenAPI 3.0/3.1, GraphQL SDL, and reverse `Z.fromJsonSchema(...)`.
8. **Zero runtime dependencies:** JDK 21 standard library only.
