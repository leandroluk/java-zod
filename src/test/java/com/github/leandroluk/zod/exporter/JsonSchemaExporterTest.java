package com.github.leandroluk.zod.exporter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.JsonSchemaOptions;
import com.github.leandroluk.zod.JsonSchemaTarget;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.TestRegistrySupport;
import com.github.leandroluk.zod.Z;
import com.github.leandroluk.zod.ZodExportException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

// @spec REQ-EXP-001
// @spec REQ-EXP-002
// @spec REQ-EXP-003
// @spec REQ-EXP-004
// @spec REQ-EXP-007
class JsonSchemaExporterTest {

    @AfterEach
    void tearDown() {
        TestRegistrySupport.reset();
    }

    @Test
    void exportsDialectsForTupleNullableAndBounds() {
        Schema<?> schema = Z.object(b -> b
                .field("pair", Z.tuple(Z.string(), Z.integer()).rest(Z.bool()))
                .field("nick", Z.string().nullable())
                .field("score", Z.number().gt(0.0).lte(10.0))
        );

        String draft2020 = Z.toJsonSchema(schema);
        assertTrue(draft2020.contains("\"https://json-schema.org/draft/2020-12/schema\""));
        assertTrue(draft2020.contains("\"prefixItems\""));
        assertTrue(draft2020.contains("\"exclusiveMinimum\":0"));
        assertTrue(draft2020.contains("[\"string\",\"null\"]"));

        String draft07 = Z.toJsonSchema(schema, JsonSchemaOptions.target(JsonSchemaTarget.DRAFT_07));
        assertTrue(draft07.contains("\"http://json-schema.org/draft-07/schema#\""));
        assertTrue(draft07.contains("\"additionalItems\":{\"type\":\"boolean\"}"));

        String draft04 = Z.toJsonSchema(schema, JsonSchemaOptions.target(JsonSchemaTarget.DRAFT_04));
        assertTrue(draft04.contains("\"http://json-schema.org/draft-04/schema#\""));
        assertTrue(draft04.contains("\"exclusiveMinimum\":true"));
        assertTrue(draft04.contains("\"minimum\":0"));

        String openApi30 = Z.toOpenApiSchema(schema, JsonSchemaOptions.target(JsonSchemaTarget.OPENAPI_3_0));
        assertFalse(openApi30.contains("\"$schema\""));
        assertTrue(openApi30.contains("\"nullable\":true"));
        assertTrue(openApi30.contains("\"exclusiveMinimum\":true"));
    }

    @Test
    void handlesUnknownKeysAndInputVsOutputModes() {
        Schema<?> schema = Z.object(b -> b
                .field("role", Z.string().defaultValue("user"))
                .field("tag", Z.string().optional())
        );

        String outJson = Z.toJsonSchema(schema, JsonSchemaOptions.defaults().withIO(JsonSchemaOptions.SchemaIO.OUTPUT));
        assertTrue(outJson.contains("\"additionalProperties\":false"));
        assertTrue(outJson.contains("\"required\":[\"role\"]"));
        assertTrue(outJson.contains("\"default\":\"user\""));

        String inJson = Z.toJsonSchema(schema, JsonSchemaOptions.defaults().withIO(JsonSchemaOptions.SchemaIO.INPUT));
        assertFalse(inJson.contains("\"additionalProperties\":false"));
        assertFalse(inJson.contains("\"required\""));

        Schema<?> catchall = Z.object(b -> b.field("id", Z.string())).catchall(Z.integer());
        assertTrue(Z.toJsonSchema(catchall).contains("\"additionalProperties\":{\"type\":\"integer\"}"));
    }

    static class NodeHolder {
        Schema<Map<String, Object>> schema;
    }

    @Test
    void handlesCyclesAndReusedSchemasWithDeterministicOutput() {
        NodeHolder holder = new NodeHolder();
        Schema<Map<String, Object>> tree = Z.lazy(() -> holder.schema);
        holder.schema = Z.object(b -> b
                .field("name", Z.string())
                .field("children", Z.array(tree).optional())
        ).meta(m -> m.id("TreeNode"));

        String cyclicJson = Z.toJsonSchema(holder.schema);
        assertTrue(cyclicJson.contains("\"$defs\":{\"TreeNode\""));
        assertTrue(cyclicJson.contains("\"$ref\":\"#/$defs/TreeNode\""));
        assertEquals(cyclicJson, Z.toJsonSchema(holder.schema));

        assertThrows(ZodExportException.class, () ->
                Z.toJsonSchema(holder.schema, JsonSchemaOptions.defaults().withCycles(JsonSchemaOptions.CyclesPolicy.THROW))
        );

        Schema<String> email = Z.email().meta(m -> m.id("Email"));
        Schema<?> pair = Z.object(b -> b.field("primary", email).field("secondary", email));
        String reusedJson = Z.toJsonSchema(pair, JsonSchemaOptions.defaults().withReused(JsonSchemaOptions.ReusedPolicy.REF));
        assertTrue(reusedJson.contains("\"$defs\":{\"Email\""));
        assertTrue(reusedJson.contains("\"$ref\":\"#/$defs/Email\""));
    }

    @Test
    void enforcesUnrepresentablePolicyAcrossUnsupportedTypes() {
        List<Schema<?>> unrepresentable = List.of(
                Z.bigInt(),
                Z.int64(),
                Z.date(),
                Z.map(Z.string(), Z.string()),
                Z.set(Z.string()),
                Z.string().transform(String::length)
        );

        for (Schema<?> s : unrepresentable) {
            assertThrows(ZodExportException.class, () -> Z.toJsonSchema(s));
            String fallback = Z.toJsonSchema(
                    s,
                    JsonSchemaOptions.defaults().withUnrepresentable(JsonSchemaOptions.UnrepresentablePolicy.ANY)
            );
            assertTrue(fallback.contains("$schema") || "{}".equals(fallback));
        }
    }
}
