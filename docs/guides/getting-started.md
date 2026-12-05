# Getting Started

`java-zod` is a pure Java 21 port of TypeScript's Zod v4, designed for reflection-free runtime schema validation, serialization, and API modeling with zero third-party runtime dependencies.

## Installation

Requires **Java 21** or newer. The library depends only on the JDK standard library.

```xml
<dependency>
  <groupId>io.github.leandroluk</groupId>
  <artifactId>java-zod</artifactId>
  <version>0.1.1</version>
</dependency>
```

```kotlin
// Gradle (Kotlin DSL)
dependencies {
    implementation("io.github.leandroluk:java-zod:0.1.1")
}
```

> [!NOTE]
> Record structs bind through method references (`User::name`), not lambdas such as `u -> u.name()`: lambdas fail fast with an `IllegalArgumentException`.

## Basic Usage

Everything is exposed through the `Z` facade class:

```java
import io.github.leandroluk.zod.*;
import java.util.Map;

public class Main {
    public static void main(String[] args) {
        // Define schema
        var schema = Z.object(s -> {
            s.field("name", Z.string().min(2));
            s.field("age", Z.integer().gte(0));
            s.field("email", Z.email());
        });

        // Parse input map
        Map<String, Object> result = schema.parse(Map.of(
                "name", "Bob",
                "age", 25,
                "email", "bob@example.com"));

        System.out.println("Name: " + result.get("name") + ", Age: " + result.get("age"));
    }
}
```

To get a typed value instead of a map, bind the schema to a Java `record`:

```java
record User(String name, int age, String email) {}

var userSchema = Z.struct(User.class, s -> {
    s.field(User::name, Z.string().min(2));
    s.field(User::age, Z.integer().gte(0));
    s.field(User::email, Z.email());
});

User user = userSchema.parse(Map.of("name", "Bob", "age", 25, "email", "bob@example.com"));
```

## Parsing JSON directly

`java-zod` ships its own streaming JSON decoder, so there is no need for an intermediate Jackson or Gson tree:

```java
String jsonData = "{\"name\": \"Alice\", \"age\": 30, \"email\": \"alice@example.com\"}";

User user = userSchema.parseJson(jsonData);          // String or byte[] (UTF-8)
User fromStream = userSchema.decode(inputStream);    // InputStream or Reader
```

## Parsing Modes

Every schema implements `Schema<T>`:

```java
schema.parse(input)                // returns T or throws ZodException
schema.parse(input, options)       // same, with ParseOptions
schema.safeParse(input)            // returns ParseResult<T> (never throws on invalid input)
schema.parseJson(json)             // String | byte[] -> T
schema.safeParseJson(json)         // String | byte[] -> ParseResult<T>
schema.decode(readerOrStream)      // Reader | InputStream -> T
schema.safeDecode(readerOrStream)  // Reader | InputStream -> ParseResult<T>
```

`ParseResult<T>` is a sealed interface, so a pattern-matching `switch` is exhaustive:

```java
switch (Z.email().safeParse("not-an-email")) {
    case ParseResult.Success<String> s -> System.out.println("Valid: " + s.value());
    case ParseResult.Failure<String> f -> System.out.println(f.error().flatten());
}
```

## Runtime Options

`ParseOptions` overrides the error locale, enables early abort, or binds cancellation and timeouts:

```java
ParseOptions opts = ParseOptions.locale("pt-BR")
        .withAbortEarly(true)
        .withTimeout(Duration.ofMillis(50))
        .withCancelled(() -> Thread.currentThread().isInterrupted());

ParseResult<String> result = Z.string().min(5).safeParse("hi", opts);
```

## Error Handling

When validation fails, `parse` throws a structured `ZodException`:

```java
try {
    schema.parse(Map.of(
            "name", "A",              // Too short
            "email", "invalid-email"));
} catch (ZodException e) {
    for (ZodIssue iss : e.issues()) {
        System.out.println("Path: " + iss.path() + ", Code: " + iss.code() + ", Message: " + iss.message());
    }

    // Or use built-in formatters:
    System.out.println(e.flatten());
    System.out.println(e.treeify());
    System.out.println(e.prettify());
}
```

## Next Steps

- [Primitives & Formats](primitives-and-formats.md)
- [Objects & Structs](objects-and-structs.md)
- [Type Conversion & Binding](type-conversion.md)
- [Error Handling & i18n](error-handling-and-i18n.md)
