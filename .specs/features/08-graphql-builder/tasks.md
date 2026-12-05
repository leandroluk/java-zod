# Tasks: 08 — GraphQL SDL Generator

### TASK-GQL-001: GraphQL SDL exporter and Milestone 6 integration tests [x]
- **REQ**: REQ-GQL-001, REQ-GQL-002, REQ-GQL-003, REQ-GQL-004, REQ-GQL-005
- **Symbols**: GraphQLOptions, GraphQLExporter, Z
- **What**: Implement `GraphQLOptions`, `GraphQLExporter`, wire `Z.toGraphQLSDL`, and verify with unit & cross-layer exporter integration tests.
- **Where**: `GraphQLOptions.java`, `exporter/GraphQLExporter.java`, `Z.java`, `src/test/java/com/github/leandroluk/zod/GraphQLExporterTest.java`, `ExportersIntegrationTest.java`
- **Depends on**: TASK-EXP-001
- **Gate**: `./mvnw test "-Dtest=*Test,!*IntegrationTest" && ./mvnw test "-Dtest=*IntegrationTest"`
