package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.schema.ObjectSchema;
import com.github.leandroluk.zod.schema.StructSchema;
import java.lang.reflect.Proxy;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Node-kind, null-option and issue-without-failure edge cases for struct/object/record schemas. */
class CovStructMiscTest {

    record Rec(String v) {}

    static final class Pojo {
        String v;

        void v(String value) {
            v = value;
        }
    }

    /** Schema whose node records an issue yet still yields a value (a "soft" issue). */
    @SuppressWarnings("unchecked")
    private static Schema<String> softIssueSchema() {
        Node node = new Node() {
            @Override
            public Object parse(ParseContext ctx, Object input) {
                ctx.addIssue(ZodIssue.builder(IssueCode.CUSTOM).message("soft"));
                return input;
            }

            @Override
            public NodeKind kind() {
                return NodeKind.STRING;
            }
        };
        return (Schema<String>) Proxy.newProxyInstance(
                CovStructMiscTest.class.getClassLoader(),
                new Class<?>[]{Schema.class, InternalSchemaAccess.NodeHolder.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "zodNode" -> node;
                    case "getMeta" -> Meta.EMPTY;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @Test
    void nodeKindsShouldIdentifyStructObjectAndRecordSchemas() {
        var struct = Z.struct(Rec.class, s -> s.field(Rec::v, Z.string()));
        assertEquals(NodeKind.STRUCT, InternalSchemaAccess.nodeOf(struct).kind());
        assertEquals(NodeKind.OBJECT, InternalSchemaAccess.nodeOf(Z.object(s -> {})).kind());
        assertEquals(NodeKind.RECORD, InternalSchemaAccess.nodeOf(Z.record(Z.string(), Z.string())).kind());
    }

    @Test
    void parseToTwoArgAndNullOptionsShouldUseDefaults() {
        var schema = Z.struct(Pojo::new, s -> s.field("v", Z.string(), Pojo::v));
        Pojo dest = new Pojo();
        assertSame(dest, schema.parseTo(Map.of("v", "x"), dest));
        assertEquals("x", dest.v);
        assertEquals("y", schema.parseJson("{\"v\":\"y\"}", null).v);
        assertEquals("z", schema.parseJsonTo("{\"v\":\"z\"}", new Pojo(), null).v);
    }

    @Test
    void softIssuesShouldStillFailStructParsing() {
        var pojo = StructSchema.forPojo(Pojo::new, b -> b.field("v", softIssueSchema(), Pojo::v));
        ZodException a = assertThrows(ZodException.class, () -> pojo.parseTo(Map.of("v", "x"), new Pojo()));
        assertEquals("soft", a.issues().getFirst().message());
        ZodException b = assertThrows(ZodException.class, () -> pojo.parseJson("{\"v\":\"x\"}"));
        assertEquals("soft", b.issues().getFirst().message());

        var rec = StructSchema.forRecord(Rec.class, b2 -> b2.field("v", softIssueSchema()));
        assertThrows(ZodException.class, () -> rec.parseJson("{\"v\":\"x\"}"));
        assertThrows(ZodException.class, () -> ObjectSchema.create(b3 -> b3.field("v", softIssueSchema())).parse(Map.of("v", "x")));
    }
}
