# Spec: 08 — GraphQL SDL Generator

## Summary
Implements Milestone 6b (`08-graphql-builder`): `Z.toGraphQLSDL(schema, options...)` generating deterministic GraphQL `type`, `input`, `enum`, `union`, and custom `scalar` (`DateTime`, `BigInt`, `Bytes`) declarations with inverted nullability (`!` on required fields and list elements).

## Requirements
- REQ-GQL-001: Generate `type` / `input` (via `GraphQLOptions.input()`), `enum`, `union`, and custom `scalar` definitions in deterministic sorted order.
- REQ-GQL-002: Nullability inversion: required fields emit `T!`, optional/nullable/nullish fields emit `T`; lists emit `[T!]!` by default.
- REQ-GQL-003: Type naming uses `Meta.id()` with PascalCase fallback (`ParentField`) and numeric collision suffixes (`Name2`).
- REQ-GQL-004: Recursive `Z.lazy` types resolve via visited node identity without infinite recursion.
- REQ-GQL-005: Constructs with no GraphQL equivalent (tuples, intersections, unions in `input` mode or containing non-objects) throw `ZodExportException`.

## Affected Components
- `GraphQLOptions.java`, `exporter/GraphQLExporter.java`, `Z.java`

## Open Questions
- None.
