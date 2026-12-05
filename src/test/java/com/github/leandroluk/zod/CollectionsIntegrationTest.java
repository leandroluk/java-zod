package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CollectionsIntegrationTest {

    // @spec REQ-COLL-001
    // @spec REQ-COLL-002
    // @spec REQ-COLL-005
    @Test
    void collectionsShouldDecodeJsonEndToEndWithLocalizedErrors() {
        var rolesMap = Z.map(Z.enumeration("admin", "user"), Z.int32().positive().array().nonEmpty());

        Map<String, List<Integer>> parsed = rolesMap.parseJson("{\"admin\": [1, 2], \"user\": [5]}");
        assertEquals(List.of(1, 2), parsed.get("admin"));
        assertEquals(List.of(5), parsed.get("user"));

        ZodException fail = assertThrows(ZodException.class,
                () -> rolesMap.parseJson("{\"admin\": [1, -2]}", ParseOptions.locale("pt-BR")));
        assertEquals("admin[1]", PathSegment.formatPath(fail.issues().getFirst().path()));
    }
}
