# Tasks: 03 — Enums & Collections

### [x] TASK-COLL-001: EnumSchema for string literals and Java enums
- **REQ**: REQ-COLL-001, REQ-COLL-006
- **Symbols**: EnumSchema
- **What**: Implement `EnumSchema<T>` supporting string values and `Class<E extends Enum<E>>`, `values()`, `extract()`, `exclude()`, `.meta()`, `.error()`.
- **Where**: `src/main/java/com/github/leandroluk/zod/schema/EnumSchema.java`
- **Depends on**: none
- **Gate**: `./mvnw test "-Dtest=EnumCollectionTest"`

### [x] TASK-COLL-002: ArraySchema, TupleSchema, SetSchema, and MapSchema
- **REQ**: REQ-COLL-002, REQ-COLL-003, REQ-COLL-004, REQ-COLL-005, REQ-COLL-006
- **Symbols**: ArraySchema, TupleSchema, SetSchema, MapSchema, Schema, Z
- **What**: Implement `ArraySchema<T>`, `TupleSchema`, `SetSchema<T>`, `MapSchema<K, V>`, add `Schema.array()`, wire `Z` constructors, and verify with unit & integration tests.
- **Where**: `src/main/java/com/github/leandroluk/zod/schema/*.java`, `Schema.java`, `Z.java`, `src/test/java/com/github/leandroluk/zod/EnumCollectionTest.java`, `CollectionsIntegrationTest.java`
- **Depends on**: TASK-COLL-001
- **Gate**: `./mvnw test "-Dtest=*Test,!*IntegrationTest" && ./mvnw test "-Dtest=*IntegrationTest"`
