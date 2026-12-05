# Design: 05 — Unions, Intersections & Lazy Recursion

## Architecture Overview
Combinator nodes orchestrate child `Node` instances while isolating candidate failures (`Union` / `XOR`) via temporary issue checkpoints (`ParseContext.issueCount()` / `truncateIssues()`) or nested `ParseContextPool` acquisitions, ensuring failed branch issues do not leak into successful parses.

## Key Design Decisions
1. **Isolated Branch Evaluation**: `UnionSchema` evaluates candidates with a fresh pooled `ParseContext` (preserving `ParseOptions`), copying issues only on failure.
2. **Intersection Conflict Exception**: Unmergeable intersection results throw `ZodIntersectionException` (mirroring Go's `ErrUnmergeableIntersection` sentinel error) rather than wrapping as a `ZodIssue`.
3. **Thread-Safe Lazy Memoization**: `LazySchema<T>` uses double-checked locking with `volatile Schema<T>` so recursive self-referential schemas initialize exactly once across virtual threads.
