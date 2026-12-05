# Stack

- **Language / Toolchain:** Java 21 LTS (`maven.compiler.release=21`, `-parameters`)
- **Runtime Dependencies:** None (JDK 21 standard library only)
- **Build Tool:** Apache Maven via `./mvnw` / `mvnw.cmd`
- **Test Framework:** JUnit Jupiter 5 (`junit-jupiter`)
- **Git Hooks:** Lefthook (`lefthook.yml`) running unit tests and integration tests on `pre-commit`
