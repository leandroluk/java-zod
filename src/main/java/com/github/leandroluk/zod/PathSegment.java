package com.github.leandroluk.zod;

import java.util.List;
import java.util.Objects;

/**
 * Represents a single step in a validation data path: an object property key or a collection index.
 */
// @spec REQ-CORE-006
public sealed interface PathSegment permits PathSegment.Property, PathSegment.Index {

    static PathSegment property(String key) {
        return new Property(key);
    }

    static PathSegment index(int index) {
        return new Index(index);
    }

    default boolean isIndex() {
        return this instanceof Index;
    }

    default String key() {
        return this instanceof Property p ? p.key() : "";
    }

    default int indexValue() {
        return this instanceof Index i ? i.index() : 0;
    }

    static String formatPath(List<PathSegment> path) {
        if (path == null || path.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < path.size(); i++) {
            PathSegment seg = path.get(i);
            if (seg instanceof Index idx) {
                sb.append('[').append(idx.index()).append(']');
            } else if (seg instanceof Property prop) {
                if (i > 0) {
                    sb.append('.');
                }
                sb.append(prop.key());
            }
        }
        return sb.toString();
    }

    record Property(String key) implements PathSegment {
        public Property {
            Objects.requireNonNull(key, "key");
        }

        @Override
        public String toString() {
            return key;
        }
    }

    record Index(int index) implements PathSegment {
        @Override
        public String toString() {
            return Integer.toString(index);
        }
    }
}
