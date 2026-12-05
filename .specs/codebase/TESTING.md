# Testing Strategy

- **Unit tests (`*Test.java`, excluding `*IntegrationTest.java`):** test single schema/node/formatter functions in isolation using Triple-A (`Arrange -> Act -> Assert`).
- **Integration tests (`*IntegrationTest.java`):** test cross-layer composition (parser + i18n + struct binding + JSON Schema/OpenAPI/GraphQL exporters) without external containers or network calls.
- **Lefthook (`lefthook.yml`):** runs both suites automatically on `pre-commit`.
