# JSON Schema & OpenAPI

`java-zod` converts schemas into deterministic **JSON Schema** or **OpenAPI** documents and reconstructs executable schemas from JSON Schema specs via `Z.fromJsonSchema`.

---

## Exporting JSON Schema & OpenAPI

```java
Schema<?> user = Z.object(b -> b
        .field("id", Z.uuid())
        .field("email", Z.email())
        .field("tags", Z.array(Z.string()).min(1))
        .field("role", Z.enumeration("admin", "member").defaultValue("member"))
).meta(m -> m.id("User").title("User Account"));

// Draft 2020-12 (default)
String jsonSchema = Z.toJsonSchema(user);

// OpenAPI 3.1 / 3.0
String openApi31 = Z.toOpenApiSchema(user);
String openApi30 = Z.toOpenApiSchema(user, JsonSchemaOptions.target(JsonSchemaTarget.OPENAPI_3_0));
```

Supported targets (`JsonSchemaTarget`):
- `DRAFT_2020_12` (default)
- `DRAFT_07`
- `DRAFT_04`
- `OPENAPI_3_1`
- `OPENAPI_3_0`

---

## Options (`JsonSchemaOptions`)

| Option | Values | Behavior |
|---|---|---|
| `withIO(io)` | `OUTPUT` (default) / `INPUT` | In `OUTPUT` strip mode, emits `"additionalProperties": false` and treats `.defaultValue()` fields as `required` |
| `withCycles(p)` | `REF` (default) / `THROW` | Emits `#/$defs/...` (or `#/definitions/` / `#/components/schemas/`) for recursive `Z.lazy` schemas |
| `withReused(p)` | `INLINE` (default) / `REF` | Extracts schemas referenced more than once into definitions |
| `withUnrepresentable(p)` | `THROW` (default) / `ANY` / handler | Handles types without JSON Schema equivalents (`bigInt`, `int64`, `date`, `map`, `set`, `transform`, `nan`) |
| `withUriMapper(fn)` | `UnaryOperator<String>` | Custom `$ref` URI generation |
| `withOverride(hook)` | `OverrideHook` | Post-processes generated schema maps per node |

---

## Importing JSON Schema (`Z.fromJsonSchema`)

```java
String externalSpec = """
        {
          "type": "object",
          "properties": {
            "email": { "type": "string", "format": "email" },
            "age": { "type": "integer", "minimum": 18 }
          },
          "required": ["email"],
          "additionalProperties": false
        }
        """;

Schema<?> dynamicValidator = Z.fromJsonSchema(externalSpec);
dynamicValidator.parse(Map.of("email", "alice@example.com", "age", 25));
```

Unsupported JSON Schema keywords (`patternProperties`, `contains`, `unevaluatedProperties`, remote `$ref`) fail loudly with `ZodExportException`.
