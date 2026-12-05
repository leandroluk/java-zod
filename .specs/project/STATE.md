# Project State

## Current Work
- **Active Feature:** None — all roadmap milestones (`01..09`) and `docs/` complete
- **Phase:** Project Complete (M1–M7 + Docsify documentation)
- **Target Toolchain:** Java 21 LTS (zero runtime dependencies, Maven Wrapper, JUnit 5, Lefthook)

## Recent Progress (Last 10)
- [2026-12-05] Documentation complete: Docsify site (`docs/index.html`, `_sidebar.md`, `README.md`, 8 guides, 2 examples, SVG logo/social banner) + root `README.md`.
- [2026-12-05] Milestone 7 (`09-optimizations`) complete: parallel inline path stack in `ParseContext` (0 `PathSegment` heap allocs on valid paths), streaming `JsonDecoder.decodeObjectStream` + fast ASCII substring scan, direct JSON streaming in `StructSchema` (`parseJson`/`parseJsonTo`), construction-time `keyIndex`, 10,000-task virtual-thread pool stress & benchmark baseline recorded. Gate: 60/60 unit + 9/9 integration pass. [REQ-OPT-001..007]
- [2026-12-05] Milestone 6 (`07-json-schema-openapi`, `08-graphql-builder`) complete: `JsonSchemaExporter` (5 targets, cycles, reuse, unrepresentables), `JsonSchemaImporter` (dynamic import + 10-schema round-trip corpus), `GraphQLExporter` (`type`/`input`/`enum`/`union`/`scalar`, inverted `!`, recursive cycles), `Z` exporter entry points. Gate: 56/56 unit + 8/8 integration pass. [REQ-EXP-001..007] [REQ-GQL-001..005]
- [2026-12-05] Milestone 5 (`06-modifiers-refinements-pipelines`) complete: `RefinedSchema` (`check`, `refine`, `superRefine`, `refineCtx`), `TransformSchema`, `PipeSchema`, `PreprocessSchema`, `CodecSchema`, `Z.stringBool`, `Z.codecs()` (`jsonString`, `base64Bytes`, `stringInt`, `stringNumber`, `epochDate`), `JsonWriter`, extras. Gate: 46/46 unit + 7/7 integration pass. [REQ-PIPE-001..009]
- [2026-12-05] Milestone 4 (`04-objects-records`, `05-unions-intersections-lazy`) complete: presence/fallback wrappers, `ObjectSchema`, `StructSchema` (Java `record` via `SerializedLambda` fail-fast + `MethodHandle`, POJO via `Supplier` + setters + `parseTo`), `RecordSchema`, `UnionSchema`, `IntersectionSchema`, `LazySchema`. Gate: 42/42 unit + 6/6 integration pass. [REQ-OBJ-001..010] [REQ-COMB-001..008]
- [2026-12-05] Milestone 3 (`03-enums-collections`) complete: `EnumSchema<T>`, `ArraySchema<T>`, `TupleSchema`, `SetSchema<T>`, `MapSchema<K, V>`. Gate: 33/33 unit + 5/5 integration pass. [REQ-COLL-001..006]
- [2026-12-05] Milestone 2 (`02-primitives-formats-coercion`) complete: primitives, `StringSchema`, 20+ formats, `Z.iso()`, `NumberSchema<T>`, `BigIntSchema`, `BigDecimalSchema`, `Z.coerce()`. Gate: 28/28 unit + 4/4 integration pass. [REQ-PRIM-001..009]
- [2026-12-05] Milestone 1 (`01-core-error-i18n`) complete: `Node` engine, `ParseContextPool`, `Schema<T>`, `ParseResult<T>`, `JsonDecoder`, `Option`/`Nullable`, `ZodIssue`/`ZodException` + formatters, `en`/`pt-BR`/`es` i18n, `Meta`/`MetaBuilder`, `ParseOptions`, `ZodConfig`. Gate: 18/18 unit + 3/3 integration pass. [REQ-CORE-001..017]

## Recent Decisions (Last 15)
- [2026-12-05] Adopted `Z.struct(Record.class, s -> s.field(Record::field, schema))` (`SerializedLambda` fail-fast validated against `RecordComponent` + canonical `MethodHandle`) for Java `record`s and `Z.struct(Pojo::new, s -> s.field("name", schema, Pojo::setName))` for mutable POJOs.
- [2026-12-05] Adopted bounded `ConcurrentLinkedDeque` for `ParseContextPool` so pooling works cleanly across Java 21 virtual threads without `ThreadLocal` leaks.
- [2026-12-05] Adopted `com.github.leandroluk.zod` root public API + `.internal`, `.i18n`, `.json`, `.schema`, `.exporter` subpackages.
- [2026-12-05] Adopted `io.github.leandroluk:java-zod` (Central-verified namespace; Java packages stay `com.github.leandroluk.zod`) with JDK 21 standard library only (no runtime third-party dependencies).
- [2026-12-05] Standardized `Z.object` (dynamic map) + `Z.struct(Class<T>, ...)` (`MethodHandle` bound at schema construction for zero runtime reflection), mirroring `golang-zod`.
- [2026-12-05] Enforced unit + integration test hooks via `lefthook.yml` (`unit-tests` and `integration-tests` without containers).

## Todos
- [x] Specify, design, and implement `01-core-error-i18n` (`M1-foundation`)
- [x] Specify, design, and implement `02-primitives-formats-coercion` (`M2-primitives`)
- [x] Specify, design, and implement `03-enums-collections` (`M3-enums-collections`)
- [x] Specify, design, and implement `04-objects-records` and `05-unions-intersections-lazy` (`M4-objects-combinators`)
- [x] Specify, design, and implement `06-modifiers-refinements-pipelines` (`M5-modifiers-pipelines`)
- [x] Specify, design, and implement `07-json-schema-openapi` and `08-graphql-builder` (`M6-exporters`)
- [x] Implement `09-optimizations` (`M7-optimizations`)
- [x] Build Docsify `docs/` site and root `README.md`
