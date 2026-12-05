package com.github.leandroluk.zod.schema;

import static org.junit.jupiter.api.Assertions.assertFalse;

import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.ZodIssue;
import java.util.List;

final class CovPrimSupport {
    private CovPrimSupport() {}

    static List<ZodIssue> issues(Schema<?> schema, Object input) {
        var result = schema.safeParse(input);
        assertFalse(result.isSuccess(), "expected failure for " + input);
        return result.error().issues();
    }

    static ZodIssue first(Schema<?> schema, Object input) {
        return issues(schema, input).getFirst();
    }

    static IssueCode code(Schema<?> schema, Object input) {
        return first(schema, input).code();
    }
}
