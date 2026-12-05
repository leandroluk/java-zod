package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EnumCollectionTest {

    enum Role {
        ADMIN, MEMBER, GUEST
    }

    // @spec REQ-COLL-001
    @Test
    void enumShouldSupportStringsJavaEnumExtractAndExclude() {
        var strEnum = Z.enumeration("admin", "member", "guest");
        assertEquals("member", strEnum.parse("member"));
        assertEquals(List.of("admin", "guest"), strEnum.exclude("member").values());
        assertEquals(List.of("admin"), strEnum.extract("admin").values());
        assertEquals(IssueCode.INVALID_VALUE,
                assertThrows(ZodException.class, () -> strEnum.parse("owner")).issues().getFirst().code());

        var javaEnum = Z.enumeration(Role.class);
        assertEquals(Role.ADMIN, javaEnum.parse("ADMIN"));
        assertEquals(Role.GUEST, javaEnum.parse(Role.GUEST));
        assertThrows(ZodException.class, () -> javaEnum.parse("UNKNOWN"));
    }

    // @spec REQ-COLL-002
    @Test
    void arrayShouldValidateElementsSizeAndRePathErrors() {
        var tags = Z.string().min(2).array().min(1).max(3);
        assertEquals(List.of("go", "java"), tags.parse(List.of("go", "java")));

        ZodException sizeErr = assertThrows(ZodException.class, () -> tags.parse(List.of()));
        assertEquals(IssueCode.TOO_SMALL, sizeErr.issues().getFirst().code());
        assertEquals("array", sizeErr.issues().getFirst().origin());

        ZodException elemErr = assertThrows(ZodException.class, () -> tags.parse(List.of("ok", "x")));
        assertEquals("[1]", PathSegment.formatPath(elemErr.issues().getFirst().path()));
        assertEquals(tags.element(), tags.unwrap());
    }

    // @spec REQ-COLL-003
    @Test
    void tupleShouldValidatePositionalItemsAndOptionalRest() {
        var fixed = Z.tuple(Z.string(), Z.int32());
        assertEquals(List.of("age", 30), fixed.parse(List.of("age", 30)));
        assertEquals(IssueCode.TOO_BIG,
                assertThrows(ZodException.class, () -> fixed.parse(List.of("age", 30, true))).issues().getFirst().code());

        var withRest = fixed.rest(Z.bool());
        assertEquals(List.of("age", 30, true, false), withRest.parse(List.of("age", 30, true, false)));
        ZodException restErr = assertThrows(ZodException.class, () -> withRest.parse(List.of("age", 30, "nope")));
        assertEquals("[2]", PathSegment.formatPath(restErr.issues().getFirst().path()));
    }

    // @spec REQ-COLL-004
    @Test
    void setShouldCollapseDuplicatesBeforeSizeChecks() {
        var setSchema = Z.set(Z.string()).size(2);
        assertEquals(Set.of("a", "b"), setSchema.parse(List.of("a", "a", "b")));
        assertEquals(IssueCode.TOO_SMALL,
                assertThrows(ZodException.class, () -> setSchema.parse(List.of("a", "a"))).issues().getFirst().code());
    }

    // @spec REQ-COLL-005
    @Test
    void mapShouldValidateKeysAndValues() {
        var mapSchema = Z.map(Z.string().min(2), Z.int32().positive()).nonEmpty();
        assertEquals(Map.of("ok", 10), mapSchema.parse(Map.of("ok", 10)));

        ZodException keyErr = assertThrows(ZodException.class, () -> mapSchema.parse(Map.of("x", 10)));
        assertEquals(IssueCode.INVALID_KEY, keyErr.issues().getFirst().code());
        assertEquals("map", keyErr.issues().getFirst().origin());

        ZodException valErr = assertThrows(ZodException.class, () -> mapSchema.parse(Map.of("ok", -5)));
        assertEquals("ok", PathSegment.formatPath(valErr.issues().getFirst().path()));
    }
}
