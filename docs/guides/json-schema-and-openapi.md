# JSON Schema & OpenAPI

`java-zod` exports any runtime schema to standards-compliant **JSON Schema** (Draft 2020-12, Draft-07, Draft-04) and **OpenAPI** (3.0 and 3.1) definitions. Output is a `String` with keys sorted alphabetically, so it is deterministic and safe to use in golden-file tests.

## Exporting JSON Schema (`Z.toJsonSchema`)

```java
Schema<?> user = Z.object(b -> b
        .field("id", Z.uuid())
        .field("name", Z.string().min(2))
        .field("email", Z.email())
        .field("bio", Z.string().optional())
).meta(m -> m
        .title("User Account")
        .description("Public profile information"));

// Export to Draft 2020-12 (default)
String jsonSchema = Z.toJsonSchema(user);
```

Output (pretty-printed here for readability, the library returns compact JSON):

```json
{
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "additionalProperties": false,
  "description": "Public profile information",
  "properties": {
    "bio": { "type": "string" },
    "email": { "format": "email", "type": "string" },
    "id": { "format": "uuid", "type": "string" },
    "name": { "minLength": 2, "type": "string" }
  },
  "required": ["email", "id", "name"],
  "title": "User Account",
  "type": "object"
}
```

`.optional()` fields are left out of `required`. By default the exporter describes the **output** side of the schema, so an object that strips unknown keys (the default) gets `"additionalProperties": false`.

### Specifying Target Dialects

```java
// Draft-07 (definitions go under "definitions")
String draft07 = Z.toJsonSchema(user, JsonSchemaOptions.target(JsonSchemaTarget.DRAFT_07));

// Draft-04 (boolean exclusiveMinimum / exclusiveMaximum)
String draft04 = Z.toJsonSchema(user, JsonSchemaOptions.target(JsonSchemaTarget.DRAFT_04));

// OpenAPI 3.1 (no "$schema" key)
String openApi31 = Z.toOpenApiSchema(user);

// OpenAPI 3.0 (emits components/schemas and nullable: true)
String openApi30 = Z.toOpenApiSchema(user, JsonSchemaOptions.target(JsonSchemaTarget.OPENAPI_3_0));
```

`JsonSchemaTarget` has five values: `DRAFT_2020_12` (default), `DRAFT_07`, `DRAFT_04`, `OPENAPI_3_0` and `OPENAPI_3_1`. `Z.toOpenApiSchema` falls back to `OPENAPI_3_1` when the options carry a draft target. Nullable fields differ per dialect:

```java
Schema<?> s = Z.object(b -> b.field("nick", Z.string().nullable()));

Z.toJsonSchema(s);                                                                // "nick": {"type": ["string", "null"]}
Z.toOpenApiSchema(s, JsonSchemaOptions.target(JsonSchemaTarget.OPENAPI_3_0));     // "nick": {"nullable": true, "type": "string"}
```

### Exporter Options

`JsonSchemaOptions` is immutable; every `with...` method returns a new instance.

- `withIO(JsonSchemaOptions.SchemaIO.OUTPUT | INPUT)`: Select the input or output side for codecs, pipes, defaults and unknown-key handling (default: `OUTPUT`).
- `withUnrepresentable(UnrepresentablePolicy.THROW | ANY)`: Choose whether schemas without a JSON Schema counterpart (`Z.date()`, `Z.bigInt()`, `Z.int64()`, `Z.map()`, `Z.set()`, `.transform(...)`, `Z.nan()`) throw `ZodExportException` or emit `{}` (default: `THROW`).
- `withUnrepresentableHandler((schema, path, reason) -> Map)`: Supply your own JSON Schema fragment for each unrepresentable node instead.
- `withCycles(CyclesPolicy.REF | THROW)`: Configure cycle resolution using `$ref` pointers (default: `REF`).
- `withReused(ReusedPolicy.INLINE | REF)`: Deduplicate repeated schemas into the definitions section (default: `INLINE`).
- `withUriMapper(id -> uri)`: Rewrite the `$ref` URI generated for each definition.
- `withOverride((schema, path, jsonSchema) -> ...)`: Mutate the generated JSON object (a `Map<String, Object>`) of each schema before it is stored.
- `withMetadataProvider(schema -> Optional<Meta>)`: Supply extra metadata (title, description, examples, ...) merged over the schema's own `Meta`.

The `withIO` switch matters for defaults and codecs:

```java
Schema<?> settings = Z.object(b -> b
        .field("role", Z.enumeration("admin", "member").defaultValue("member")));

Z.toJsonSchema(settings);                                                              // "required": ["role"]
Z.toJsonSchema(settings, JsonSchemaOptions.defaults().withIO(JsonSchemaOptions.SchemaIO.INPUT)); // no "required", no "additionalProperties"
```

```java
CodecSchema<String, Integer> port = Z.codecs().stringInt();

Z.toJsonSchema(port);                                                                  // {"type": "integer"}
Z.toJsonSchema(port, JsonSchemaOptions.defaults().withIO(JsonSchemaOptions.SchemaIO.INPUT)); // {"type": "string"}
```

Integer schemas (`Z.integer()`, `Z.int8()`, ...) export as `type: "integer"` and `Z.int64()` is unrepresentable; Record, Tuple, Struct, Pipe/Codec, Readonly, Default, Catch and Prefault each have their own mapping.

### Metadata, Ids and Reuse

A schema with `Meta.id` is registered under the definitions section of the document (`$defs`, `definitions` or `components/schemas`, depending on the target). With `ReusedPolicy.REF`, every occurrence becomes a `$ref` to that definition. Ids are also what GraphQL uses for type names, and they must be unique per schema lineage, so reuse the same schema instance instead of redefining the id.

```java
Schema<?> address = Z.object(b -> b.field("city", Z.string())).meta(m -> m.id("Address"));

Schema<?> person = Z.object(b -> b
        .field("home", address)
        .field("work", address));

String shared = Z.toJsonSchema(person, JsonSchemaOptions.defaults()
        .withReused(JsonSchemaOptions.ReusedPolicy.REF));
```

```json
{
  "$defs": {
    "Address": {
      "additionalProperties": false,
      "properties": { "city": { "type": "string" } },
      "required": ["city"],
      "type": "object"
    }
  },
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "additionalProperties": false,
  "properties": {
    "home": { "$ref": "#/$defs/Address" },
    "work": { "$ref": "#/$defs/Address" }
  },
  "required": ["home", "work"],
  "type": "object"
}
```

Reference prefixes per target: `#/$defs/` (2020-12), `#/definitions/` (Draft-07 and Draft-04) and `#/components/schemas/` (OpenAPI). Use `withUriMapper` to point references at published documents:

```java
JsonSchemaOptions options = JsonSchemaOptions.defaults()
        .withReused(JsonSchemaOptions.ReusedPolicy.REF)
        .withUriMapper(id -> "https://example.com/schemas/" + id + ".json");
// "home": {"$ref": "https://example.com/schemas/Address.json"}
```

Schemas without an id that appear more than once also get a definition under a generated name (`__schema0`, `__schema1`, ...) when `ReusedPolicy.REF` is on.

### Cycles

Recursive schemas built with `Z.lazy` and an id resolve through `$ref` by default:

```java
class Ref { Schema<Map<String, Object>> node; }
Ref ref = new Ref();
ref.node = Z.object(b -> b
        .field("name", Z.string())
        .field("children", Z.array(Z.lazy(() -> ref.node)).optional())
).meta(m -> m.id("Category"));

String json = Z.toJsonSchema(ref.node);
```

```json
{
  "$defs": {
    "Category": {
      "additionalProperties": false,
      "properties": {
        "children": { "items": { "$ref": "#/$defs/Category" }, "type": "array" },
        "name": { "type": "string" }
      },
      "required": ["name"],
      "type": "object"
    }
  },
  "$schema": "https://json-schema.org/draft/2020-12/schema",
  "additionalProperties": false,
  "properties": {
    "children": { "items": { "$ref": "#/$defs/Category" }, "type": "array" },
    "name": { "type": "string" }
  },
  "required": ["name"],
  "type": "object"
}
```

With `withCycles(CyclesPolicy.THROW)` the same schema fails with `ZodExportException: Cycle detected for schema "Category"`.

### Unrepresentable Schemas

```java
Schema<?> event = Z.object(b -> b
        .field("at", Z.date())
        .field("count", Z.int64()));

Z.toJsonSchema(event);
// throws ZodExportException: Unrepresentable node kind DATE at ".at"

Z.toJsonSchema(event, JsonSchemaOptions.defaults()
        .withUnrepresentable(JsonSchemaOptions.UnrepresentablePolicy.ANY));
// "at": {}, "count": {}

Z.toJsonSchema(event, JsonSchemaOptions.defaults()
        .withUnrepresentableHandler((schema, path, reason) ->
                Map.of("type", "string", "description", reason + " at " + path)));
// "at": {"description": "node kind DATE at .at", "type": "string"}
```

`Z.never()` is representable and exports as `{"not": {}}`.

> [!NOTE]
> A schema that carries an id is always added to the definitions section, even when it is also the root of the document or `ReusedPolicy.INLINE` is active (the default). The root then appears inline and again inside `$defs`; this is harmless but bigger than needed, so leave the root id off if you do not need it.

---

## Reverse JSON Schema Importer (`Z.fromJsonSchema`)

`java-zod` can dynamically reconstruct validation schemas from external JSON Schema specifications at runtime. It accepts a `String` or `byte[]` (UTF-8) and returns a `Schema<?>`. It supports local `$ref` (including recursion with `#`), `anyOf`/`oneOf`/`allOf`, `not`, `const`/`enum`, numeric, string, array and object constraints, `prefixItems` tuples, `nullable` and `type` arrays such as `["integer", "null"]`, and string `format`s (`email`, `uuid`, `uri`, `hostname`, `ipv4`, `ipv6`, `date`, `time`, `date-time`, `duration`). Keywords it cannot reproduce faithfully (remote `$ref`, `patternProperties`, `contains`, `unevaluated*`, `$dynamicRef`, `$anchor`, ...) throw `ZodExportException` instead of being silently ignored:

```java
String rawSchema = """
        {
          "type": "object",
          "properties": {
            "title": { "type": "string" },
            "pages": { "type": "integer", "minimum": 1 }
          },
          "required": ["title"]
        }
        """;

Schema<?> dynamicSchema = Z.fromJsonSchema(rawSchema);

// Validate input using the reconstructed schema
Object ok = dynamicSchema.parse(Map.of("title", "Effective Java", "pages", 416));
// {title=Effective Java, pages=416}

boolean valid = dynamicSchema.safeParse(Map.of("pages", 0)).isSuccess(); // false
```

Unsupported input fails loudly:

```java
Z.fromJsonSchema("{\"patternProperties\":{}}");
// ZodExportException: Unsupported JSON Schema keyword "patternProperties" at "#"

Z.fromJsonSchema("{\"$ref\":\"https://example.com/user.json\"}");
// ZodExportException: Remote or relative $ref "https://example.com/user.json" is not supported at "#"
```

> [!NOTE]
> Java notes: the importer is untyped (`Schema<?>`), because the shape is only known at runtime. Objects come back as `Map<String, Object>`.
