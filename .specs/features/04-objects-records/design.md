# Design: 04 — Objects (`Z.object`, `Z.struct`) & Records

## Architecture Overview
`ObjectNode` provides a common structural abstraction over `ObjectSchema` and `StructSchema<T>`. Presence wrappers implement an internal `AbsentHandler` interface so container nodes handle absent keys consistently without special-casing every wrapper type.

## Key Design Decisions
1. **Record Struct Binding (`SerializedLambda` + `MethodHandle`)**: At `Z.struct(Record.class, ...)` construction, `SerializableAccessor.extractMethodName()` invokes `writeReplace()` on the serializable lambda, rejects `lambda$...` names immediately, matches the `RecordComponent` by name, binds `MethodHandles.Lookup.findConstructor(...)`, and pre-computes argument slot indices. At parse time, validated values fill an `Object[]` and invoke the `MethodHandle` directly with zero reflection.
2. **POJO Struct Binding (`Supplier<T>` + `BiConsumer<T, F>`)**: At `Z.struct(Pojo::new, ...)`, each field binds an explicit JSON key, schema, and typed setter lambda, avoiding both reflection and `SerializedLambda`.
3. **Optional/Nullable Field Adaptation**: `RecordStructBuilder` supports `field(User::email, schema)`, `fieldOptional(User::bio, schema)` (for `Optional<F>`), `fieldOption(User::bio, schema)` (for `Option<F>`), and `fieldNullable(User::deletedAt, schema)` (for `Nullable<F>`), plus custom JSON key overloads.
