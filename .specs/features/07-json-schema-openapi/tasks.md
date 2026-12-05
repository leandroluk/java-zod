# Tasks: 07 — JSON Schema, OpenAPI & Reverse Importer

### TASK-EXP-001: JSON Schema and OpenAPI 3.0/3.1 exporter [x]
- **REQ**: REQ-EXP-001, REQ-EXP-002, REQ-EXP-003, REQ-EXP-004, REQ-EXP-007
- **Symbols**: JsonSchemaTarget, JsonSchemaOptions, ZodExportException, JsonSchemaExporter
- **What**: Implement `JsonSchemaTarget`, `JsonSchemaOptions`, `ZodExportException`, and `JsonSchemaExporter` supporting all 5 targets, cycles, reuse deduplication, overrides, metadata registry, unrepresentable policies, and deterministic output.
- **Where**: `src/main/java/com/github/leandroluk/zod/*.java`, `src/main/java/com/github/leandroluk/zod/exporter/JsonSchemaExporter.java`
- **Depends on**: none
- **Gate**: `./mvnw test "-Dtest=JsonSchemaExporterTest"`

### TASK-EXP-002: Reverse JSON Schema importer and round-trip verification [x]
- **REQ**: REQ-EXP-005, REQ-EXP-006
- **Symbols**: JsonSchemaImporter, Z
- **What**: Implement `JsonSchemaImporter`, wire `Z.toJsonSchema`, `Z.toOpenApiSchema`, `Z.fromJsonSchema`, and verify a 10-schema round-trip corpus.
- **Where**: `src/main/java/com/github/leandroluk/zod/exporter/JsonSchemaImporter.java`, `Z.java`, `src/test/java/com/github/leandroluk/zod/JsonSchemaExporterTest.java`, `JsonSchemaImporterTest.java`
- **Depends on**: TASK-EXP-001
- **Gate**: `./mvnw test "-Dtest=JsonSchemaExporterTest,JsonSchemaImporterTest"`
