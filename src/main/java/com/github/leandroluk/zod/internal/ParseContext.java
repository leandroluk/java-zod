package com.github.leandroluk.zod.internal;

import com.github.leandroluk.zod.Locale;
import com.github.leandroluk.zod.Locales;
import com.github.leandroluk.zod.ParseOptions;
import com.github.leandroluk.zod.PathSegment;
import com.github.leandroluk.zod.ZodCancelledException;
import com.github.leandroluk.zod.ZodConfig;
import com.github.leandroluk.zod.ZodIssue;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

/**
 * Ephemeral per-parse execution context recycled via {@link ParseContextPool}.
 * Uses an inline 8-segment path stack with overflow spill so valid shallow payloads
 * incur zero path allocations.
 */
// @spec REQ-CORE-001
// @spec REQ-CORE-012
// @spec REQ-CORE-017
// @spec REQ-OPT-001
public final class ParseContext {
    public static final Object FAILED = new Object();
    static final int INLINE_PATH_CAPACITY = 8;

    private ParseOptions options;
    private Locale locale;
    private boolean abortEarly;
    private ParseDirection direction = ParseDirection.PARSE;
    private final String[] inlineKeys = new String[INLINE_PATH_CAPACITY];
    private final int[] inlineIndices = new int[INLINE_PATH_CAPACITY];
    private final boolean[] inlineIsIndex = new boolean[INLINE_PATH_CAPACITY];
    private int pathLen;
    private final List<PathSegment> pathSpill = new ArrayList<>(4);
    private final List<ZodIssue> issues = new ArrayList<>(8);

    private ErrorOverride schemaErr;
    private int schemaErrDepth;
    private ErrorOverride checkErr;

    ParseContext() {}

    void init(ParseOptions options) {
        ParseOptions resolved = options == null ? ParseOptions.defaults() : options;
        this.options = resolved;
        this.locale = Locales.resolveActive(resolved);
        this.abortEarly = resolved.isAbortEarly();
        this.direction = ParseDirection.PARSE;
        this.pathLen = 0;
        this.pathSpill.clear();
        this.issues.clear();
        this.schemaErr = null;
        this.schemaErrDepth = 0;
        this.checkErr = null;
    }

    void reset() {
        this.options = null;
        this.locale = null;
        this.abortEarly = false;
        this.direction = ParseDirection.PARSE;
        Arrays.fill(this.inlineKeys, 0, Math.min(this.pathLen, INLINE_PATH_CAPACITY), null);
        this.pathLen = 0;
        this.pathSpill.clear();
        this.issues.clear();
        this.schemaErr = null;
        this.schemaErrDepth = 0;
        this.checkErr = null;
    }

    public ParseOptions options() {
        return options;
    }

    public Locale locale() {
        return locale;
    }

    public boolean isAbortEarly() {
        return abortEarly;
    }

    public ParseDirection direction() {
        return direction;
    }

    public void setDirection(ParseDirection direction) {
        this.direction = direction;
    }

    public void pushKey(String key) {
        if (pathLen < INLINE_PATH_CAPACITY) {
            inlineIsIndex[pathLen] = false;
            inlineKeys[pathLen] = key;
        } else {
            pathSpill.add(PathSegment.property(key));
        }
        pathLen++;
    }

    public void pushIndex(int index) {
        if (pathLen < INLINE_PATH_CAPACITY) {
            inlineIsIndex[pathLen] = true;
            inlineIndices[pathLen] = index;
        } else {
            pathSpill.add(PathSegment.index(index));
        }
        pathLen++;
    }

    public void pushSegment(PathSegment segment) {
        if (pathLen < INLINE_PATH_CAPACITY) {
            if (segment instanceof PathSegment.Index idx) {
                inlineIsIndex[pathLen] = true;
                inlineIndices[pathLen] = idx.index();
            } else if (segment instanceof PathSegment.Property prop) {
                inlineIsIndex[pathLen] = false;
                inlineKeys[pathLen] = prop.key();
            }
            pathLen++;
            return;
        }
        pathSpill.add(segment);
        pathLen++;
    }

    public void popPath() {
        if (pathLen > 0) {
            pathLen--;
            if (pathLen < INLINE_PATH_CAPACITY) {
                inlineKeys[pathLen] = null;
            } else {
                pathSpill.remove(pathSpill.size() - 1);
            }
        }
    }

    public int pathLength() {
        return pathLen;
    }

    public List<PathSegment> currentPath() {
        if (pathLen == 0) {
            return List.of();
        }
        List<PathSegment> copy = new ArrayList<>(pathLen);
        int inlineCount = Math.min(pathLen, INLINE_PATH_CAPACITY);
        for (int i = 0; i < inlineCount; i++) {
            copy.add(inlineIsIndex[i]
                    ? PathSegment.index(inlineIndices[i])
                    : PathSegment.property(inlineKeys[i]));
        }
        for (int i = 0; i < pathSpill.size(); i++) {
            copy.add(pathSpill.get(i));
        }
        return List.copyOf(copy);
    }

    public void addIssue(ZodIssue rawIssue) {
        ZodIssue issue = rawIssue;
        if (issue.path().isEmpty() && pathLen > 0) {
            issue = issue.withPath(currentPath());
        }
        if (issue.message().isEmpty()) {
            String custom = resolveCustomMessage(issue);
            String finalMsg = (custom != null && !custom.isEmpty()) ? custom : locale.formatMessage(issue);
            issue = issue.withMessage(finalMsg);
        }
        issues.add(issue);
    }

    public void addIssue(ZodIssue.Builder builder) {
        addIssue(builder.build());
    }

    public boolean hasIssues() {
        return !issues.isEmpty();
    }

    public int issueCount() {
        return issues.size();
    }

    public List<ZodIssue> issues() {
        return issues;
    }

    public List<ZodIssue> copyIssuesFrom(int startIndex) {
        if (startIndex >= issues.size()) {
            return List.of();
        }
        return List.copyOf(issues.subList(startIndex, issues.size()));
    }

    public void truncateIssues(int size) {
        while (issues.size() > size) {
            issues.remove(issues.size() - 1);
        }
    }

    public boolean shouldAbort() {
        return abortEarly && !issues.isEmpty();
    }

    // @spec REQ-CORE-017
    public void checkCancelled() {
        if (options != null && options.isCancelledNow()) {
            throw new ZodCancelledException(options.cancellationReason());
        }
    }

    public ErrorOverride pushSchemaError(ErrorOverride override) {
        ErrorOverride prev = this.schemaErr;
        int prevDepth = this.schemaErrDepth;
        this.schemaErr = override;
        this.schemaErrDepth = this.pathLen;
        return new ErrorOverrideMarker(prev, prevDepth).prev();
    }

    public ErrorOverride getSchemaError() {
        return schemaErr;
    }

    public int getSchemaErrorDepth() {
        return schemaErrDepth;
    }

    public void setSchemaError(ErrorOverride override, int depth) {
        this.schemaErr = override;
        this.schemaErrDepth = depth;
    }

    public ErrorOverride getCheckError() {
        return checkErr;
    }

    public void setCheckError(ErrorOverride checkErr) {
        this.checkErr = checkErr;
    }

    public int beginCheck(ErrorOverride override) {
        this.checkErr = override;
        return this.issues.size();
    }

    public boolean endCheck(int issueStart, ErrorOverride override) {
        this.checkErr = null;
        return override != null && override.abort() && this.issues.size() > issueStart;
    }

    private String resolveCustomMessage(ZodIssue issue) {
        if (checkErr != null) {
            String msg = checkErr.resolve(issue);
            if (!msg.isEmpty()) {
                return msg;
            }
        }
        if (schemaErr != null && pathLen == schemaErrDepth) {
            String msg = schemaErr.resolve(issue);
            if (!msg.isEmpty()) {
                return msg;
            }
        }
        if (options != null && options.errorMapper() != null) {
            String msg = options.errorMapper().apply(issue);
            if (msg != null && !msg.isEmpty()) {
                return msg;
            }
        }
        Function<ZodIssue, String> globalMapper = ZodConfig.INSTANCE.globalErrorMapper();
        if (globalMapper != null) {
            String msg = globalMapper.apply(issue);
            if (msg != null && !msg.isEmpty()) {
                return msg;
            }
        }
        return "";
    }

    private record ErrorOverrideMarker(ErrorOverride prev, int prevDepth) {}
}
