# Spec: 05 — Unions, Intersections & Lazy Recursion

## Summary
Implements Milestone 4b (`05-unions-intersections-lazy`):
1. `Z.union(options...)` (`UnionSchema`): first successful option wins; failure emits `INVALID_UNION` carrying per-option issue lists.
2. `Z.discriminatedUnion(discriminator, options...)` (`UnionSchema`): O(1) dispatch by discriminator literal/enum key.
3. `Z.xor(options...)` (`UnionSchema`): exclusive union requiring exactly one option to match.
4. `Z.intersection(left, right)` (`IntersectionSchema`): parses both sides and recursively merges maps/lists/equal scalars; unmergeable conflicts throw `ZodIntersectionException`.
5. `Z.lazy(supplier)` (`LazySchema<T>`): thread-safe memoized recursive schema.

## Requirements
- REQ-COMB-001: `Z.union` aggregating per-option `ZodIssue` lists into `ZodIssue.errors()`.
- REQ-COMB-002: `Z.discriminatedUnion` building a dispatch map at construction, failing fast if an option lacks the discriminator or values collide, and reporting missing/unmatched discriminators at `PathSegment.property(discriminator)` with `note: "No matching discriminator"`, `discriminator`, and `options`.
- REQ-COMB-003: `Z.xor` reporting `INVALID_UNION` (`errors` populated, `inclusive: true`) on zero matches and `INVALID_UNION` (`inclusive: false`, `matches` indices, `"Invalid input: more than one option matched"`) on >1 matches.
- REQ-COMB-004: `Z.intersection` merging maps recursively, equal scalars, and equal-length lists; unmergeable conflicts throw `ZodIntersectionException` containing the conflict path (not `ZodException`).
- REQ-COMB-005: `Z.lazy` with thread-safe memoization (`resolve()` returns stable `Schema<T>` instance).
- REQ-COMB-006: First-class `NodeKind` values (`UNION`, `DISCRIMINATED_UNION`, `INTERSECTION`, `LAZY`) for exporter cycle detection.
- REQ-COMB-007: Test recursive 3-level `Category` tree (`{name, children: List<Category>}`).
- REQ-COMB-008: All combinator schemas support `.meta(...)`, `.error(...)`, `.errorFn(...)`, and `Schema<T>` modifiers.

## Affected Components
- `ZodIntersectionException.java`, `schema/UnionSchema.java`, `schema/IntersectionSchema.java`, `schema/LazySchema.java`, `Z.java`

## Open Questions
- None.
