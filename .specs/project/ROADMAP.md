# Roadmap: java-zod (Pure Zod v4 Port for Java 21+)

> Modeled after `leandroluk/golang-zod`. Implement milestones in order; each depends on the previous.

## Milestone 1: Foundation, Errors, i18n, Engine (`M1-foundation`)
- **Feature 01 (`01-core-error-i18n`)**: `Schema<T>` base, `ParseContext` + `ParseResult<T>`, entry points (`parse`, `safeParse`, `parseJson`, `decode`), `Meta`, 11 issue codes, `ZodException` + `ZodIssue`, formatters (`flatten`, `treeify`, `prettify`), i18n catalogs (`en`, `pt-BR`, `es`).

## Milestone 2: Primitives, String Formats, Numbers, Coercion (`M2-primitives`)
- **Feature 02 (`02-primitives-formats-coercion`)**: `String`, `Boolean`, `Null`, `Any`, `Unknown`, `Never`, `Instant`/`Date`, `Bytes`, `Literal`; text checks/transforms; top-level formats and `Z.iso().*`; numeric constructors (`number`, `int32`, `int64`, `bigInt`) and checks; `Z.coerce().*`.

## Milestone 3: Enums & Collections (`M3-enums-collections`)
- **Feature 03 (`03-enums-collections`)**: `Z.enumeration(...)` (`values`, `extract`, `exclude`), `Array`/`List`, `Tuple`, `Set`, `Map`.

## Milestone 4: Objects, Records, Combinators (`M4-objects-combinators`)
- **Feature 04 (`04-objects-records`)**: `Z.object(...)` (`Map<String, Object>`), `Z.struct(...)` (`Record.class` via `Record::getter` + `MethodHandle` or `Supplier<T>` via `T::setter`, typed `T`), `Z.strictObject(...)`, `Z.looseObject(...)`, unknown-key modes, shape ops (`pick`, `omit`, `extend`), `Z.record(keySchema, valueSchema)` (`Map<K, V>`).
- **Feature 05 (`05-unions-intersections-lazy`)**: `Union`, `DiscriminatedUnion`, `XOR`, `Intersection`, `Lazy`.

## Milestone 5: Modifiers, Refinements, Codecs, Pipelines (`M5-modifiers-pipelines`)
- **Feature 06 (`06-modifiers-refinements-pipelines`)**: `.optional/.nullable/.nullish/.defaultValue/.prefault/.catchValue/.readonly`, `.check/.refine/.superRefine`, `.transform/.preprocess/.pipe`, `Z.codec(...)`, `Z.stringBool()`, custom error maps.

## Milestone 6: Exporters (`M6-exporters`)
- **Feature 07 (`07-json-schema-openapi`)**: `toJsonSchema`, `toOpenApiSchema`, `Z.fromJsonSchema(...)`.
- **Feature 08 (`08-graphql-builder`)**: `toGraphQLSDL`.

## Milestone 7: Performance (`M7-optimizations`)
- **Feature 09 (`09-optimizations`)**: streaming JSON parser, inline path stack, JMH / micro-benchmark harness.
