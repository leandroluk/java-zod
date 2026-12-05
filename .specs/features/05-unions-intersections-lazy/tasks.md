# Tasks: 05 — Unions, Intersections & Lazy Recursion

### [x] TASK-COMB-001: Union, DiscriminatedUnion, and XOR
- **REQ**: REQ-COMB-001, REQ-COMB-002, REQ-COMB-003, REQ-COMB-006, REQ-COMB-008
- **Symbols**: UnionSchema
- **What**: Implement `UnionSchema` supporting first-match `union`, O(1) `discriminatedUnion`, and exclusive `xor`.
- **Where**: `src/main/java/com/github/leandroluk/zod/schema/UnionSchema.java`
- **Depends on**: TASK-OBJ-002
- **Gate**: `./mvnw test "-Dtest=CombinatorsTest"`

### [x] TASK-COMB-002: Intersection, Lazy, and Milestone 4 integration verification
- **REQ**: REQ-COMB-004, REQ-COMB-005, REQ-COMB-006, REQ-COMB-007, REQ-COMB-008
- **Symbols**: IntersectionSchema, ZodIntersectionException, LazySchema, Z
- **What**: Implement `IntersectionSchema` (`ZodIntersectionException`), `LazySchema<T>`, wire `Z.union`/`Z.xor`/`Z.discriminatedUnion`/`Z.intersection`/`Z.lazy`, and verify recursive schemas and cross-layer integration.
- **Where**: `src/main/java/com/github/leandroluk/zod/ZodIntersectionException.java`, `schema/IntersectionSchema.java`, `schema/LazySchema.java`, `Z.java`, `src/test/java/com/github/leandroluk/zod/CombinatorsTest.java`, `ObjectsCombinatorsIntegrationTest.java`
- **Depends on**: TASK-COMB-001
- **Gate**: `./mvnw test "-Dtest=*Test,!*IntegrationTest" && ./mvnw test "-Dtest=*IntegrationTest"`
