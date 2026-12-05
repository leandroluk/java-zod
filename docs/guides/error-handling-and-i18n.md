# Error Handling & Internationalization (i18n)

`java-zod` provides a comprehensive error model following Zod v4's exact 11 issue codes, paired with an integrated multilingual translation engine.

## The `ZodException` Structure

Validation failures produce a `ZodException` (an unchecked `RuntimeException`). `parse` throws it; `safeParse` returns it inside `ParseResult.Failure`:

```java
switch (userSchema.safeParse(input)) {
    case ParseResult.Success<User> ok -> handle(ok.value());
    case ParseResult.Failure<User> fail -> {
        ZodException ex = fail.error();
        List<ZodIssue> issues = ex.issues();
    }
}
```

Each `ZodIssue` is an immutable record. The most commonly used components are:

```java
IssueCode code;            // IssueCode.INVALID_TYPE, code.wireValue() == "invalid_type"
List<PathSegment> path;    // [Property("tags"), Index(1)]; PathSegment.formatPath(path) == "tags[1]"
String message;            // localized message
String expected;           // e.g. "string"
Object minimum;            // TOO_SMALL
Object maximum;            // TOO_BIG
boolean inclusive;
String origin;             // "string", "number", "array", ...
String format;             // INVALID_FORMAT, e.g. "email"
Object divisor;            // NOT_MULTIPLE_OF
List<String> keys;         // UNRECOGNIZED_KEYS
List<Object> values;       // INVALID_VALUE
List<List<ZodIssue>> errors;   // INVALID_UNION: issues of each branch
```

`ZodIssue.builder(IssueCode)` creates issues for custom refinements, and `withPath` / `withMessage` / `toBuilder` derive modified copies.

### Issue Codes

1. `INVALID_TYPE`: Expected type mismatch (e.g., expected `string`, received `number`), including a missing required key.
2. `INVALID_VALUE`: Input value not in the allowed set (`Z.literal`, `Z.enumeration`).
3. `TOO_SMALL`: String length, number value, or collection size below minimum.
4. `TOO_BIG`: String length, number value, or collection size exceeding maximum.
5. `UNRECOGNIZED_KEYS`: Unexpected properties present in `strict()` mode.
6. `INVALID_UNION`: No branch matched in `Z.union` / `Z.discriminatedUnion`, or more than one in `Z.xor`.
7. `INVALID_FORMAT`: Malformed UUID, email, IP, ISO timestamp, or any other string format.
8. `NOT_MULTIPLE_OF`: Number is not a multiple of the specified factor.
9. `INVALID_KEY`: A map or record key failed the key schema.
10. `INVALID_ELEMENT`: A collection element was rejected as a whole. Catalogued and translated in every locale, but built-in schemas currently report element failures with the element's own issue instead.
11. `CUSTOM`: Custom refinement or transform error.

```java
Z.string().safeParse(1);                                             // invalid_type "Expected string"
Z.string().max(2).safeParse("abc");                                  // too_big
Z.integer().min(5).safeParse(1);                                     // too_small
Z.email().safeParse("x");                                            // invalid_format
Z.integer().multipleOf(3).safeParse(4);                              // not_multiple_of
Z.strictObject(b -> b.field("a", Z.string())).safeParse(extra);      // unrecognized_keys
Z.union(Z.string(), Z.integer()).safeParse(true);                    // invalid_union
Z.record(Z.string().min(3), Z.integer()).safeParse(Map.of("a", 1));  // invalid_key at "a"
Z.literal("a", "b").safeParse("c");                                  // invalid_value
Z.string().refine(s -> false).safeParse("x");                        // custom "Invalid input"
```

> [!NOTE]
> **Java notes:** non-finite floating point numbers (`NaN`, `Infinity`) are rejected with `INVALID_TYPE` rather than a separate issue code, and elements of a `Z.set` / `Z.array` report their own issue (for example `too_small`) at the element index path.

---

## Error Formatters

`java-zod` includes 3 built-in formatters, available as instance methods on `ZodException` and as static methods taking a `List<ZodIssue>`:

The examples below use this schema and input:

```java
ObjectSchema user = Z.object(b -> b
        .field("email", Z.email())
        .field("age", Z.integer().min(18))
        .field("tags", Z.array(Z.string().min(2)))
        .field("profile", Z.object(c -> c.field("bio", Z.string().min(10)))));

Map<String, Object> input = Map.of("email", "nope", "age", 10, "tags", List.of("ok", "x"), "profile", Map.of("bio", "short"));
ZodException ex = user.safeParse(input) instanceof ParseResult.Failure<Map<String, Object>> f ? f.error() : null;
```

### 1. `flatten()`

Produces a `FlattenedErrors` record: `formErrors` holds the messages of issues without a path, and `fieldErrors` maps the **first** path segment to its messages:

```java
FlattenedErrors flat = ex.flatten();
flat.fieldErrors();
// {email=[Invalid email],
//  age=[Number must be greater than or equal to 18],
//  tags=[String must contain at least 2 character(s)],
//  profile=[String must contain at least 10 character(s)]}
flat.formErrors();   // []
```

### 2. `treeify()`

Builds an `ErrorTreeNode` tree mirroring the nesting: each node has `errors()`, `properties()` (by key) and `items()` (by array index):

```java
ErrorTreeNode tree = ex.treeify();
tree.properties().get("email").errors();                                        // [Invalid email]
tree.properties().get("tags").items().get(1).errors();                          // [String must contain at least 2 character(s)]
tree.properties().get("profile").properties().get("bio").errors();              // [String must contain at least 10 character(s)]
```

### 3. `prettify()`

Generates a human-readable summary for logs and console output. `getMessage()` returns the same text, so an uncaught `ZodException` already prints it:

```java
ex.prettify();
// ✖ Invalid email
//   → at email
// ✖ Number must be greater than or equal to 18
//   → at age
// ✖ String must contain at least 2 character(s)
//   → at tags[1]
// ✖ String must contain at least 10 character(s)
//   → at profile.bio
```

---

## Built-in Internationalization (i18n)

`java-zod` includes pre-translated locale catalogs:
- `Locales.EN` (`en`, `en-US`): English (Default)
- `Locales.PT_BR` (`pt-BR`, `pt`): Brazilian Portuguese
- `Locales.ES` (`es`, `es-ES`): Spanish

```java
Z.string().safeParse(1);                                  // "Expected string"
Z.string().safeParse(1, ParseOptions.locale("pt-BR"));    // "Esperado string"
Z.string().safeParse(1, ParseOptions.locale(Locales.ES)); // "Se esperaba string"
```

The locale of a parse is chosen in this order: `ParseOptions` locale, then the scoped locale of `Z.withLocale`, then the global locale.

### Setting Global Locale

```java
Z.setLocale(Locales.PT_BR);
Z.getLocale().tag();                // "pt-BR"
Z.config().useLocale("es");         // by tag, ignored when unknown
Z.config().reset();                 // back to English and default config
```

### Per-Request Scoped Locale (`Z.withLocale`)

In web servers (such as Spring, Javalin, Helidon or the plain JDK `HttpServer`), pass the request's `Accept-Language` header. `Z.withLocale` accepts either a single tag or a full header and applies the locale to everything executed inside the callback, on the current thread only:

```java
void handleRequest(HttpExchange exchange) {
    // Negotiates the header (e.g. "pt-BR,pt;q=0.9,en;q=0.8") by q-value, then by language prefix
    String header = exchange.getRequestHeaders().getFirst("Accept-Language");

    ParseResult<User> result = Z.withLocale(header, () -> userSchema.safeParseJson(body));
    // Issues are translated into Portuguese automatically!
}
```

`Z.resolveLocale` performs the same negotiation without running anything and returns `null` when no registered locale matches (in which case `Z.withLocale` runs the callback unchanged):

```java
Z.resolveLocale("fr;q=0.9,pt-BR;q=0.8,en;q=0.5").tag();   // "pt-BR" (fr is not registered, pt-BR is next)
Z.resolveLocale("xx");                                     // null
```

A per-parse override never depends on thread state, so it is the safer option when parsing happens on another thread:

```java
userSchema.safeParseJson(body, ParseOptions.locale(header));
```

### Registering Custom Locales

A locale implements `io.github.leandroluk.zod.Locale` (`String tag()` and `String formatMessage(ZodIssue issue)`). It has two methods, so it cannot be written as a lambda, and its name clashes with `java.util.Locale`: import one of them explicitly.

```java
import io.github.leandroluk.zod.Locale;

public final class FrenchLocale implements Locale {
    @Override public String tag() { return "fr"; }

    @Override public String formatMessage(ZodIssue issue) {
        return switch (issue.code()) {
            case INVALID_TYPE -> "Type invalide : attendu " + issue.expected();
            default -> Locales.EN.formatMessage(issue);
        };
    }
}

Z.registerLocale("fr", new FrenchLocale());

Z.string().safeParse(1, ParseOptions.locale("fr-CA"));   // "Type invalide : attendu string" (matched by language prefix)
Z.withLocale("fr", () -> Z.string().safeParse(1));
```

---

## Custom Error Messages

Messages can be customized at four levels. From highest to lowest precedence: the **check**, the **schema**, the **parse call** (`ParseOptions`) and a **global function**; the locale catalog is the fallback. A function that returns `null` falls through to the next level.

```java
// Check level: trailing options on built-in checks
Z.string().min(5, Z.message("too short"));
Z.integer().min(18, Z.messageFn(issue -> "adults only"));
Z.string().min(5, Z.abort(true)).regex(pattern); // stop evaluating checks if min fails

// Schema level
Z.string().error("must be text");
Z.string().errorFn(issue -> "bad " + issue.expected());

// Parse level
userSchema.safeParse(input, ParseOptions.defaults().withErrorMapper(issue -> "per parse"));

// Global level (application startup)
Z.config().useError(issue -> issue.code() == IssueCode.INVALID_TYPE ? "type error" : null); // null removes it
```

A schema-level message applies only to the issues that schema itself produces, never to the issues of its children:

```java
Z.string().min(6, Z.message("check")).error("schema").safeParse("a");   // "check"
Z.string().min(6).error("schema").safeParse("a");                       // "schema"
Z.object(b -> b.field("n", Z.string())).error("obj").safeParse(Map.of("n", 1));   // "Expected string"
```

Refinements have their own options (`Z.refineMessage`, `Z.refineMessageFn`), see [Codecs & Pipelines](codecs-and-pipelines.md).

### Abort Early

By default every issue is collected. Stop at the first failing field globally or per parse:

```java
Z.config().useAbortEarly(true);
userSchema.safeParse(input, ParseOptions.abortEarly(true));
```

### Non-Validation Failures

Cancellation and timeouts are not validation issues. `ParseOptions.timeout(Duration)`, `withDeadline(Instant)` and `withCancelled(BooleanSupplier)` abort a parse with `ZodCancelledException`. `ZodEncodeException` signals an encode that cannot run (a one-way transformation, or an encode function that throws), `ZodJsonException` malformed JSON (thrown even by `safeParseJson`, since there is no value to report issues against), and `ZodExportException` a schema that cannot be exported.
