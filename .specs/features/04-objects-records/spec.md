# Spec: 04 — Objects (`Z.object`, `Z.struct`) & Records

## Summary
Implements Milestone 4a (`04-objects-records`):
1. `Z.object(s -> ...)`, `Z.strictObject(...)`, `Z.looseObject(...)` (`ObjectSchema`, output `Map<String, Object>`).
2. `Z.struct(Record.class, s -> ...)` (Java 21 `record` targets via `SerializedLambda` fail-fast validation + `MethodHandle` canonical constructor resolved once at construction, zero parse-time reflection) and `Z.struct(Pojo::new, s -> ...)` (mutable POJO targets via `Supplier<T>` + `BiConsumer<T, F>` setters, zero reflection).
3. `Z.record(keySchema, valSchema)`, `Z.partialRecord(...)`, `Z.looseRecord(...)` (`RecordSchema<K, V>`).
4. Presence/fallback wrappers (`OptionalSchema`, `NullableSchema`, `NullishSchema`, `DefaultSchema`, `PrefaultSchema`, `CatchSchema`, `ReadonlySchema`) supporting Zod v4 absent vs `null` key semantics.

## Requirements
- REQ-OBJ-001: `Z.object`, `Z.strictObject`, `Z.looseObject` with `ObjectBuilder.field(name, schema)`, rejecting null schemas or duplicate field names at construction.
- REQ-OBJ-002: `ObjectSchema` unknown-key modes (`strip` default, `.strict()`, `.loose()`, `.strip()`, `.catchall(AnySchema)`) and shape operations (`.extend(...)`, `.pick(...)`, `.omit(...)`, `.partial(...)`, `.required(...)`, `.keyof()`), failing fast on unknown keys in `pick`/`omit`/`partial`/`required`.
- REQ-OBJ-003: Presence semantics in objects & structs: `.optional()` allows absent key (omitted in `Map`, `null`/`Optional.empty()`/`Option.none()` in struct) and rejects `null`; `.nullable()` requires key and accepts `null`; `.nullish()` allows both; `.defaultValue`/`.prefault`/`.catchValue` apply only on absence (except `.catchValue` also on validation failure).
- REQ-OBJ-004: `Z.struct(Class<T> recordClass, ...)` uses `SerializedLambda` on direct method references (`User::email`), validates fail-fast at construction that the extracted method name is not a synthetic `lambda$...` and matches a `RecordComponent` of `T`, rejects primitive components bound to optional/nullable without default, and resolves the canonical constructor `MethodHandle` once at construction.
- REQ-OBJ-005: `Z.struct(Supplier<T> factory, ...)` binds POJO setters (`BiConsumer<T, F>`) with zero `SerializedLambda` and zero reflection, and supports `parseTo(input, dest)`. Zero `java.lang.reflect` calls occur during `parse`, `parseJson`, or `decode`.
- REQ-OBJ-006: `StructSchema<T>` exposes `.strict()`, `.strip()`, `.pick(...)`, `.omit(...)`, `.keyof()` (preserving `T`), and omits `.loose()`, `.catchall()`, `.extend()`, `.partial()`, `.required()`.
- REQ-OBJ-007: Retired (`ParseInto` replaced by `Z.struct` + `parseTo`; ID reserved).
- REQ-OBJ-008: `Z.record`, `Z.partialRecord`, `Z.looseRecord` with `EnumSchema` exhaustiveness in default mode, `INVALID_KEY` (`origin: "record"`), `UNRECOGNIZED_KEYS`, and silent skip of non-matching keys in `looseRecord`.
- REQ-OBJ-009: `ObjectNode` interface implemented by both `ObjectSchema` and `StructSchema<T>` for uniform exporter and `DiscriminatedUnion` consumption.
- REQ-OBJ-010: Comprehensive unit & integration tests covering object modes, shape ops, record `MethodHandle` binding, `SerializedLambda` fail-fast rejection of `u -> u.email()`, POJO setters, `Record` variants, and concurrent virtual-thread parses.

## Affected Components
- `ObjectNode.java`, `SerializableAccessor.java`, `schema/ObjectSchema.java`, `schema/StructSchema.java`, `schema/RecordSchema.java`, `schema/PresenceSchemas.java` (or individual wrapper classes)
- `Schema.java`, `Z.java`

## Open Questions
- None.
