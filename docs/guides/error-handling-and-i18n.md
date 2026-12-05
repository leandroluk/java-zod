# Error Handling & i18n

`java-zod` implements the full 11-variant Zod v4 `IssueCode` taxonomy with structured formatting (`flatten`, `treeify`, pretty string) and built-in internationalization.

---

## Error Formatting (`ZodException`)

```java
switch (userSchema.safeParse(invalidInput)) {
    case ParseResult.Success<User> ok -> handle(ok.value());
    case ParseResult.Failure<User> fail -> {
        ZodException ex = fail.error();

        // 1. Pretty multiline message
        String pretty = ex.getMessage();

        // 2. Flattened form errors + field errors Map<String, List<String>>
        FlattenedErrors flat = ex.flatten();

        // 3. Nested JSON-ready error tree
        ErrorTreeNode tree = ex.treeify();
    }
}
```

---

## Custom Error Overrides

Override messages at the schema level or check level (schema errors apply cleanly across child paths; check-level `CheckOption` messages override defaults):

```java
Schema<String> code = Z.string()
        .min(6, Z.message("Access code needs 6 characters"))
        .error("Invalid access code");
```

---

## Built-in i18n (`en`, `pt-BR`, `es`)

`java-zod` ships built-in message catalogs for:
- `Locales.EN` (`"en"`) — default
- `Locales.PT_BR` (`"pt-BR"`, `"pt"`)
- `Locales.ES` (`"es"`)

### Global & Scoped Locale Configuration

```java
// Global default
Z.setLocale(Locales.PT_BR);

// Virtual-thread-safe ScopedValue execution for a single HTTP request
Locale reqLocale = Z.resolveLocale("pt-BR,pt;q=0.9,en;q=0.8");
ParseResult<User> res = Z.withLocale("es", () -> userSchema.safeParse(payload));

// Per-parse override
ParseResult<User> ptRes = userSchema.safeParse(
        payload,
        ParseOptions.locale("pt-BR")
);
```

### Registering Custom Locales

```java
Z.registerLocale("fr", issue -> switch (issue.code()) {
    case TOO_SMALL -> "Valeur trop petite";
    default -> Locales.EN.formatMessage(issue);
});
```
