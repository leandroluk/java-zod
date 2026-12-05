package io.github.leandroluk.zod.exporter;

import io.github.leandroluk.zod.AnySchema;
import io.github.leandroluk.zod.Schema;
import io.github.leandroluk.zod.Z;
import io.github.leandroluk.zod.ZodExportException;
import io.github.leandroluk.zod.json.JsonDecoder;
import io.github.leandroluk.zod.json.JsonNumber;
import io.github.leandroluk.zod.schema.ArraySchema;
import io.github.leandroluk.zod.schema.NumberSchema;
import io.github.leandroluk.zod.schema.ObjectSchema;
import io.github.leandroluk.zod.schema.StringSchema;
import io.github.leandroluk.zod.schema.TupleSchema;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Reconstructs executable {@code java-zod} schemas from JSON Schema documents.
 */
// @spec REQ-EXP-005
// @spec REQ-EXP-006
public final class JsonSchemaImporter {
    private static final List<String> UNSUPPORTED_KEYWORDS = List.of(
            "patternProperties",
            "contains",
            "minContains",
            "maxContains",
            "dependentSchemas",
            "dependentRequired",
            "dependencies",
            "unevaluatedProperties",
            "unevaluatedItems",
            "$dynamicRef",
            "$recursiveRef",
            "$anchor"
    );

    private JsonSchemaImporter() {}

    public static Schema<?> fromJsonSchema(String json) {
        Objects.requireNonNull(json, "json");
        Object decoded = JsonDecoder.decode(json);
        return buildRoot(decoded);
    }

    public static Schema<?> fromJsonSchema(byte[] utf8Json) {
        Objects.requireNonNull(utf8Json, "utf8Json");
        Object decoded = JsonDecoder.decode(utf8Json);
        return buildRoot(decoded);
    }

    private static Schema<?> buildRoot(Object decoded) {
        if (decoded instanceof Boolean b) {
            return b ? Z.any() : Z.never();
        }
        if (!(decoded instanceof Map<?, ?> rawRoot)) {
            throw new ZodExportException("JSON Schema root must be a JSON object or boolean");
        }
        Map<String, Object> root = asStringMap(rawRoot);
        ImportCtx ctx = new ImportCtx(root);
        return ctx.importNode(root, "#");
    }

    private static final class ImportCtx {
        private final Map<String, Object> root;
        private final Map<String, Schema<?>> cache = new LinkedHashMap<>();

        ImportCtx(Map<String, Object> root) {
            this.root = root;
        }

        Schema<?> importNode(Object raw, String path) {
            if (raw instanceof Boolean b) {
                return b ? Z.any() : Z.never();
            }
            if (!(raw instanceof Map<?, ?> rawMap)) {
                throw new ZodExportException("Invalid JSON Schema node at \"" + path + "\"");
            }
            Map<String, Object> doc = asStringMap(rawMap);
            for (String kw : UNSUPPORTED_KEYWORDS) {
                if (doc.containsKey(kw)) {
                    throw new ZodExportException("Unsupported JSON Schema keyword \"" + kw + "\" at \"" + path + "\"");
                }
            }

            if (doc.get("$ref") instanceof String refStr) {
                Schema<?> target = resolveRef(refStr, path);
                return applyMetaAndDefault(target, doc);
            }
            if (doc.containsKey("$ref")) {
                throw new ZodExportException("Invalid $ref value at \"" + path + "\"");
            }

            if (doc.isEmpty()) {
                return Z.any();
            }

            Schema<?> base = buildBaseSchema(doc, path);
            if (Boolean.TRUE.equals(doc.get("nullable"))) {
                base = base.nullable();
            }
            base = applyConditionals(base, doc, path);
            return applyMetaAndDefault(base, doc);
        }

        @SuppressWarnings("unchecked")
        private Schema<?> resolveRef(String ref, String path) {
            if (!ref.startsWith("#")) {
                throw new ZodExportException("Remote or relative $ref \"" + ref + "\" is not supported at \"" + path + "\"");
            }
            Schema<?> existing = cache.get(ref);
            if (existing != null) {
                return existing;
            }
            // Pre-register lazy proxy so recursive field/element references resolve once built
            Schema<Object> lazyProxy = Z.lazy(() -> (Schema<Object>) cache.get(ref));
            cache.put(ref, lazyProxy);
            Object targetNode = lookupPointer(root, ref);
            Schema<?> built = importNode(targetNode, ref);
            cache.put(ref, built);
            return built;
        }

        private static Object lookupPointer(Map<String, Object> root, String pointer) {
            if ("#".equals(pointer) || "#/".equals(pointer)) {
                return root;
            }
            String body = pointer.startsWith("#/") ? pointer.substring(2) : pointer.substring(1);
            String[] segments = body.split("/");
            Object cur = root;
            for (String seg : segments) {
                String unescaped = seg.replace("~1", "/").replace("~0", "~");
                if (cur instanceof Map<?, ?> m) {
                    if (!m.containsKey(unescaped)) {
                        throw new ZodExportException("Unresolvable JSON pointer \"" + pointer + "\"");
                    }
                    cur = m.get(unescaped);
                } else if (cur instanceof List<?> list) {
                    int idx;
                    try {
                        idx = Integer.parseInt(unescaped);
                    } catch (NumberFormatException e) {
                        throw new ZodExportException("Invalid array index in JSON pointer \"" + pointer + "\"");
                    }
                    if (idx < 0 || idx >= list.size()) {
                        throw new ZodExportException("Index out of bounds in JSON pointer \"" + pointer + "\"");
                    }
                    cur = list.get(idx);
                } else {
                    throw new ZodExportException("Unresolvable JSON pointer \"" + pointer + "\"");
                }
            }
            return cur;
        }

        private Schema<?> buildBaseSchema(Map<String, Object> doc, String path) {
            if (doc.containsKey("const")) {
                return literalFromJson(doc.get("const"));
            }
            if (doc.get("enum") instanceof List<?> values) {
                if (values.isEmpty()) {
                    return Z.never();
                }
                boolean allStrings = values.stream().allMatch(v -> v instanceof String);
                if (allStrings) {
                    List<String> strs = values.stream().map(v -> (String) v).toList();
                    return Z.enumeration(strs);
                }
                // JSON null cannot be a literal value; model it as nullability of the remaining literals
                Object[] literals = values.stream()
                        .filter(Objects::nonNull)
                        .map(JsonSchemaImporter::normalizeJsonValue)
                        .toArray();
                if (literals.length == 0) {
                    return Z.nullValue();
                }
                Schema<?> literal = Z.literal(literals);
                return literals.length < values.size() ? literal.nullable() : literal;
            }
            if (doc.get("allOf") instanceof List<?> allOfList) {
                return buildAllOf(allOfList, doc, path);
            }
            if (doc.get("anyOf") instanceof List<?> anyOfList) {
                return buildUnion(anyOfList, false, path);
            }
            if (doc.get("oneOf") instanceof List<?> oneOfList) {
                return buildUnion(oneOfList, true, path);
            }
            if (isStandaloneNot(doc)) {
                Object notRaw = doc.get("not");
                if (notRaw instanceof Map<?, ?> notMap && notMap.isEmpty()) {
                    return Z.never();
                }
                if (Boolean.TRUE.equals(notRaw)) {
                    return Z.never();
                }
                if (Boolean.FALSE.equals(notRaw)) {
                    return Z.any();
                }
                Schema<?> forbidden = importNode(notRaw, path + ".not");
                return Z.any().refine(v -> !forbidden.safeParse(v).isSuccess(), Z.refineMessage("Must not match negated schema"));
            }

            Object rawType = doc.get("type");
            if (rawType instanceof String typeName) {
                return buildTypedSchema(typeName, doc, path);
            }
            if (rawType instanceof List<?> typeList) {
                if (typeList.isEmpty()) {
                    return Z.never();
                }
                boolean hasNull = typeList.stream().anyMatch("null"::equals);
                List<String> nonNullTypes = new ArrayList<>();
                for (Object item : typeList) {
                    if (item instanceof String s && !"null".equals(s)) {
                        nonNullTypes.add(s);
                    }
                }
                if (nonNullTypes.isEmpty()) {
                    return Z.nullValue();
                }
                Schema<?> inner;
                if (nonNullTypes.size() == 1) {
                    inner = buildTypedSchema(nonNullTypes.getFirst(), doc, path);
                } else {
                    AnySchema[] branches = nonNullTypes.stream()
                            .map(t -> (AnySchema) buildTypedSchema(t, doc, path))
                            .toArray(AnySchema[]::new);
                    inner = Z.union(branches);
                }
                return hasNull ? inner.nullable() : inner;
            }

            // Infer from keywords when "type" is omitted
            if (doc.containsKey("properties") || doc.containsKey("additionalProperties")
                    || doc.containsKey("required") || doc.containsKey("minProperties") || doc.containsKey("maxProperties")) {
                return buildObject(doc, path);
            }
            if (doc.containsKey("items") || doc.containsKey("prefixItems")
                    || doc.containsKey("minItems") || doc.containsKey("maxItems") || doc.containsKey("uniqueItems")) {
                return buildArrayOrTuple(doc, path);
            }
            if (doc.containsKey("minLength") || doc.containsKey("maxLength")
                    || doc.containsKey("pattern") || doc.containsKey("format")) {
                return buildString(doc);
            }
            if (doc.containsKey("minimum") || doc.containsKey("maximum")
                    || doc.containsKey("exclusiveMinimum") || doc.containsKey("exclusiveMaximum")
                    || doc.containsKey("multipleOf")) {
                return buildNumber(doc, false);
            }
            return Z.any();
        }

        /** True when {@code not} is the schema's only applicator, so buildBaseSchema already applies it. */
        private static boolean isStandaloneNot(Map<String, Object> doc) {
            return doc.containsKey("not")
                    && !doc.containsKey("const")
                    && !(doc.get("enum") instanceof List<?>)
                    && !(doc.get("allOf") instanceof List<?>)
                    && !(doc.get("anyOf") instanceof List<?>)
                    && !(doc.get("oneOf") instanceof List<?>)
                    && !doc.containsKey("type")
                    && !doc.containsKey("properties")
                    && !doc.containsKey("items")
                    && !doc.containsKey("prefixItems");
        }

        private static Schema<?> applyRequiredKeys(Schema<?> schema, Set<String> keys) {
            if (keys.isEmpty()) {
                return schema;
            }
            return schema.refine(v -> ((Map<?, ?>) v).keySet().containsAll(keys),
                    Z.refineMessage("Missing required property"));
        }

        private Schema<?> buildTypedSchema(String typeName, Map<String, Object> doc, String path) {
            return switch (typeName) {
                case "string" -> buildString(doc);
                case "integer" -> buildNumber(doc, true);
                case "number" -> buildNumber(doc, false);
                case "boolean" -> Z.bool();
                case "null" -> Z.nullValue();
                case "array" -> buildArrayOrTuple(doc, path);
                case "object" -> buildObject(doc, path);
                default -> throw new ZodExportException("Unsupported JSON Schema type \"" + typeName + "\" at \"" + path + "\"");
            };
        }

        private Schema<?> buildString(Map<String, Object> doc) {
            if ("base64".equals(doc.get("contentEncoding"))) {
                return Z.bytes();
            }
            StringSchema s = switch (doc.get("format") instanceof String fmt ? fmt : "") {
                case "email" -> Z.email();
                case "uuid" -> Z.uuid();
                case "uri" -> Z.url();
                case "hostname" -> Z.hostname();
                case "ipv4" -> Z.ipv4();
                case "ipv6" -> Z.ipv6();
                case "date" -> Z.iso().date();
                case "time" -> Z.iso().time();
                case "date-time" -> Z.iso().dateTime();
                case "duration" -> Z.iso().duration();
                default -> Z.string();
            };
            if (doc.get("minLength") instanceof Number minLen) {
                s = s.min(minLen.intValue());
            }
            if (doc.get("maxLength") instanceof Number maxLen) {
                s = s.max(maxLen.intValue());
            }
            if (doc.get("pattern") instanceof String pat) {
                s = s.regex(pat);
            }
            return s;
        }

        private Schema<?> buildNumber(Map<String, Object> doc, boolean integer) {
            if (integer) {
                NumberSchema<Integer> n = Z.integer();
                if (doc.get("minimum") instanceof Number min) {
                    if (Boolean.TRUE.equals(doc.get("exclusiveMinimum"))) {
                        n = n.gt(min.intValue());
                    } else {
                        n = n.gte(min.intValue());
                    }
                }
                if (doc.get("exclusiveMinimum") instanceof Number exMin) {
                    n = n.gt(exMin.intValue());
                }
                if (doc.get("maximum") instanceof Number max) {
                    if (Boolean.TRUE.equals(doc.get("exclusiveMaximum"))) {
                        n = n.lt(max.intValue());
                    } else {
                        n = n.lte(max.intValue());
                    }
                }
                if (doc.get("exclusiveMaximum") instanceof Number exMax) {
                    n = n.lt(exMax.intValue());
                }
                if (doc.get("multipleOf") instanceof Number mult) {
                    n = n.multipleOf(mult.intValue());
                }
                return n;
            }

            NumberSchema<Double> n = Z.number();
            if (doc.get("minimum") instanceof Number min) {
                if (Boolean.TRUE.equals(doc.get("exclusiveMinimum"))) {
                    n = n.gt(min.doubleValue());
                } else {
                    n = n.gte(min.doubleValue());
                }
            }
            if (doc.get("exclusiveMinimum") instanceof Number exMin) {
                n = n.gt(exMin.doubleValue());
            }
            if (doc.get("maximum") instanceof Number max) {
                if (Boolean.TRUE.equals(doc.get("exclusiveMaximum"))) {
                    n = n.lt(max.doubleValue());
                } else {
                    n = n.lte(max.doubleValue());
                }
            }
            if (doc.get("exclusiveMaximum") instanceof Number exMax) {
                n = n.lt(exMax.doubleValue());
            }
            if (doc.get("multipleOf") instanceof Number mult) {
                n = n.multipleOf(mult.doubleValue());
            }
            return n;
        }

        private Schema<?> buildArrayOrTuple(Map<String, Object> doc, String path) {
            if (doc.get("prefixItems") instanceof List<?> prefixList) {
                List<AnySchema> items = new ArrayList<>();
                for (int i = 0; i < prefixList.size(); i++) {
                    items.add(importNode(prefixList.get(i), path + "[" + i + "]"));
                }
                TupleSchema tuple = Z.tuple(items.toArray(AnySchema[]::new));
                if (doc.containsKey("items") && !(Boolean.FALSE.equals(doc.get("items")))) {
                    tuple = tuple.rest(importNode(doc.get("items"), path + "[]"));
                }
                return applyArrayRefinements(tuple, doc);
            }

            Object rawItems = doc.get("items");
            if (rawItems instanceof List<?> tupleItems) {
                List<AnySchema> items = new ArrayList<>();
                for (int i = 0; i < tupleItems.size(); i++) {
                    items.add(importNode(tupleItems.get(i), path + "[" + i + "]"));
                }
                TupleSchema tuple = Z.tuple(items.toArray(AnySchema[]::new));
                if (doc.containsKey("additionalItems") && !(Boolean.FALSE.equals(doc.get("additionalItems")))) {
                    tuple = tuple.rest(importNode(doc.get("additionalItems"), path + "[]"));
                }
                return applyArrayRefinements(tuple, doc);
            }

            Schema<?> elem = rawItems != null ? importNode(rawItems, path + "[]") : Z.any();
            @SuppressWarnings("unchecked")
            ArraySchema<Object> arr = Z.array((Schema<Object>) elem);
            if (doc.get("minItems") instanceof Number minItems) {
                arr = arr.min(minItems.intValue());
            }
            if (doc.get("maxItems") instanceof Number maxItems) {
                arr = arr.max(maxItems.intValue());
            }
            return applyArrayRefinements(arr, doc);
        }

        private static Schema<?> applyArrayRefinements(Schema<?> schema, Map<String, Object> doc) {
            if (!Boolean.TRUE.equals(doc.get("uniqueItems"))) {
                return schema;
            }
            return schema.refine(val -> {
                Set<Object> seen = new HashSet<>();
                for (Object item : (List<?>) val) {
                    if (!seen.add(item)) {
                        return false;
                    }
                }
                return true;
            }, Z.refineMessage("Array items must be unique"));
        }

        @SuppressWarnings("unchecked")
        private Schema<?> buildObject(Map<String, Object> doc, String path) {
            boolean hasProperties = doc.containsKey("properties");
            Object addProps = doc.get("additionalProperties");
            Object propNames = doc.get("propertyNames");

            if (!hasProperties && addProps != null && !(addProps instanceof Boolean)) {
                Schema<Object> valSchema = (Schema<Object>) importNode(addProps, path + ".*");
                Schema<String> keySchema = propNames != null
                        ? (Schema<String>) importNode(propNames, path + ".#key")
                        : Z.string();
                Schema<?> rec = Z.record(keySchema, valSchema);
                return applyObjectSizeBounds(applyRequiredKeys(rec, requiredNames(doc)), doc);
            }

            Map<String, Object> props = hasProperties && doc.get("properties") instanceof Map<?, ?> m
                    ? asStringMap(m)
                    : Map.of();
            Set<String> required = requiredNames(doc);
            Set<String> undeclaredRequired = new LinkedHashSet<>(required);
            undeclaredRequired.removeAll(props.keySet());

            ObjectSchema obj = Z.object(b -> {
                for (Map.Entry<String, Object> entry : props.entrySet()) {
                    String name = entry.getKey();
                    Schema<?> fieldSchema = importNode(entry.getValue(), path + "." + name);
                    boolean hasDefault = entry.getValue() instanceof Map<?, ?> pm && pm.containsKey("default");
                    // A defaulted property already tolerates absence; wrapping it in optional() would
                    // short-circuit the default when the key is missing.
                    if (!required.contains(name) && !hasDefault) {
                        fieldSchema = fieldSchema.optional();
                    }
                    b.field(name, fieldSchema);
                }
            });

            if (Boolean.FALSE.equals(addProps)) {
                obj = obj.strict();
            } else if (Boolean.TRUE.equals(addProps)) {
                obj = obj.loose();
            } else if (addProps instanceof Map<?, ?>) {
                obj = obj.catchall(importNode(addProps, path + ".*"));
            } else {
                // Omitted additionalProperties defaults to allowing extra properties in JSON Schema
                obj = obj.loose();
            }
            return applyObjectSizeBounds(applyRequiredKeys(obj, undeclaredRequired), doc);
        }

        private static Set<String> requiredNames(Map<String, Object> doc) {
            Set<String> required = new LinkedHashSet<>();
            if (doc.get("required") instanceof List<?> reqList) {
                for (Object r : reqList) {
                    if (r instanceof String s) {
                        required.add(s);
                    }
                }
            }
            return required;
        }

        private static Schema<?> applyObjectSizeBounds(Schema<?> schema, Map<String, Object> doc) {
            Integer minProps = doc.get("minProperties") instanceof Number n ? n.intValue() : null;
            Integer maxProps = doc.get("maxProperties") instanceof Number n ? n.intValue() : null;
            Schema<?> out = schema;
            if (minProps != null) {
                int min = minProps;
                out = out.refine(v -> ((Map<?, ?>) v).size() >= min,
                        Z.refineMessage("Object must have at least " + min + " properties"));
            }
            if (maxProps != null) {
                int max = maxProps;
                out = out.refine(v -> ((Map<?, ?>) v).size() <= max,
                        Z.refineMessage("Object must have at most " + max + " properties"));
            }
            return out;
        }

        private Schema<?> buildAllOf(List<?> list, Map<String, Object> parentDoc, String path) {
            if (list.isEmpty()) {
                return Z.any();
            }
            if (list.size() == 1) {
                return importNode(list.getFirst(), path + "&0");
            }
            AnySchema acc = importNode(list.getFirst(), path + "&0");
            for (int i = 1; i < list.size(); i++) {
                AnySchema next = importNode(list.get(i), path + "&" + i);
                acc = Z.intersection(acc, next);
            }
            return (Schema<?>) acc;
        }

        private Schema<?> buildUnion(List<?> list, boolean xor, String path) {
            if (list.isEmpty()) {
                return Z.never();
            }
            if (list.size() == 1) {
                return importNode(list.getFirst(), path + "|0");
            }
            AnySchema[] options = new AnySchema[list.size()];
            for (int i = 0; i < list.size(); i++) {
                options[i] = importNode(list.get(i), path + "|" + i);
            }
            return xor ? Z.xor(options) : Z.union(options);
        }

        private Schema<?> applyConditionals(Schema<?> base, Map<String, Object> doc, String path) {
            Schema<?> cur = base;
            if (doc.containsKey("not") && !isStandaloneNot(doc)) {
                Schema<?> forbidden = importNode(doc.get("not"), path + ".not");
                cur = cur.refine(v -> !forbidden.safeParse(v).isSuccess(),
                        Z.refineMessage("Value matched forbidden \"not\" schema"));
            }
            if (doc.containsKey("if")) {
                Schema<?> cond = importNode(doc.get("if"), path + ".if");
                Schema<?> thenSch = doc.containsKey("then") ? importNode(doc.get("then"), path + ".then") : null;
                Schema<?> elseSch = doc.containsKey("else") ? importNode(doc.get("else"), path + ".else") : null;
                cur = cur.superRefine((val, ctx) -> {
                    boolean matched = cond.safeParse(val).isSuccess();
                    Schema<?> branch = matched ? thenSch : elseSch;
                    if (branch != null) {
                        var res = branch.safeParse(val);
                        if (!res.isSuccess()) {
                            ctx.addCustomIssue("Conditional schema failed");
                        }
                    }
                });
            }
            return cur;
        }

        @SuppressWarnings("unchecked")
        private static Schema<?> applyMetaAndDefault(Schema<?> schema, Map<String, Object> doc) {
            Schema<?> cur = schema;
            if (doc.containsKey("default")) {
                Object rawDef = doc.get("default");
                Object defVal = rawDef instanceof Double && "number".equals(doc.get("type"))
                        ? rawDef
                        : normalizeAnnotationValue(rawDef);
                Schema<Object> typed = (Schema<Object>) cur;
                cur = typed.defaultValue(defVal);
            }
            String title = doc.get("title") instanceof String t ? t : null;
            String description = doc.get("description") instanceof String d ? d : null;
            boolean deprecated = Boolean.TRUE.equals(doc.get("deprecated"));
            boolean readOnly = Boolean.TRUE.equals(doc.get("readOnly"));
            Object[] examples = doc.get("examples") instanceof List<?> ex
                    ? ex.stream().map(JsonSchemaImporter::normalizeAnnotationValue).toArray()
                    : null;
            if (title != null || description != null || deprecated || readOnly || examples != null) {
                cur = cur.meta(b -> {
                    if (title != null) {
                        b.title(title);
                    }
                    if (description != null) {
                        b.description(description);
                    }
                    if (deprecated) {
                        b.deprecated(true);
                    }
                    if (readOnly) {
                        b.readOnly(true);
                    }
                    if (examples != null) {
                        b.examples(examples);
                    }
                });
            }
            return cur;
        }
    }

    private static Schema<?> literalFromJson(Object raw) {
        Object norm = normalizeJsonValue(raw);
        if (norm == null) {
            return Z.nullValue();
        }
        return Z.literal(norm);
    }

    private static Object normalizeJsonValue(Object raw) {
        return normalizeJsonValue(raw, false);
    }

    private static Object normalizeJsonValue(Object raw, boolean integral) {
        if (raw instanceof JsonNumber jn) {
            String text = jn.raw();
            if (text.indexOf('.') < 0 && text.indexOf('e') < 0 && text.indexOf('E') < 0) {
                return jn.bigIntegerValue();
            }
            return jn.bigDecimalValue();
        }
        if (integral && raw instanceof Double d && d == Math.rint(d) && Math.abs(d) <= 9.007199254740991E15) {
            long l = d.longValue();
            return l == (int) l ? (Object) (int) l : (Object) l;
        }
        if (raw instanceof List<?> list) {
            List<Object> out = new ArrayList<>(list.size());
            for (Object item : list) {
                out.add(normalizeJsonValue(item, integral));
            }
            return out;
        }
        if (raw instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                out.put(String.valueOf(e.getKey()), normalizeJsonValue(e.getValue(), integral));
            }
            return out;
        }
        return raw;
    }

    /** Normalizes default/examples: integer-valued numbers become Integer/Long instead of Double. */
    private static Object normalizeAnnotationValue(Object raw) {
        return normalizeJsonValue(raw, true);
    }

    private static Map<String, Object> asStringMap(Map<?, ?> raw) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : raw.entrySet()) {
            out.put(String.valueOf(e.getKey()), e.getValue());
        }
        return out;
    }
}
