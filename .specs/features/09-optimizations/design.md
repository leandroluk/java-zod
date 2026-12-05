# Design: 09 — Allocation & Throughput Optimizations

## Architecture Overview
1. **Zero-Allocation Inline Path Stack (`ParseContext`):**
   - Replace `PathSegment[] pathInline` with `String[] inlineKeys = new String[8]`, `int[] inlineIndices = new int[8]`, and `boolean[] inlineIsIndex = new boolean[8]`.
   - `pushKey(String)` / `pushIndex(int)` write into index `pathLen` without constructing `PathSegment` objects when `pathLen < 8`.
   - `currentPath()` constructs `PathSegment` records only when an issue is emitted or `currentPath()` is explicitly inspected.
   - `reset()` clears only `inlineKeys[0..min(pathLen, 8))` so reference clearing stays O(depth).
2. **Streaming Root JSON Object Parsing (`JsonDecoder` -> `StructSchema<T>`):**
   - Add `JsonDecoder.decodeObjectStream(String, BooleanSupplier, ObjectStreamVisitor)` (and `byte[]` overload) + a value-decoder handle allowing the visitor to read or skip each property value directly from the underlying `CharSource`.
   - When the root token is not `{`, the visitor receives `onNonObject(decodedValue)` (or triggers `INVALID_TYPE`) cleanly with existing syntax/depth checks preserved.
   - `StructSchema.StructBackend<T>` builds a `Map<String, Integer>` mapping `jsonKey -> bindingIndex` once at schema construction, plus `parseJsonInto(...)` driving `JsonDecoder.decodeObjectStream(...)` and tracking seen bindings in a `boolean[]` (or `long` mask for `<= 64` fields) with zero `LinkedHashSet` allocation.
   - Absent fields and unknown-key policies (`STRICT` vs `STRIP`) execute identically to map parsing; `STRUCT.parseJsonTo(json, dest)` / `safeParseJsonTo` reuses mutable POJOs cleanly.
3. **Verification & Baseline Capture:**
   - `OptimizationTest`: validates 12-level path spill (`REQ-OPT-001`), zero-leak 10,000-task virtual-thread pool stress (`REQ-OPT-004`), `JsonNumber` 64-bit precision preservation (`REQ-OPT-003`), and streaming `StructSchema` parity (`strict`, `strip`, `optional`, `default`, absent handling, nested objects, arrays, error paths) (`REQ-OPT-002`, `REQ-OPT-006`).
   - `OptimizationBenchmarkIntegrationTest`: warmup + measured throughput & GC allocation delta across the standard suite, recording real results into `spec.md`.
