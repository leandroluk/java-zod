package com.github.leandroluk.zod;

import com.github.leandroluk.zod.internal.ParseContext;
import java.util.Objects;

/**
 * Context passed to {@link Schema#superRefine} allowing imperative multi-issue reporting.
 */
// @spec REQ-PIPE-003
public final class RefineContext {
    private final ParseContext parseContext;
    private boolean failed;

    public RefineContext(ParseContext parseContext) {
        this.parseContext = Objects.requireNonNull(parseContext, "parseContext");
    }

    public ParseOptions options() {
        return parseContext.options();
    }

    public void addIssue(ZodIssue issue) {
        Objects.requireNonNull(issue, "issue");
        this.failed = true;
        parseContext.addIssue(issue);
    }

    public void addIssue(ZodIssue.Builder builder) {
        Objects.requireNonNull(builder, "builder");
        this.failed = true;
        parseContext.addIssue(builder);
    }

    public void addCustomIssue(String message) {
        addIssue(ZodIssue.builder(IssueCode.CUSTOM).message(message));
    }

    public boolean hasFailed() {
        return failed;
    }
}
