package com.github.leandroluk.zod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Runtime exception thrown when schema validation fails.
 */
// @spec REQ-CORE-006
// @spec REQ-CORE-007
public class ZodException extends RuntimeException {
    private final List<ZodIssue> issues;

    public ZodException(List<ZodIssue> issues) {
        this.issues = issues == null ? List.of() : List.copyOf(issues);
    }

    // @spec REQ-CORE-006
    public List<ZodIssue> issues() {
        return issues;
    }

    // @spec REQ-CORE-007
    public FlattenedErrors flatten() {
        return flatten(issues);
    }

    // @spec REQ-CORE-007
    public ErrorTreeNode treeify() {
        return treeify(issues);
    }

    // @spec REQ-CORE-007
    public String prettify() {
        return prettify(issues);
    }

    @Override
    public String getMessage() {
        return prettify(issues);
    }

    // @spec REQ-CORE-007
    public static FlattenedErrors flatten(List<ZodIssue> issues) {
        List<String> formErrors = new ArrayList<>();
        Map<String, List<String>> fieldErrors = new LinkedHashMap<>();
        if (issues != null) {
            for (ZodIssue issue : issues) {
                if (issue.path().isEmpty()) {
                    formErrors.add(issue.message());
                } else {
                    String first = issue.path().getFirst().toString();
                    fieldErrors.computeIfAbsent(first, k -> new ArrayList<>()).add(issue.message());
                }
            }
        }
        Map<String, List<String>> immutableFields = new LinkedHashMap<>();
        fieldErrors.forEach((k, v) -> immutableFields.put(k, List.copyOf(v)));
        return new FlattenedErrors(formErrors, immutableFields);
    }

    // @spec REQ-CORE-007
    public static ErrorTreeNode treeify(List<ZodIssue> issues) {
        MutableTreeNode root = new MutableTreeNode();
        if (issues != null) {
            for (ZodIssue issue : issues) {
                insertTreeNode(root, issue.path(), 0, issue.message());
            }
        }
        return root.freeze();
    }

    private static void insertTreeNode(MutableTreeNode node, List<PathSegment> path, int offset, String message) {
        if (offset >= path.size()) {
            node.errors.add(message);
            return;
        }
        PathSegment head = path.get(offset);
        if (head instanceof PathSegment.Index idx) {
            MutableTreeNode child = node.items.computeIfAbsent(idx.index(), k -> new MutableTreeNode());
            insertTreeNode(child, path, offset + 1, message);
        } else if (head instanceof PathSegment.Property prop) {
            MutableTreeNode child = node.properties.computeIfAbsent(prop.key(), k -> new MutableTreeNode());
            insertTreeNode(child, path, offset + 1, message);
        }
    }

    // @spec REQ-CORE-007
    public static String prettify(List<ZodIssue> issues) {
        if (issues == null || issues.isEmpty()) {
            return "";
        }
        List<ZodIssue> sorted = new ArrayList<>(issues);
        sorted.sort(Comparator.comparingInt(issue -> issue.path().size()));

        List<String> lines = new ArrayList<>(sorted.size() * 2);
        for (ZodIssue issue : sorted) {
            String msg = issue.message().isEmpty() ? issue.code().wireValue() : issue.message();
            lines.add("✖ " + msg);
            String formattedPath = PathSegment.formatPath(issue.path());
            if (!formattedPath.isEmpty()) {
                lines.add("  → at " + formattedPath);
            }
        }
        return String.join("\n", lines);
    }

    private static final class MutableTreeNode {
        final List<String> errors = new ArrayList<>();
        final Map<String, MutableTreeNode> properties = new LinkedHashMap<>();
        final Map<Integer, MutableTreeNode> items = new LinkedHashMap<>();

        ErrorTreeNode freeze() {
            Map<String, ErrorTreeNode> frozenProps = new LinkedHashMap<>();
            properties.forEach((k, v) -> frozenProps.put(k, v.freeze()));
            Map<Integer, ErrorTreeNode> frozenItems = new LinkedHashMap<>();
            items.forEach((k, v) -> frozenItems.put(k, v.freeze()));
            return new ErrorTreeNode(errors, frozenProps, frozenItems);
        }
    }
}
