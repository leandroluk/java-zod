# Spec: 01 — Core Engine, Typed Schema, Errors, Formatters & i18n

## Summary
Establishes the foundation of `java-zod` (Milestone 1): the internal untyped engine (`Node`, `NodeKind`, `ParseContext`, `ParseContextPool`), the `Schema<T>` and `AnySchema` contracts with entry points (`parse`, `safeParse`, `parseJson`, `safeParseJson`, `decode`, `safeDecode`), the zero-dependency RFC 8259 `JsonDecoder`, explicit presence types (`Option<T>`, `Nullable<T>`), immutable `Meta` & `MetaBuilder` with duplicate ID protection, the 11-code Zod v4 issue taxonomy (`IssueCode`, `PathSegment`, `ZodIssue`, `ZodException`), the 3 non-deprecated formatters (`flatten`, `treeify`, `prettify`), per-call `ParseOptions` (locale, abortEarly, cancellation/deadline), global `ZodConfig`, and the i18n system (`en`, `pt-BR`, `es`) with `Accept-Language` negotiation.

## Requirements
- REQ-CORE-001: Define the internal untyped engine `Node` (`Object parse(ParseContext ctx, Object input)`, `NodeKind kind()`). Failures return the `ParseContext.FAILED` sentinel after recording issues in `ctx`, allowing `null` to be a valid output. Define `Absent.INSTANCE` sentinel to distinguish missing object keys from explicit `null`.
- REQ-CORE-002: Define `AnySchema` and `Schema<T>` with entry points: `parse(Object)`, `parse(Object, ParseOptions)`, `safeParse(Object)`, `safeParse(Object, ParseOptions)`, `parseJson(String)`, `parseJson(String, ParseOptions)`, `parseJson(byte[])`, `parseJson(byte[], ParseOptions)`, `safeParseJson(...)`, `decode(Reader)`, `decode(Reader, ParseOptions)`, `decode(InputStream)`, `decode(InputStream, ParseOptions)`, `safeDecode(...)`, and `getMeta()`. `BaseSchema<T>` provides copy-on-write `Meta`, slot updates, and typed conversion.
- REQ-CORE-003: Implement a zero-dependency RFC 8259 `JsonDecoder` supporting `String`, `byte[]`, `Reader`, and `InputStream` (UTF-8). Numbers are parsed from token text so exact integers outside IEEE-754 `double` precision (`long` > 2^53, `BigInteger`, `BigDecimal`) retain full precision via `JsonNumber` without lossy `double` conversion. Malformed JSON throws `ZodJsonException` (not `ZodException`).
- REQ-CORE-004: Implement explicit presence types `Option<T>` (`some`, `none`, `isSome`, `isNone`, `value`, `orElse`, `toOptional`) and `Nullable<T>` (`of`, `ofNull`, `isNull`, `isPresent`, `value`, `orElse`, `toOptional`).
- REQ-CORE-005: Define `IssueCode` enum with exact 11 Zod v4 codes and wire values: `invalid_type`, `too_big`, `too_small`, `invalid_format`, `not_multiple_of`, `unrecognized_keys`, `invalid_union`, `invalid_key`, `invalid_element`, `invalid_value`, `custom`.
- REQ-CORE-006: Define `PathSegment` (`Property(String)` | `Index(int)`), `ZodIssue` (containing code, path, message, input, and all Zod v4 code-specific fields: `expected` without `received`, `origin`/`maximum`/`minimum`/`inclusive`/`exact`, `format`/`pattern`/`prefix`/`suffix`/`includes`/`algorithm`, `divisor`, `keys`, `errors`/`discriminator`/`options`/`unionInclusive`/`matches`/`note`, `key`/`issues`, `values`, `params`), and `ZodException` exposing `issues()`, `flatten()`, `treeify()`, `prettify()`.
- REQ-CORE-007: Implement the 3 non-deprecated Zod v4 formatters on `ZodException`: `flatten()` (`formErrors`, `fieldErrors` keyed strictly by the first path segment), `treeify()` (`errors`, `properties`, `items`), and `prettify()` (sorted by path length ascending, `✖ message` and `  → at path` formatted as `users[0].email`).
- REQ-CORE-008: Provide complete default messages in `en`, `pt-BR`, and `es` for all 11 issue codes, all sizing origins (`string`, `array`, `set`, `map`, `bytes`/`file`, `date`, `number`/`int`/`bigint`), and string format constraints.
- REQ-CORE-009: Implement `Locale` interface, `Locales.EN`, `Locales.PT_BR`, `Locales.ES`, and thread-safe global `Z.setLocale(Locale)` / `Z.getLocale()`.
- REQ-CORE-010: Implement immutable `Meta` (`id`, `title`, `description`, `examples`, `deprecated`, `readOnly`, `custom`), `MetaBuilder` (`id`, `title`, `describe`/`description`, `examples`, `deprecated`, `readOnly`, `custom`, `reset`), copy-on-write merging on repeated `.meta(...)`, and `SchemaIdRegistry` throwing `IllegalStateException` on duplicate non-empty `id` across distinct schema lineages.
- REQ-CORE-011: Implement immutable `ParseOptions` carrying per-call `locale` (tag/Accept-Language or `Locale`), `abortEarly`, `errorMapper`, and cancellation/deadline (`cancelled` supplier / `deadline` `Instant`). Provide convenience factories `ParseOptions.defaults()`, `ParseOptions.locale(...)`, `ParseOptions.abortEarly(boolean)`, `ParseOptions.timeout(Duration)`, and fluent `with*` methods.
- REQ-CORE-012: Implement `ParseContext` recycled via a bounded lock-free `ParseContextPool` (safe for virtual threads), with inline `[8]` `PathSegment` stack + overflow list, issue collection, abortEarly state, and full state reset on release.
- REQ-CORE-013: Implement locale resolution order per parse: (1) `ParseOptions` locale, (2) scoped `Z.withLocale(...)` if active on current thread, (3) global `Z.getLocale()`, (4) `Locales.EN`. Support `Accept-Language` q-value sorting and prefix fallback (`es-MX` -> `es`, `pt` -> `pt-BR`).
- REQ-CORE-014: Implement `Z.registerLocale(String tag, Locale)` (case-insensitive, thread-safe) and `Z.withLocale(String tag, Supplier<T>)` / `Runnable` scoped helper with guaranteed cleanup.
- REQ-CORE-015: Verify concurrency safety (parallel virtual/platform thread parses with isolated locales), `Accept-Language` resolution edge cases, and formatter outputs.
- REQ-CORE-016: Implement global `ZodConfig` (`Z.config()`) for startup defaults (`defaultLocale`, `defaultAbortEarly`, `globalErrorMapper`).
- REQ-CORE-017: Respect cancellation and deadlines (`ParseOptions.withCancelled(...)`, `ParseOptions.withDeadline(...)`, `ParseOptions.withTimeout(...)`, or thread interruption): checked on parse entry and container boundaries, throwing `ZodCancelledException` (not `ZodException`).

## Affected Components
- `Z.java`, `Schema.java`, `AnySchema.java`, `BaseSchema.java`, `ParseResult.java`, `ParseOptions.java`, `ZodConfig.java`
- `Option.java`, `Nullable.java`, `Meta.java`, `MetaBuilder.java`, `SchemaIdRegistry.java`
- `IssueCode.java`, `PathSegment.java`, `ZodIssue.java`, `ZodException.java`, `ZodJsonException.java`, `ZodCancelledException.java`, `FlattenedErrors.java`, `ErrorTreeNode.java`
- `Locale.java`, `Locales.java`, `i18n/LocaleEN.java`, `i18n/LocalePtBR.java`, `i18n/LocaleES.java`
- `internal/Node.java`, `internal/NodeKind.java`, `internal/ParseContext.java`, `internal/ParseContextPool.java`, `internal/Absent.java`, `internal/ErrorOverride.java`, `internal/InternalSchemaAccess.java`
- `json/JsonDecoder.java`, `json/JsonNumber.java`

## Out of Scope
- Reflection/MethodHandle struct binding (Milestone 4)
- Concrete primitive/collection schemas (Milestones 2 & 3)
- Streaming token-direct struct population (Milestone 7)

## Open Questions
- None.
