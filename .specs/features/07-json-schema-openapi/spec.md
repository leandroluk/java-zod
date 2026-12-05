# Spec: 07 — JSON Schema, OpenAPI & Reverse Importer

## Summary
Implements Milestone 6a (`07-json-schema-openapi`):
1. `Z.toJsonSchema(schema, options...)` and `Z.toOpenApiSchema(schema, ...)`: supports `DRAFT_2020_12` (default), `DRAFT_07`, `DRAFT_04`, `OPENAPI_3_0`, `OPENAPI_3_1`; `IO` (`OUTPUT` default / `INPUT`), `Unrepresentable` (`THROW` default / `ANY` / handler), `Cycles` (`REF` default / `THROW`), `Reused` (`INLINE` default / `REF`), `uriMapper`, `override`, `metadataProvider`.
2. `Z.fromJsonSchema(String / byte[])`: dynamic schema reconstruction supporting `$ref`, `anyOf`, `oneOf`, `allOf`, `not`, `if`/`then`/`else`, `const`/`enum`, string formats & constraints, numeric bounds & `multipleOf`, arrays/tuples (`prefixItems`), objects (`additionalProperties`), and `nullable`.

## Requirements
- REQ-EXP-001: Support `DRAFT_2020_12`, `DRAFT_07`, `DRAFT_04`, `OPENAPI_3_0`, `OPENAPI_3_1` dialect differences (`$schema`, `prefixItems` vs `items` array vs OpenAPI 3.0 `anyOf`, `$defs` vs `definitions` vs `components/schemas`, `exclusiveMinimum` numeric vs boolean, `nullable: true` vs `type: [..., "null"]`).
- REQ-EXP-002: Constraint fidelity: emit `format`, `minLength`, `maxLength`, `pattern`, `minimum`, `maximum`, `exclusive*`, `multipleOf`, `minItems`, `maxItems`, `oneOf`/`anyOf`/`allOf`, `additionalProperties` (`false` in `OUTPUT` strip mode, omitted in `INPUT` strip mode, `false` in `STRICT`, omitted in `LOOSE`, schema in `CATCHALL`), `const`/`enum`, `default`, `readOnly`, and `Meta` (`title`, `description`, `deprecated`, `examples`, `custom`).
- REQ-EXP-003: Cycle detection (`REF` via `$defs`/`$ref` vs `THROW`) and reused schema extraction (`Reused.REF`).
- REQ-EXP-004: `IO.INPUT` vs `IO.OUTPUT` and `Unrepresentable` handling (`bigInt`, `int64`, `date`, `map`, `set`, `transform`).
- REQ-EXP-005: `Z.fromJsonSchema` dynamic importer handling all supported JSON Schema constructs and rejecting unsupported keywords (`patternProperties`, `contains`, `unevaluated*`, remote `$ref`).
- REQ-EXP-006: Round-trip verification across a 10-schema corpus (`Z.fromJsonSchema(Z.toJsonSchema(s))`).
- REQ-EXP-007: Deterministic sorted JSON output via `JsonWriter.stringifySorted`.

## Affected Components
- `JsonSchemaTarget.java`, `JsonSchemaOptions.java`, `ZodExportException.java`
- `exporter/JsonSchemaExporter.java`, `exporter/JsonSchemaImporter.java`, `Z.java`

## Open Questions
- None.
