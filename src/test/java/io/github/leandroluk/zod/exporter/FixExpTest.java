package io.github.leandroluk.zod.exporter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leandroluk.zod.JsonSchemaOptions;
import io.github.leandroluk.zod.JsonSchemaOptions.ReusedPolicy;
import io.github.leandroluk.zod.Schema;
import io.github.leandroluk.zod.TestRegistrySupport;
import io.github.leandroluk.zod.Z;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class FixExpTest {

    @AfterEach
    void tearDown() {
        TestRegistrySupport.reset();
    }

    @SuppressWarnings("unchecked")
    private static Schema<Object> imp(String json) {
        return (Schema<Object>) JsonSchemaImporter.fromJsonSchema(json);
    }

    @Test
    void importerAppliesDefaultForAbsentOptionalProperty() {
        Schema<Object> s = imp("{\"type\":\"object\",\"properties\":{\"a\":{\"type\":\"string\",\"default\":\"x\"},"
                + "\"b\":{\"type\":\"string\"}}}");
        var r = s.safeParse(new LinkedHashMap<String, Object>());
        assertTrue(r.isSuccess());
        Map<?, ?> out = (Map<?, ?>) r.getOrThrow();
        assertEquals("x", out.get("a"));
        assertFalse(out.containsKey("b"));
    }

    @Test
    void importerEnforcesRequiredNamesNotInProperties() {
        Schema<Object> s = imp("{\"type\":\"object\",\"required\":[\"n\"]}");
        assertFalse(s.safeParse(new LinkedHashMap<String, Object>()).isSuccess());
        Map<String, Object> ok = new LinkedHashMap<>();
        ok.put("n", 1);
        assertTrue(s.safeParse(ok).isSuccess());
        Schema<Object> noType = imp("{\"required\":[\"n\"]}");
        assertFalse(noType.safeParse(new LinkedHashMap<String, Object>()).isSuccess());
    }

    @Test
    void importerStandaloneNotReportsSingleIssue() {
        Schema<Object> s = imp("{\"not\":{\"type\":\"string\"}}");
        var r = s.safeParse("abc");
        assertFalse(r.isSuccess());
        assertEquals(1, r.error().issues().size());
        assertTrue(s.safeParse(1).isSuccess());
    }

    @Test
    void graphQlLazyPreservesNullability() {
        Schema<String> lazyOpt = Z.lazy(() -> Z.string().optional());
        String sdl = Z.toGraphQLSDL(Z.object(b -> b.field("a", lazyOpt)).meta(m -> m.id("FooX")));
        assertTrue(sdl.contains("a: String\n"), sdl);
        Schema<String> lazyReq = Z.lazy(() -> Z.string());
        String sdl2 = Z.toGraphQLSDL(Z.object(b -> b.field("a", lazyReq)).meta(m -> m.id("FooY")));
        assertTrue(sdl2.contains("a: String!"), sdl2);
    }

    @Test
    @SuppressWarnings("unchecked")
    void graphQlLazyNullableRecursiveObject() {
        Schema<?>[] holder = new Schema<?>[1];
        Schema<?> node = Z.object(b -> {
            b.field("name", Z.string());
            b.field("next", Z.lazy(() -> ((Schema<Object>) holder[0]).nullable()));
        }).meta(m -> m.id("Node"));
        holder[0] = node;
        String sdl = Z.toGraphQLSDL(node);
        assertTrue(sdl.contains("next: Node\n"), sdl);
    }

    @Test
    void innerIdSurvivesWrappingInJsonSchemaAndGraphQl() {
        Schema<?> inner = Z.object(b -> b.field("x", Z.string())).meta(m -> m.id("Inner"));
        Schema<?> root = Z.object(b -> {
            b.field("a", inner.optional());
            b.field("b", inner.nullable());
        });
        String js = Z.toJsonSchema(root, JsonSchemaOptions.defaults().withReused(ReusedPolicy.REF));
        assertTrue(js.contains("#/$defs/Inner"), js);
        assertFalse(js.contains("__schema"), js);
        Schema<?> root2 = Z.object(b -> {
            b.field("a", inner.optional());
            b.field("b", inner.nullable());
        }).meta(m -> m.id("Holder"));
        String gql = Z.toGraphQLSDL(root2);
        assertTrue(gql.contains("a: Inner"), gql);
        assertTrue(gql.contains("type Inner"), gql);
    }
}
