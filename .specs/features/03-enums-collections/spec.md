# Spec: 03 — Enums & Collections

## Summary
Implements Milestone 3 (`M3-enums-collections`):
1. `Z.enumeration(...)` (`EnumSchema<T>`): string variadic (`Z.enumeration("admin", "member")`), string list, and Java `enum` class (`Z.enumeration(Role.class)`), with `.values()`, `.extract(...)`, `.exclude(...)`.
2. `Z.array(item)` (`ArraySchema<T>`, output `List<T>`) and fluent `.array()` on `Schema<T>`, with `.min(n)`, `.max(n)`, `.length(n)`, `.nonEmpty()`, `.element()`, `.unwrap()`.
3. `Z.tuple(items...)` (`TupleSchema`, output `List<Object>`) with `.rest(AnySchema)`.
4. `Z.set(item)` (`SetSchema<T>`, output `Set<T>` preserving insertion order) with `.min(n)`, `.max(n)`, `.size(n)`, `.nonEmpty()`, collapsing duplicates without error.
5. `Z.map(keySchema, valSchema)` (`MapSchema<K, V>`, output `Map<K, V>`) with `.min(n)`, `.max(n)`, `.size(n)`, `.nonEmpty()`.

## Requirements
- REQ-COLL-001: Implement `EnumSchema<T>` supporting both string literals and Java `enum` classes (`Enum<E>`), failure is `INVALID_VALUE` with `values` populated; `.extract(...)` and `.exclude(...)` preserve metadata.
- REQ-COLL-002: Implement `ArraySchema<T>` (`List<T>`) and `Schema.array()` convenience method, validating `List<?>` or Java arrays, enforcing `min`/`max`/`length`/`nonEmpty` (`origin: "array"`), and re-pathing element issues with `PathSegment.index(i)`.
- REQ-COLL-003: Implement `TupleSchema` (`List<Object>`) validating fixed positional schemas and optional `.rest(...)`, reporting size mismatches via `TOO_SMALL`/`TOO_BIG` (`origin: "array"`, `exact: true` when no rest).
- REQ-COLL-004: Implement `SetSchema<T>` (`LinkedHashSet<T>`) collapsing duplicate elements before checking `min`/`max`/`size`/`nonEmpty` (`origin: "set"`).
- REQ-COLL-005: Implement `MapSchema<K, V>` (`LinkedHashMap<K, V>`) validating map entries: key failures emit `INVALID_KEY` (`origin: "map"`), value failures emit inner issues re-pathed with `PathSegment.property(key)`, size checks use `origin: "map"`.
- REQ-COLL-006: All collection schemas support `.meta(...)`, `.error(...)`, `.errorFn(...)`.

## Affected Components
- `schema/EnumSchema.java`, `schema/ArraySchema.java`, `schema/TupleSchema.java`, `schema/SetSchema.java`, `schema/MapSchema.java`
- `Schema.java`, `Z.java`

## Out of Scope
- `Z.object`, `Z.struct`, `Z.record` — Milestone 4.

## Open Questions
- None.
