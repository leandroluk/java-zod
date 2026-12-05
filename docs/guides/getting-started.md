# Getting Started

This guide covers installing `java-zod`, declaring your first schema, choosing between `parse` and `safeParse`, and streaming JSON directly into typed Java records or POJOs.

---

## Requirements & Installation

- **Java 21 LTS** or newer (`--release 21`, `-parameters`)
- **Zero third-party runtime dependencies** (uses JDK 21 stdlib only)

### Maven

```xml
<dependency>
  <groupId>com.github.leandroluk</groupId>
  <artifactId>java-zod</artifactId>
  <version>0.1.0-SNAPSHOT</version>
</dependency>
```

### Gradle (Kotlin DSL)

```kotlin
dependencies {
    implementation("com.github.leandroluk:java-zod:0.1.0-SNAPSHOT")
}
```

---

## Parsing Modes

All schemas implement `Schema<T>`:

- **`parse(input)`** / **`parse(input, options)`**: returns `T` or throws `ZodException`.
- **`safeParse(input)`** / **`safeParse(input, options)`**: returns a sealed `ParseResult<T>` (`ParseResult.Success<T>` or `ParseResult.Failure<T>`).
- **`parseJson(String | byte[])`** / **`safeParseJson(String | byte[])`**: parses UTF-8 JSON directly via `JsonDecoder`.
- **`decode(Reader | InputStream)`** / **`safeDecode(...)`**: streams JSON from readers or input streams.

```java
import com.github.leandroluk.zod.*;

Schema<String> emailSchema = Z.email().meta(m -> m.title("Contact Email"));

String ok = emailSchema.parse("dev@example.com");

switch (emailSchema.safeParse("not-an-email")) {
    case ParseResult.Success<String> s -> System.out.println("Valid: " + s.value());
    case ParseResult.Failure<String> f -> {
        System.out.println(f.error().getMessage());
        System.out.println(f.error().flatten());
    }
}
```

---

## Runtime Options & Context Cancellation

Use fluent `ParseOptions` factories and `.with*` helpers to override the error locale, enable early abort, or bind cancellation timeouts:

```java
ParseOptions opts = ParseOptions.locale("pt-BR")
        .withAbortEarly(true)
        .withCancelled(() -> Thread.currentThread().isInterrupted());

ParseResult<String> result = Z.string().min(5).safeParse("hi", opts);
```

---

## Next Steps

- [Primitives & Formats](primitives-and-formats.md)
- [Objects & Structs](objects-and-structs.md)
- [Error Handling & i18n](error-handling-and-i18n.md)
