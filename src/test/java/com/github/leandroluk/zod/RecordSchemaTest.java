package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import org.junit.jupiter.api.Test;

class RecordSchemaTest {

    // @spec REQ-OBJ-008
    @Test
    void recordShouldEnforceEnumExhaustivenessAndSupportPartialAndLoose() {
        var keys = Z.enumeration("read", "write");

        var strictRecord = Z.record(keys, Z.bool());
        assertEquals(Map.of("read", true, "write", false),
                strictRecord.parse(Map.of("read", true, "write", false)));

        ZodException missingErr = assertThrows(ZodException.class,
                () -> strictRecord.parse(Map.of("read", true)));
        assertEquals("write", PathSegment.formatPath(missingErr.issues().getFirst().path()));

        ZodException extraErr = assertThrows(ZodException.class,
                () -> strictRecord.parse(Map.of("read", true, "write", false, "exec", true)));
        assertEquals(IssueCode.UNRECOGNIZED_KEYS, extraErr.issues().getFirst().code());

        var partialRecord = Z.partialRecord(keys, Z.bool());
        assertEquals(Map.of("read", true), partialRecord.parse(Map.of("read", true)));

        var looseRecord = Z.looseRecord(Z.string().min(3), Z.int32());
        Map<String, Integer> looseOut = looseRecord.parse(Map.of("abc", 1, "x", 99));
        assertEquals(1, looseOut.get("abc"));
        assertFalse(looseOut.containsKey("x"));

        var invalidKeySchema = Z.record(Z.string().min(3), Z.int32());
        ZodException keyErr = assertThrows(ZodException.class, () -> invalidKeySchema.parse(Map.of("x", 1)));
        assertEquals(IssueCode.INVALID_KEY, keyErr.issues().getFirst().code());
        assertEquals("record", keyErr.issues().getFirst().origin());
    }
}
