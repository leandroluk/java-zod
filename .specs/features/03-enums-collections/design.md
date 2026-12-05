# Design: 03 — Enums & Collections

## Architecture Overview
Collection schemas compose inner `AnySchema` / `Schema<T>` nodes via `InternalSchemaAccess.nodeOf(...)`, pushing `PathSegment.index(i)` or `PathSegment.property(k)` onto `ParseContext` around inner parses and checking `ctx.checkCancelled()` on every element boundary.

## Key Design Decisions
1. **Java `Enum` support in `EnumSchema`**: `Z.enumeration(Class<E>)` converts incoming `String` matching `E.name()` (or existing `E` instances) into the typed `E` constant, while `Z.enumeration(String...)` validates string literals.
2. **Deterministic Iteration Order**: `SetSchema` returns `LinkedHashSet<T>` and `MapSchema` returns `LinkedHashMap<K, V>`, matching `JsonDecoder` key order.
3. **Exporter Introspection**: Collection schemas expose `element()`, `items()`, `rest()`, `keySchema()`, `valueSchema()`, `minSize()`, `maxSize()`, `exactSize()`, and `stringValues()` for M6 exporters.
