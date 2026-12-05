package com.github.leandroluk.zod.exporter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.leandroluk.zod.GraphQLOptions;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.TestRegistrySupport;
import com.github.leandroluk.zod.Z;
import com.github.leandroluk.zod.ZodExportException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class CovExporterGraphQLExporterTest {

    @AfterEach
    void tearDown() {
        TestRegistrySupport.reset();
    }

    private static Schema<?> obj(String id, String field, Schema<?> schema) {
        return Z.object(b -> b.field(field, schema)).meta(m -> m.id(id));
    }

    @Test
    void nullOptionsDefaultToTypeDefinitions() {
        assertEquals("type Root {\n  a: String!\n}\n", GraphQLExporter.toSDL(Z.object(b -> b.field("a", Z.string())), null));
        assertThrows(NullPointerException.class, () -> GraphQLExporter.toSDL(null, null));
    }

    @Test
    void mapsPrimitivesAndCustomScalars() {
        Schema<?> s = Z.object(b -> b
                .field("s", Z.string())
                .field("i", Z.integer())
                .field("f", Z.number())
                .field("bd", Z.bigDecimal())
                .field("l", Z.int64())
                .field("bi", Z.bigInt())
                .field("b", Z.bool())
                .field("d", Z.date())
                .field("by", Z.bytes()));
        assertEquals("""
                scalar BigInt

                scalar Bytes

                scalar DateTime

                type Root {
                  s: String!
                  i: Int!
                  f: Float!
                  bd: Float!
                  l: BigInt!
                  bi: BigInt!
                  b: Boolean!
                  d: DateTime!
                  by: Bytes!
                }
                """, Z.toGraphQLSDL(s));
    }

    @Test
    void stringWithIdMetaBecomesIdScalarCaseInsensitively() {
        Schema<?> s = Z.object(b -> b
                .field("a", Z.string().meta(m -> m.id("ID")))
                .field("c", Z.string().meta(m -> m.id("id"))));
        assertEquals("type Root {\n  a: ID!\n  c: ID!\n}\n", Z.toGraphQLSDL(s));
    }

    @Test
    void literalTypesFollowFirstValue() {
        Schema<?> s = Z.object(b -> b
                .field("bool", Z.literal(true))
                .field("int", Z.literal(1))
                .field("long", Z.literal(1L))
                .field("short", Z.literal((short) 1))
                .field("byte", Z.literal((byte) 1))
                .field("dbl", Z.literal(1.5))
                .field("str", Z.literal("x"))
                .field("none", Z.literal(new String[0]))
                .field("other", Z.literal('c')));
        assertEquals("""
                type Root {
                  bool: Boolean!
                  int: Int!
                  long: Int!
                  short: Int!
                  byte: Int!
                  dbl: Float!
                  str: String!
                  none: String!
                  other: String!
                }
                """, Z.toGraphQLSDL(s));
    }

    @Test
    void enumsAreNamedSanitizedAndDeduplicated() {
        Schema<?> color = Z.enumeration("red", "dark-blue", "", "9lives", "with space", "ok_1");
        Schema<?> s = Z.object(b -> b
                .field("c1", color)
                .field("c2", color)
                .field("c3", Z.enumeration("x")));
        assertEquals("""
                enum RootC1 {
                  RED
                  DARK_BLUE
                  _EMPTY
                  _9LIVES
                  WITH_SPACE
                  OK_1
                }

                enum RootC3 {
                  X
                }

                type Root {
                  c1: RootC1!
                  c2: RootC1!
                  c3: RootC3!
                }
                """, Z.toGraphQLSDL(s));
    }

    @Test
    void arraysNestAndNameElementsBySingularizedHint() {
        Schema<?> s = Z.object(b -> b
                .field("items", Z.array(Z.object(x -> x.field("n", Z.integer()))))
                .field("grid", Z.array(Z.array(Z.integer().optional()))));
        assertEquals("""
                type Root {
                  items: [RootItemItem!]!
                  grid: [[Int]!]!
                }

                type RootItemItem {
                  n: Int!
                }
                """, Z.toGraphQLSDL(s));
    }

    @Test
    void rootCanBeAnyNonObjectType() {
        assertEquals("", Z.toGraphQLSDL(Z.string()));
        assertEquals("scalar DateTime\n", Z.toGraphQLSDL(Z.date()));
        assertEquals("enum Root {\n  A\n}\n", Z.toGraphQLSDL(Z.enumeration("a")));
    }

    @Test
    void modifiersControlNullability() {
        Schema<?> s = Z.object(b -> b
                .field("opt", Z.string().optional())
                .field("nul", Z.string().nullable())
                .field("nsh", Z.string().nullish())
                .field("def", Z.string().defaultValue("x"))
                .field("pre", Z.string().prefault("x"))
                .field("cat", Z.string().catchValue("x"))
                .field("ro", Z.string().readonly())
                .field("ref", Z.string().refine(v -> true))
                .field("err", Z.string().error("bad"))
                .field("roOpt", Z.string().optional().readonly())
                .field("optRo", Z.string().readonly().optional()));
        assertEquals("""
                type Root {
                  opt: String
                  nul: String
                  nsh: String
                  def: String
                  pre: String
                  cat: String
                  ro: String!
                  ref: String!
                  err: String!
                  roOpt: String
                  optRo: String
                }
                """, Z.toGraphQLSDL(s));
    }

    @Test
    void inputTypesUseInputKeyword() {
        Schema<?> s = Z.object(b -> b
                .field("a", Z.string())
                .field("inner", Z.object(x -> x.field("b", Z.integer()))));
        assertEquals("""
                input Root {
                  a: String!
                  inner: RootInner!
                }

                input RootInner {
                  b: Int!
                }
                """, Z.toGraphQLSDL(s, GraphQLOptions.input()));
    }

    @Test
    void objectNamesAreSanitizedAndCollisionsGetNumericSuffixes() {
        Schema<?> a = obj("my-type name", "x", Z.string());
        Schema<?> b = obj("my type name", "y", Z.string());
        Schema<?> c = obj("my.type.name", "z", Z.string());
        Schema<?> d = obj("9lives", "w", Z.string());
        Schema<?> e = obj("!!!", "v", Z.string());
        Schema<?> root = Z.object(r -> r.field("a", a).field("b", b).field("c", c).field("d", d).field("e", e));
        String sdl = Z.toGraphQLSDL(root);
        assertEquals("""
                type MyTypeName {
                  x: String!
                }

                type MyTypeName2 {
                  y: String!
                }

                type MyTypeName3 {
                  z: String!
                }

                type Root {
                  a: MyTypeName!
                  b: MyTypeName2!
                  c: MyTypeName3!
                  d: _9lives!
                  e: Type!
                }

                type Type {
                  v: String!
                }

                type _9lives {
                  w: String!
                }
                """, sdl);
    }

    @Test
    void sameObjectInstanceIsReusedByName() {
        Schema<?> shared = Z.object(b -> b.field("x", Z.integer()));
        Schema<?> root = Z.object(b -> b.field("p", shared).field("q", shared));
        assertEquals("""
                type Root {
                  p: RootP!
                  q: RootP!
                }

                type RootP {
                  x: Int!
                }
                """, Z.toGraphQLSDL(root));
    }

    @Test
    void emptyFieldNamesStillProduceAHint() {
        Schema<?> s = Z.object(b -> b.field("", Z.object(x -> x.field("a", Z.bool()))));
        assertEquals("""
                type Root {
                  : Root!
                }

                type Root2 {
                  a: Boolean!
                }
                """.replace(": Root!", ": Root2!"), Z.toGraphQLSDL(s));
    }

    @Test
    void unionsOfObjectsAndLazyObjects() {
        Schema<?> cat = obj("Cat", "meow", Z.bool());
        Schema<?> dog = obj("Dog", "bark", Z.bool());
        Schema<?> pet = Z.union(cat, dog).meta(m -> m.id("Pet"));
        Schema<?> root = Z.object(b -> b.field("p1", pet).field("p2", pet).field("p3", pet.nullable()));
        assertEquals("""
                union Pet = Cat | Dog

                type Cat {
                  meow: Boolean!
                }

                type Dog {
                  bark: Boolean!
                }

                type Root {
                  p1: Pet!
                  p2: Pet!
                  p3: Pet
                }
                """.replace("union Pet = Cat | Dog\n\ntype Cat", "union Pet = Cat | Dog\n\ntype Cat"), Z.toGraphQLSDL(root));

        // members declared with modifiers and lazily
        Schema<?> lazyCat = Z.lazy(() -> (Schema<Map<String, Object>>) cat);
        Schema<?> u2 = Z.union(lazyCat, dog.optional());
        assertEquals("union Root = Cat | Dog\n\ntype Cat {\n  meow: Boolean!\n}\n\ntype Dog {\n  bark: Boolean!\n}\n",
                Z.toGraphQLSDL(u2));

        Schema<?> disc = Z.discriminatedUnion("k",
                Z.object(b -> b.field("k", Z.literal("a"))).meta(m -> m.id("A")),
                Z.object(b -> b.field("k", Z.literal("b"))).meta(m -> m.id("B")));
        assertEquals("union Root = A | B\n\ntype A {\n  k: String!\n}\n\ntype B {\n  k: String!\n}\n", Z.toGraphQLSDL(disc));
    }

    @Test
    void unionErrors() {
        Schema<?> inputUnion = Z.union(obj("A", "a", Z.string()), obj("B", "b", Z.string()));
        ZodExportException input = assertThrows(ZodExportException.class,
                () -> Z.toGraphQLSDL(inputUnion, GraphQLOptions.input()));
        assertEquals("GraphQL input types do not support unions", input.getMessage());

        ZodExportException scalar = assertThrows(ZodExportException.class,
                () -> Z.toGraphQLSDL(Z.union(Z.string(), obj("A2", "a", Z.string()))));
        assertEquals("GraphQL union members must be object types, found STRING", scalar.getMessage());

        // a lazy member that resolves to a non-object is rejected after resolution
        Schema<String> lazyString = Z.lazy(Z::string);
        ZodExportException lazy = assertThrows(ZodExportException.class,
                () -> Z.toGraphQLSDL(Z.union(lazyString, obj("A3", "a", Z.string()))));
        assertEquals("GraphQL union members must resolve to object types", lazy.getMessage());
    }

    @Test
    void unsupportedKindsAreRejectedWithTheirKind() {
        List<Map.Entry<Schema<?>, String>> cases = List.of(
                Map.entry(Z.tuple(Z.string()), "TUPLE"),
                Map.entry(Z.record(Z.string(), Z.string()), "RECORD"),
                Map.entry(Z.set(Z.string()), "SET"),
                Map.entry(Z.map(Z.string(), Z.string()), "MAP"),
                Map.entry(Z.string().transform(String::length), "TRANSFORM"),
                Map.entry(Z.any(), "UNKNOWN"),
                Map.entry(Z.nullSchema(), "NULLABLE"),
                Map.entry(Z.string().pipe(Z.string()), "PIPE"),
                Map.entry(Z.intersection(Z.string(), Z.string()), "INTERSECTION"));
        for (Map.Entry<Schema<?>, String> c : cases) {
            ZodExportException ex = assertThrows(ZodExportException.class, () -> Z.toGraphQLSDL(c.getKey()));
            assertEquals("Unsupported schema kind for GraphQL SDL: " + c.getValue(), ex.getMessage());
        }
    }

    record Pt(int x, String label) {}

    @Test
    void structsAreExportedLikeObjects() {
        Schema<?> struct = Z.struct(Pt.class, s -> {
            s.field(Pt::x, Z.integer());
            s.field(Pt::label, Z.string());
        });
        assertEquals("type Root {\n  x: Int!\n  label: String!\n}\n", Z.toGraphQLSDL(struct));
    }

    static class Holder {
        Schema<Map<String, Object>> schema;
    }

    @Test
    void recursiveLazyObjectsAreNamedOnce() {
        Holder holder = new Holder();
        Schema<Map<String, Object>> self = Z.lazy(() -> holder.schema);
        holder.schema = Z.object(b -> b
                .field("name", Z.string())
                .field("parent", self.optional())
                .field("again", self.optional()));
        assertEquals("type Root {\n  name: String!\n  parent: Root\n  again: Root\n}\n", Z.toGraphQLSDL(holder.schema));

        // a lazy root resolves through the lazy path and registers both identities
        assertEquals("type Root {\n  name: String!\n  parent: Root\n  again: Root\n}\n", Z.toGraphQLSDL(self));
    }

    @Test
    void differentLazyInstancesPointingAtTheSameObjectShareTheName() {
        Schema<?> shared = Z.object(b -> b.field("x", Z.integer()));
        @SuppressWarnings("unchecked")
        Schema<Map<String, Object>> typed = (Schema<Map<String, Object>>) shared;
        Schema<?> root = Z.object(b -> b
                .field("direct", shared)
                .field("viaLazy", Z.lazy(() -> typed))
                .field("viaLazy2", Z.lazy(() -> typed)));
        assertEquals("""
                type Root {
                  direct: RootDirect!
                  viaLazy: RootDirect!
                  viaLazy2: RootDirect!
                }

                type RootDirect {
                  x: Int!
                }
                """, Z.toGraphQLSDL(root));
    }

    @Test
    void lazyNamingPrefersLazyMetaThenResolvedMetaThenHint() {
        Schema<?> target = obj("Target", "x", Z.integer());
        @SuppressWarnings("unchecked")
        Schema<Map<String, Object>> typed = (Schema<Map<String, Object>>) target;
        // lazy meta without id falls back to the resolved schema id
        Schema<?> withTitle = Z.lazy(() -> typed).meta(m -> m.title("t"));
        assertEquals("type Target {\n  x: Int!\n}\n", Z.toGraphQLSDL(withTitle));

        // lazy resolving to a non-object delegates to the resolved type
        Schema<?> root = Z.object(b -> b.field("s", Z.lazy(Z::string)));
        assertEquals("type Root {\n  s: String!\n}\n", Z.toGraphQLSDL(root));
    }


    @Test
    void underscoresSurviveInTypeNames() {
        assertEquals("type My_type {\n  a: String!\n}\n", Z.toGraphQLSDL(obj("my_type", "a", Z.string())));
    }

    @Test
    void structsWorkInsideLazyAndUnions() {
        Schema<?> pt = Z.struct(Pt.class, s -> {
            s.field(Pt::x, Z.integer());
            s.field(Pt::label, Z.string());
        }).meta(m -> m.id("Pt"));
        @SuppressWarnings("unchecked")
        Schema<Pt> typed = (Schema<Pt>) pt;
        assertEquals("type Pt {\n  x: Int!\n  label: String!\n}\n", Z.toGraphQLSDL(Z.lazy(() -> typed)));

        Schema<?> other = obj("Other", "o", Z.bool());
        String sdl = Z.toGraphQLSDL(Z.union(pt, other).meta(m -> m.id("Either")));
        assertEquals("union Either = Pt | Other\n\ntype Other {\n  o: Boolean!\n}\n\n"
                + "type Pt {\n  x: Int!\n  label: String!\n}\n", sdl);
    }

    static class UnionHolder {
        Schema<Map<String, Object>> schema;
    }

    @Test
    void unionMembersMayReferToTheObjectCurrentlyBeingBuilt() {
        UnionHolder holder = new UnionHolder();
        Schema<Map<String, Object>> self = Z.lazy(() -> holder.schema);
        Schema<?> leaf = obj("Leaf", "v", Z.integer());
        holder.schema = Z.object(b -> b.field("child", Z.union(self, leaf).optional())).meta(m -> m.id("Branch"));
        assertEquals("union BranchChild = Branch | Leaf\n\ntype Branch {\n  child: BranchChild\n}\n\n"
                + "type Leaf {\n  v: Int!\n}\n", Z.toGraphQLSDL(holder.schema));
    }

    @Test
    void emptySchemaRendersNothingElseRendersTrailingNewline() {
        assertEquals("", Z.toGraphQLSDL(Z.bool()));
        assertEquals("scalar Bytes\n", Z.toGraphQLSDL(Z.bytes()));
    }
}
