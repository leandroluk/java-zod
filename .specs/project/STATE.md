# Project State

## Current Work
- **Active Feature:** Bootstrap complete (`M1-foundation` `01-core-error-i18n` ready for Phase 1 Specify)
- **Phase:** Initialized
- **Target Toolchain:** Java 21 LTS (zero runtime dependencies, Maven Wrapper, JUnit 5, Lefthook)

## Recent Progress (Last 10)
- [2026-12-05] Initialized `java-zod` repository at `c:\dev\github.com\leandroluk\java-zod` with Java 21 Maven Wrapper, `pom.xml` (zero runtime dependencies), `lefthook.yml`, `.specs/` baseline adapted from `leandroluk/golang-zod`, and smoke tests.

## Recent Decisions (Last 15)
- [2026-12-05] Adopted `com.github.leandroluk:java-zod` with JDK 21 standard library only (no runtime third-party dependencies).
- [2026-12-05] Standardized `Z.object` (dynamic `Map<String, Object>`), `Z.record(key, value)` (dictionary `Map<K, V>`), and `Z.struct` (typed `T` via `Record::getter` + cached `MethodHandle` or `Supplier<T>` + `T::setter` with zero runtime reflection).
- [2026-12-05] Enforced unit + integration test hooks via `lefthook.yml` (`unit-tests` and `integration-tests` without containers).

## Todos
- [ ] Specify & design `01-core-error-i18n` (`M1-foundation`)
- [ ] Implement `01-core-error-i18n` through `09-optimizations`
