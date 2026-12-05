# Code Conventions: java-zod

## Naming & Style
- Root public facade: `com.github.leandroluk.zod.Z` (static constructors: `Z.string()`, `Z.email()`, `Z.uuid()`, `Z.iso().dateTime()`, `Z.int32()`, `Z.object(...)`, `Z.struct(...)`).
- Java camelCase for methods and fields (`safeParse`, `parseJson`, `getMeta`, `defaultValue`, `startsWith`, `endsWith`, `notMultipleOf`).
- Uppercase acronyms inside method/type names where idiomatic: `UUID`, `URL`, `HTTPURL`, `IPv4`, `IPv6`, `CIDRv4`, `CIDRv6`, `JWT`, `JSON`, `SDL`, `OpenAPI`, `gt`, `gte`, `lt`, `lte`.
- Zod method aliases kept as in Zod v4: `gte`/`min`, `lte`/`max`, `Z.strictObject`/`strict()`, `Z.looseObject`/`loose()`.
- Checks that preserve `T` return the concrete schema type (`StringSchema`, `NumberSchema<T>`, `ObjectSchema`, etc.) via copy-on-write immutability.
- Modifiers that change `T` or semantics return distinct wrapper types (`OptionalSchema<T>`, `NullableSchema<T>`, `NullishSchema<T>`, `DefaultSchema<T>`, `ArraySchema<T>`).

## Errors & Results
- `parse(...)` throws `ZodException` on validation failure; `ZodJsonException` on malformed JSON syntax; `ZodCancelledException` on cancellation/deadline.
- `safeParse(...)` returns `ParseResult<T>` (`sealed interface` with `ParseResult.Success<T>` and `ParseResult.Failure<T>`).
- Never return `null` from `safeParse`.

## Concurrency & Memory
- Schemas are immutable after construction; chain methods return copies.
- Global defaults (`Locale`, `ZodConfig`) use `AtomicReference` / `ConcurrentHashMap`.
- `ParseContext` uses a bounded lock-free pool safe for both platform threads and Java 21 virtual threads, fully reset on release.

## Tests
- Unit tests: `*Test.java` (excluding `*IntegrationTest.java`), Triple-A (`Arrange -> Act -> Assert`) using JUnit 5.
- Integration tests: `*IntegrationTest.java`, testing cross-layer composition without containers or network calls.
- Requirement coverage: tests reference `@spec REQ-*` or method names `reqCore001_...` / `@DisplayName("REQ-CORE-001 ...")`.

## Requirement Traceability
Implementations reference requirements in comments immediately preceding the symbol:
```java
// @spec REQ-CORE-005
public enum IssueCode { ... }
```
