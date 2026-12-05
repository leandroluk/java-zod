package com.github.leandroluk.zod.exporter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.ParseResult;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.TestRegistrySupport;
import com.github.leandroluk.zod.Z;
import com.github.leandroluk.zod.ZodExportException;
import com.github.leandroluk.zod.ZodJsonException;
import com.github.leandroluk.zod.schema.EnumSchema;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class CovExporterJsonSchemaImporterTest {

    @AfterEach
    void tearDown() {
        TestRegistrySupport.reset();
    }

    private static Schema<?> imp(String json) {
        return JsonSchemaImporter.fromJsonSchema(json);
    }

    private static boolean ok(Schema<?> schema, Object value) {
        return schema.safeParse(value).isSuccess();
    }

    private static List<String> messages(Schema<?> schema, Object value) {
        ParseResult<?> r = schema.safeParse(value);
        assertFalse(r.isSuccess());
        List<String> out = new ArrayList<>();
        ((ParseResult.Failure<?>) r).error().issues().forEach(i -> out.add(i.message()));
        return out;
    }

    private static ZodExportException fails(String json) {
        return assertThrows(ZodExportException.class, () -> imp(json));
    }

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    // ---------------------------------------------------------------- root

    @Test
    void rootBooleansAndInvalidRoots() {
        assertTrue(ok(imp("true"), "anything"));
        assertFalse(ok(imp("false"), "anything"));
        assertEquals("JSON Schema root must be a JSON object or boolean", fails("42").getMessage());
        assertEquals("JSON Schema root must be a JSON object or boolean", fails("[]").getMessage());
        assertThrows(NullPointerException.class, () -> JsonSchemaImporter.fromJsonSchema((String) null));
        assertThrows(NullPointerException.class, () -> JsonSchemaImporter.fromJsonSchema((byte[]) null));
        assertThrows(ZodJsonException.class, () -> imp("{"));
    }

    @Test
    void importsFromUtf8Bytes() {
        Schema<?> s = JsonSchemaImporter.fromJsonSchema("{\"type\":\"string\",\"minLength\":2}".getBytes(StandardCharsets.UTF_8));
        assertTrue(ok(s, "ab"));
        assertFalse(ok(s, "a"));
        assertTrue(ok(Z.fromJsonSchema("true".getBytes(StandardCharsets.UTF_8)), 1));
    }

    @Test
    void emptySchemaAcceptsAnything() {
        Schema<?> s = imp("{}");
        assertTrue(ok(s, 1));
        assertTrue(ok(s, "x"));
        assertTrue(ok(s, null));
        // a document with only unknown keywords also accepts anything
        assertTrue(ok(imp("{\"$comment\":\"hi\"}"), List.of()));
    }

    // ------------------------------------------------------------ unsupported

    @Test
    void everyUnsupportedKeywordIsRejectedWithItsPath() {
        for (String kw : List.of("patternProperties", "contains", "minContains", "maxContains", "dependentSchemas",
                "dependentRequired", "dependencies", "unevaluatedProperties", "unevaluatedItems", "$dynamicRef",
                "$recursiveRef", "$anchor")) {
            assertEquals("Unsupported JSON Schema keyword \"" + kw + "\" at \"#\"",
                    fails("{\"" + kw + "\":{}}").getMessage());
        }
        assertEquals("Unsupported JSON Schema keyword \"contains\" at \"#.a\"",
                fails("{\"properties\":{\"a\":{\"contains\":{}}}}").getMessage());
    }

    @Test
    void invalidNodesAndRefs() {
        assertEquals("Invalid JSON Schema node at \"#.a\"", fails("{\"properties\":{\"a\":5}}").getMessage());
        assertEquals("Invalid JSON Schema node at \"#[]\"", fails("{\"type\":\"array\",\"items\":\"x\"}").getMessage());
        assertEquals("Invalid $ref value at \"#\"", fails("{\"$ref\":5}").getMessage());
        assertEquals("Remote or relative $ref \"other.json\" is not supported at \"#\"",
                fails("{\"$ref\":\"other.json\"}").getMessage());
        assertEquals("Unsupported JSON Schema type \"weird\" at \"#\"", fails("{\"type\":\"weird\"}").getMessage());
        assertEquals("Unsupported JSON Schema type \"weird\" at \"#.p\"",
                fails("{\"properties\":{\"p\":{\"type\":\"weird\"}}}").getMessage());
    }

    // --------------------------------------------------------------- $ref

    @Test
    void resolvesRefsToRootDefinitionsAndPointerForms() {
        Schema<?> s = imp("""
                {"definitions":{"a/b":{"type":"string"},"t~x":{"type":"integer"},"list":[{"type":"boolean"}]},
                 "properties":{
                   "slash":{"$ref":"#/definitions/a~1b"},
                   "tilde":{"$ref":"#/definitions/t~0x"},
                   "idx":{"$ref":"#/definitions/list/0"}
                 }}
                """);
        assertTrue(ok(s, map("slash", "x", "tilde", 3, "idx", true)));
        assertFalse(ok(s, map("slash", 1)));
        assertFalse(ok(s, map("tilde", "no")));
        assertFalse(ok(s, map("idx", "no")));
    }

    @Test
    void pointerWithoutLeadingSlashIsLookedUpAsKey() {
        Schema<?> s = imp("{\"definitions\":{},\"foo\":{\"type\":\"string\"},\"properties\":{\"p\":{\"$ref\":\"#foo\"}}}");
        assertTrue(ok(s, map("p", "x")));
        assertFalse(ok(s, map("p", 1)));
    }

    @Test
    void refToRootIsRecursive() {
        Schema<?> tree = imp("""
                {"type":"object","properties":{"v":{"type":"integer"},"kids":{"type":"array","items":{"$ref":"#"}}},
                 "required":["v"],"additionalProperties":false}
                """);
        assertTrue(ok(tree, map("v", 1, "kids", List.of(map("v", 2, "kids", List.of())))));
        assertFalse(ok(tree, map("v", 1, "kids", List.of(map("v", "bad")))));
        // "#/" is also the root
        Schema<?> tree2 = imp("{\"type\":\"object\",\"properties\":{\"n\":{\"$ref\":\"#/\"}},\"additionalProperties\":false}");
        assertTrue(ok(tree2, map("n", map("n", map()))));
        assertFalse(ok(tree2, map("n", map("x", 1))));
    }

    @Test
    void refsAreCachedAndRecursiveDefinitionsResolve() {
        Schema<?> s = imp("""
                {"$defs":{"Node":{"type":"object","properties":{"next":{"$ref":"#/$defs/Node"}},"additionalProperties":false}},
                 "type":"object",
                 "properties":{"a":{"$ref":"#/$defs/Node"},"b":{"$ref":"#/$defs/Node"}}}
                """);
        assertTrue(ok(s, map("a", map("next", map("next", map())), "b", map())));
        assertFalse(ok(s, map("a", map("next", map("bad", 1)))));
    }

    @Test
    void refPlusSiblingsAppliesMetaAndDefault() {
        Schema<?> s = imp("""
                {"$defs":{"S":{"type":"string"}},
                 "properties":{"x":{"$ref":"#/$defs/S","default":"d","title":"T","description":"D"}},
                 "required":["x"]}
                """);
        ParseResult<?> r = s.safeParse(map());
        assertTrue(r.isSuccess());
        assertEquals(map("x", "d"), r.getOrThrow());
    }

    @Test
    void unresolvablePointers() {
        assertEquals("Unresolvable JSON pointer \"#/missing\"",
                fails("{\"properties\":{\"a\":{\"$ref\":\"#/missing\"}}}").getMessage());
        assertEquals("Unresolvable JSON pointer \"#/definitions/x/y\"",
                fails("{\"definitions\":{\"x\":5},\"properties\":{\"a\":{\"$ref\":\"#/definitions/x/y\"}}}").getMessage());
        assertEquals("Invalid array index in JSON pointer \"#/definitions/l/zero\"",
                fails("{\"definitions\":{\"l\":[]},\"properties\":{\"a\":{\"$ref\":\"#/definitions/l/zero\"}}}").getMessage());
        assertEquals("Index out of bounds in JSON pointer \"#/definitions/l/1\"",
                fails("{\"definitions\":{\"l\":[{}]},\"properties\":{\"a\":{\"$ref\":\"#/definitions/l/1\"}}}").getMessage());
        assertEquals("Index out of bounds in JSON pointer \"#/definitions/l/-1\"",
                fails("{\"definitions\":{\"l\":[{}]},\"properties\":{\"a\":{\"$ref\":\"#/definitions/l/-1\"}}}").getMessage());
    }

    // -------------------------------------------------- const / enum / literal

    @Test
    void constAndEnumKeywords() {
        Schema<?> c = imp("{\"const\":\"a\"}");
        assertTrue(ok(c, "a"));
        assertFalse(ok(c, "b"));
        assertTrue(ok(imp("{\"const\":null}"), null));
        assertFalse(ok(imp("{\"const\":null}"), "x"));
        assertTrue(ok(imp("{\"const\":true}"), true));

        Schema<?> strEnum = imp("{\"enum\":[\"A\",\"B\"]}");
        assertInstanceOf(EnumSchema.class, strEnum);
        assertTrue(ok(strEnum, "A"));
        assertFalse(ok(strEnum, "C"));

        assertFalse(ok(imp("{\"enum\":[]}"), "x"));

        Schema<?> mixed = imp("{\"enum\":[\"a\",true,null]}");
        assertTrue(ok(mixed, "a"));
        assertTrue(ok(mixed, true));
        assertTrue(ok(mixed, null));
        assertFalse(ok(mixed, false));

        // an enum made only of null is the null schema
        Schema<?> onlyNull = imp("{\"enum\":[null]}");
        assertTrue(ok(onlyNull, null));
        assertFalse(ok(onlyNull, "a"));

        // a non-array "enum" is ignored and the remaining keywords decide
        assertTrue(ok(imp("{\"enum\":5,\"type\":\"string\"}"), "x"));
    }

    @Test
    void literalNumbersAreNormalised() {
        // integers beyond 2^53 are kept exactly as BigInteger
        Schema<?> big = imp("{\"const\":12345678901234567890}");
        assertTrue(ok(big, new BigInteger("12345678901234567890")));
        // numbers that overflow a double are kept as BigDecimal (exponent forms and long decimals)
        Schema<?> exp = imp("{\"const\":1e999}");
        assertTrue(ok(exp, new BigDecimal("1e999")));
        Schema<?> upper = imp("{\"const\":1E999}");
        assertTrue(ok(upper, new BigDecimal("1E999")));
        String longDecimal = "1" + "0".repeat(400) + ".5";
        Schema<?> dec = imp("{\"const\":" + longDecimal + "}");
        assertTrue(ok(dec, new BigDecimal(longDecimal)));
        // ordinary numbers decode as doubles and match integral input
        Schema<?> small = imp("{\"enum\":[1.5, 2]}");
        assertTrue(ok(small, 1.5));
        assertTrue(ok(small, 2));
        assertFalse(ok(small, 3));
        Schema<?> nested = imp("{\"const\":{\"a\":[1,{\"b\":null}]}}");
        assertTrue(ok(nested, map("a", List.of(1.0, map("b", null)))));
        assertFalse(ok(nested, map("a", List.of(2.0, map("b", null)))));
    }

    // -------------------------------------------------------- allOf/anyOf/oneOf

    @Test
    void allOfCombinations() {
        assertTrue(ok(imp("{\"allOf\":[]}"), 1));
        Schema<?> single = imp("{\"allOf\":[{\"type\":\"string\"}]}");
        assertTrue(ok(single, "x"));
        assertFalse(ok(single, 1));
        Schema<?> multi = imp("""
                {"allOf":[{"type":"string","minLength":2},{"type":"string","maxLength":3},{"pattern":"^a"}]}
                """);
        assertTrue(ok(multi, "ab"));
        assertFalse(ok(multi, "a"));
        assertFalse(ok(multi, "abcd"));
        assertFalse(ok(multi, "bb"));
        // a non-array allOf is ignored
        assertTrue(ok(imp("{\"allOf\":5,\"type\":\"string\"}"), "x"));
    }

    @Test
    void anyOfAndOneOfCombinations() {
        assertFalse(ok(imp("{\"anyOf\":[]}"), "x"));
        assertFalse(ok(imp("{\"oneOf\":[]}"), "x"));
        Schema<?> single = imp("{\"anyOf\":[{\"type\":\"integer\"}]}");
        assertTrue(ok(single, 1));
        assertFalse(ok(single, "x"));
        assertTrue(ok(imp("{\"oneOf\":[{\"type\":\"integer\"}]}"), 1));

        Schema<?> any = imp("{\"anyOf\":[{\"type\":\"integer\"},{\"type\":\"string\"}]}");
        assertTrue(ok(any, 1));
        assertTrue(ok(any, "x"));
        assertFalse(ok(any, true));

        Schema<?> one = imp("{\"oneOf\":[{\"type\":\"string\",\"minLength\":1},{\"type\":\"string\",\"maxLength\":3}]}");
        assertTrue(ok(one, ""));
        assertTrue(ok(one, "abcd"));
        assertFalse(ok(one, "ab"), "matches both branches so oneOf must fail");
        assertFalse(ok(one, 1));
    }

    // --------------------------------------------------------------------- not

    @Test
    void notKeywordStandalone() {
        assertFalse(ok(imp("{\"not\":{}}"), "x"));
        assertFalse(ok(imp("{\"not\":true}"), "x"));
        assertTrue(ok(imp("{\"not\":false}"), "x"));
        Schema<?> notString = imp("{\"not\":{\"type\":\"string\"}}");
        assertTrue(ok(notString, 1));
        assertFalse(ok(notString, "x"));
        assertTrue(messages(notString, "x").contains("Must not match negated schema"));
    }

    @Test
    void notKeywordCombinedWithTypeUsesConditionalRefinement() {
        Schema<?> s = imp("{\"type\":\"string\",\"not\":{\"const\":\"bad\"}}");
        assertTrue(ok(s, "good"));
        assertFalse(ok(s, "bad"));
        assertEquals(List.of("Value matched forbidden \"not\" schema"), messages(s, "bad"));
        // a "properties" sibling also takes the typed route
        Schema<?> obj = imp("{\"properties\":{\"a\":{\"type\":\"string\"}},\"not\":{\"properties\":{\"a\":{\"type\":\"string\"}},\"required\":[\"a\"]}}");
        assertFalse(ok(obj, map("a", "x")));
        assertTrue(ok(obj, map()));
        Schema<?> items = imp("{\"items\":{\"type\":\"string\"},\"not\":{\"maxItems\":0}}");
        assertTrue(ok(items, List.of("a")));
        assertFalse(ok(items, List.of()));
        Schema<?> prefix = imp("{\"prefixItems\":[{\"type\":\"string\"}],\"not\":{\"maxItems\":0}}");
        assertTrue(ok(prefix, List.of("a")));
    }

    // ------------------------------------------------------------- if/then/else

    @Test
    void conditionalIfThenElse() {
        Schema<?> s = imp("""
                {"type":"object","properties":{"kind":{"type":"string"},"n":{"type":"integer"}},
                 "if":{"properties":{"kind":{"const":"num"}},"required":["kind"]},
                 "then":{"properties":{"n":{"type":"integer"}},"required":["n"]},
                 "else":{"properties":{"n":false}}}
                """);
        assertTrue(ok(s, map("kind", "num", "n", 1)));
        assertFalse(ok(s, map("kind", "num")));
        assertEquals(List.of("Conditional schema failed"), messages(s, map("kind", "num")));
        assertTrue(ok(s, map("kind", "other")));

        Schema<?> onlyThen = imp("{\"type\":\"string\",\"if\":{\"const\":\"a\"},\"then\":{\"minLength\":5}}");
        assertFalse(ok(onlyThen, "a"));
        assertTrue(ok(onlyThen, "b"));

        Schema<?> onlyElse = imp("{\"type\":\"string\",\"if\":{\"const\":\"a\"},\"else\":{\"minLength\":5}}");
        assertTrue(ok(onlyElse, "a"));
        assertFalse(ok(onlyElse, "b"));
        assertTrue(ok(onlyElse, "bbbbbb"));
    }

    // ------------------------------------------------------------------- type

    @Test
    void typeArrays() {
        assertFalse(ok(imp("{\"type\":[]}"), "x"));
        Schema<?> onlyNull = imp("{\"type\":[\"null\"]}");
        assertTrue(ok(onlyNull, null));
        assertFalse(ok(onlyNull, "x"));
        Schema<?> nullable = imp("{\"type\":[\"string\",\"null\"],\"minLength\":2}");
        assertTrue(ok(nullable, null));
        assertTrue(ok(nullable, "ab"));
        assertFalse(ok(nullable, "a"));
        Schema<?> plain = imp("{\"type\":[\"string\"]}");
        assertTrue(ok(plain, "x"));
        assertFalse(ok(plain, null));
        Schema<?> multi = imp("{\"type\":[\"string\",\"integer\"]}");
        assertTrue(ok(multi, "x"));
        assertTrue(ok(multi, 1));
        assertFalse(ok(multi, true));
        Schema<?> multiNull = imp("{\"type\":[\"string\",\"integer\",\"null\"]}");
        assertTrue(ok(multiNull, null));
        assertTrue(ok(multiNull, 2));
        // non-string entries are ignored
        Schema<?> weird = imp("{\"type\":[5,\"string\"]}");
        assertTrue(ok(weird, "x"));
        assertFalse(ok(weird, 1));
        assertFalse(ok(imp("{\"type\":[5]}"), 1));
    }

    @Test
    void nullableKeywordAndTypeNull() {
        Schema<?> s = imp("{\"type\":\"string\",\"nullable\":true}");
        assertTrue(ok(s, null));
        assertTrue(ok(s, "x"));
        Schema<?> notNullable = imp("{\"type\":\"string\",\"nullable\":false}");
        assertFalse(ok(notNullable, null));
        Schema<?> nul = imp("{\"type\":\"null\"}");
        assertTrue(ok(nul, null));
        assertFalse(ok(nul, 0));
        Schema<?> bool = imp("{\"type\":\"boolean\"}");
        assertTrue(ok(bool, false));
        assertFalse(ok(bool, "false"));
    }

    @Test
    void typeInferredFromKeywords() {
        assertTrue(ok(imp("{\"properties\":{\"a\":{\"type\":\"integer\"}},\"required\":[\"a\"]}"), map("a", 1)));
        assertFalse(ok(imp("{\"properties\":{\"a\":{\"type\":\"integer\"}},\"required\":[\"a\"]}"), map()));
        assertTrue(ok(imp("{\"required\":[\"a\"]}"), map("a", 1, "b", 2)));
        assertFalse(ok(imp("{\"additionalProperties\":false}"), map("a", 1)));
        assertTrue(ok(imp("{\"minProperties\":1}"), map("a", 1)));
        assertFalse(ok(imp("{\"minProperties\":1}"), map()));
        assertFalse(ok(imp("{\"maxProperties\":0}"), map("a", 1)));

        assertFalse(ok(imp("{\"items\":{\"type\":\"string\"}}"), List.of(1)));
        assertFalse(ok(imp("{\"minItems\":1}"), List.of()));
        assertFalse(ok(imp("{\"maxItems\":1}"), List.of(1, 2)));
        assertFalse(ok(imp("{\"uniqueItems\":true}"), List.of(1, 1)));
        assertTrue(ok(imp("{\"prefixItems\":[{\"type\":\"string\"}]}"), List.of("a")));

        assertFalse(ok(imp("{\"minLength\":2}"), "a"));
        assertFalse(ok(imp("{\"maxLength\":1}"), "ab"));
        assertFalse(ok(imp("{\"pattern\":\"^a\"}"), "b"));
        assertFalse(ok(imp("{\"format\":\"email\"}"), "nope"));

        assertFalse(ok(imp("{\"minimum\":5}"), 4));
        assertFalse(ok(imp("{\"maximum\":5}"), 6));
        assertFalse(ok(imp("{\"exclusiveMinimum\":5}"), 5));
        assertFalse(ok(imp("{\"exclusiveMaximum\":5}"), 5));
        assertFalse(ok(imp("{\"multipleOf\":2}"), 3));
    }

    // ----------------------------------------------------------------- strings

    @Test
    void stringFormats() {
        Map<String, List<Object>> cases = new LinkedHashMap<>();
        cases.put("email", List.of("a@b.co", "nope"));
        cases.put("uuid", List.of("550e8400-e29b-41d4-a716-446655440000", "nope"));
        cases.put("uri", List.of("https://example.com/x", "not a uri"));
        cases.put("hostname", List.of("example.com", "-bad-"));
        cases.put("ipv4", List.of("10.0.0.1", "999.1.1.1"));
        cases.put("ipv6", List.of("::1", "nope"));
        cases.put("date", List.of("2020-01-02", "nope"));
        cases.put("time", List.of("10:20:30", "nope"));
        cases.put("date-time", List.of("2020-01-02T10:20:30Z", "nope"));
        cases.put("duration", List.of("P1D", "nope"));
        for (Map.Entry<String, List<Object>> e : cases.entrySet()) {
            Schema<?> s = imp("{\"type\":\"string\",\"format\":\"" + e.getKey() + "\"}");
            assertTrue(ok(s, e.getValue().get(0)), e.getKey() + " should accept " + e.getValue().get(0));
            assertFalse(ok(s, e.getValue().get(1)), e.getKey() + " should reject " + e.getValue().get(1));
        }
        Schema<?> unknown = imp("{\"type\":\"string\",\"format\":\"mystery\"}");
        assertTrue(ok(unknown, "anything"));
        Schema<?> nonStringFormat = imp("{\"type\":\"string\",\"format\":5}");
        assertTrue(ok(nonStringFormat, "anything"));
    }

    @Test
    void stringConstraintsAndBase64() {
        Schema<?> s = imp("{\"type\":\"string\",\"minLength\":2,\"maxLength\":4,\"pattern\":\"^[a-z]+$\"}");
        assertTrue(ok(s, "abc"));
        assertFalse(ok(s, "a"));
        assertFalse(ok(s, "abcde"));
        assertFalse(ok(s, "AB"));
        // non-numeric bounds / non-string patterns are ignored
        Schema<?> lenient = imp("{\"type\":\"string\",\"minLength\":\"x\",\"maxLength\":\"y\",\"pattern\":5}");
        assertTrue(ok(lenient, ""));

        Schema<?> bytes = imp("{\"type\":\"string\",\"contentEncoding\":\"base64\"}");
        assertTrue(ok(bytes, new byte[] {1, 2, 3}));
        assertFalse(ok(bytes, 12));
        // other encodings are treated as plain strings
        assertTrue(ok(imp("{\"type\":\"string\",\"contentEncoding\":\"7bit\"}"), "x"));
    }

    // ----------------------------------------------------------------- numbers

    @Test
    void integerBounds() {
        Schema<?> s = imp("{\"type\":\"integer\",\"minimum\":1,\"maximum\":10,\"multipleOf\":3}");
        assertTrue(ok(s, 3));
        assertTrue(ok(s, 9));
        assertFalse(ok(s, 0));
        assertFalse(ok(s, 12));
        assertFalse(ok(s, 4));
        assertFalse(ok(s, 1.5));

        Schema<?> ex = imp("{\"type\":\"integer\",\"exclusiveMinimum\":1,\"exclusiveMaximum\":5}");
        assertFalse(ok(ex, 1));
        assertTrue(ok(ex, 2));
        assertTrue(ok(ex, 4));
        assertFalse(ok(ex, 5));

        // draft-04 boolean exclusivity
        Schema<?> d4 = imp("{\"type\":\"integer\",\"minimum\":1,\"exclusiveMinimum\":true,\"maximum\":5,\"exclusiveMaximum\":true}");
        assertFalse(ok(d4, 1));
        assertTrue(ok(d4, 2));
        assertFalse(ok(d4, 5));
        Schema<?> d4false = imp("{\"type\":\"integer\",\"minimum\":1,\"exclusiveMinimum\":false,\"maximum\":5,\"exclusiveMaximum\":false}");
        assertTrue(ok(d4false, 1));
        assertTrue(ok(d4false, 5));
    }

    @Test
    void numberBounds() {
        Schema<?> s = imp("{\"type\":\"number\",\"minimum\":0.5,\"maximum\":2.5,\"multipleOf\":0.5}");
        assertTrue(ok(s, 0.5));
        assertTrue(ok(s, 2.5));
        assertFalse(ok(s, 0.0));
        assertFalse(ok(s, 3.0));
        assertFalse(ok(s, 1.2));

        Schema<?> ex = imp("{\"type\":\"number\",\"exclusiveMinimum\":0,\"exclusiveMaximum\":1}");
        assertFalse(ok(ex, 0.0));
        assertTrue(ok(ex, 0.5));
        assertFalse(ok(ex, 1.0));

        Schema<?> d4 = imp("{\"type\":\"number\",\"minimum\":0,\"exclusiveMinimum\":true,\"maximum\":1,\"exclusiveMaximum\":true}");
        assertFalse(ok(d4, 0.0));
        assertTrue(ok(d4, 0.5));
        assertFalse(ok(d4, 1.0));
        Schema<?> d4open = imp("{\"type\":\"number\",\"minimum\":0,\"exclusiveMinimum\":false,\"maximum\":1,\"exclusiveMaximum\":false}");
        assertTrue(ok(d4open, 0.0));
        assertTrue(ok(d4open, 1.0));
        assertTrue(ok(imp("{\"type\":\"number\"}"), 1.5));
        assertFalse(ok(imp("{\"type\":\"number\"}"), "1"));
    }

    // ------------------------------------------------------------------ arrays

    @Test
    void arraysAndUniqueItems() {
        Schema<?> s = imp("{\"type\":\"array\",\"items\":{\"type\":\"integer\"},\"minItems\":1,\"maxItems\":3,\"uniqueItems\":true}");
        assertTrue(ok(s, List.of(1, 2)));
        assertFalse(ok(s, List.of()));
        assertFalse(ok(s, List.of(1, 2, 3, 4)));
        assertFalse(ok(s, List.of(1, 1)));
        assertEquals(List.of("Array items must be unique"), messages(s, List.of(1, 1)));
        assertFalse(ok(s, List.of("x")));

        // no items: any elements; uniqueItems false does not add the check
        Schema<?> any = imp("{\"type\":\"array\",\"uniqueItems\":false}");
        assertTrue(ok(any, Arrays.asList(1, "a", 1)));
        assertFalse(ok(any, "notalist"));
        // non-numeric bounds are ignored
        assertTrue(ok(imp("{\"type\":\"array\",\"minItems\":\"x\",\"maxItems\":\"y\"}"), List.of()));
    }

    @Test
    void tuplesFromPrefixItems() {
        Schema<?> fixed = imp("{\"type\":\"array\",\"prefixItems\":[{\"type\":\"string\"},{\"type\":\"integer\"}],\"items\":false}");
        assertTrue(ok(fixed, List.of("a", 1)));
        assertFalse(ok(fixed, List.of("a")));
        assertFalse(ok(fixed, List.of("a", 1, 2)));

        Schema<?> rest = imp("{\"type\":\"array\",\"prefixItems\":[{\"type\":\"string\"}],\"items\":{\"type\":\"boolean\"}}");
        assertTrue(ok(rest, List.of("a", true, false)));
        assertFalse(ok(rest, List.of("a", 1)));

        Schema<?> unique = imp("{\"type\":\"array\",\"prefixItems\":[{},{}],\"uniqueItems\":true}");
        assertTrue(ok(unique, List.of(1, 2)));
        assertFalse(ok(unique, List.of(1, 1)));
    }

    @Test
    void tuplesFromItemsArrayAndAdditionalItems() {
        Schema<?> fixed = imp("{\"type\":\"array\",\"items\":[{\"type\":\"string\"},{\"type\":\"integer\"}],\"additionalItems\":false}");
        assertTrue(ok(fixed, List.of("a", 1)));
        assertFalse(ok(fixed, List.of("a", 1, 2)));
        assertFalse(ok(fixed, List.of(1, 1)));

        Schema<?> open = imp("{\"type\":\"array\",\"items\":[{\"type\":\"string\"}],\"additionalItems\":{\"type\":\"boolean\"}}");
        assertTrue(ok(open, List.of("a", true)));
        assertFalse(ok(open, List.of("a", "b")));

        Schema<?> noAdditional = imp("{\"type\":\"array\",\"items\":[{\"type\":\"string\"}]}");
        assertTrue(ok(noAdditional, List.of("a")));
        assertFalse(ok(noAdditional, List.of("a", 1)));

        Schema<?> unique = imp("{\"type\":\"array\",\"items\":[{},{}],\"uniqueItems\":true}");
        assertFalse(ok(unique, List.of(1, 1)));
    }

    // ----------------------------------------------------------------- objects

    @Test
    void objectsRequiredAndAdditionalProperties() {
        Schema<?> strict = imp("""
                {"type":"object","properties":{"a":{"type":"integer"},"b":{"type":"string"}},
                 "required":["a",5],"additionalProperties":false}
                """);
        assertTrue(ok(strict, map("a", 1)));
        assertTrue(ok(strict, map("a", 1, "b", "x")));
        assertFalse(ok(strict, map("b", "x")));
        assertFalse(ok(strict, map("a", 1, "c", 1)));

        Schema<?> loose = imp("{\"type\":\"object\",\"properties\":{\"a\":{}},\"additionalProperties\":true}");
        assertTrue(ok(loose, map("a", 1, "zz", 2)));
        Schema<?> omitted = imp("{\"type\":\"object\",\"properties\":{\"a\":{}}}");
        assertTrue(ok(omitted, map("a", 1, "zz", 2)));
        Schema<?> weirdAdditional = imp("{\"type\":\"object\",\"properties\":{\"a\":{}},\"additionalProperties\":\"yes\"}");
        assertTrue(ok(weirdAdditional, map("a", 1, "zz", 2)));

        Schema<?> catchall = imp("{\"type\":\"object\",\"properties\":{\"a\":{\"type\":\"integer\"}},\"additionalProperties\":{\"type\":\"string\"}}");
        assertTrue(ok(catchall, map("a", 1, "x", "s")));
        assertFalse(ok(catchall, map("a", 1, "x", 5)));

        // non-object "properties" is treated as empty
        Schema<?> badProps = imp("{\"type\":\"object\",\"properties\":[1]}");
        assertTrue(ok(badProps, map("a", 1)));
        // non-list required is ignored
        Schema<?> badReq = imp("{\"type\":\"object\",\"properties\":{\"a\":{}},\"required\":\"a\"}");
        assertTrue(ok(badReq, map()));
        // bare object without keywords
        assertTrue(ok(imp("{\"type\":\"object\"}"), map("q", 1)));
        assertFalse(ok(imp("{\"type\":\"object\"}"), "x"));
        // boolean additionalProperties without properties
        assertFalse(ok(imp("{\"type\":\"object\",\"additionalProperties\":false}"), map("a", 1)));
        assertTrue(ok(imp("{\"type\":\"object\",\"additionalProperties\":true}"), map("a", 1)));
    }

    @Test
    void recordsFromAdditionalPropertiesSchemas() {
        Schema<?> rec = imp("{\"type\":\"object\",\"additionalProperties\":{\"type\":\"integer\"}}");
        assertTrue(ok(rec, map("a", 1, "b", 2)));
        assertFalse(ok(rec, map("a", "x")));

        Schema<?> keyed = imp("""
                {"type":"object","additionalProperties":{"type":"integer"},"propertyNames":{"minLength":2}}
                """);
        assertTrue(ok(keyed, map("ab", 1)));
        assertFalse(ok(keyed, map("a", 1)));
        assertEquals("Invalid JSON Schema node at \"#.*\"",
                fails("{\"type\":\"object\",\"additionalProperties\":[1]}").getMessage());
    }

    @Test
    void propertyCountBounds() {
        Schema<?> obj = imp("{\"type\":\"object\",\"minProperties\":1,\"maxProperties\":2}");
        assertTrue(ok(obj, map("a", 1)));
        assertFalse(ok(obj, map()));
        assertFalse(ok(obj, map("a", 1, "b", 2, "c", 3)));
        assertEquals(List.of("Object must have at least 1 properties"), messages(obj, map()));
        assertEquals(List.of("Object must have at most 2 properties"), messages(obj, map("a", 1, "b", 2, "c", 3)));

        Schema<?> rec = imp("{\"type\":\"object\",\"additionalProperties\":{\"type\":\"integer\"},\"minProperties\":1,\"maxProperties\":1}");
        assertFalse(ok(rec, map()));
        assertTrue(ok(rec, map("a", 1)));
        assertFalse(ok(rec, map("a", 1, "b", 2)));
        // non-numeric bounds are ignored
        assertTrue(ok(imp("{\"type\":\"object\",\"minProperties\":\"x\",\"maxProperties\":\"y\"}"), map()));
    }

    // -------------------------------------------------------- default & metadata

    @Test
    void defaultsAndAnnotations() {
        Schema<?> s = imp("""
                {"type":"object","properties":{
                    "a":{"type":"string","default":"hi"},
                    "n":{"type":"integer","default":3},
                    "obj":{"type":"object","default":{"k":[1,2]}}
                 },"required":["a","n","obj"]}
                """);
        ParseResult<?> r = s.safeParse(map());
        assertTrue(r.isSuccess(), r.toString());
        @SuppressWarnings("unchecked")
        Map<String, Object> out = (Map<String, Object>) r.getOrThrow();
        assertEquals("hi", out.get("a"));
        assertEquals(3.0, out.get("n"));
        assertEquals(map("k", List.of(1.0, 2.0)), out.get("obj"));

        Schema<?> meta = imp("""
                {"type":"string","title":"T","description":"D","deprecated":true,"readOnly":true,"examples":["a",1,2.5]}
                """);
        assertEquals("T", meta.getMeta().title());
        assertEquals("D", meta.getMeta().description());
        assertTrue(meta.getMeta().deprecated());
        assertTrue(meta.getMeta().readOnly());
        assertEquals(List.of("a", 1.0, 2.5), meta.getMeta().examples());

        Schema<?> onlyTitle = imp("{\"type\":\"string\",\"title\":\"T\"}");
        assertEquals("T", onlyTitle.getMeta().title());
        assertTrue(onlyTitle.getMeta().description().isEmpty());
        assertFalse(onlyTitle.getMeta().deprecated());
        Schema<?> onlyDescription = imp("{\"type\":\"string\",\"description\":\"D\"}");
        assertEquals("D", onlyDescription.getMeta().description());
        Schema<?> onlyDeprecated = imp("{\"type\":\"string\",\"deprecated\":true}");
        assertTrue(onlyDeprecated.getMeta().deprecated());
        Schema<?> onlyReadOnly = imp("{\"type\":\"string\",\"readOnly\":true}");
        assertTrue(onlyReadOnly.getMeta().readOnly());
        Schema<?> onlyExamples = imp("{\"type\":\"string\",\"examples\":[\"x\"]}");
        assertEquals(List.of("x"), onlyExamples.getMeta().examples());
        // wrong types are ignored
        Schema<?> ignored = imp("{\"type\":\"string\",\"title\":5,\"description\":5,\"deprecated\":\"yes\",\"readOnly\":\"yes\",\"examples\":5}");
        assertTrue(ignored.getMeta().isEmpty());
    }

    // ------------------------------------------------------------- round trips

    @Test
    void exportedSchemasWithAllDialectsReimport() {
        Schema<?> source = Z.object(b -> b
                .field("id", Z.uuid())
                .field("tags", Z.array(Z.string()).min(1))
                .field("pair", Z.tuple(Z.string(), Z.integer()))
                .field("opt", Z.integer().optional())
                .field("choice", Z.union(Z.string(), Z.integer()))
                .field("rec", Z.record(Z.string(), Z.bool()))
                .field("lit", Z.literal("x"))).strict();
        for (var target : com.github.leandroluk.zod.JsonSchemaTarget.values()) {
            String json = Z.toJsonSchema(source, com.github.leandroluk.zod.JsonSchemaOptions.target(target));
            Schema<?> re = Z.fromJsonSchema(json);
            Map<String, Object> valid = map(
                    "id", "550e8400-e29b-41d4-a716-446655440000",
                    "tags", List.of("a"),
                    "pair", List.of("a", 1),
                    "choice", 4,
                    "rec", map("k", true),
                    "lit", "x");
            assertTrue(ok(re, valid), target + ": " + json);
            Map<String, Object> invalid = new LinkedHashMap<>(valid);
            invalid.put("tags", List.of());
            assertFalse(ok(re, invalid), target + ": " + json);
        }
    }
}
