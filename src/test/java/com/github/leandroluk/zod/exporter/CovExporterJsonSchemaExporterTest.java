package com.github.leandroluk.zod.exporter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.JsonSchemaOptions;
import com.github.leandroluk.zod.JsonSchemaOptions.CyclesPolicy;
import com.github.leandroluk.zod.JsonSchemaOptions.ReusedPolicy;
import com.github.leandroluk.zod.JsonSchemaOptions.SchemaIO;
import com.github.leandroluk.zod.JsonSchemaOptions.UnrepresentablePolicy;
import com.github.leandroluk.zod.JsonSchemaTarget;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.ObjectNode;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.TestRegistrySupport;
import com.github.leandroluk.zod.Z;
import com.github.leandroluk.zod.ZodExportException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class CovExporterJsonSchemaExporterTest {

    private static final String S2020 = "\"$schema\":\"https://json-schema.org/draft/2020-12/schema\"";

    @AfterEach
    void tearDown() {
        TestRegistrySupport.reset();
    }

    private static JsonSchemaOptions target(JsonSchemaTarget t) {
        return JsonSchemaOptions.target(t);
    }

    @Test
    void nullOptionsFallBackToDefaultsAndNullSchemaIsRejected() {
        assertEquals("{" + S2020 + ",\"type\":\"boolean\"}", JsonSchemaExporter.export(Z.bool(), null));
        assertThrows(NullPointerException.class, () -> JsonSchemaExporter.export(null, null));
    }

    @Test
    void exportsMetadataFields() {
        Schema<String> s = Z.string().meta(m -> m
                .title("T").description("D").deprecated(true).readOnly(true).examples("a", "b").custom("x-k", "v"));
        assertEquals("{" + S2020 + ",\"deprecated\":true,\"description\":\"D\",\"examples\":[\"a\",\"b\"],"
                + "\"readOnly\":true,\"title\":\"T\",\"type\":\"string\",\"x-k\":\"v\"}", Z.toJsonSchema(s));
    }

    @Test
    void exportsStringConstraintsAndAllFormats() {
        assertEquals("{" + S2020 + ",\"maxLength\":9,\"minLength\":2,\"pattern\":\"^a+$\",\"type\":\"string\"}",
                Z.toJsonSchema(Z.string().min(2).max(9).regex("^a+$")));
        Map<Schema<String>, String> formats = new LinkedHashMap<>();
        formats.put(Z.email(), "email");
        formats.put(Z.uuid(), "uuid");
        formats.put(Z.uuidv4(), "uuid");
        formats.put(Z.guid(), "uuid");
        formats.put(Z.url(), "uri");
        formats.put(Z.httpUrl(), "uri");
        formats.put(Z.hostname(), "hostname");
        formats.put(Z.ipv4(), "ipv4");
        formats.put(Z.ipv6(), "ipv6");
        formats.put(Z.iso().date(), "date");
        formats.put(Z.iso().time(), "time");
        formats.put(Z.iso().dateTime(), "date-time");
        formats.put(Z.iso().duration(), "duration");
        for (Map.Entry<Schema<String>, String> e : formats.entrySet()) {
            String json = Z.toJsonSchema(e.getKey());
            assertTrue(json.contains("\"format\":\"" + e.getValue() + "\""), json);
        }
        // Formats with no JSON Schema equivalent and a plain string omit "format".
        assertEquals("{" + S2020 + ",\"type\":\"string\"}", Z.toJsonSchema(Z.ulid()));
        assertEquals("{" + S2020 + ",\"type\":\"string\"}", Z.toJsonSchema(Z.string()));
    }

    @Test
    void exportsNumbersWithBoundsPerTarget() {
        Schema<Double> both = Z.number().gt(1.0).gte(2.0).lt(9.0).lte(8.0).multipleOf(0.5);
        assertEquals("{" + S2020 + ",\"exclusiveMaximum\":9,\"exclusiveMinimum\":1,\"maximum\":8,\"minimum\":2,"
                + "\"multipleOf\":0.5,\"type\":\"number\"}", Z.toJsonSchema(both));
        assertEquals("{" + S2020 + ",\"exclusiveMinimum\":1.5,\"type\":\"number\"}",
                Z.toJsonSchema(Z.number().gt(1.5)));
        // values beyond int range keep their double representation
        assertTrue(Z.toJsonSchema(Z.number().lte(3.0e9)).contains("\"maximum\":3.0E9")
                || Z.toJsonSchema(Z.number().lte(3.0e9)).contains("\"maximum\":3000000000"),
                Z.toJsonSchema(Z.number().lte(3.0e9)));
        // tighter bound wins regardless of declaration order (draft 2020-12)
        assertEquals("{" + S2020 + ",\"minimum\":5,\"type\":\"number\"}",
                Z.toJsonSchema(Z.number().gte(5.0).gte(3.0)));
        assertEquals("{" + S2020 + ",\"maximum\":3,\"type\":\"number\"}",
                Z.toJsonSchema(Z.number().lte(3.0).lte(5.0)));
        assertEquals("{" + S2020 + ",\"exclusiveMaximum\":3,\"type\":\"number\"}",
                Z.toJsonSchema(Z.number().lt(3.0).lt(5.0)));
        // a tighter bound declared later replaces the looser one
        assertEquals("{" + S2020 + ",\"minimum\":5,\"type\":\"number\"}",
                Z.toJsonSchema(Z.number().gte(3.0).gte(5.0)));
        assertEquals("{" + S2020 + ",\"maximum\":3,\"type\":\"number\"}",
                Z.toJsonSchema(Z.number().lte(5.0).lte(3.0)));
        assertEquals("{" + S2020 + ",\"type\":\"integer\"}", Z.toJsonSchema(Z.int32()));
        assertEquals("{" + S2020 + ",\"type\":\"number\"}", Z.toJsonSchema(Z.float32()));

        for (JsonSchemaTarget t : List.of(JsonSchemaTarget.DRAFT_04, JsonSchemaTarget.OPENAPI_3_0)) {
            String prefix = t == JsonSchemaTarget.DRAFT_04
                    ? "{\"$schema\":\"http://json-schema.org/draft-04/schema#\","
                    : "{";
            assertEquals(prefix + "\"exclusiveMinimum\":true,\"minimum\":1.5,\"type\":\"number\"}",
                    Z.toJsonSchema(Z.number().gt(1.5), target(t)));
            assertEquals(prefix + "\"maximum\":7,\"type\":\"number\"}",
                    Z.toJsonSchema(Z.number().lte(7.0), target(t)));
            assertEquals(prefix + "\"exclusiveMaximum\":true,\"maximum\":7,\"type\":\"number\"}",
                    Z.toJsonSchema(Z.number().lt(7.0), target(t)));
            // an inclusive bound at the same value as an existing bound is ignored
            assertEquals(prefix + "\"exclusiveMinimum\":true,\"minimum\":2,\"type\":\"number\"}",
                    Z.toJsonSchema(Z.number().gt(2.0).gte(2.0), target(t)));
            // a looser bound never replaces a tighter one
            assertEquals(prefix + "\"minimum\":5,\"type\":\"number\"}",
                    Z.toJsonSchema(Z.number().gte(5.0).gte(3.0), target(t)));
            assertEquals(prefix + "\"maximum\":3,\"type\":\"number\"}",
                    Z.toJsonSchema(Z.number().lte(3.0).lte(5.0), target(t)));
            assertEquals(prefix + "\"maximum\":3,\"type\":\"number\"}",
                    Z.toJsonSchema(Z.number().lte(5.0).lte(3.0), target(t)));
            assertEquals(prefix + "\"exclusiveMinimum\":true,\"minimum\":2,\"type\":\"number\"}",
                    Z.toJsonSchema(Z.number().gte(2.0).gt(2.0), target(t)));
            assertEquals(prefix + "\"exclusiveMaximum\":true,\"maximum\":4,\"type\":\"number\"}",
                    Z.toJsonSchema(Z.number().lte(4.0).lt(4.0), target(t)));
            // a tighter bound replaces a looser one and clears the exclusive flag
            assertEquals(prefix + "\"minimum\":5,\"type\":\"number\"}",
                    Z.toJsonSchema(Z.number().gt(3.0).gte(5.0), target(t)));
        }
    }

    @Test
    void int64IsUnrepresentableButOtherIntegersAreFine() {
        assertThrows(ZodExportException.class, () -> Z.toJsonSchema(Z.int64()));
        assertEquals("{" + S2020 + ",\"type\":\"integer\"}", Z.toJsonSchema(Z.int16()));
    }

    @Test
    void exportsBytesBooleanNullLiteralEnumAndNever() {
        assertEquals("{" + S2020 + ",\"contentEncoding\":\"base64\",\"type\":\"string\"}", Z.toJsonSchema(Z.bytes()));
        assertEquals("{" + S2020 + ",\"type\":\"null\"}", Z.toJsonSchema(Z.nullValue()));
        assertEquals("{" + S2020 + ",\"const\":\"x\"}", Z.toJsonSchema(Z.literal("x")));
        assertEquals("{" + S2020 + ",\"enum\":[1,2,3]}", Z.toJsonSchema(Z.literal(1, 2, 3)));
        assertEquals("{" + S2020 + ",\"enum\":[\"A\",\"B\"]}", Z.toJsonSchema(Z.enumeration("A", "B")));
        assertEquals("{" + S2020 + ",\"not\":{}}", Z.toJsonSchema(Z.never()));
        // any / json / custom have no constraints; the exporter yields an empty schema (and thus no $schema)
        assertEquals("{}", Z.toJsonSchema(Z.any()));
        assertEquals("{}", Z.toJsonSchema(Z.json()));
        assertEquals("{}", Z.toJsonSchema(Z.custom(String.class, v -> true)));
    }

    @Test
    void nanIsUnrepresentable() {
        assertThrows(ZodExportException.class, () -> Z.toJsonSchema(Z.nan()));
        assertEquals("{}", Z.toJsonSchema(Z.nan(),
                JsonSchemaOptions.defaults().withUnrepresentable(UnrepresentablePolicy.ANY)));
    }

    @Test
    void unrepresentableKindsReportReasonAndPathThroughHandler() {
        List<String> seen = new ArrayList<>();
        JsonSchemaOptions opts = JsonSchemaOptions.defaults().withUnrepresentableHandler((s, path, reason) -> {
            seen.add(path + "=" + reason);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("x-unrepresentable", reason);
            return m;
        });
        Schema<?> obj = Z.object(b -> b
                .field("big", Z.bigInt())
                .field("when", Z.date())
                .field("set", Z.set(Z.string()))
                .field("map", Z.map(Z.string(), Z.string()))
                .field("tr", Z.string().transform(String::length))
                .field("nan", Z.nan())
                .field("long", Z.int64()));
        String json = Z.toJsonSchema(obj, opts);
        assertEquals(List.of(
                ".big=node kind BIG_INT",
                ".when=node kind DATE",
                ".set=node kind SET",
                ".map=node kind MAP",
                ".tr=node kind TRANSFORM",
                ".nan=nan",
                ".long=int64"), seen);
        assertTrue(json.contains("\"big\":{\"x-unrepresentable\":\"node kind BIG_INT\"}"), json);

        ZodExportException ex = assertThrows(ZodExportException.class, () -> Z.toJsonSchema(obj));
        assertEquals("Unrepresentable node kind BIG_INT at \".big\"", ex.getMessage());
    }

    @Test
    void exportsArraysAndTuplesForEveryTarget() {
        assertEquals("{" + S2020 + ",\"items\":{\"type\":\"string\"},\"maxItems\":4,\"minItems\":2,\"type\":\"array\"}",
                Z.toJsonSchema(Z.array(Z.string()).min(2).max(4)));
        assertEquals("{" + S2020 + ",\"items\":{\"type\":\"string\"},\"maxItems\":3,\"minItems\":3,\"type\":\"array\"}",
                Z.toJsonSchema(Z.array(Z.string()).length(3)));

        // empty tuple, with and without rest
        assertEquals("{" + S2020 + ",\"maxItems\":0,\"type\":\"array\"}", Z.toJsonSchema(Z.tuple()));
        assertEquals("{" + S2020 + ",\"items\":{\"type\":\"boolean\"},\"type\":\"array\"}",
                Z.toJsonSchema(Z.tuple().rest(Z.bool())));

        Schema<?> fixed = Z.tuple(Z.string(), Z.integer());
        Schema<?> withRest = Z.tuple(Z.string(), Z.integer()).rest(Z.bool());

        assertEquals("{" + S2020 + ",\"maxItems\":2,\"minItems\":2,\"prefixItems\":[{\"type\":\"string\"},"
                + "{\"type\":\"integer\"}],\"type\":\"array\"}", Z.toJsonSchema(fixed));
        assertEquals("{" + S2020 + ",\"items\":{\"type\":\"boolean\"},\"minItems\":2,\"prefixItems\":["
                + "{\"type\":\"string\"},{\"type\":\"integer\"}],\"type\":\"array\"}", Z.toJsonSchema(withRest));
        assertEquals("{\"items\":{\"type\":\"boolean\"},\"minItems\":2,\"prefixItems\":[{\"type\":\"string\"},"
                + "{\"type\":\"integer\"}],\"type\":\"array\"}", Z.toJsonSchema(withRest, target(JsonSchemaTarget.OPENAPI_3_1)));

        assertEquals("{\"$schema\":\"http://json-schema.org/draft-07/schema#\",\"items\":[{\"type\":\"string\"},"
                + "{\"type\":\"integer\"}],\"maxItems\":2,\"minItems\":2,\"type\":\"array\"}",
                Z.toJsonSchema(fixed, target(JsonSchemaTarget.DRAFT_07)));
        assertEquals("{\"$schema\":\"http://json-schema.org/draft-04/schema#\",\"additionalItems\":{\"type\":\"boolean\"},"
                + "\"items\":[{\"type\":\"string\"},{\"type\":\"integer\"}],\"minItems\":2,\"type\":\"array\"}",
                Z.toJsonSchema(withRest, target(JsonSchemaTarget.DRAFT_04)));

        assertEquals("{\"items\":{\"anyOf\":[{\"type\":\"string\"},{\"type\":\"integer\"}]},\"maxItems\":2,"
                + "\"minItems\":2,\"type\":\"array\"}", Z.toJsonSchema(fixed, target(JsonSchemaTarget.OPENAPI_3_0)));
        assertEquals("{\"items\":{\"anyOf\":[{\"type\":\"string\"},{\"type\":\"integer\"},{\"type\":\"boolean\"}]},"
                + "\"minItems\":2,\"type\":\"array\"}", Z.toJsonSchema(withRest, target(JsonSchemaTarget.OPENAPI_3_0)));
    }

    @Test
    void exportsRecordsAndPropertyNames() {
        assertEquals("{" + S2020 + ",\"additionalProperties\":{\"type\":\"integer\"},\"type\":\"object\"}",
                Z.toJsonSchema(Z.record(Z.string(), Z.integer())));
        // non plain-string keys produce propertyNames on dialects that support it
        Schema<?> keyed = Z.record(Z.string().min(2), Z.integer());
        assertEquals("{" + S2020 + ",\"additionalProperties\":{\"type\":\"integer\"},"
                + "\"propertyNames\":{\"minLength\":2,\"type\":\"string\"},\"type\":\"object\"}", Z.toJsonSchema(keyed));
        assertEquals("{\"$schema\":\"http://json-schema.org/draft-07/schema#\",\"additionalProperties\":"
                + "{\"type\":\"integer\"},\"propertyNames\":{\"minLength\":2,\"type\":\"string\"},\"type\":\"object\"}",
                Z.toJsonSchema(keyed, target(JsonSchemaTarget.DRAFT_07)));
        assertEquals("{\"additionalProperties\":{\"type\":\"integer\"},\"propertyNames\":{\"minLength\":2,"
                + "\"type\":\"string\"},\"type\":\"object\"}", Z.toJsonSchema(keyed, target(JsonSchemaTarget.OPENAPI_3_1)));
        // draft-04 / OpenAPI 3.0 have no propertyNames
        assertEquals("{\"$schema\":\"http://json-schema.org/draft-04/schema#\",\"additionalProperties\":"
                + "{\"type\":\"integer\"},\"type\":\"object\"}", Z.toJsonSchema(keyed, target(JsonSchemaTarget.DRAFT_04)));
        // single-keyword key schemas that are not {"type":"string"} are still emitted
        assertEquals("{" + S2020 + ",\"additionalProperties\":{\"type\":\"integer\"},"
                + "\"propertyNames\":{\"enum\":[\"a\",\"b\"]},\"type\":\"object\"}",
                Z.toJsonSchema(Z.record(Z.enumeration("a", "b"), Z.integer())));
        assertEquals("{\"additionalProperties\":{\"type\":\"integer\"},\"type\":\"object\"}",
                Z.toJsonSchema(keyed, target(JsonSchemaTarget.OPENAPI_3_0)));
    }

    @Test
    void exportsObjectsRequiredAndUnknownKeyModes() {
        Schema<?> base = Z.object(b -> b
                .field("b", Z.string())
                .field("a", Z.integer())
                .field("o", Z.string().optional())
                .field("n", Z.string().nullish())
                .field("p", Z.string().prefault("x"))
                .field("c", Z.string().catchValue("y"))
                .field("d", Z.string().defaultValue("z")));
        String out = Z.toJsonSchema(base);
        assertTrue(out.contains("\"required\":[\"a\",\"b\",\"d\"]"), out);
        assertTrue(out.contains("\"additionalProperties\":false"), out);
        String in = Z.toJsonSchema(base, JsonSchemaOptions.defaults().withIO(SchemaIO.INPUT));
        assertTrue(in.contains("\"required\":[\"a\",\"b\"]"), in);
        assertTrue(!in.contains("additionalProperties"), in);

        assertEquals("{" + S2020 + ",\"additionalProperties\":false,\"type\":\"object\"}",
                Z.toJsonSchema(Z.object(b -> { }).strict()));
        assertEquals("{" + S2020 + ",\"type\":\"object\"}", Z.toJsonSchema(Z.object(b -> { }).loose()));
        assertEquals("{" + S2020 + ",\"additionalProperties\":false,\"type\":\"object\"}",
                Z.toJsonSchema(Z.object(b -> { }).strip()));
        assertEquals("{" + S2020 + ",\"type\":\"object\"}",
                Z.toJsonSchema(Z.object(b -> { }).strip(), JsonSchemaOptions.defaults().withIO(SchemaIO.INPUT)));
        assertEquals("{" + S2020 + ",\"additionalProperties\":{\"type\":\"string\"},\"properties\":{\"k\":{\"type\":"
                + "\"integer\"}},\"required\":[\"k\"],\"type\":\"object\"}",
                Z.toJsonSchema(Z.object(b -> b.field("k", Z.integer())).catchall(Z.string())));
    }

    @Test
    void exportsUnionsDiscriminatedUnionsAndIntersections() {
        assertEquals("{" + S2020 + ",\"anyOf\":[{\"type\":\"string\"},{\"type\":\"integer\"}]}",
                Z.toJsonSchema(Z.union(Z.string(), Z.integer())));
        assertEquals("{" + S2020 + ",\"oneOf\":[{\"type\":\"string\"},{\"type\":\"integer\"}]}",
                Z.toJsonSchema(Z.xor(Z.string(), Z.integer())));

        ObjectNode cat = Z.object(b -> b.field("kind", Z.literal("cat")));
        ObjectNode dog = Z.object(b -> b.field("kind", Z.literal("dog")));
        Schema<?> du = Z.discriminatedUnion("kind", cat, dog);
        String d2020 = Z.toJsonSchema(du);
        assertTrue(d2020.contains("\"oneOf\":["), d2020);
        assertTrue(!d2020.contains("discriminator"), d2020);
        for (JsonSchemaTarget t : List.of(JsonSchemaTarget.OPENAPI_3_0, JsonSchemaTarget.OPENAPI_3_1)) {
            String oa = Z.toJsonSchema(du, target(t));
            assertTrue(oa.contains("\"discriminator\":{\"propertyName\":\"kind\"}"), oa);
        }
        // plain xor never gets a discriminator even on OpenAPI
        assertTrue(!Z.toOpenApiSchema(Z.xor(Z.string(), Z.integer())).contains("discriminator"));

        assertEquals("{" + S2020 + ",\"allOf\":[{\"type\":\"string\"},{\"minLength\":1,\"type\":\"string\"}]}",
                Z.toJsonSchema(Z.intersection(Z.string(), Z.string().min(1))));
    }

    @Test
    void unwrapsOptionalReadonlyCatchPrefaultAndCustom() {
        assertEquals("{" + S2020 + ",\"type\":\"string\"}", Z.toJsonSchema(Z.string().optional()));
        assertEquals("{" + S2020 + ",\"type\":\"string\"}", Z.toJsonSchema(Z.string().catchValue("a")));
        assertEquals("{" + S2020 + ",\"type\":\"string\"}", Z.toJsonSchema(Z.string().prefault("a")));
        assertEquals("{" + S2020 + ",\"readOnly\":true,\"type\":\"string\"}", Z.toJsonSchema(Z.string().readonly()));
        // errors wrap nodes transparently
        assertEquals("{" + S2020 + ",\"type\":\"string\"}", Z.toJsonSchema(Z.string().error("bad")));
    }

    @Test
    void exportsNullableForEveryTarget() {
        Schema<?> s = Z.string().nullable();
        assertEquals("{" + S2020 + ",\"type\":[\"string\",\"null\"]}", Z.toJsonSchema(s));
        assertEquals("{\"nullable\":true,\"type\":\"string\"}", Z.toJsonSchema(s, target(JsonSchemaTarget.OPENAPI_3_0)));
        // nullable of a type-less schema becomes anyOf with null
        assertEquals("{" + S2020 + ",\"anyOf\":[{\"const\":\"a\"},{\"type\":\"null\"}]}",
                Z.toJsonSchema(Z.literal("a").nullable()));
        // null schema (as a nullable node)
        assertEquals("{" + S2020 + ",\"type\":\"null\"}", Z.toJsonSchema(Z.nullSchema()));
        assertEquals("{\"enum\":[null],\"nullable\":true,\"type\":\"string\"}",
                Z.toJsonSchema(Z.nullSchema(), target(JsonSchemaTarget.OPENAPI_3_0)));
        assertEquals("{" + S2020 + ",\"type\":[\"string\",\"null\"]}", Z.toJsonSchema(Z.string().nullish()));
    }

    @Test
    void exportsDefaults() {
        assertEquals("{" + S2020 + ",\"default\":\"x\",\"type\":\"string\"}",
                Z.toJsonSchema(Z.string().defaultValue("x")));
        // dynamic defaults do not produce a "default" keyword
        assertEquals("{" + S2020 + ",\"type\":\"string\"}", Z.toJsonSchema(Z.string().defaultFn(() -> "x")));
        // non JSON representable default values are unrepresentable
        Schema<Object> weird = Z.any().defaultValue(Double.NaN);
        assertThrows(ZodExportException.class, () -> Z.toJsonSchema(weird));
        assertEquals("{}", Z.toJsonSchema(weird,
                JsonSchemaOptions.defaults().withUnrepresentable(UnrepresentablePolicy.ANY)));
    }

    @Test
    void exportsPipesAndCodecsDependingOnIO() {
        Schema<?> pipe = Z.string().pipe(Z.integer());
        JsonSchemaOptions in = JsonSchemaOptions.defaults().withIO(SchemaIO.INPUT);
        assertEquals("{" + S2020 + ",\"type\":\"integer\"}", Z.toJsonSchema(pipe));
        assertEquals("{" + S2020 + ",\"type\":\"string\"}", Z.toJsonSchema(pipe, in));

        // when the pipe input is a transform the output side is used even for INPUT
        Schema<?> viaTransform = Z.string().transform(String::length).pipe(Z.integer());
        assertEquals("{" + S2020 + ",\"type\":\"integer\"}", Z.toJsonSchema(viaTransform, in));

        Schema<?> codec = Z.codec(Z.string(), Z.integer(), Integer::parseInt, String::valueOf);
        assertEquals("{" + S2020 + ",\"type\":\"integer\"}", Z.toJsonSchema(codec));
        assertEquals("{" + S2020 + ",\"type\":\"string\"}", Z.toJsonSchema(codec, in));
    }

    @Test
    void lazyResolvesToUnderlyingSchema() {
        Schema<String> lazy = Z.lazy(Z::string);
        assertEquals("{" + S2020 + ",\"type\":\"string\"}", Z.toJsonSchema(lazy));
    }

    static class Holder {
        Schema<Map<String, Object>> schema;
    }

    @Test
    void cyclesUseDialectSpecificDefinitionContainers() {
        Holder holder = new Holder();
        Schema<Map<String, Object>> self = Z.lazy(() -> holder.schema);
        holder.schema = Z.object(b -> b.field("next", self.optional())).meta(m -> m.id("Node"));

        String d07 = Z.toJsonSchema(holder.schema, target(JsonSchemaTarget.DRAFT_07));
        assertTrue(d07.contains("\"definitions\":{\"Node\":"), d07);
        assertTrue(d07.contains("\"$ref\":\"#/definitions/Node\""), d07);
        String d04 = Z.toJsonSchema(holder.schema, target(JsonSchemaTarget.DRAFT_04));
        assertTrue(d04.contains("\"definitions\":{\"Node\":"), d04);
        String o30 = Z.toOpenApiSchema(holder.schema, target(JsonSchemaTarget.OPENAPI_3_0));
        assertTrue(o30.contains("\"components\":{\"schemas\":{\"Node\":"), o30);
        assertTrue(o30.contains("\"$ref\":\"#/components/schemas/Node\""), o30);
        String o31 = Z.toOpenApiSchema(holder.schema);
        assertTrue(o31.contains("\"$defs\":{\"Node\":"), o31);
        assertTrue(o31.contains("\"$ref\":\"#/components/schemas/Node\""), o31);
        assertTrue(!o31.contains("$schema"), o31);

        String mapped = Z.toJsonSchema(holder.schema,
                JsonSchemaOptions.defaults().withUriMapper(id -> "https://example.com/" + id + ".json"));
        assertTrue(mapped.contains("\"$ref\":\"https://example.com/Node.json\""), mapped);
    }

    @Test
    void anonymousCyclesGetGeneratedNamesAndCanThrow() {
        Holder holder = new Holder();
        Schema<Map<String, Object>> self = Z.lazy(() -> holder.schema);
        holder.schema = Z.object(b -> b.field("next", self.optional()));

        String json = Z.toJsonSchema(holder.schema);
        assertTrue(json.contains("\"$ref\":\"#/$defs/__schema0\""), json);
        assertTrue(json.contains("\"$defs\":{\"__schema0\":"), json);

        ZodExportException ex = assertThrows(ZodExportException.class, () -> Z.toJsonSchema(
                holder.schema, JsonSchemaOptions.defaults().withCycles(CyclesPolicy.THROW)));
        assertEquals("Cycle detected for schema \"__schema0\"", ex.getMessage());
    }

    @Test
    void reusedSchemasBecomeRefsOnlyWhenRequested() {
        Schema<?> shared = Z.object(b -> b.field("x", Z.integer()));
        Schema<?> root = Z.object(b -> b.field("a", shared).field("b", shared));

        String inline = Z.toJsonSchema(root);
        assertTrue(!inline.contains("$ref"), inline);

        JsonSchemaOptions ref = JsonSchemaOptions.defaults().withReused(ReusedPolicy.REF);
        String refd = Z.toJsonSchema(root, ref);
        assertTrue(refd.contains("\"a\":{\"$ref\":\"#/$defs/__schema0\"}"), refd);
        assertTrue(refd.contains("\"b\":{\"$ref\":\"#/$defs/__schema0\"}"), refd);
        assertTrue(refd.contains("\"$defs\":{\"__schema0\":{"), refd);

        String d07 = Z.toJsonSchema(root, ref.withTarget(JsonSchemaTarget.DRAFT_07));
        assertTrue(d07.contains("\"$ref\":\"#/definitions/__schema0\""), d07);
        String oa = Z.toJsonSchema(root, ref.withTarget(JsonSchemaTarget.OPENAPI_3_1));
        assertTrue(oa.contains("\"$ref\":\"#/components/schemas/__schema0\""), oa);
    }

    @Test
    void idSchemasAreHoistedIntoDefinitionsEvenWhenInlined() {
        Schema<String> email = Z.email().meta(m -> m.id("Email"));
        Schema<?> pair = Z.object(b -> b.field("a", email).field("b", email));
        String json = Z.toJsonSchema(pair);
        assertTrue(json.contains("\"$defs\":{\"Email\":{\"format\":\"email\",\"type\":\"string\"}}"), json);
        assertTrue(json.contains("\"a\":{\"format\":\"email\",\"type\":\"string\"}"), json);
    }

    @Test
    void refSiblingsAreWrappedInAllOfOnLegacyDialects() {
        Schema<String> email = Z.email();
        Schema<?> root = Z.object(b -> b
                .field("d", email.defaultValue("a@b.c"))
                .field("n", email.nullable()));
        JsonSchemaOptions ref = JsonSchemaOptions.defaults().withReused(ReusedPolicy.REF);

        String d07 = Z.toJsonSchema(root, ref.withTarget(JsonSchemaTarget.DRAFT_07));
        assertTrue(d07.contains("\"d\":{\"allOf\":[{\"$ref\":\"#/definitions/__schema0\"}],\"default\":\"a@b.c\"}"), d07);
        assertTrue(d07.contains("\"n\":{\"anyOf\":[{\"$ref\":\"#/definitions/__schema0\"},{\"type\":\"null\"}]}"), d07);

        String o30 = Z.toJsonSchema(root, ref.withTarget(JsonSchemaTarget.OPENAPI_3_0));
        assertTrue(o30.contains("\"d\":{\"allOf\":[{\"$ref\":\"#/components/schemas/__schema0\"}],\"default\":\"a@b.c\"}"), o30);
        assertTrue(o30.contains("\"n\":{\"allOf\":[{\"$ref\":\"#/components/schemas/__schema0\"}],\"nullable\":true}"), o30);

        // modern dialects keep $ref siblings
        String d2020 = Z.toJsonSchema(root, ref);
        assertTrue(d2020.contains("\"d\":{\"$ref\":\"#/$defs/__schema0\",\"default\":\"a@b.c\"}"), d2020);
    }

    @Test
    void metadataProviderMergesExternalMetadata() {
        Schema<String> s = Z.string().meta(m -> m.title("own").custom("a", 1).readOnly(true));
        Meta ext = new Meta("", "ext", "extdesc", List.of("ex"), true, false, Map.of("b", 2));
        String json = Z.toJsonSchema(s, JsonSchemaOptions.defaults().withMetadataProvider(x -> Optional.of(ext)));
        assertEquals("{" + S2020 + ",\"a\":1,\"b\":2,\"deprecated\":true,\"description\":\"extdesc\","
                + "\"examples\":[\"ex\"],\"readOnly\":true,\"title\":\"ext\",\"type\":\"string\"}", json);

        // empty external metadata keeps the base values
        Meta empty = Meta.EMPTY;
        Schema<String> base = Z.string().meta(m -> m.title("own").description("d").examples("e"));
        String kept = Z.toJsonSchema(base, JsonSchemaOptions.defaults().withMetadataProvider(x -> Optional.of(empty)));
        assertEquals("{" + S2020 + ",\"description\":\"d\",\"examples\":[\"e\"],\"title\":\"own\",\"type\":\"string\"}", kept);

        // an empty Optional or a null result leaves the metadata untouched
        assertEquals("{" + S2020 + ",\"type\":\"string\"}", Z.toJsonSchema(Z.string(),
                JsonSchemaOptions.defaults().withMetadataProvider(x -> Optional.empty())));
        assertEquals("{" + S2020 + ",\"type\":\"string\"}", Z.toJsonSchema(Z.string(),
                JsonSchemaOptions.defaults().withMetadataProvider(x -> null)));
    }

    @Test
    void overrideHookRunsForBuiltNodesButNotForPassthroughWrappers() {
        List<String> paths = new ArrayList<>();
        JsonSchemaOptions opts = JsonSchemaOptions.defaults().withOverride((schema, path, js) -> {
            paths.add(path);
            js.put("x-path", path);
        });
        Schema<?> obj = Z.object(b -> b.field("a", Z.string().optional()));
        String json = Z.toJsonSchema(obj, opts);
        assertEquals(List.of(".a", ""), paths);
        assertTrue(json.contains("\"a\":{\"type\":\"string\",\"x-path\":\".a\"}"), json);
        assertTrue(json.contains("\"x-path\":\"\""), json);
    }

    record Pt(int x, String label) {}

    @Test
    void exportsStructsLikeObjects() {
        Schema<?> struct = Z.struct(Pt.class, s -> {
            s.field(Pt::x, Z.integer());
            s.field(Pt::label, Z.string());
        });
        String json = Z.toJsonSchema(struct);
        assertTrue(json.contains("\"properties\":{\"label\":{\"type\":\"string\"},\"x\":{\"type\":\"integer\"}}"), json);
        assertTrue(json.contains("\"required\":[\"label\",\"x\"]"), json);
        assertTrue(json.contains("\"type\":\"object\""), json);
    }

    @Test
    void bigDecimalExportsAsPlainNumberAndEmptyLiteralHasNoConstraint() {
        assertEquals("{" + S2020 + ",\"type\":\"number\"}", Z.toJsonSchema(Z.bigDecimal()));
        assertEquals("{}", Z.toJsonSchema(Z.literal(new String[0])));
    }

    @Test
    void codecWithoutOutputSchemaExportsEmptySchema() {
        Schema<?> codec = Z.<String, Integer>codec(Z.string(), null, Integer::parseInt, String::valueOf);
        assertEquals("{}", Z.toJsonSchema(codec));
        assertEquals("{" + S2020 + ",\"type\":\"string\"}",
                Z.toJsonSchema(codec, JsonSchemaOptions.defaults().withIO(SchemaIO.INPUT)));
    }

    @Test
    void wrapperIdsAndReusedNullablesAreHoistedIntoDefinitions() {
        // id on the optional wrapper: the passthrough result is not registered twice
        Schema<?> wrapped = Z.string().optional().meta(m -> m.id("Opt"));
        Schema<?> holder = Z.object(b -> b.field("f", wrapped));
        String json = Z.toJsonSchema(holder);
        assertTrue(json.contains("\"$defs\":{\"Opt\":{\"type\":\"string\"}}"), json);
        assertTrue(json.contains("\"f\":{\"type\":\"string\"}"), json);

        // a reused lazy (no id) is a passthrough with a generated name
        Schema<String> lazy = Z.lazy(Z::string);
        Schema<?> pair = Z.object(b -> b.field("a", lazy).field("b", lazy));
        String refd = Z.toJsonSchema(pair, JsonSchemaOptions.defaults().withReused(ReusedPolicy.REF));
        assertTrue(refd.contains("\"a\":{\"$ref\":\"#/$defs/__schema0\"}"), refd);
        assertTrue(refd.contains("\"$defs\":{\"__schema0\":{\"type\":\"string\"}}"), refd);
    }

    @Test
    void draft04AlsoWrapsRefSiblingsInAllOf() {
        Schema<String> shared = Z.email();
        Schema<?> root = Z.object(b -> b.field("a", shared.defaultValue("x")).field("b", shared));
        String json = Z.toJsonSchema(root, JsonSchemaOptions.target(JsonSchemaTarget.DRAFT_04)
                .withReused(ReusedPolicy.REF));
        assertTrue(json.contains("\"a\":{\"allOf\":[{\"$ref\":\"#/definitions/__schema0\"}],\"default\":\"x\"}"), json);
    }

    @Test
    void metadataMergeCombinesFlagsFromBothSides() {
        Schema<String> s = Z.string().meta(m -> m.deprecated(true));
        Meta ro = new Meta("", "", "", List.of(), false, true, Map.of());
        String json = Z.toJsonSchema(s, JsonSchemaOptions.defaults().withMetadataProvider(x -> Optional.of(ro)));
        assertEquals("{" + S2020 + ",\"deprecated\":true,\"readOnly\":true,\"type\":\"string\"}", json);
    }

    @Test
    void everythingAtOnceIsDeterministic() {
        Schema<?> s = Z.object(b -> b
                .field("z", Z.array(Z.union(Z.string(), Z.integer())))
                .field("a", Z.record(Z.string(), Z.bool().nullable())));
        assertEquals(Z.toJsonSchema(s), Z.toJsonSchema(s));
    }
}
