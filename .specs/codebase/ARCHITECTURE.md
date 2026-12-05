# Architecture: java-zod

## 1. Package Layout
```text
com.github.leandroluk.zod
├── Z.java                        # Public entry point & static DSL facade
├── Schema.java                   # Generic Schema<T> contract
├── AnySchema.java                # Non-generic base marker for heterogeneous combinators
├── ParseResult.java              # Sealed Success<T> | Failure<T>
├── ParseOptions.java             # Per-call locale, abortEarly, deadline/cancellation, error mapper
├── ZodConfig.java                # Global configuration (Z.config())
├── IssueCode.java                # 11 Zod v4 issue codes
├── PathSegment.java              # Property(String) | Index(int)
├── ZodIssue.java                 # Validation issue record with Zod v4 code-specific fields
├── ZodException.java             # Runtime validation exception + flatten/treeify/prettify
├── ZodJsonException.java         # Malformed JSON syntax exception
├── ZodCancelledException.java    # Cancellation / deadline exception
├── FlattenedErrors.java          # Output of flatten()
├── ErrorTreeNode.java            # Output of treeify()
├── Meta.java / MetaBuilder.java  # Immutable schema metadata + duplicate ID registry
├── Option.java / Nullable.java   # Explicit tri-state presence types
├── Locale.java / Locales.java    # Locale interface, registry, Accept-Language resolution
├── i18n/                         # LocaleEN, LocalePtBR, LocaleES
├── internal/                     # Untyped Node engine, ParseContext, ParseContextPool, Absent
├── json/                         # Zero-dependency RFC 8259 JsonDecoder & JsonWriter
├── schema/                       # All concrete schemas, builders, wrappers, codecs
└── exporter/                     # JSON Schema, OpenAPI, GraphQL SDL exporters & importer
```

## 2. Two-Layer Design
1. **Untyped Engine (`com.github.leandroluk.zod.internal.Node`)**:
   - `Object parse(ParseContext ctx, Object input)` returns `ParseContext.FAILED` sentinel on validation failure (issues recorded in `ctx`) or the parsed value (including `null` when valid).
   - `NodeKind kind()` exposes the first-class schema kind for exporters and introspection.
2. **Typed Layer (`Schema<T>` & concrete `BaseSchema<T>` subclasses)**:
   - Wraps `Node`, implements `parse`, `safeParse`, `parseJson`, `safeParseJson`, `decode`, `safeDecode`, `getMeta`, and typed fluent chaining.
   - Copy-on-write on every builder/check method for thread-safe sharing across virtual threads.

## 3. Object & Struct Builders
- `Z.object(s -> ...)`: dynamic `Map<String, Object>` (`LinkedHashMap`) output, zero reflection.
- `Z.struct(Record.class, s -> s.field(Record::field, schema))`: `SerializedLambda` extracts method name at construction, validates fail-fast against `RecordComponent`s, resolves canonical constructor `MethodHandle` once at construction (zero reflection at parse time).
- `Z.struct(Pojo::new, s -> s.field("name", schema, Pojo::setName))`: zero reflection, zero `SerializedLambda`.
