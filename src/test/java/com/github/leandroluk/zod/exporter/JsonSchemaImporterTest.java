package com.github.leandroluk.zod.exporter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.ParseOptions;
import com.github.leandroluk.zod.ParseResult;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.TestRegistrySupport;
import com.github.leandroluk.zod.Z;
import com.github.leandroluk.zod.ZodExportException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

// @spec REQ-EXP-005
// @spec REQ-EXP-006
class JsonSchemaImporterTest {

    @AfterEach
    void tearDown() {
        TestRegistrySupport.reset();
    }

    @Test
    void importsComplexConstructsConditionalsAndRefs() {
        String raw = """
                {
                  "$defs": {
                    "Address": {
                      "type": "object",
                      "properties": {
                        "zip": { "type": "string", "minLength": 5, "maxLength": 10 }
                      },
                      "required": ["zip"],
                      "additionalProperties": false
                    }
                  },
                  "type": "object",
                  "properties": {
                    "email": { "type": "string", "format": "email" },
                    "age": { "type": "integer", "minimum": 18, "exclusiveMaximum": 120 },
                    "tags": { "type": "array", "items": { "type": "string" }, "uniqueItems": true },
                    "address": { "$ref": "#/$defs/Address" },
                    "nick": { "type": ["string", "null"] }
                  },
                  "required": ["email", "address"],
                  "additionalProperties": false
                }
                """;

        Schema<?> imported = Z.fromJsonSchema(raw);
        Map<String, Object> valid = new LinkedHashMap<>();
        valid.put("email", "alice@example.com");
        valid.put("age", 30);
        valid.put("tags", List.of("java", "zod"));
        valid.put("address", Map.of("zip", "12345"));
        valid.put("nick", null);
        ParseResult<?> res = imported.safeParse(valid);
        assertTrue(res.isSuccess(), () -> "Expected valid payload to pass, got: " + res);

        Map<String, Object> duplicateTags = new LinkedHashMap<>(valid);
        duplicateTags.put("tags", List.of("java", "java"));
        assertFalse(imported.safeParse(duplicateTags).isSuccess());

        Map<String, Object> badAge = new LinkedHashMap<>(valid);
        badAge.put("age", 120);
        assertFalse(imported.safeParse(badAge).isSuccess());
    }

    @Test
    void rejectsUnsupportedKeywordsAndRemoteRefs() {
        assertThrows(ZodExportException.class, () ->
                Z.fromJsonSchema("{\"type\":\"object\",\"patternProperties\":{\"^S_\":{\"type\":\"string\"}}}")
        );
        assertThrows(ZodExportException.class, () ->
                Z.fromJsonSchema("{\"type\":\"array\",\"contains\":{\"type\":\"number\"}}")
        );
        assertThrows(ZodExportException.class, () ->
                Z.fromJsonSchema("{\"$ref\":\"https://example.com/user.json\"}")
        );
    }

    @Test
    void roundTripsTenSchemaCorpus() {
        record CorpusCase(Schema<?> schema, List<Object> validInputs, List<Object> invalidInputs) {}

        List<CorpusCase> corpus = List.of(
                new CorpusCase(Z.string().min(2).max(5), List.of("hi", "hello"), List.of("a", "toolong")),
                new CorpusCase(Z.email(), List.of("a@b.com"), List.of("not-an-email")),
                new CorpusCase(Z.integer().gte(1).lte(10), List.of(1, 10), List.of(0, 11)),
                new CorpusCase(Z.number().multipleOf(0.5), List.of(1.5, 2.0), List.of(1.2)),
                new CorpusCase(Z.bool(), List.of(true, false), List.of("true", 1)),
                new CorpusCase(Z.enumeration("RED", "GREEN"), List.of("RED"), List.of("BLUE")),
                new CorpusCase(Z.array(Z.integer()).min(1).max(2), List.of(List.of(1), List.of(1, 2)), List.of(List.of(), List.of(1, 2, 3))),
                new CorpusCase(Z.tuple(Z.string(), Z.bool()), List.of(List.of("a", true)), List.of(List.of("a"), List.of(1, true))),
                new CorpusCase(Z.string().nullable(), Arrays.asList("ok", nullVal()), List.of(123)),
                new CorpusCase(
                        Z.object(b -> b.field("id", Z.uuid()).field("count", Z.integer().min(0))).strict(),
                        List.of(Map.of("id", "550e8400-e29b-41d4-a716-446655440000", "count", 3)),
                        List.of(Map.of("id", "bad-uuid", "count", 3), Map.of("id", "550e8400-e29b-41d4-a716-446655440000", "count", 3, "extra", 1))
                )
        );

        assertEquals(10, corpus.size());
        for (CorpusCase c : corpus) {
            String exported = Z.toJsonSchema(c.schema());
            Schema<?> reimported = Z.fromJsonSchema(exported);
            for (Object ok : c.validInputs()) {
                assertTrue(c.schema().safeParse(ok, ParseOptions.defaults()).isSuccess());
                assertTrue(reimported.safeParse(ok, ParseOptions.defaults()).isSuccess(), "Expected valid round-trip for " + ok + " in " + exported);
            }
            for (Object bad : c.invalidInputs()) {
                assertFalse(c.schema().safeParse(bad).isSuccess());
                assertFalse(reimported.safeParse(bad).isSuccess(), "Expected invalid round-trip for " + bad + " in " + exported);
            }
        }
    }

    private static Object nullVal() {
        return null;
    }
}
