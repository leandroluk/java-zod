package com.github.leandroluk.zod;

import java.util.List;
import java.util.Map;

/**
 * Hierarchical error node produced by {@link ZodException#treeify()}.
 *
 * @param errors     messages attached directly to this path node
 * @param properties nested object property error nodes
 * @param items      nested array/tuple index error nodes
 */
// @spec REQ-CORE-007
public record ErrorTreeNode(
        List<String> errors,
        Map<String, ErrorTreeNode> properties,
        Map<Integer, ErrorTreeNode> items
) {
    public ErrorTreeNode {
        errors = errors == null ? List.of() : List.copyOf(errors);
        properties = properties == null ? Map.of() : Map.copyOf(properties);
        items = items == null ? Map.of() : Map.copyOf(items);
    }
}
