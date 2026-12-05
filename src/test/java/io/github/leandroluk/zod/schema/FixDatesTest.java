package io.github.leandroluk.zod.schema;

import static io.github.leandroluk.zod.schema.CovPrimSupport.first;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.leandroluk.zod.IsoDateTimeOptions;
import io.github.leandroluk.zod.IssueCode;
import io.github.leandroluk.zod.Schema;
import io.github.leandroluk.zod.Z;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class FixDatesTest {

    private static void check(Schema<?> s, List<String> ok, List<String> bad) {
        for (String v : ok) {
            s.parse(v);
        }
        for (String v : bad) {
            assertEquals(IssueCode.INVALID_FORMAT, first(s, v).code(), v);
        }
    }

    @Test
    void coercedDateShouldKeepCoercingAfterMinMaxAndModifiers() {
        var lo = Instant.ofEpochSecond(1_000_000_000L);
        var hi = Instant.ofEpochSecond(2_000_000_000L);
        var s = Z.coerce().date().min(lo).max(hi);
        assertEquals(Instant.ofEpochSecond(1_700_000_000L), s.parse(1_700_000_000L));
        assertEquals(Instant.ofEpochMilli(1_700_000_000_123L), s.parse("1700000000123"));
        assertEquals(Instant.ofEpochSecond(1_700_000_000L), s.meta(b -> b.title("t")).parse(1_700_000_000L));
        assertEquals(Instant.ofEpochSecond(1_700_000_000L), s.error("e").parse(1_700_000_000L));
        assertEquals(Instant.ofEpochSecond(1_700_000_000L), s.errorFn(i -> "e").parse(1_700_000_000L));
        assertEquals(IssueCode.TOO_SMALL, first(s, 5).code());
        assertEquals(IssueCode.TOO_BIG, first(s, 3_000_000_000L).code());
        assertEquals(Instant.ofEpochSecond(1_700_000_000L), Z.coerce().date().max(hi).parse(1_700_000_000L));
    }

    @Test
    void dateSchemaWithCustomNodeShouldKeepItAcrossModifiers() {
        io.github.leandroluk.zod.internal.Node node = new io.github.leandroluk.zod.internal.Node() {
            @Override
            public Object parse(io.github.leandroluk.zod.internal.ParseContext ctx, Object input) {
                return Instant.ofEpochSecond(((Number) input).longValue());
            }

            @Override
            public io.github.leandroluk.zod.internal.NodeKind kind() {
                return io.github.leandroluk.zod.internal.NodeKind.DATE;
            }
        };
        var custom = new DateSchema(node, io.github.leandroluk.zod.Meta.EMPTY);
        var expected = Instant.ofEpochSecond(7);
        assertEquals(expected, custom.meta(b -> b.title("t")).parse(7));
        assertEquals(expected, custom.error("e").parse(7));
        assertEquals(expected, custom.errorFn(i -> "e").parse(7));
    }

    @Test
    void plainDateShouldNotCoerceNumbers() {
        assertEquals(IssueCode.INVALID_TYPE, first(Z.date().min(Instant.EPOCH), 5).code());
    }

    @Test
    void coercedDateShouldAcceptZonedDateTime() {
        var zdt = ZonedDateTime.of(2025, 1, 1, 1, 0, 0, 0, ZoneId.of("Europe/Paris"));
        assertEquals(zdt.toInstant(), Z.coerce().date().parse(zdt));
        assertEquals(zdt.toInstant(), Z.coerce().date().min(Instant.EPOCH).parse(zdt));
    }

    @Test
    void isoDateTimeOffsetFalseShouldAllowOnlyZ() {
        var s = Z.iso().dateTime(IsoDateTimeOptions.DEFAULT.withOffset(false));
        s.parse("2025-01-01T12:00:00Z");
        assertEquals(IssueCode.INVALID_FORMAT, first(s, "2025-01-01T12:00:00+02:00").code());
        assertEquals(IssueCode.INVALID_FORMAT, first(s, "2025-01-01T12:00:00").code());
        Z.iso().dateTime().parse("2025-01-01T12:00:00+02:00");
    }

    @Test
    void isoDurationShouldRejectMalformedValues() {
        check(Z.iso().duration(),
                List.of("P1Y", "PT1H", "P1Y2M3DT4H5M6S", "PT0.5S", "P2W", "P1DT1S"),
                List.of("P1YT", "P1DT", "P", "PT", "P1Y2", "PT1H2", "P1Y2W", "PT1H1Y", "P1D1Y", "PT1S1M",
                        "P1.5Y", "PT.5S", "", "P1YT1"));
    }

    @Test
    void literalNullShouldMatchOnlyNull() {
        var s = Z.literal((Object) null);
        assertNull(s.parse(null));
        assertEquals(IssueCode.INVALID_VALUE, first(s, "x").code());
        assertEquals(1, s.values().size());
        var mixed = Z.literal("a", null);
        assertNull(mixed.parse(null));
        assertEquals("a", mixed.parse("a"));
        assertEquals(IssueCode.INVALID_VALUE, first(mixed, "b").code());
    }
}
