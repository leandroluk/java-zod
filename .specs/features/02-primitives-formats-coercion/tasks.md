# Tasks: 02 — Primitives, Top-Level String Formats, Numbers & Coercion

### [x] TASK-PRIM-001: CheckOption and primitive schemas (Boolean, Null, Any, Unknown, Never, Date, Bytes, Literal)
- **REQ**: REQ-PRIM-001, REQ-PRIM-009
- **Symbols**: CheckOption, BooleanSchema, NullSchema, AnyPrimitiveSchema, NeverSchema, DateSchema, BytesSchema, LiteralSchema
- **What**: Implement `CheckOption` (`Z.message`, `Z.messageFn`, `Z.abort`) and all non-string/non-numeric primitive schemas with `.meta()`, `.error()`, `.errorFn()`.
- **Where**: `src/main/java/com/github/leandroluk/zod/CheckOption.java`, `src/main/java/com/github/leandroluk/zod/schema/*.java`, `src/test/java/com/github/leandroluk/zod/PrimitivesTest.java`
- **Depends on**: none
- **Done when**: Unit tests for all primitive schemas pass.
- **Gate**: `./mvnw test "-Dtest=PrimitivesTest"`

### [x] TASK-PRIM-002: StringSchema checks, transforms, and normalize
- **REQ**: REQ-PRIM-002, REQ-PRIM-009
- **Symbols**: StringSchema
- **What**: Implement `StringSchema` with checks (`min`, `max`, `length`, `nonEmpty`, `regex`, `includes`, `startsWith`, `endsWith`, `lowercase`, `uppercase`, custom format checks) and transforms (`trim`, `toLowerCase`, `toUpperCase`, `slugify`, `normalize`).
- **Where**: `src/main/java/com/github/leandroluk/zod/schema/StringSchema.java`, `src/test/java/com/github/leandroluk/zod/StringSchemaTest.java`
- **Depends on**: TASK-PRIM-001
- **Done when**: Unit tests for string checks, transforms, check options, and immutability pass.
- **Gate**: `./mvnw test "-Dtest=StringSchemaTest"`

### [x] TASK-PRIM-003: Top-level string formats and ISO namespace
- **REQ**: REQ-PRIM-003, REQ-PRIM-004, REQ-PRIM-005, REQ-PRIM-006
- **Symbols**: StringFormats, IsoNamespace, IsoDateTimeOptions, HashAlgorithm, HashEncoding
- **What**: Implement identifier, web/network, encoding/token, hash, custom format, and `Z.iso()` (`date`, `time`, `dateTime`, `duration`) validators.
- **Where**: `src/main/java/com/github/leandroluk/zod/schema/StringFormats.java`, `IsoNamespace.java`, `src/test/java/com/github/leandroluk/zod/StringFormatsTest.java`
- **Depends on**: TASK-PRIM-002
- **Done when**: Unit tests pass for all formats and ISO variants.
- **Gate**: `./mvnw test "-Dtest=StringFormatsTest"`

### [x] TASK-PRIM-004: Numeric schemas (NumberSchema, BigIntSchema, BigDecimalSchema)
- **REQ**: REQ-PRIM-007, REQ-PRIM-009
- **Symbols**: NumberSchema, BigIntSchema, BigDecimalSchema
- **What**: Implement `NumberSchema<T>` (`number`, `float64`, `float32`, `int8`, `int16`, `int32`, `int64`), `BigIntSchema`, `BigDecimalSchema`, numeric checks (`gt`, `gte`/`min`, `lt`, `lte`/`max`, `positive`, `nonNegative`, `negative`, `nonPositive`, `multipleOf`), and precision/range enforcement.
- **Where**: `src/main/java/com/github/leandroluk/zod/schema/NumberSchema.java`, `BigIntSchema.java`, `BigDecimalSchema.java`, `src/test/java/com/github/leandroluk/zod/NumberSchemaTest.java`
- **Depends on**: TASK-PRIM-001
- **Done when**: Unit tests pass for all numeric types, `JsonNumber` 64-bit precision, overflow/underflow, and checks.
- **Gate**: `./mvnw test "-Dtest=NumberSchemaTest"`

### [x] TASK-PRIM-005: Coercion namespace and Z facade integration
- **REQ**: REQ-PRIM-008
- **Symbols**: CoerceNamespace, Z
- **What**: Implement `CoerceNamespace` (`string`, `bool`, `number`, `float64`, `float32`, `int32`, `int64`, `bigInt`, `date`), wire all M2 constructors into `Z`, and write cross-layer M2 integration tests.
- **Where**: `src/main/java/com/github/leandroluk/zod/schema/CoerceNamespace.java`, `Z.java`, `src/test/java/com/github/leandroluk/zod/CoerceTest.java`, `src/test/java/com/github/leandroluk/zod/PrimitivesIntegrationTest.java`
- **Depends on**: TASK-PRIM-002, TASK-PRIM-003, TASK-PRIM-004
- **Done when**: All unit and integration tests pass cleanly.
- **Gate**: `./mvnw test "-Dtest=*Test,!*IntegrationTest" && ./mvnw test "-Dtest=*IntegrationTest"`
