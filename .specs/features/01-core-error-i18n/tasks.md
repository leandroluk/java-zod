# Tasks: 01 — Core Engine, Typed Schema, Errors, Formatters & i18n

### [x] TASK-CORE-001: Presence types Option and Nullable
- **REQ**: REQ-CORE-004
- **Symbols**: Option, Nullable
- **What**: Implement immutable `Option<T>` (`some`, `none`, `isSome`, `isNone`, `value`, `orElse`, `toOptional`) and `Nullable<T>` (`of`, `ofNull`, `isNull`, `isPresent`, `value`, `orElse`, `toOptional`) with `equals`/`hashCode`/`toString`.
- **Where**: `src/main/java/com/github/leandroluk/zod/Option.java`, `src/main/java/com/github/leandroluk/zod/Nullable.java`, `src/test/java/com/github/leandroluk/zod/PresenceTest.java`
- **Depends on**: none
- **Done when**: Unit tests covering `Option` and `Nullable` semantics pass.
- **Gate**: `./mvnw test "-Dtest=PresenceTest"`

### [x] TASK-CORE-002: Error taxonomy, PathSegment, ZodIssue, and ZodException
- **REQ**: REQ-CORE-005, REQ-CORE-006
- **Symbols**: IssueCode, PathSegment, ZodIssue, ZodException
- **What**: Define the 11 `IssueCode` enum values, sealed `PathSegment` (`Property`/`Index`), `ZodIssue` with all Zod v4 fields and builder, and `ZodException`.
- **Where**: `src/main/java/com/github/leandroluk/zod/IssueCode.java`, `PathSegment.java`, `ZodIssue.java`, `ZodException.java`, `src/test/java/com/github/leandroluk/zod/ErrorTaxonomyTest.java`
- **Depends on**: none
- **Done when**: Unit tests verifying all 11 issue codes, path segments, and issue fields pass.
- **Gate**: `./mvnw test "-Dtest=ErrorTaxonomyTest"`

### [x] TASK-CORE-003: Error formatters flatten, treeify, and prettify
- **REQ**: REQ-CORE-007
- **Symbols**: FlattenedErrors, ErrorTreeNode, ZodException
- **What**: Implement `flatten()` (first-segment field keys + formErrors), `treeify()` (nested properties/items tree), and `prettify()` (sorted by path length, `✖` + `  → at path`).
- **Where**: `src/main/java/com/github/leandroluk/zod/FlattenedErrors.java`, `ErrorTreeNode.java`, `ZodException.java`, `src/test/java/com/github/leandroluk/zod/FormatterTest.java`
- **Depends on**: TASK-CORE-002
- **Done when**: Unit tests verifying `flatten`, `treeify`, and `prettify` match Zod v4 output pass.
- **Gate**: `./mvnw test "-Dtest=FormatterTest"`

### [x] TASK-CORE-004: i18n catalogs, locale registry, and Accept-Language negotiation
- **REQ**: REQ-CORE-008, REQ-CORE-009, REQ-CORE-013, REQ-CORE-014
- **Symbols**: Locale, Locales, LocaleEN, LocalePtBR, LocaleES
- **What**: Implement `Locale`, `Locales` (atomic global locale, case-insensitive registry, `Accept-Language` q-factor & prefix negotiation), and full message catalogs for `en`, `pt-BR`, and `es`.
- **Where**: `src/main/java/com/github/leandroluk/zod/Locale.java`, `Locales.java`, `i18n/LocaleEN.java`, `i18n/LocalePtBR.java`, `i18n/LocaleES.java`, `src/test/java/com/github/leandroluk/zod/I18nTest.java`
- **Depends on**: TASK-CORE-002
- **Done when**: Unit tests pass for all 11 codes across EN, pt-BR, ES and Accept-Language resolution.
- **Gate**: `./mvnw test "-Dtest=I18nTest"`

### [x] TASK-CORE-005: Meta, MetaBuilder, and duplicate ID registry
- **REQ**: REQ-CORE-010
- **Symbols**: Meta, MetaBuilder, SchemaIdRegistry
- **What**: Implement immutable `Meta`, fluent `MetaBuilder` (merging from current meta, `reset()`), and `SchemaIdRegistry` detecting duplicate non-empty IDs across distinct schema lineages.
- **Where**: `src/main/java/com/github/leandroluk/zod/Meta.java`, `MetaBuilder.java`, `SchemaIdRegistry.java`, `src/test/java/com/github/leandroluk/zod/MetaTest.java`
- **Depends on**: none
- **Done when**: Unit tests pass for Meta merging, reset, and duplicate ID failure.
- **Gate**: `./mvnw test "-Dtest=MetaTest"`

### [x] TASK-CORE-006: Internal Node engine, ParseContext, and ParseContextPool
- **REQ**: REQ-CORE-001, REQ-CORE-012, REQ-CORE-017
- **Symbols**: Node, NodeKind, ParseContext, ParseContextPool, Absent, ErrorOverride
- **What**: Implement `Node`, `NodeKind`, `Absent`, `ErrorOverride`, `ParseContext` (inline 8-segment path stack + spill, issue collection, abortEarly, error override precedence, cancellation checks), and bounded `ParseContextPool`.
- **Where**: `src/main/java/com/github/leandroluk/zod/internal/*.java`, `src/test/java/com/github/leandroluk/zod/internal/ParseContextTest.java`
- **Depends on**: TASK-CORE-002, TASK-CORE-004
- **Done when**: Unit tests verify pool recycling, 12-level path spill, and cancellation halting.
- **Gate**: `./mvnw test "-Dtest=ParseContextTest"`

### [x] TASK-CORE-007: Zero-dependency RFC 8259 JsonDecoder
- **REQ**: REQ-CORE-003
- **Symbols**: JsonDecoder, JsonNumber, ZodJsonException
- **What**: Implement single-pass JSON parser supporting `String`, `byte[]`, `Reader`, `InputStream`, UTF-8, surrogate escapes, precision-preserving `JsonNumber` for large integers, and `ZodJsonException` on syntax errors.
- **Where**: `src/main/java/com/github/leandroluk/zod/json/JsonDecoder.java`, `json/JsonNumber.java`, `ZodJsonException.java`, `src/test/java/com/github/leandroluk/zod/json/JsonDecoderTest.java`
- **Depends on**: none
- **Done when**: Unit tests pass for all JSON types, escapes, large integers, and syntax errors.
- **Gate**: `./mvnw test "-Dtest=JsonDecoderTest"`

### [x] TASK-CORE-008: Schema contract, BaseSchema, ParseResult, ParseOptions, ZodConfig, Z
- **REQ**: REQ-CORE-002, REQ-CORE-011, REQ-CORE-015, REQ-CORE-016, REQ-CORE-017
- **Symbols**: Schema, AnySchema, BaseSchema, ParseResult, ParseOptions, ZodConfig, Z
- **What**: Implement `Schema<T>`, `AnySchema`, `BaseSchema<T>`, `ParseResult<T>`, `ParseOptions`, `ZodConfig`, `ZodCancelledException`, wire `Z` i18n/config methods, and add end-to-end integration tests (virtual-thread concurrency, cancellation, scoped locales).
- **Where**: `src/main/java/com/github/leandroluk/zod/*.java`, `src/test/java/com/github/leandroluk/zod/CoreIntegrationTest.java`
- **Depends on**: TASK-CORE-001, TASK-CORE-003, TASK-CORE-004, TASK-CORE-005, TASK-CORE-006, TASK-CORE-007
- **Done when**: Both unit and integration test suites pass completely.
- **Gate**: `./mvnw test "-Dtest=*Test,!*IntegrationTest" && ./mvnw test "-Dtest=*IntegrationTest"`
