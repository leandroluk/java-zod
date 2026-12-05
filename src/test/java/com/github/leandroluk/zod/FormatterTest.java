package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class FormatterTest {

    // @spec REQ-CORE-007
    @Test
    void flattenShouldUseOnlyFirstPathSegmentAndCollectFormErrors() {
        ZodException ex = new ZodException(List.of(
                ZodIssue.builder(IssueCode.CUSTOM).message("Root failure").build(),
                ZodIssue.builder(IssueCode.INVALID_FORMAT)
                        .path(List.of(PathSegment.property("users"), PathSegment.index(0), PathSegment.property("email")))
                        .message("Invalid email")
                        .build(),
                ZodIssue.builder(IssueCode.TOO_SMALL)
                        .path(List.of(PathSegment.property("name")))
                        .message("Too short")
                        .build()
        ));

        FlattenedErrors flattened = ex.flatten();
        assertEquals(List.of("Root failure"), flattened.formErrors());
        assertEquals(List.of("Invalid email"), flattened.fieldErrors().get("users"));
        assertEquals(List.of("Too short"), flattened.fieldErrors().get("name"));
    }

    // @spec REQ-CORE-007
    @Test
    void treeifyShouldBuildNestedPropertiesAndItemsTree() {
        ZodException ex = new ZodException(List.of(
                ZodIssue.builder(IssueCode.CUSTOM).message("Root").build(),
                ZodIssue.builder(IssueCode.INVALID_FORMAT)
                        .path(List.of(PathSegment.property("users"), PathSegment.index(2), PathSegment.property("email")))
                        .message("Bad email")
                        .build()
        ));

        ErrorTreeNode tree = ex.treeify();
        assertEquals(List.of("Root"), tree.errors());
        assertEquals(
                List.of("Bad email"),
                tree.properties().get("users").items().get(2).properties().get("email").errors()
        );
    }

    // @spec REQ-CORE-007
    @Test
    void prettifyShouldSortByPathLengthAscendingAndFormatArrows() {
        ZodException ex = new ZodException(List.of(
                ZodIssue.builder(IssueCode.INVALID_FORMAT)
                        .path(List.of(PathSegment.property("users"), PathSegment.index(0), PathSegment.property("email")))
                        .message("Invalid email")
                        .build(),
                ZodIssue.builder(IssueCode.CUSTOM).message("Top error").build()
        ));

        String pretty = ex.prettify();
        assertTrue(pretty.startsWith("✖ Top error\n"));
        assertTrue(pretty.contains("✖ Invalid email\n  → at users[0].email"));
    }
}
