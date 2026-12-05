# Project State

## Current Work
- **Active Feature:** `06-modifiers-refinements-pipelines` (`M5-modifiers-pipelines`) — ready for Specify
- **Phase:** Milestone 4 complete
- **Target Toolchain:** Java 21 LTS (zero runtime dependencies, Maven Wrapper, JUnit 5, Lefthook)

## Recent Progress (Last 10)
- [2026-12-05] Milestone 4 (`04-objects-records`, `05-unions-intersections-lazy`) complete: presence/fallback wrappers, `ObjectSchema`, `StructSchema` (Java `record` via `SerializedLambda` fail-fast + `MethodHandle`, POJO via `Supplier` + setters + `parseTo`), `RecordSchema`, `UnionSchema` (`union`, `xor`, `discriminatedUnion`), `IntersectionSchema`, `LazySchema`. Gate: 42/42 unit + 6/6 integration pass. [REQ-OBJ-001..010] [REQ-COMB-001..008]
- [2026-12-05] Milestone 3 (`03-enums-collections`) complete: `EnumSchema<T>` (strings & Java enums), `ArraySchema<T>`, `TupleSchema`, `SetSchema<T>`, `MapSchema<K, V>`. Gate: 33/33 unit + 5/5 integration pass. [REQ-COLL-001..006]
- [2026-12-05] Milestone 2 (`02-primitives-formats-coercion`) complete: primitives, `StringSchema` checks/transforms/`normalize`, 20+ formats, `Z.iso()`, `NumberSchema<T>`, `BigIntSchema`, `BigDecimalSchema`, `Z.coerce()`. Gate: 28/28 unit + 4/4 integration pass. [REQ-PRIM-001..009]
- [2026-12-05] Milestone 1 (`01-core-error-i18n`) complete: `Node` engine, `ParseContextPool`, `Schema<T>`, `ParseResult<T>`, `JsonDecoder`, `Option`/`Nullable`, `ZodIssue`/`ZodException` + formatters, `en`/`pt-BR`/`es` i18n, `Meta`/`MetaBuilder`, `ParseOptions`, `ZodConfig`. Gate: 18/18 unit + 3/3 integration pass. [REQ-CORE-001..017]

## Recent Decisions (Last 15)
- [2026-12-05] Adopted `Z.struct(Record.class, s -> s.field(Record::field, schema))` (`SerializedLambda` fail-fast validated against `RecordComponent` + canonical `MethodHandle`) for Java `record`s and `Z.struct(Pojo::new, s -> s.field("name", schema, Pojo::setName))` for mutable POJOs.
- [2026-12-05] Adopted bounded `ConcurrentLinkedDeque` for `ParseContextPool` so pooling works cleanly across Java 21 virtual threads without `ThreadLocal` leaks.
- [2026-12-05] Adopted `com.github.leandroluk.zod` root public API + `.internal`, `.i18n`, `.json`, `.schema`, `.exporter` subpackages.
- [2026-12-05] Adopted `com.github.leandroluk:java-zod` with JDK 21 standard library only (no runtime third-party dependencies).
- [2026-12-05] Standardized `Z.object` (dynamic map) + `Z.struct(Class<T>, ...)` (`MethodHandle` bound at schema construction for zero runtime reflection), mirroring `golang-zod`.
- [2026-12-05] Enforced unit + integration test hooks via `lefthook.yml` (`unit-tests` and `integration-tests` without containers).

## Todos
- [x] Specify, design, and implement `01-core-error-i18n` (`M1-foundation`)
- [x] Specify, design, and implement `02-primitives-formats-coercion` (`M2-primitives`)
- [x] Specify, design, and implement `03-enums-collections` (`M3-enums-collections`)
- [x] Specify, design, and implement `04-objects-records` and `05-unions-intersections-lazy` (`M4-objects-combinators`)
- [ ] Specify, design, and implement `06-modifiers-refinements-pipelines` (`M5-modifiers-pipelines`)
- [ ] Implement `07-json-schema-openapi` through `09-optimizations` and `docs/`
