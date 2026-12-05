# Structure: java-zod

- `pom.xml` — Maven project (Java 21 LTS, JUnit 5 test-only dependency)
- `mvnw`, `mvnw.cmd`, `.mvn/` — Maven Wrapper
- `lefthook.yml` — Pre-commit hooks (`*Test` unit tests and `*IntegrationTest` integration tests)
- `src/main/java/com/github/leandroluk/zod/` — Production source tree
- `src/test/java/com/github/leandroluk/zod/` — JUnit 5 unit and integration tests
- `docs/` — Docsify documentation site (to be populated alongside/after milestones)
- `.specs/` — NexSpec specs, roadmap, state, and `.index/`
