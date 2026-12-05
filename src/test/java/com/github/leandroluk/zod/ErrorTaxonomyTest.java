package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ErrorTaxonomyTest {

    // @spec REQ-CORE-005
    @Test
    void shouldDefineAllElevenZodV4IssueCodesWithWireValues() {
        assertEquals(11, IssueCode.values().length);
        assertEquals("invalid_type", IssueCode.INVALID_TYPE.wireValue());
        assertEquals("too_big", IssueCode.TOO_BIG.wireValue());
        assertEquals("too_small", IssueCode.TOO_SMALL.wireValue());
        assertEquals("invalid_format", IssueCode.INVALID_FORMAT.wireValue());
        assertEquals("not_multiple_of", IssueCode.NOT_MULTIPLE_OF.wireValue());
        assertEquals("unrecognized_keys", IssueCode.UNRECOGNIZED_KEYS.wireValue());
        assertEquals("invalid_union", IssueCode.INVALID_UNION.wireValue());
        assertEquals("invalid_key", IssueCode.INVALID_KEY.wireValue());
        assertEquals("invalid_element", IssueCode.INVALID_ELEMENT.wireValue());
        assertEquals("invalid_value", IssueCode.INVALID_VALUE.wireValue());
        assertEquals("custom", IssueCode.CUSTOM.wireValue());
    }

    // @spec REQ-CORE-006
    @Test
    void shouldBuildPathSegmentsAndZodIssuesWithCodeSpecificFields() {
        List<PathSegment> path = List.of(
                PathSegment.property("users"),
                PathSegment.index(0),
                PathSegment.property("email")
        );
        assertEquals("users[0].email", PathSegment.formatPath(path));
        assertFalse(path.get(0).isIndex());
        assertTrue(path.get(1).isIndex());
        assertEquals(0, path.get(1).indexValue());

        ZodIssue issue = ZodIssue.builder(IssueCode.INVALID_FORMAT)
                .path(path)
                .format("email")
                .message("Invalid email")
                .params(Map.of("rule", "strict"))
                .build();

        ZodException ex = new ZodException(List.of(issue));
        assertEquals(1, ex.issues().size());
        assertEquals("email", ex.issues().getFirst().format());
        assertEquals("strict", ex.issues().getFirst().params().get("rule"));
    }
}
