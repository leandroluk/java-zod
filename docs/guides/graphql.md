# GraphQL SDL Generator

`java-zod` includes an exporter that compiles schemas into standard GraphQL Schema Definition Language (SDL) strings.

## Exporting GraphQL SDL (`Z.toGraphQLSDL`)

```java
Schema<?> role = Z.enumeration("ADMIN", "MEMBER", "GUEST").meta(m -> m.id("Role"));

Schema<?> user = Z.object(b -> b
        .field("id", Z.uuid())
        .field("name", Z.string())
        .field("email", Z.email())
        .field("role", role)
        .field("bio", Z.string().optional())
        .field("skills", Z.array(Z.string()))
        .field("createdAt", Z.date())
        .field("balance", Z.int64())
        .field("avatar", Z.bytes().optional())
).meta(m -> m.id("User"));

String sdl = Z.toGraphQLSDL(user);

System.out.println(sdl);
```

### Output:

```graphql
scalar BigInt

scalar Bytes

scalar DateTime

enum Role {
  ADMIN
  MEMBER
  GUEST
}

type User {
  id: String!
  name: String!
  email: String!
  role: Role!
  bio: String
  skills: [String!]!
  createdAt: DateTime!
  balance: BigInt!
  avatar: Bytes
}
```

Blocks are sorted deterministically: scalars first, then enums, unions and finally object types, each group alphabetically.

---

## Key Rules & Invariants

### 1. Inverted Nullability

GraphQL fields are nullable by default. `java-zod` mirrors Zod v4's inverted nullability:
- Required fields emit the non-null modifier `!`.
- `.optional()`, `.nullable()`, `.nullish()` and defaulted (`.defaultValue(...)`) fields emit standard nullable types without `!`.
- Array elements are non-null by default: `[String!]!`.

### 2. Naming, Unions and Unsupported Constructs

- Type names come from `Meta.id`; otherwise the parent type name plus the field name (`address` inside `Profile` becomes `ProfileAddress`). Names are sanitised to valid GraphQL identifiers, and distinct types that collide get a numeric suffix (`ProfileAddress2`). The field name is appended as written, so snake_case keys keep their underscore (`home_town` becomes `ProfileHome_town`); give such types an explicit id.
- `Z.union`, `Z.xor` and `Z.discriminatedUnion` of objects or structs emit `union Name = A | B`:

```java
Schema<?> feed = Z.object(b -> b
        .field("event", Z.discriminatedUnion("type",
                Z.object(c -> c.field("type", Z.literal("created")).field("id", Z.uuid())).meta(m -> m.id("Created")),
                Z.object(c -> c.field("type", Z.literal("deleted")).field("reason", Z.string())).meta(m -> m.id("Deleted"))
        ).meta(m -> m.id("Event")))
).meta(m -> m.id("Feed"));

String unionSdl = Z.toGraphQLSDL(feed);
```

```graphql
union Event = Created | Deleted

type Created {
  type: String!
  id: String!
}

type Deleted {
  type: String!
  reason: String!
}

type Feed {
  event: Event!
}
```

- Constructs GraphQL cannot represent (tuples, records, intersections and every other kind without a GraphQL counterpart, such as `Z.never()`, or unions with non-object members) throw `ZodExportException` with a descriptive message, for example `Unsupported schema kind for GraphQL SDL: TUPLE`.
- Strings map to `String`, or to `ID` when the string schema carries `meta(m -> m.id("ID"))`. `Z.integer()` and the smaller integer kinds map to `Int`, floating-point numbers to `Float`, `Z.bool()` to `Boolean`, and string enums (`Z.enumeration`) to `enum` types with upper-cased, sanitised values.

### 3. Input Types (`GraphQLOptions.input()`)

To generate GraphQL `input` definitions rather than `type`:

```java
String inputSdl = Z.toGraphQLSDL(user, GraphQLOptions.input());
```

Emits:

```graphql
input User {
  id: String!
  name: String!
  ...
}
```

Unions cannot be used as input types, so `GraphQLOptions.input()` on a schema containing one throws `ZodExportException` (`GraphQL input types do not support unions`).

### 4. Custom Scalars

Primitives like `Z.date()`, `Z.bigInt()` / `Z.int64()` and `Z.bytes()` automatically declare their respective GraphQL custom scalar definitions (`scalar DateTime`, `scalar BigInt`, `scalar Bytes`).

### 5. Recursion

Recursive `Z.lazy` objects resolve by identity into a self-reference instead of looping:

```java
class Ref { Schema<Map<String, Object>> node; }
Ref ref = new Ref();
ref.node = Z.object(b -> b
        .field("name", Z.string())
        .field("children", Z.array(Z.lazy(() -> ref.node)).optional())
).meta(m -> m.id("Category"));

String tree = Z.toGraphQLSDL(ref.node);
```

```graphql
type Category {
  name: String!
  children: [Category!]
}
```

> [!NOTE]
> Java notes: record schemas built with `Z.struct` export just like objects, and the wire name chosen with `.key("user_id")` is the GraphQL field name. Because `Z.uuid()` and `Z.email()` are string schemas they map to `String`; only an explicit `id("ID")` produces `ID`.
