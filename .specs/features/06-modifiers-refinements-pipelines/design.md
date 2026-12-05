# Design: 06 — Modifiers, Refinements, Pipelines & Codecs

## Architecture Overview
Refinements and pipelines compose around any `Schema<T>` using `UnwrappingNode` / first-class `NodeKind` (`TRANSFORM`, `PIPE`, `CODEC`, `CUSTOM`) so exporters in M6 can inspect input/output sides cleanly.

## Key Design Decisions
1. **Zero-Dependency `JsonWriter`**: Pure JDK 21 RFC 8259 JSON serializer supporting deterministic/sorted-key mode (for golden JSON Schema output in M6) and compact mode (for `Z.codecs().jsonString()`).
2. **`Schema<T>` Fluent Defaults**: Adding `.check()`, `.refine()`, `.superRefine()`, `.refineCtx()`, `.transform()`, `.pipe()` directly as `default` methods on `Schema<T>` enables seamless chaining across all concrete schemas.
3. **`ZodEncodeException`**: Distinct runtime exception thrown when calling `.encode(...)` on a codec with no encoder or an unencodable pipeline step.
