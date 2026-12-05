# Tasks: 06 — Modifiers, Refinements, Pipelines & Codecs

### [x] TASK-PIPE-001: Refinements (Check, Refine, SuperRefine, RefineCtx)
- **REQ**: REQ-PIPE-003, REQ-PIPE-007
- **Symbols**: RefinedSchema, RefineOption, RefineContext
- **What**: Implement `RefineOption`, `RefineContext`, `RefinedSchema<T>`, and wire `.check()`, `.refine()`, `.superRefine()`, `.refineCtx()` on `Schema<T>`.
- **Where**: `RefineOption.java`, `RefineContext.java`, `schema/RefinedSchema.java`, `Schema.java`
- **Depends on**: none
- **Gate**: `./mvnw test "-Dtest=RefinementsPipelinesTest"`

### [x] TASK-PIPE-002: Transforms, Pipes, Preprocess, and JsonWriter
- **REQ**: REQ-PIPE-004, REQ-PIPE-008
- **Symbols**: TransformSchema, PipeSchema, PreprocessSchema, JsonWriter
- **What**: Implement `TransformSchema`, `PipeSchema`, `PreprocessSchema`, `JsonWriter` (compact + sorted deterministic output), and wire `.transform()`, `.pipe()`, `Z.preprocess()`.
- **Where**: `json/JsonWriter.java`, `schema/TransformSchema.java`, `PipeSchema.java`, `PreprocessSchema.java`, `Schema.java`, `Z.java`
- **Depends on**: none
- **Gate**: `./mvnw test "-Dtest=RefinementsPipelinesTest"`

### [x] TASK-PIPE-003: Codecs, StringBool, Recipes, and Extras
- **REQ**: REQ-PIPE-005, REQ-PIPE-006, REQ-PIPE-008, REQ-PIPE-009
- **Symbols**: CodecSchema, ZodEncodeException, StringBoolOptions, CodecRecipes, ExtraSchemas
- **What**: Implement `CodecSchema<A, B>`, `ZodEncodeException`, `Z.stringBool()`, `Z.codecs()`, `Z.invertCodec()`, `Z.custom()`, `Z.nan()`, `Z.json()`, `Z.success()`, `Z.templateLiteral()`, `NumberSchema.step()/safe()/finite()`, and M5 unit + integration tests.
- **Where**: `ZodEncodeException.java`, `StringBoolOptions.java`, `schema/CodecSchema.java`, `CodecRecipes.java`, `ExtraSchemas.java`, `NumberSchema.java`, `Z.java`, `src/test/java/com/github/leandroluk/zod/RefinementsPipelinesTest.java`, `CodecTest.java`, `PipelinesIntegrationTest.java`
- **Depends on**: TASK-PIPE-001, TASK-PIPE-002
- **Gate**: `./mvnw test "-Dtest=*Test,!*IntegrationTest" && ./mvnw test "-Dtest=*IntegrationTest"`
