package io.github.leandroluk.zod.exporter;

import io.github.leandroluk.zod.AnySchema;
import io.github.leandroluk.zod.GraphQLOptions;
import io.github.leandroluk.zod.ObjectNode;
import io.github.leandroluk.zod.ZodExportException;
import io.github.leandroluk.zod.internal.ErrorNode;
import io.github.leandroluk.zod.internal.InternalSchemaAccess;
import io.github.leandroluk.zod.internal.Node;
import io.github.leandroluk.zod.internal.NodeKind;
import io.github.leandroluk.zod.internal.UnwrappingNode;
import io.github.leandroluk.zod.schema.ArraySchema;
import io.github.leandroluk.zod.schema.EnumSchema;
import io.github.leandroluk.zod.schema.LazySchema;
import io.github.leandroluk.zod.schema.LiteralSchema;
import io.github.leandroluk.zod.schema.NumberSchema;
import io.github.leandroluk.zod.schema.UnionSchema;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Generates deterministic GraphQL Schema Definition Language (SDL) from {@code java-zod} schemas.
 */
// @spec REQ-GQL-001
// @spec REQ-GQL-002
// @spec REQ-GQL-003
// @spec REQ-GQL-004
// @spec REQ-GQL-005
public final class GraphQLExporter {
    private GraphQLExporter() {}

    public static String toSDL(AnySchema root, GraphQLOptions options) {
        Objects.requireNonNull(root, "schema");
        GraphQLOptions opts = options == null ? GraphQLOptions.defaults() : options;
        Ctx ctx = new Ctx(opts);
        ctx.resolveType(root, "Root");
        return ctx.render();
    }

    private static final class Ctx {
        private final GraphQLOptions opts;
        private final Set<String> usedNames = new LinkedHashSet<>();
        private final Map<Object, String> identityToName = new IdentityHashMap<>();

        private final Set<String> scalars = new TreeSet<>();
        private final Map<String, List<String>> enums = new TreeMap<>();
        private final Map<String, List<String>> unions = new TreeMap<>();
        private final Map<String, List<String>> objects = new TreeMap<>();

        Ctx(GraphQLOptions opts) {
            this.opts = opts;
        }

        String resolveType(AnySchema schema, String fallbackHint) {
            NullUnwrap unwrapped = unwrapModifiers(schema);
            AnySchema core = unwrapped.core();
            boolean nonNull = unwrapped.required() && lazyTargetRequired(core);

            String gqlBase = buildBaseType(core, fallbackHint);
            return nonNull ? gqlBase + "!" : gqlBase;
        }

        /** A lazy target may itself be optional/nullable; follow lazy chains (cycle-safe) to find out. */
        private boolean lazyTargetRequired(AnySchema core) {
            Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            AnySchema cur = core;
            while (cur instanceof LazySchema<?> lz && seen.add(lz.cycleIdentity())) {
                NullUnwrap inner = unwrapModifiers(lz.resolve());
                if (!inner.required()) {
                    return false;
                }
                cur = inner.core();
            }
            return true;
        }

        private String buildBaseType(AnySchema schema, String fallbackHint) {
            Node n = unwrapError(InternalSchemaAccess.nodeOf(schema));
            NodeKind kind = n.kind();

            return switch (kind) {
                case LAZY -> {
                    LazySchema<?> lz = (LazySchema<?>) schema;
                    Object cycleId = lz.cycleIdentity();
                    String existing = identityToName.get(cycleId);
                    if (existing != null) {
                        yield existing;
                    }
                    AnySchema resolved = lz.resolve();
                    NullUnwrap ru = unwrapModifiers(resolved);
                    String coreExisting = identityToName.get(ru.core());
                    if (coreExisting != null) {
                        identityToName.put(cycleId, coreExisting);
                        yield coreExisting;
                    }
                    NodeKind rk = unwrapError(InternalSchemaAccess.nodeOf(ru.core())).kind();
                    if (rk != NodeKind.OBJECT && rk != NodeKind.STRUCT) {
                        yield buildBaseType(ru.core(), fallbackHint);
                    }
                    String name = allocateName(lz.getMeta().id(), resolved.getMeta().id(), fallbackHint);
                    identityToName.put(cycleId, name);
                    identityToName.put(ru.core(), name);
                    buildObjectFields(name, (ObjectNode) ru.core());
                    yield name;
                }
                case STRING -> {
                    String id = schema.getMeta().id();
                    if ("ID".equalsIgnoreCase(id)) {
                        yield "ID";
                    }
                    yield "String";
                }
                case NUMBER -> {
                    if (schema instanceof NumberSchema<?> ns) {
                        if (ns.numberKind() == NumberSchema.NumberKind.LONG) {
                            scalars.add("BigInt");
                            yield "BigInt";
                        }
                        yield ns.numberKind().isInteger() ? "Int" : "Float";
                    }
                    yield "Float";
                }
                case BOOLEAN -> "Boolean";
                case DATE -> {
                    scalars.add("DateTime");
                    yield "DateTime";
                }
                case BIG_INT -> {
                    scalars.add("BigInt");
                    yield "BigInt";
                }
                case BYTES -> {
                    scalars.add("Bytes");
                    yield "Bytes";
                }
                case LITERAL -> {
                    LiteralSchema<?> lit = (LiteralSchema<?>) schema;
                    if (!lit.values().isEmpty()) {
                        Object v = lit.values().getFirst();
                        if (v instanceof Boolean) {
                            yield "Boolean";
                        }
                        if (v instanceof Integer || v instanceof Long || v instanceof Short || v instanceof Byte) {
                            yield "Int";
                        }
                        if (v instanceof Number) {
                            yield "Float";
                        }
                    }
                    yield "String";
                }
                case ENUM -> {
                    EnumSchema<?> es = (EnumSchema<?>) schema;
                    String existing = identityToName.get(schema);
                    if (existing != null) {
                        yield existing;
                    }
                    String name = allocateName(schema.getMeta().id(), "", fallbackHint);
                    identityToName.put(schema, name);
                    enums.put(name, es.stringValues().stream().map(Ctx::sanitizeEnumValue).toList());
                    yield name;
                }
                case ARRAY -> {
                    ArraySchema<?> arr = (ArraySchema<?>) schema;
                    String elemType = resolveType(arr.element(), singularize(fallbackHint) + "Item");
                    yield "[" + elemType + "]";
                }
                case OBJECT, STRUCT -> {
                    ObjectNode obj = (ObjectNode) schema;
                    String existing = identityToName.get(obj);
                    if (existing != null) {
                        yield existing;
                    }
                    String name = allocateName(schema.getMeta().id(), "", fallbackHint);
                    identityToName.put(obj, name);
                    buildObjectFields(name, obj);
                    yield name;
                }
                case UNION, DISCRIMINATED_UNION -> {
                    if (opts.inputTypes()) {
                        throw new ZodExportException("GraphQL input types do not support unions");
                    }
                    UnionSchema us = (UnionSchema) schema;
                    String existing = identityToName.get(us);
                    if (existing != null) {
                        yield existing;
                    }
                    List<String> memberNames = new ArrayList<>();
                    List<AnySchema> options = us.options();
                    for (int i = 0; i < options.size(); i++) {
                        NullUnwrap memberUnwrap = unwrapModifiers(options.get(i));
                        NodeKind mk = unwrapError(InternalSchemaAccess.nodeOf(memberUnwrap.core())).kind();
                        if (mk != NodeKind.OBJECT && mk != NodeKind.STRUCT && mk != NodeKind.LAZY) {
                            throw new ZodExportException("GraphQL union members must be object types, found " + mk);
                        }
                        String memberType = buildBaseType(memberUnwrap.core(), fallbackHint + "Option" + (i + 1));
                        if (!objects.containsKey(memberType) && !identityToName.containsValue(memberType)) {
                            throw new ZodExportException("GraphQL union members must resolve to object types");
                        }
                        memberNames.add(memberType);
                    }
                    String name = allocateName(schema.getMeta().id(), "", fallbackHint);
                    identityToName.put(us, name);
                    unions.put(name, memberNames);
                    yield name;
                }
                default -> throw new ZodExportException("Unsupported schema kind for GraphQL SDL: " + kind);
            };
        }

        private void buildObjectFields(String typeName, ObjectNode obj) {
            List<String> fieldLines = new ArrayList<>();
            for (String fieldName : obj.fieldNames()) {
                AnySchema fieldSchema = obj.fieldSchema(fieldName);
                String childHint = typeName + toPascalCase(fieldName);
                String fieldType = resolveType(fieldSchema, childHint);
                fieldLines.add("  " + fieldName + ": " + fieldType);
            }
            objects.put(typeName, fieldLines);
        }

        private NullUnwrap unwrapModifiers(AnySchema schema) {
            AnySchema cur = schema;
            boolean required = true;
            while (true) {
                Node n = unwrapError(InternalSchemaAccess.nodeOf(cur));
                NodeKind k = n.kind();
                if (k == NodeKind.OPTIONAL || k == NodeKind.NULLABLE || k == NodeKind.NULLISH
                        || k == NodeKind.DEFAULT || k == NodeKind.PREFAULT || k == NodeKind.CATCH) {
                    required = false;
                    if (n instanceof UnwrappingNode un) {
                        cur = un.unwrap();
                        continue;
                    }
                }
                if (k == NodeKind.READONLY || k == NodeKind.CUSTOM) {
                    cur = ((UnwrappingNode) n).unwrap();
                    continue;
                }
                break;
            }
            return new NullUnwrap(cur, required);
        }

        private String allocateName(String primaryId, String secondaryId, String fallbackHint) {
            String base = !primaryId.isEmpty() ? primaryId
                    : (!secondaryId.isEmpty() ? secondaryId : fallbackHint);
            base = sanitizeTypeName(base);
            if (base.isEmpty()) {
                base = "Type";
            }
            if (usedNames.add(base)) {
                return base;
            }
            int suffix = 2;
            while (!usedNames.add(base + suffix)) {
                suffix++;
            }
            return base + suffix;
        }

        private static String sanitizeTypeName(String raw) {
            StringBuilder sb = new StringBuilder();
            boolean upperNext = true;
            for (int i = 0; i < raw.length(); i++) {
                char c = raw.charAt(i);
                if (Character.isLetterOrDigit(c) || c == '_') {
                    sb.append(upperNext ? Character.toUpperCase(c) : c);
                    upperNext = false;
                } else {
                    upperNext = true;
                }
            }
            if (!sb.isEmpty() && Character.isDigit(sb.charAt(0))) {
                sb.insert(0, '_');
            }
            return sb.toString();
        }

        private static String sanitizeEnumValue(String raw) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < raw.length(); i++) {
                char c = raw.charAt(i);
                if (Character.isLetterOrDigit(c) || c == '_') {
                    sb.append(c);
                } else {
                    sb.append('_');
                }
            }
            if (sb.isEmpty()) {
                return "_EMPTY";
            }
            if (Character.isDigit(sb.charAt(0))) {
                sb.insert(0, '_');
            }
            return sb.toString().toUpperCase(Locale.ROOT);
        }

        private static String toPascalCase(String s) {
            if (s.isEmpty()) {
                return "";
            }
            return Character.toUpperCase(s.charAt(0)) + s.substring(1);
        }

        private static String singularize(String s) {
            if (s.endsWith("s")) {
                return s.substring(0, s.length() - 1);
            }
            return s;
        }

        private static Node unwrapError(Node n) {
            while (n instanceof ErrorNode en) {
                n = en.inner();
            }
            return n;
        }

        String render() {
            List<String> blocks = new ArrayList<>();
            for (String scalar : scalars) {
                blocks.add("scalar " + scalar);
            }
            for (Map.Entry<String, List<String>> e : enums.entrySet()) {
                StringBuilder sb = new StringBuilder();
                sb.append("enum ").append(e.getKey()).append(" {\n");
                for (String val : e.getValue()) {
                    sb.append("  ").append(val).append('\n');
                }
                sb.append('}');
                blocks.add(sb.toString());
            }
            for (Map.Entry<String, List<String>> e : unions.entrySet()) {
                blocks.add("union " + e.getKey() + " = " + String.join(" | ", e.getValue()));
            }
            String kw = opts.inputTypes() ? "input " : "type ";
            for (Map.Entry<String, List<String>> e : objects.entrySet()) {
                StringBuilder sb = new StringBuilder();
                sb.append(kw).append(e.getKey()).append(" {\n");
                for (String line : e.getValue()) {
                    sb.append(line).append('\n');
                }
                sb.append('}');
                blocks.add(sb.toString());
            }
            return String.join("\n\n", blocks) + (blocks.isEmpty() ? "" : "\n");
        }

        private record NullUnwrap(AnySchema core, boolean required) {}
    }
}
