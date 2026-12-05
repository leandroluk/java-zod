# Design: 07 — JSON Schema, OpenAPI & Reverse Importer

## Architecture Overview
`JsonSchemaExporter` inspects `Node` / `NodeKind` and concrete schema metadata/constraint accessors (`StringSchema`, `NumberSchema`, `ArraySchema`, `ObjectNode`, `EnumSchema`, `LiteralSchema`, `LazySchema`, `PipeSchema`, `CodecSchema`) and produces a nested `Map<String, Object>` tree serialized deterministically with `JsonWriter.stringifySorted`.

## Key Design Decisions
1. **Identity-based cycle & reuse tracking**: Active node tracking uses `IdentityHashMap<Object, ...>` keyed on underlying `Node` (or `LazySchema.cycleIdentity()`), ensuring recursive `Z.lazy(...)` schemas emit `$ref` without looping.
2. **Fail-fast importer**: `JsonSchemaImporter` validates decoded JSON Schema maps and throws `ZodExportException` on unsupported restricting keywords so imported schemas never silently accept invalid payloads.
