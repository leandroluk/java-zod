package com.github.leandroluk.zod;

import com.github.leandroluk.zod.internal.ErrorOverride;
import java.util.List;
import java.util.Map;

/**
 * Immutable schema metadata matching Zod v4 {@code meta()}.
 */
// @spec REQ-CORE-010
public record Meta(
        String id,
        String title,
        String description,
        List<Object> examples,
        boolean deprecated,
        boolean readOnly,
        Map<String, Object> custom,
        ErrorOverride errorOverride,
        Object lineage,
        boolean defaultId
) {
    public static final Meta EMPTY = new Meta(
            "", "", "", List.of(), false, false, Map.of(), null, null, false
    );

    public Meta {
        id = id == null ? "" : id;
        title = title == null ? "" : title;
        description = description == null ? "" : description;
        examples = examples == null ? List.of() : List.copyOf(examples);
        custom = custom == null ? Map.of() : Map.copyOf(custom);
    }

    public Meta(
            String id,
            String title,
            String description,
            List<Object> examples,
            boolean deprecated,
            boolean readOnly,
            Map<String, Object> custom
    ) {
        this(id, title, description, examples, deprecated, readOnly, custom, null, null, false);
    }

    public Meta withReadOnly(boolean readOnly) {
        return new Meta(id, title, description, examples, deprecated, readOnly, custom, errorOverride, lineage, defaultId);
    }

    public Meta withErrorOverride(ErrorOverride override) {
        return new Meta(id, title, description, examples, deprecated, readOnly, custom, override, lineage, defaultId);
    }

    public Meta withLineage(Object newLineage) {
        return new Meta(id, title, description, examples, deprecated, readOnly, custom, errorOverride, newLineage, defaultId);
    }

    public boolean isEmpty() {
        return id.isEmpty()
                && title.isEmpty()
                && description.isEmpty()
                && examples.isEmpty()
                && !deprecated
                && !readOnly
                && custom.isEmpty();
    }
}
