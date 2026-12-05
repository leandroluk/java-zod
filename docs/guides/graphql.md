# GraphQL SDL

Generate deterministic **GraphQL Schema Definition Language** (`type`, `input`, `enum`, `union`, and custom `scalar` definitions) directly from your schemas using `Z.toGraphQLSDL`.

---

## Usage

```java
Schema<?> role = Z.enumeration("ADMIN", "MEMBER").meta(m -> m.id("Role"));

Schema<?> user = Z.object(b -> b
        .field("id", Z.string().meta(m -> m.id("ID")))
        .field("role", role)
        .field("createdAt", Z.date())
        .field("tags", Z.array(Z.string()))
        .field("bio", Z.string().optional())
).meta(m -> m.id("User"));

String sdl = Z.toGraphQLSDL(user);
```

Generated output (sorted deterministically):

```graphql
scalar DateTime

enum Role {
  ADMIN
  MEMBER
}

type User {
  id: ID!
  role: Role!
  createdAt: DateTime!
  tags: [String!]!
  bio: String
}
```

---

## Input Types & Rules

Pass `GraphQLOptions.input()` to emit `input` definitions for GraphQL mutations:

```java
String inputSdl = Z.toGraphQLSDL(createUserSchema, GraphQLOptions.input());
```

Key conventions:
- **Inverted Nullability**: Required fields emit `T!`; `.optional()`, `.nullable()`, `.nullish()`, and defaulted fields emit `T`.
- **Naming**: Uses `Meta.id()`, falling back to PascalCase (`ParentField`) with numeric deduplication suffixes (`2`, `3`) on collisions.
- **Custom Scalars**: Emits `scalar DateTime` (`Z.date()`), `scalar BigInt` (`Z.bigInt()` / `Z.int64()`), and `scalar Bytes` (`Z.bytes()`).
- **Cycles & Unsupported Shapes**: Recursive `Z.lazy` objects resolve cleanly by identity; GraphQL-incompatible constructs (`Z.tuple`, `Z.intersection`, or `union` in `input` mode / non-object unions) throw `ZodExportException`.
