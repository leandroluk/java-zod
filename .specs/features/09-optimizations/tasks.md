# Tasks: 09 — Allocation & Throughput Optimizations

### TASK-OPT-001: Zero-allocation inline path stack in ParseContext [x]
- **REQ**: REQ-OPT-001, REQ-OPT-004
- **Symbols**: ParseContext
- **What**: Replace eager `PathSegment` instantiation on `pushKey`/`pushIndex` with parallel inline arrays and lazy `PathSegment` materialization in `currentPath()`.
- **Where**: `src/main/java/com/github/leandroluk/zod/internal/ParseContext.java`
- **Depends on**: none
- **Gate**: `./mvnw test "-Dtest=ParseContextTest"`

### TASK-OPT-002: Streaming JSON object decoding in JsonDecoder and StructSchema [x]
- **REQ**: REQ-OPT-002, REQ-OPT-003, REQ-OPT-006
- **Symbols**: JsonDecoder, StructSchema
- **What**: Add streaming root JSON object key/value visitor in `JsonDecoder` (`decodeObjectStream`), construction-time field lookup & presence tracking in `StructSchema`, and `parseJsonTo`/`safeParseJsonTo` for zero-intermediate-map POJO reuse and fast record parsing.
- **Where**: `src/main/java/com/github/leandroluk/zod/json/JsonDecoder.java`, `src/main/java/com/github/leandroluk/zod/schema/StructSchema.java`
- **Depends on**: TASK-OPT-001
- **Gate**: `./mvnw test "-Dtest=OptimizationTest"`

### TASK-OPT-003: Virtual-thread pool isolation and micro-benchmark baseline [x]
- **REQ**: REQ-OPT-001, REQ-OPT-004, REQ-OPT-005, REQ-OPT-007
- **Symbols**: OptimizationTest, OptimizationBenchmarkIntegrationTest
- **What**: Verify 12-level spill, 10,000-task virtual-thread pool isolation, run micro-benchmarks, record baseline results in `spec.md`, and run full unit + integration gates.
- **Where**: `src/test/java/com/github/leandroluk/zod/OptimizationTest.java`, `src/test/java/com/github/leandroluk/zod/OptimizationBenchmarkIntegrationTest.java`, `.specs/features/09-optimizations/spec.md`
- **Depends on**: TASK-OPT-002
- **Gate**: `./mvnw test "-Dtest=*Test,!*IntegrationTest" && ./mvnw test "-Dtest=*IntegrationTest"`
