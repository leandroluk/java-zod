# Design: 01 — Core Engine, Typed Schema, Errors, Formatters & i18n

## Architecture Overview
`java-zod` separates the public strongly-typed `Schema<T>` API from an internal untyped `Node` execution engine. Every schema wraps a `Node` and delegates validation to `Node.parse(ParseContext, Object)`. `ParseResult<T>` is a Java 21 `sealed interface` (`Success<T>` | `Failure<T>`), enabling exhaustive `switch` pattern matching, while `parse(...)` unwraps `Success` or throws `ZodException`.

## Dependency Paths
- `REQ-CORE-001` → `internal/Node` → `internal/ParseContext` → `internal/ParseContextPool`
- `REQ-CORE-002` → `Schema<T>` → `BaseSchema<T>` → `ParseResult<T>`
- `REQ-CORE-003` → `BaseSchema.parseJson/decode` → `json/JsonDecoder` → `json/JsonNumber`
- `REQ-CORE-005..007` → `IssueCode` → `ZodIssue` → `ZodException` (`flatten`, `treeify`, `prettify`)
- `REQ-CORE-008..009, 013..014` → `Locale` → `Locales` → `i18n/LocaleEN`, `LocalePtBR`, `LocaleES`
- `REQ-CORE-010` → `Meta` → `MetaBuilder` → `SchemaIdRegistry`
- `REQ-CORE-011, 016, 017` → `ParseOptions` → `ZodConfig` → `ZodCancelledException`

## Key Design Decisions
1. **Sentinel return on `Node.parse`**: `ParseContext.FAILED` indicates failure (issues already pushed to `ctx`), so `null` is unambiguously a valid output value without allocating wrapper objects on every node traversal.
2. **Bounded lock-free pool (`ParseContextPool`)**: Uses `ConcurrentLinkedDeque<ParseContext>` capped at 128 entries instead of `ThreadLocal`, preventing memory retention across short-lived Java 21 virtual threads while keeping zero-allocation reuse on hot paths.
3. **Hidden internal bridge (`InternalSchemaAccess`)**: `Schema<T>` exposes only clean public methods (`parse`, `safeParse`, `parseJson`, `decode`, `getMeta`). Package-internal consumers extract `Node` via `InternalSchemaAccess` (or `SchemaNodeHolder` interface implemented by `BaseSchema<T>`).
4. **Pure JDK 21 JSON tokenizer (`JsonDecoder`)**: Parses JSON values directly from `Reader` / `String` / `byte[]` in a single pass, storing unrepresentable integers as `JsonNumber(String)` to preserve 64-bit integer and `BigInteger` precision.
5. **Inline Path Stack**: `ParseContext` holds `PathSegment[8]` inline plus an `ArrayList<PathSegment>` spill buffer for depths > 8, materializing a `List<PathSegment>` copy only when an issue is actually recorded.

## Risks
- `BaseSchema<T>` and `ParseContext` are high-fan-in components touched by every subsequent milestone; their contracts (`Node.parse`, `ParseContext` lifecycle, `ZodIssue` fields) must remain backward-compatible across M2–M7.
