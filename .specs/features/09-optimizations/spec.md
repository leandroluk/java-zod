# Spec: 09 — Allocation & Throughput Optimizations

## Summary
Specifies Milestone 7 optimizations for `java-zod` on Java 21 LTS:
1. Zero-allocation inline path stack in `ParseContext` using parallel arrays (deferring `PathSegment` allocation until issue emission).
2. Direct single-pass JSON token streaming in `JsonDecoder` + `StructSchema<T>` (`parseJson`, `safeParseJson`, `parseJsonTo`, `safeParseJsonTo`), avoiding intermediate top-level `LinkedHashMap` allocations.
3. Construction-time field index maps & bitmask/`boolean[]` presence tracking in `StructSchema<T>` (eliminating per-parse `LinkedHashSet`).
4. Precision-preserving `JsonNumber` decoding outside `2^53 - 1`.
5. Virtual-thread `ParseContextPool` isolation stress test (10,000 mixed parses) & reproducible micro-benchmark baseline.

## Requirements
- REQ-OPT-001: `ParseContext` path stack uses `[8]` parallel inline storage (`inlineKeys`, `inlineIndices`, `inlineIsIndex`) plus overflow spill `List<PathSegment>`, allocating zero `PathSegment` instances during valid shallow parses. Verified at 12 nesting levels.
- REQ-OPT-002: `StructSchema<T>` `parseJson`/`safeParseJson` and `parseJsonTo`/`safeParseJsonTo` stream root JSON object keys directly into field bindings via `JsonDecoder.decodeObjectStream(...)` without allocating an intermediate root `LinkedHashMap`.
- REQ-OPT-003: `JsonDecoder` preserves exact large integers (`|n| > 2^53 - 1`) via `JsonNumber` so `Z.int64()` / `Z.bigInt()` / `Z.bigDecimal()` never lose precision.
- REQ-OPT-004: `ParseContextPool` leaks zero issues, paths, or options across 10,000 concurrent valid/invalid virtual-thread parses.
- REQ-OPT-005: Micro-benchmark suite (`OptimizationBenchmarkIntegrationTest`) exercises string, email, 6-field `Z.object`, 6-field `Z.struct` (`Record` & POJO `parseTo` / `parseJsonTo`), and invalid error paths, recording measured baseline results in this spec.
- REQ-OPT-006: `StructSchema<T>` field tracking uses immutable construction-time index lookup and stack/array presence tracking without allocating per-parse `LinkedHashSet`s.
- REQ-OPT-007: All optimizations keep 100% of existing unit and integration tests green.

## Affected Components
- `internal/ParseContext.java`
- `json/JsonDecoder.java`
- `schema/StructSchema.java`
- `src/test/java/com/github/leandroluk/zod/OptimizationTest.java`
- `src/test/java/com/github/leandroluk/zod/OptimizationBenchmarkIntegrationTest.java`

## Status / Measured Baseline
Measured via `OptimizationBenchmarkIntegrationTest` (Java 21 LTS, warmup = 3,000, iterations = 20,000, `com.sun.management.ThreadMXBean.getCurrentThreadAllocatedBytes`):
- `PrimitiveString.parse`: `496.0 ns/op` (`2,016,068 ops/s`, `104.1 B/op`)
- `Email.parse`: `1,214.0 ns/op` (`823,754 ops/s`, `560.0 B/op`)
- `Object6Fields.parse(Map)`: `2,447.1 ns/op` (`408,650 ops/s`, `1,790.0 B/op`)
- `Object6Fields.parseJson(bytes)`: `5,690.0 ns/op` (`175,746 ops/s`, `2,914.3 B/op`)
- `StructRecord6.parseJson(bytes)`: `2,596.1 ns/op` (`385,187 ops/s`, `1,770.1 B/op`) — streaming JSON bypasses intermediate `LinkedHashMap` (>2x faster than `Object6Fields.parseJson`)
- `StructPojo6.parseJson(bytes)`: `3,862.7 ns/op` (`258,885 ops/s`, `1,672.1 B/op`)
- `StructPojo6.parseJsonTo(reused)`: `2,843.2 ns/op` (`351,716 ops/s`, `1,640.0 B/op`)
- `InvalidObject6.safeParse`: `11,272.8 ns/op` (`88,709 ops/s`, `12,043.4 B/op`)
