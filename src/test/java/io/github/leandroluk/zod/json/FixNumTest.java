package io.github.leandroluk.zod.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import io.github.leandroluk.zod.Schema;
import io.github.leandroluk.zod.Z;
import io.github.leandroluk.zod.exporter.JsonSchemaImporter;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FixNumTest {

    @Test
    void bigDecimalParseJsonKeepsPrecision() {
        assertEquals(new BigDecimal("123456789.123456789"), Z.bigDecimal().parseJson("123456789.123456789"));
        assertEquals(new BigDecimal("0.1234567890123456789"), Z.bigDecimal().parseJson("0.1234567890123456789"));
    }

    @Test
    void bigDecimalInsideObjectKeepsPrecision() {
        var s = Z.object(b -> b.field("v", Z.bigDecimal()));
        Map<String, Object> out = s.parseJson("{\"v\":123456789.123456789}");
        assertEquals(new BigDecimal("123456789.123456789"), out.get("v"));
    }

    @Test
    void ordinaryDecimalsStayDouble() {
        assertEquals(1.5, Z.number().parseJson("1.5"));
        assertEquals(0.1, JsonDecoder.decode("0.1"));
        assertEquals(1.0E-5, JsonDecoder.decode("0.00001"));
        assertEquals(1.5e300, JsonDecoder.decode("1.5e300"));
        assertEquals(1.5e-300, JsonDecoder.decode("0.000000000000000015E-283"));
        assertEquals(1.5e9, JsonDecoder.decode("0.0000000000000000015E27"));
    }

    @Test
    void longDecimalsForNumberSchemaStillWork() {
        assertEquals(123456789.123456789, Z.number().parseJson("123456789.123456789"));
        assertInstanceOf(JsonNumber.class, JsonDecoder.decode("123456789.123456789"));
        assertInstanceOf(JsonNumber.class, JsonDecoder.decode("0.1234567890123456789e5"));
    }

    @Test
    void importerNormalizesIntegerValuedNumbers() {
        Schema<?> s = JsonSchemaImporter.fromJsonSchema(
                "{\"type\":\"integer\",\"examples\":[1,2.5,3.0]}");
        assertEquals(List.of(1, 2.5, 3), s.getMeta().examples());
        Schema<?> n = JsonSchemaImporter.fromJsonSchema("{\"type\":\"number\",\"default\":2}");
        assertEquals(2.0, n.parse(null));
        Schema<?> i = JsonSchemaImporter.fromJsonSchema("{\"type\":\"integer\",\"default\":3}");
        assertEquals(3, i.parse(null));
        Schema<?> big = JsonSchemaImporter.fromJsonSchema("{\"type\":\"integer\",\"examples\":[5000000000]}");
        assertEquals(List.of(5000000000L), big.getMeta().examples());
    }
}
