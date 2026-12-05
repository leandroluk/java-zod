package com.github.leandroluk.zod;

import com.github.leandroluk.zod.internal.ErrorOverride;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Fluent mutable builder used inside {@code .meta(m -> ...)} to produce an immutable {@link Meta}.
 * Starts from a copy of the schema's current metadata so repeated {@code .meta(...)} calls merge.
 */
// @spec REQ-CORE-010
public final class MetaBuilder {
    private String id;
    private String title;
    private String description;
    private List<Object> examples;
    private boolean deprecated;
    private boolean readOnly;
    private Map<String, Object> custom;
    private ErrorOverride errorOverride;
    private Object lineage;
    private boolean defaultId;

    public MetaBuilder(Meta current) {
        Meta base = current == null ? Meta.EMPTY : current;
        this.id = base.id();
        this.title = base.title();
        this.description = base.description();
        this.examples = new ArrayList<>(base.examples());
        this.deprecated = base.deprecated();
        this.readOnly = base.readOnly();
        this.custom = new LinkedHashMap<>(base.custom());
        this.errorOverride = base.errorOverride();
        this.lineage = base.lineage();
        this.defaultId = base.defaultId();
    }

    // @spec REQ-CORE-010
    public MetaBuilder id(String id) {
        String normalized = id == null ? "" : id;
        this.defaultId = false;
        if (!normalized.equals(this.id)) {
            this.lineage = null;
        }
        this.id = normalized;
        return this;
    }

    // @spec REQ-CORE-010
    public MetaBuilder title(String title) {
        this.title = title == null ? "" : title;
        return this;
    }

    // @spec REQ-CORE-010
    public MetaBuilder describe(String description) {
        this.description = description == null ? "" : description;
        return this;
    }

    // @spec REQ-CORE-010
    public MetaBuilder description(String description) {
        return describe(description);
    }

    // @spec REQ-CORE-010
    public MetaBuilder examples(Object... values) {
        if (values != null) {
            Collections.addAll(this.examples, values);
        }
        return this;
    }

    // @spec REQ-CORE-010
    public MetaBuilder deprecated(boolean deprecated) {
        this.deprecated = deprecated;
        return this;
    }

    // @spec REQ-CORE-010
    public MetaBuilder readOnly(boolean readOnly) {
        this.readOnly = readOnly;
        return this;
    }

    // @spec REQ-CORE-010
    public MetaBuilder custom(String key, Object value) {
        Objects.requireNonNull(key, "key");
        this.custom.put(key, value);
        return this;
    }

    // @spec REQ-CORE-010
    public MetaBuilder reset() {
        this.id = "";
        this.title = "";
        this.description = "";
        this.examples.clear();
        this.deprecated = false;
        this.readOnly = false;
        this.custom.clear();
        this.errorOverride = null;
        this.lineage = null;
        this.defaultId = false;
        return this;
    }

    public Meta build() {
        return new Meta(
                id,
                title,
                description,
                examples,
                deprecated,
                readOnly,
                custom,
                errorOverride,
                lineage,
                defaultId
        );
    }
}
