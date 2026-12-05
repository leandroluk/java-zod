package com.github.leandroluk.zod.exporter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.GraphQLOptions;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.TestRegistrySupport;
import com.github.leandroluk.zod.Z;
import com.github.leandroluk.zod.ZodExportException;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

// @spec REQ-GQL-001
// @spec REQ-GQL-002
// @spec REQ-GQL-003
// @spec REQ-GQL-004
// @spec REQ-GQL-005
class GraphQLExporterTest {

    @AfterEach
    void tearDown() {
        TestRegistrySupport.reset();
    }

    @Test
    void generatesTypesEnumsUnionsAndCustomScalarsWithInvertedNullability() {
        Schema<?> roleEnum = Z.enumeration("ADMIN", "USER").meta(m -> m.id("Role"));
        Schema<?> cat = Z.object(b -> b.field("name", Z.string())).meta(m -> m.id("Cat"));
        Schema<?> dog = Z.object(b -> b.field("bark", Z.bool())).meta(m -> m.id("Dog"));
        Schema<?> pet = Z.union(cat, dog).meta(m -> m.id("Pet"));

        Schema<?> user = Z.object(b -> b
                .field("id", Z.string().meta(m -> m.id("ID")))
                .field("role", roleEnum)
                .field("createdAt", Z.date())
                .field("points", Z.bigInt())
                .field("avatar", Z.bytes().optional())
                .field("tags", Z.array(Z.string()))
                .field("pet", pet.nullable())
        ).meta(m -> m.id("User"));

        String sdl = Z.toGraphQLSDL(user);
        assertTrue(sdl.contains("scalar BigInt"));
        assertTrue(sdl.contains("scalar Bytes"));
        assertTrue(sdl.contains("scalar DateTime"));
        assertTrue(sdl.contains("enum Role {\n  ADMIN\n  USER\n}"));
        assertTrue(sdl.contains("union Pet = Cat | Dog"));
        assertTrue(sdl.contains("id: ID!"));
        assertTrue(sdl.contains("role: Role!"));
        assertTrue(sdl.contains("avatar: Bytes\n"));
        assertTrue(sdl.contains("tags: [String!]!"));
        assertTrue(sdl.contains("pet: Pet\n"));
        assertEquals(sdl, Z.toGraphQLSDL(user));
    }

    static class CommentHolder {
        Schema<Map<String, Object>> schema;
    }

    @Test
    void handlesInputTypesCollisionsAndLazyCycles() {
        Schema<?> addrA = Z.object(b -> b.field("zip", Z.string()));
        Schema<?> addrB = Z.object(b -> b.field("zip", Z.string()));
        Schema<?> root = Z.object(b -> b
                .field("addr", addrA)
                .field("backup", Z.object(x -> x.field("addr", addrB)))
        ).meta(m -> m.id("Profile"));

        String inputSdl = Z.toGraphQLSDL(root, GraphQLOptions.input());
        assertTrue(inputSdl.contains("input Profile {"));
        assertTrue(inputSdl.contains("input ProfileAddr {"));

        CommentHolder holder = new CommentHolder();
        Schema<Map<String, Object>> commentRef = Z.lazy(() -> holder.schema);
        holder.schema = Z.object(b -> b
                .field("body", Z.string())
                .field("replies", Z.array(commentRef).optional())
        ).meta(m -> m.id("Comment"));

        String recursiveSdl = Z.toGraphQLSDL(holder.schema);
        assertTrue(recursiveSdl.contains("type Comment {"));
        assertTrue(recursiveSdl.contains("replies: [Comment!]"));
    }

    @Test
    void rejectsUnsupportedGraphQLConstructs() {
        assertThrows(ZodExportException.class, () -> Z.toGraphQLSDL(Z.tuple(Z.string(), Z.integer())));
        assertThrows(ZodExportException.class, () ->
                Z.toGraphQLSDL(Z.intersection(Z.object(b -> b.field("a", Z.string())), Z.object(b -> b.field("b", Z.integer()))))
        );
        assertThrows(ZodExportException.class, () ->
                Z.toGraphQLSDL(Z.union(Z.object(b -> b.field("a", Z.string())), Z.object(b -> b.field("b", Z.integer()))),
                        GraphQLOptions.input())
        );
        assertThrows(ZodExportException.class, () -> Z.toGraphQLSDL(Z.union(Z.string(), Z.integer())));
    }
}
