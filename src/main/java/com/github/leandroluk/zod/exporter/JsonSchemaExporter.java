package com.github.leandroluk.zod.exporter;

import com.github.leandroluk.zod.AnySchema;
import com.github.leandroluk.zod.JsonSchemaOptions;
import com.github.leandroluk.zod.JsonSchemaTarget;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.ObjectNode;
import com.github.leandroluk.zod.UnknownKeysMode;
import com.github.leandroluk.zod.ZodExportException;
import com.github.leandroluk.zod.internal.ErrorNode;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.UnwrappingNode;
import com.github.leandroluk.zod.json.JsonWriter;
import com.github.leandroluk.zod.schema.ArraySchema;
import com.github.leandroluk.zod.schema.CodecSchema;
import com.github.leandroluk.zod.schema.DefaultSchema;
import com.github.leandroluk.zod.schema.EnumSchema;
import com.github.leandroluk.zod.schema.ExtraSchemas;
import com.github.leandroluk.zod.schema.IntersectionSchema;
import com.github.leandroluk.zod.schema.LazySchema;
import com.github.leandroluk.zod.schema.LiteralSchema;
import com.github.leandroluk.zod.schema.NeverSchema;
import com.github.leandroluk.zod.schema.NullSchema;
import com.github.leandroluk.zod.schema.NumberSchema;
import com.github.leandroluk.zod.schema.PipeSchema;
import com.github.leandroluk.zod.schema.RecordSchema;
import com.github.leandroluk.zod.schema.StringSchema;
import com.github.leandroluk.zod.schema.TupleSchema;
import com.github.leandroluk.zod.schema.UnionSchema;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Exports {@code java-zod} schemas to JSON Schema (Draft 2020-12, Draft-07, Draft-04)
 * and OpenAPI 3.0 / 3.1 with deterministic sorted output.
 */
// @spec REQ-EXP-001
// @spec REQ-EXP-002
// @spec REQ-EXP-003
// @spec REQ-EXP-004
// @spec REQ-EXP-007
public final class JsonSchemaExporter {
    private JsonSchemaExporter() {}

    public static String export(AnySchema schema, JsonSchemaOptions options) {
        Objects.requireNonNull(schema, "schema");
        JsonSchemaOptions cfg = options == null ? JsonSchemaOptions.defaults() : options;

        GenCtx ctx = new GenCtx(cfg, false);
        if (cfg.reused() == JsonSchemaOptions.ReusedPolicy.REF) {
            GenCtx pre = new GenCtx(cfg, true);
            pre.generateNode(schema, schema.getMeta(), "");
            ctx.counts.putAll(pre.seen);
        }

        Map<String, Object> root = ctx.generateNode(schema, schema.getMeta(), "");

        for (Map.Entry<String, Map<String, Object>> entry : ctx.defs.entrySet()) {
            if (entry.getValue() == root) {
                entry.setValue(new LinkedHashMap<>(root));
            }
        }

        if (!root.isEmpty()) {
            switch (cfg.target()) {
                case DRAFT_2020_12 -> root.put("$schema", "https://json-schema.org/draft/2020-12/schema");
                case DRAFT_07 -> root.put("$schema", "http://json-schema.org/draft-07/schema#");
                case DRAFT_04 -> root.put("$schema", "http://json-schema.org/draft-04/schema#");
                case OPENAPI_3_0, OPENAPI_3_1 -> {
                    // OpenAPI targets do not emit $schema
                }
            }
        }

        if (!ctx.defs.isEmpty()) {
            if (cfg.target() == JsonSchemaTarget.DRAFT_07 || cfg.target() == JsonSchemaTarget.DRAFT_04) {
                root.put("definitions", ctx.defs);
            } else if (cfg.target() == JsonSchemaTarget.OPENAPI_3_0) {
                root.put("components", Map.of("schemas", ctx.defs));
            } else {
                root.put("$defs", ctx.defs);
            }
        }

        return JsonWriter.stringifySorted(root);
    }

    private static final class GenCtx {
        final JsonSchemaOptions opts;
        final boolean counting;
        final Map<String, Map<String, Object>> defs = new LinkedHashMap<>();
        final IdentityHashMap<Node, Boolean> active = new IdentityHashMap<>();
        final IdentityHashMap<Node, Integer> seen = new IdentityHashMap<>();
        final IdentityHashMap<Node, Integer> counts = new IdentityHashMap<>();
        final IdentityHashMap<Node, String> names = new IdentityHashMap<>();

        GenCtx(JsonSchemaOptions opts, boolean counting) {
            this.opts = opts;
            this.counting = counting;
        }

        String nameFor(Node n) {
            return names.computeIfAbsent(n, k -> "__schema" + names.size());
        }

        Map<String, Object> generateNode(AnySchema schema, Meta meta, String path) {
            Node raw = InternalSchemaAccess.nodeOf(schema);
            Node n = unwrapError(raw);
            NodeKind kind = n.kind();

            if (kind == NodeKind.BIG_INT || kind == NodeKind.DATE || kind == NodeKind.MAP
                    || kind == NodeKind.SET || kind == NodeKind.TRANSFORM) {
                return unrepresentable(schema, "node kind " + kind, path);
            }

            Meta effectiveMeta = meta == null ? Meta.EMPTY : meta;
            if (!counting && opts.metadataProvider() != null) {
                Optional<Meta> ext = opts.metadataProvider().apply(schema);
                if (ext != null && ext.isPresent()) {
                    effectiveMeta = mergeMeta(effectiveMeta, ext.get());
                }
            }

            String name = effectiveMeta.id();
            if (counting) {
                if (countable(kind)) {
                    int count = seen.getOrDefault(n, 0) + 1;
                    seen.put(n, count);
                    if (count > 1) {
                        return new LinkedHashMap<>();
                    }
                }
            } else if (name.isEmpty() && counts.getOrDefault(n, 0) > 1) {
                name = nameFor(n);
            }

            if (active.containsKey(n)) {
                if (name.isEmpty()) {
                    name = nameFor(n);
                }
                if (opts.cycles() == JsonSchemaOptions.CyclesPolicy.THROW) {
                    throw new ZodExportException("Cycle detected for schema \"" + name + "\"");
                }
                return makeRef(name);
            }
            if (!name.isEmpty() && defs.containsKey(name) && effectiveMeta.id().isEmpty()) {
                return makeRef(name);
            }

            active.put(n, Boolean.TRUE);
            BuildResult built;
            try {
                built = build(schema, n, kind, effectiveMeta, path);
            } finally {
                active.remove(n);
            }

            Map<String, Object> res = built.schema();
            if (!built.passthrough() && !counting && opts.override() != null) {
                opts.override().apply(schema, path, res);
            }

            if (name.isEmpty()) {
                name = names.getOrDefault(n, "");
            }
            if (name.isEmpty() || (built.passthrough() && !effectiveMeta.id().isEmpty())) {
                return res;
            }
            defs.put(name, res);
            if (opts.reused() == JsonSchemaOptions.ReusedPolicy.REF) {
                return makeRef(name);
            }
            return res;
        }

        private record BuildResult(Map<String, Object> schema, boolean passthrough) {}

        private BuildResult build(AnySchema schema, Node n, NodeKind kind, Meta meta, String path) {
            Map<String, Object> res = new LinkedHashMap<>();
            res.putAll(meta.custom());
            if (!meta.title().isEmpty()) {
                res.put("title", meta.title());
            }
            if (!meta.description().isEmpty()) {
                res.put("description", meta.description());
            }
            if (meta.deprecated()) {
                res.put("deprecated", true);
            }
            if (meta.readOnly()) {
                res.put("readOnly", true);
            }
            if (!meta.examples().isEmpty()) {
                res.put("examples", meta.examples());
            }

            switch (kind) {
                case STRING -> buildString(schema, res);
                case NUMBER -> {
                    if (schema instanceof NumberSchema<?> ns) {
                        if (ns.numberKind() == NumberSchema.NumberKind.LONG) {
                            return new BuildResult(unrepresentable(schema, "int64", path), true);
                        }
                        res.put("type", ns.numberKind().isInteger() ? "integer" : "number");
                        for (NumberSchema.NumCheck<?> check : ns.checks()) {
                            double v = check.value().doubleValue();
                            switch (check.kind()) {
                                case GT -> applyBound(res, true, true, v);
                                case GTE -> applyBound(res, true, false, v);
                                case LT -> applyBound(res, false, true, v);
                                case LTE -> applyBound(res, false, false, v);
                                case MULTIPLE_OF -> res.put("multipleOf", check.value());
                            }
                        }
                    } else {
                        res.put("type", "number");
                    }
                }
                case BOOLEAN -> res.put("type", "boolean");
                case BYTES -> {
                    res.put("type", "string");
                    res.put("contentEncoding", "base64");
                }
                case DATE -> {
                    return new BuildResult(unrepresentable(schema, "date", path), true);
                }
                case BIG_INT -> {
                    return new BuildResult(unrepresentable(schema, "bigInt", path), true);
                }
                case SET -> {
                    return new BuildResult(unrepresentable(schema, "set", path), true);
                }
                case MAP -> {
                    return new BuildResult(unrepresentable(schema, "map", path), true);
                }
                case TRANSFORM -> {
                    return new BuildResult(unrepresentable(schema, "transform", path), true);
                }
                case UNKNOWN -> {
                    if (schema instanceof NeverSchema) {
                        res.put("not", Map.of());
                    } else if (schema instanceof ExtraSchemas.NanSchema) {
                        return new BuildResult(unrepresentable(schema, "nan", path), true);
                    }
                }
                case LITERAL -> {
                    if (schema instanceof LiteralSchema<?> lit) {
                        List<?> vals = lit.values();
                        if (vals.size() == 1) {
                            res.put("const", vals.getFirst());
                        } else if (vals.size() > 1) {
                            res.put("enum", vals);
                        }
                    }
                }
                case ENUM -> {
                    if (schema instanceof EnumSchema<?> es) {
                        res.put("enum", es.stringValues());
                    }
                }
                case ARRAY -> {
                    res.put("type", "array");
                    if (schema instanceof ArraySchema<?> arr) {
                        res.put("items", generateNode(arr.element(), arr.element().getMeta(), path + "[]"));
                        if (arr.exactSize() != null) {
                            res.put("minItems", arr.exactSize());
                            res.put("maxItems", arr.exactSize());
                        }
                        if (arr.minSize() != null) {
                            res.put("minItems", arr.minSize());
                        }
                        if (arr.maxSize() != null) {
                            res.put("maxItems", arr.maxSize());
                        }
                    }
                }
                case TUPLE -> {
                    res.put("type", "array");
                    if (schema instanceof TupleSchema ts) {
                        List<Map<String, Object>> prefix = new ArrayList<>();
                        List<AnySchema> items = ts.items();
                        for (int i = 0; i < items.size(); i++) {
                            AnySchema item = items.get(i);
                            prefix.add(generateNode(item, item.getMeta(), path + "[" + i + "]"));
                        }
                        Map<String, Object> restJs = ts.restSchema() != null
                                ? generateNode(ts.restSchema(), ts.restSchema().getMeta(), path + "[]")
                                : null;

                        if (prefix.isEmpty()) {
                            if (restJs != null) {
                                res.put("items", restJs);
                            }
                        } else if (opts.target() == JsonSchemaTarget.OPENAPI_3_0) {
                            List<Map<String, Object>> variants = new ArrayList<>(prefix);
                            if (restJs != null) {
                                variants.add(restJs);
                            }
                            res.put("items", Map.of("anyOf", variants));
                        } else if (opts.target() == JsonSchemaTarget.DRAFT_2020_12
                                || opts.target() == JsonSchemaTarget.OPENAPI_3_1) {
                            res.put("prefixItems", prefix);
                            if (restJs != null) {
                                res.put("items", restJs);
                            }
                        } else {
                            res.put("items", prefix);
                            if (restJs != null) {
                                res.put("additionalItems", restJs);
                            }
                        }
                        if (!items.isEmpty()) {
                            res.put("minItems", items.size());
                        }
                        if (ts.restSchema() == null) {
                            res.put("maxItems", items.size());
                        }
                    }
                }
                case RECORD -> {
                    res.put("type", "object");
                    if (schema instanceof RecordSchema<?, ?> rc) {
                        Map<String, Object> valJs = generateNode(
                                rc.valueSchema(), rc.valueSchema().getMeta(), path + ".*"
                        );
                        res.put("additionalProperties", valJs);
                        if (opts.target() != JsonSchemaTarget.DRAFT_04
                                && opts.target() != JsonSchemaTarget.OPENAPI_3_0) {
                            Map<String, Object> keyJs = generateNode(
                                    rc.keySchema(), rc.keySchema().getMeta(), path + ".#key"
                            );
                            if (keyJs.size() != 1 || !"string".equals(keyJs.get("type"))) {
                                res.put("propertyNames", keyJs);
                            }
                        }
                    }
                }
                case OBJECT, STRUCT -> {
                    res.put("type", "object");
                    if (schema instanceof ObjectNode obj) {
                        Map<String, Object> props = new LinkedHashMap<>();
                        List<String> required = new ArrayList<>();
                        for (String fieldName : obj.fieldNames()) {
                            AnySchema fSch = obj.fieldSchema(fieldName);
                            NodeKind fk = unwrapError(InternalSchemaAccess.nodeOf(fSch)).kind();
                            if (fieldRequired(fk)) {
                                required.add(fieldName);
                            }
                            props.put(fieldName, generateNode(fSch, fSch.getMeta(), path + "." + fieldName));
                        }
                        if (!props.isEmpty()) {
                            res.put("properties", props);
                        }
                        if (!required.isEmpty()) {
                            Collections.sort(required);
                            res.put("required", required);
                        }
                        switch (obj.unknownKeysMode()) {
                            case STRICT -> res.put("additionalProperties", false);
                            case LOOSE -> {
                                // omit additionalProperties
                            }
                            case STRIP -> {
                                if (opts.io() == JsonSchemaOptions.SchemaIO.OUTPUT) {
                                    res.put("additionalProperties", false);
                                }
                            }
                            case CATCHALL -> {
                                AnySchema ca = obj.catchallSchema();
                                if (ca != null) {
                                    res.put("additionalProperties", generateNode(ca, ca.getMeta(), path + ".*"));
                                }
                            }
                        }
                    }
                }
                case UNION, DISCRIMINATED_UNION -> {
                    if (schema instanceof UnionSchema us) {
                        List<Map<String, Object>> branches = new ArrayList<>();
                        List<AnySchema> options = us.options();
                        for (int i = 0; i < options.size(); i++) {
                            AnySchema opt = options.get(i);
                            branches.add(generateNode(opt, opt.getMeta(), path + "|" + i));
                        }
                        String key = (us.mode() == UnionSchema.UnionMode.FIRST) ? "anyOf" : "oneOf";
                        res.put(key, branches);
                        if (us.mode() == UnionSchema.UnionMode.DISCRIMINATED
                                && (opts.target() == JsonSchemaTarget.OPENAPI_3_0
                                || opts.target() == JsonSchemaTarget.OPENAPI_3_1)) {
                            res.put("discriminator", Map.of("propertyName", us.discriminator()));
                        }
                    }
                }
                case INTERSECTION -> {
                    if (schema instanceof IntersectionSchema is) {
                        Map<String, Object> left = generateNode(is.left(), is.left().getMeta(), path + "&L");
                        Map<String, Object> right = generateNode(is.right(), is.right().getMeta(), path + "&R");
                        res.put("allOf", List.of(left, right));
                    }
                }
                case OPTIONAL, PREFAULT, CATCH, CUSTOM -> {
                    if (n instanceof UnwrappingNode un) {
                        return new BuildResult(generateNode(un.unwrap(), meta, path), true);
                    }
                }
                case READONLY -> {
                    if (n instanceof UnwrappingNode un) {
                        return new BuildResult(generateNode(un.unwrap(), meta.withReadOnly(true), path), true);
                    }
                }
                case NULLABLE, NULLISH -> {
                    if (schema instanceof NullSchema) {
                        if (opts.target() == JsonSchemaTarget.OPENAPI_3_0) {
                            res.put("type", "string");
                            res.put("nullable", true);
                            List<Object> nullList = new ArrayList<>();
                            nullList.add(null);
                            res.put("enum", nullList);
                        } else {
                            res.put("type", "null");
                        }
                    } else if (n instanceof UnwrappingNode un) {
                        Map<String, Object> inner = generateNode(un.unwrap(), meta, path);
                        if (opts.target() == JsonSchemaTarget.OPENAPI_3_0) {
                            return new BuildResult(annotate(inner, Map.of("nullable", true)), true);
                        }
                        if (inner.get("type") instanceof String tStr) {
                            Map<String, Object> copy = new LinkedHashMap<>(inner);
                            copy.put("type", List.of(tStr, "null"));
                            return new BuildResult(copy, true);
                        }
                        Map<String, Object> anyOfMap = new LinkedHashMap<>();
                        anyOfMap.put("anyOf", List.of(inner, Map.of("type", "null")));
                        return new BuildResult(anyOfMap, true);
                    }
                }
                case DEFAULT -> {
                    if (n instanceof UnwrappingNode un && schema instanceof DefaultSchema<?> ds) {
                        Map<String, Object> inner = generateNode(un.unwrap(), meta, path);
                        if (!ds.isDynamic()) {
                            Object defVal = ds.staticDefault();
                            if (isJsonRepresentable(defVal)) {
                                Map<String, Object> defMap = new LinkedHashMap<>();
                                defMap.put("default", defVal);
                                return new BuildResult(annotate(inner, defMap), true);
                            } else {
                                return new BuildResult(unrepresentable(schema, "default value", path), true);
                            }
                        }
                        return new BuildResult(inner, true);
                    }
                }
                case LAZY -> {
                    if (schema instanceof LazySchema<?> lz) {
                        AnySchema resolved = lz.resolve();
                        return new BuildResult(generateNode(resolved, resolved.getMeta(), path), true);
                    }
                }
                case PIPE -> {
                    if (schema instanceof PipeSchema<?, ?> ps) {
                        AnySchema target = (opts.io() == JsonSchemaOptions.SchemaIO.INPUT
                                && unwrapError(InternalSchemaAccess.nodeOf(ps.input())).kind() != NodeKind.TRANSFORM)
                                ? ps.input()
                                : ps.output();
                        if (target != null) {
                            return new BuildResult(generateNode(target, target.getMeta(), path), true);
                        }
                    }
                }
                case CODEC -> {
                    if (schema instanceof CodecSchema<?, ?> cs) {
                        AnySchema target = (opts.io() == JsonSchemaOptions.SchemaIO.INPUT)
                                ? cs.inSchema()
                                : cs.outSchema();
                        if (target != null) {
                            return new BuildResult(generateNode(target, target.getMeta(), path), true);
                        }
                    }
                }
            }
            return new BuildResult(res, false);
        }

        private void buildString(AnySchema schema, Map<String, Object> res) {
            res.put("type", "string");
            if (schema instanceof StringSchema ss) {
                if (ss.minLength() != null) {
                    res.put("minLength", ss.minLength());
                }
                if (ss.maxLength() != null) {
                    res.put("maxLength", ss.maxLength());
                }
                if (ss.firstPattern() != null) {
                    res.put("pattern", ss.firstPattern());
                }
                String mappedFormat = mapJsonSchemaFormat(ss.formatName());
                if (mappedFormat != null) {
                    res.put("format", mappedFormat);
                }
            }
        }

        private static String mapJsonSchemaFormat(String format) {
            if (format == null || format.isEmpty()) {
                return null;
            }
            return switch (format) {
                case "email" -> "email";
                case "uuid", "uuid_v4", "uuid_v6", "uuid_v7", "guid" -> "uuid";
                case "url", "http_url" -> "uri";
                case "hostname" -> "hostname";
                case "ipv4" -> "ipv4";
                case "ipv6" -> "ipv6";
                case "iso_date" -> "date";
                case "iso_time" -> "time";
                case "iso_datetime" -> "date-time";
                case "iso_duration" -> "duration";
                default -> null;
            };
        }

        private boolean fieldRequired(NodeKind fk) {
            return switch (fk) {
                case OPTIONAL, NULLISH, PREFAULT, CATCH -> false;
                case DEFAULT -> opts.io() == JsonSchemaOptions.SchemaIO.OUTPUT;
                default -> true;
            };
        }

        private void applyBound(Map<String, Object> res, boolean lower, boolean exclusive, double v) {
            String key = lower ? "minimum" : "maximum";
            String exKey = lower ? "exclusiveMinimum" : "exclusiveMaximum";
            if (opts.target() == JsonSchemaTarget.DRAFT_04 || opts.target() == JsonSchemaTarget.OPENAPI_3_0) {
                if (res.get(key) instanceof Number oldNum) {
                    double old = oldNum.doubleValue();
                    if ((old == v && !exclusive) || (lower && old > v) || (!lower && old < v)) {
                        return;
                    }
                }
                res.put(key, formatNum(v));
                if (exclusive) {
                    res.put(exKey, true);
                } else {
                    res.remove(exKey);
                }
                return;
            }
            String targetKey = exclusive ? exKey : key;
            if (res.get(targetKey) instanceof Number oldNum) {
                double old = oldNum.doubleValue();
                if ((lower && old >= v) || (!lower && old <= v)) {
                    return;
                }
            }
            res.put(targetKey, formatNum(v));
        }

        private static Number formatNum(double d) {
            if (d == Math.rint(d) && !Double.isInfinite(d) && Math.abs(d) <= Integer.MAX_VALUE) {
                return (int) d;
            }
            return d;
        }

        private Map<String, Object> unrepresentable(AnySchema schema, String reason, String path) {
            if (opts.unrepresentableHandler() != null) {
                return opts.unrepresentableHandler().handle(schema, path, reason);
            }
            if (opts.unrepresentable() == JsonSchemaOptions.UnrepresentablePolicy.THROW) {
                throw new ZodExportException("Unrepresentable " + reason + " at \"" + path + "\"");
            }
            return new LinkedHashMap<>();
        }

        private Map<String, Object> annotate(Map<String, Object> sub, Map<String, Object> extra) {
            boolean refSiblingsIgnored = opts.target() == JsonSchemaTarget.DRAFT_07
                    || opts.target() == JsonSchemaTarget.DRAFT_04
                    || opts.target() == JsonSchemaTarget.OPENAPI_3_0;
            Map<String, Object> out;
            if (sub.containsKey("$ref") && refSiblingsIgnored) {
                out = new LinkedHashMap<>();
                out.put("allOf", List.of(sub));
            } else {
                out = new LinkedHashMap<>(sub);
            }
            out.putAll(extra);
            return out;
        }

        private Map<String, Object> makeRef(String id) {
            String prefix = switch (opts.target()) {
                case DRAFT_07, DRAFT_04 -> "#/definitions/";
                case OPENAPI_3_0, OPENAPI_3_1 -> "#/components/schemas/";
                case DRAFT_2020_12 -> "#/$defs/";
            };
            String uri = opts.uriMapper() != null ? opts.uriMapper().apply(id) : prefix + id;
            Map<String, Object> refMap = new LinkedHashMap<>();
            refMap.put("$ref", uri);
            return refMap;
        }

        private static boolean countable(NodeKind k) {
            return switch (k) {
                case UNKNOWN, OPTIONAL, NULLABLE, NULLISH, DEFAULT, PREFAULT, CATCH,
                        READONLY, PIPE, CODEC, CUSTOM -> false;
                default -> true;
            };
        }

        private static Node unwrapError(Node n) {
            while (n instanceof ErrorNode en) {
                n = en.inner();
            }
            return n;
        }

        private static Meta mergeMeta(Meta base, Meta ext) {
            Map<String, Object> mergedCustom = new LinkedHashMap<>(base.custom());
            mergedCustom.putAll(ext.custom());
            return new Meta(
                    base.id(),
                    !ext.title().isEmpty() ? ext.title() : base.title(),
                    !ext.description().isEmpty() ? ext.description() : base.description(),
                    !ext.examples().isEmpty() ? ext.examples() : base.examples(),
                    base.deprecated() || ext.deprecated(),
                    base.readOnly() || ext.readOnly(),
                    mergedCustom,
                    base.errorOverride(),
                    base.lineage(),
                    base.defaultId()
            );
        }

        private static boolean isJsonRepresentable(Object v) {
            try {
                JsonWriter.stringify(v);
                return true;
            } catch (RuntimeException e) {
                return false;
            }
        }
    }
}
