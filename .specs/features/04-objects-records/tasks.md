# Tasks: 04 — Objects (`Z.object`, `Z.struct`) & Records

### [x] TASK-OBJ-001: Presence and fallback wrapper schemas
- **REQ**: REQ-OBJ-003
- **Symbols**: OptionalSchema, NullableSchema, NullishSchema, DefaultSchema, PrefaultSchema, CatchSchema, ReadonlySchema
- **What**: Implement the 7 presence/fallback wrappers (`AbsentHandler`), wire `.optional()`, `.nullable()`, `.nullish()`, `.defaultValue()`, `.defaultFn()`, `.prefault()`, `.prefaultFn()`, `.catchValue()`, `.catchFn()`, `.readonly()` on `Schema<T>`.
- **Where**: `src/main/java/com/github/leandroluk/zod/internal/AbsentHandler.java`, `src/main/java/com/github/leandroluk/zod/schema/PresenceWrappers.java`, `Schema.java`
- **Depends on**: none
- **Gate**: `./mvnw test "-Dtest=ObjectSchemaTest"`

### [x] TASK-OBJ-002: ObjectNode, ObjectSchema, and unknown-key modes/shape ops
- **REQ**: REQ-OBJ-001, REQ-OBJ-002, REQ-OBJ-009
- **Symbols**: ObjectNode, ObjectSchema, UnknownKeysMode
- **What**: Implement `ObjectNode`, `ObjectSchema` (`strip`/`strict`/`loose`/`catchall`, `extend`, `pick`, `omit`, `partial`, `required`, `keyof`), and `Z.object`/`Z.strictObject`/`Z.looseObject`.
- **Where**: `src/main/java/com/github/leandroluk/zod/ObjectNode.java`, `src/main/java/com/github/leandroluk/zod/schema/ObjectSchema.java`
- **Depends on**: TASK-OBJ-001
- **Gate**: `./mvnw test "-Dtest=ObjectSchemaTest"`

### [x] TASK-OBJ-003: StructSchema for Java records and mutable POJOs
- **REQ**: REQ-OBJ-004, REQ-OBJ-005, REQ-OBJ-006, REQ-OBJ-009
- **Symbols**: StructSchema, SerializableAccessor
- **What**: Implement `StructSchema<T>` supporting both `record`s (`SerializedLambda` fail-fast validation + `MethodHandle` canonical constructor) and mutable POJOs (`Supplier<T>` + `BiConsumer<T, F>` + `parseTo`), plus `.strict()`, `.strip()`, `.pick()`, `.omit()`, `.keyof()`.
- **Where**: `src/main/java/com/github/leandroluk/zod/SerializableAccessor.java`, `src/main/java/com/github/leandroluk/zod/schema/StructSchema.java`
- **Depends on**: TASK-OBJ-001, TASK-OBJ-002
- **Gate**: `./mvnw test "-Dtest=StructSchemaTest"`

### [x] TASK-OBJ-004: RecordSchema and Milestone 4a tests
- **REQ**: REQ-OBJ-008, REQ-OBJ-010
- **Symbols**: RecordSchema, Z
- **What**: Implement `RecordSchema<K, V>` (`record`, `partialRecord`, `looseRecord`), wire `Z` object/struct/record methods, and write unit + integration tests.
- **Where**: `src/main/java/com/github/leandroluk/zod/schema/RecordSchema.java`, `Z.java`, `src/test/java/com/github/leandroluk/zod/ObjectSchemaTest.java`, `StructSchemaTest.java`, `RecordSchemaTest.java`
- **Depends on**: TASK-OBJ-002, TASK-OBJ-003
- **Gate**: `./mvnw test "-Dtest=ObjectSchemaTest,StructSchemaTest,RecordSchemaTest"`
