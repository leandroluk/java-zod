# Design: 08 — GraphQL SDL Generator

## Architecture Overview
`GraphQLExporter` traverses `ObjectNode`, `EnumSchema`, `UnionSchema`, `ArraySchema`, `LazySchema`, and primitive nodes using an `IdentityHashMap` to memoize visited object/enum/union definitions and prevent recursive infinite loops.
