package com.github.leandroluk.zod.schema;

import static com.github.leandroluk.zod.schema.CovPrimSupport.code;
import static com.github.leandroluk.zod.schema.CovPrimSupport.first;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.leandroluk.zod.IsoDateTimeOptions;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.Z;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.json.JsonNumber;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.Test;

class CovPrimIsoDateTest {

    private static void check(Schema<String> schema, String format, List<String> valid, List<String> invalid) {
        for (String v : valid) {
            assertEquals(v, schema.parse(v), "should accept '" + v + "' for " + format);
        }
        for (String v : invalid) {
            var issue = first(schema, v);
            assertEquals(IssueCode.INVALID_FORMAT, issue.code(), "should reject '" + v + "' for " + format);
            assertEquals(format, issue.format());
        }
    }

    @Test
    void isoDateShouldValidateCalendarDates() {
        check(Z.iso().date(), "iso_date",
                List.of("2025-01-31", "2024-02-29", "0001-01-01"),
                List.of("", "2025-02-30", "2025-02-29", "2025-13-01", "2025-00-10", "25-01-01", "2025-1-1",
                        "2025-01-32", "2025-01-31T00:00:00Z"));
    }

    @Test
    void isoTimeShouldValidateClockTimesWithOptionalZone() {
        check(Z.iso().time(), "iso_time",
                List.of("12:30:45", "00:00:00", "23:59:59.123", "12:30:45Z", "12:30:45+02:00", "12:30:45.5-03:30"),
                List.of("", "24:00:00", "12:60:00", "12:30:60", "12:30", "12:30:45+25:00", "12:30:45+0200", "1:30:45",
                        "12:30:45."));
    }

    @Test
    void isoDateTimeDefaultShouldRequireOffset() {
        check(Z.iso().dateTime(), "iso_datetime",
                List.of("2025-01-01T12:00:00Z", "2025-01-01T12:00:00+02:00", "2025-01-01T12:00:00.123Z",
                        "2025-01-01T12:00:00.123456789-03:00"),
                List.of("", "2025-01-01", "2025-01-01T12:00:00", "garbageTgarbage", "2025-01-01T25:00:00Z",
                        "2025-01-01 12:00:00Z"));
        // null and DEFAULT options behave like the no-arg overload
        check(Z.iso().dateTime(null), "iso_datetime", List.of("2025-01-01T12:00:00Z"), List.of("2025-01-01T12:00:00"));
        check(Z.iso().dateTime(IsoDateTimeOptions.of()), "iso_datetime", List.of("2025-01-01T12:00:00Z"),
                List.of("2025-01-01T12:00:00"));
    }

    @Test
    void isoDateTimeLocalOptionShouldAcceptOffsetlessValues() {
        var opts = IsoDateTimeOptions.DEFAULT.withLocal(true);
        check(Z.iso().dateTime(opts), "iso_datetime",
                List.of("2025-01-01T12:00:00", "2025-01-01T12:00:00Z", "2025-01-01T12:00:00.5"),
                List.of("", "2025-01-01", "2025-01-01T25:00:00", "xTy"));
    }

    @Test
    void isoDateTimePrecisionOptionShouldConstrainFractionDigits() {
        var zero = IsoDateTimeOptions.DEFAULT.withPrecision(0);
        check(Z.iso().dateTime(zero), "iso_datetime",
                List.of("2025-01-01T12:00:00Z"), List.of("2025-01-01T12:00:00.1Z"));
        var three = IsoDateTimeOptions.DEFAULT.withPrecision(3);
        check(Z.iso().dateTime(three), "iso_datetime",
                List.of("2025-01-01T12:00:00.123Z", "2025-01-01T12:00:00.123+01:00"),
                List.of("2025-01-01T12:00:00Z", "2025-01-01T12:00:00.12Z", "2025-01-01T12:00:00.1234Z"));
        var threeLocal = IsoDateTimeOptions.DEFAULT.withPrecision(3).withLocal(true).withOffset(false);
        check(Z.iso().dateTime(threeLocal), "iso_datetime",
                List.of("2025-01-01T12:00:00.123", "2025-01-01T12:00:00.123Z"),
                List.of("2025-01-01T12:00:00", "2025-01-01T12:00:00.12"));
    }

    @Test
    void isoDurationShouldValidateDesignators() {
        check(Z.iso().duration(), "iso_duration",
                List.of("P1Y2M3DT4H5M6S", "PT1H", "P1D", "PT0.5S", "P2M", "PT30M", "P1Y"),
                List.of("", "P", "PT", "1D", "P1H", "PT1D", "P-1D", "p1d", "PD", "abc"));
    }

    @Test
    void isoOptionsRecordShouldBeImmutableAndFluent() {
        var d = IsoDateTimeOptions.DEFAULT;
        assertEquals(true, d.offset());
        assertEquals(false, d.local());
        assertEquals(-1, d.precision());
        var e = d.withOffset(false).withLocal(true).withPrecision(2);
        assertEquals(new IsoDateTimeOptions(false, true, 2), e);
        assertEquals(d, IsoDateTimeOptions.of());
    }

    // ---- DateSchema -------------------------------------------------------------------------------

    @Test
    void dateSchemaShouldAcceptTemporalTypesAndRfc3339Strings() {
        var inst = Instant.parse("2025-01-01T00:00:00Z");
        var s = Z.date();
        assertEquals(inst, s.parse(inst));
        assertEquals(inst, s.parse(OffsetDateTime.of(2025, 1, 1, 2, 0, 0, 0, ZoneOffset.ofHours(2))));
        assertEquals(inst, s.parse(ZonedDateTime.of(2025, 1, 1, 0, 0, 0, 0, ZoneId.of("UTC"))));
        assertEquals(inst, s.parse(Date.from(inst)));
        assertEquals(inst, s.parse("2025-01-01T00:00:00Z"));
        assertEquals(inst, s.parse("2025-01-01T02:00:00+02:00"));
        // Instant.parse accepts leap seconds that OffsetDateTime.parse rejects
        assertEquals(Instant.parse("2016-12-31T23:59:60Z"), s.parse("2016-12-31T23:59:60Z"));
        var bad = first(s, "not a date");
        assertEquals(IssueCode.INVALID_TYPE, bad.code());
        assertEquals("date", bad.expected());
        assertEquals(IssueCode.INVALID_TYPE, code(s, 1_700_000_000L));
        assertEquals(IssueCode.INVALID_TYPE, code(s, null));
        assertEquals(NodeKind.DATE, s.zodNode().kind());
        assertNull(s.minDate());
        assertNull(s.maxDate());
    }

    @Test
    void dateSchemaShouldEnforceRange() {
        var lo = Instant.parse("2025-01-01T00:00:00Z");
        var hi = Instant.parse("2025-12-31T00:00:00Z");
        var s = Z.date().min(lo).max(hi);
        assertEquals(lo, s.minDate());
        assertEquals(hi, s.maxDate());
        assertEquals(lo, s.parse(lo));
        assertEquals(hi, s.parse(hi));
        var early = first(s, lo.minusSeconds(1));
        assertEquals(IssueCode.TOO_SMALL, early.code());
        assertEquals("date", early.origin());
        assertEquals(lo, early.minimum());
        var late = first(s, hi.plusSeconds(1));
        assertEquals(IssueCode.TOO_BIG, late.code());
        assertEquals(hi, late.maximum());
        assertThrows(NullPointerException.class, () -> Z.date().min(null));
        assertThrows(NullPointerException.class, () -> Z.date().max(null));
        // only one side configured
        assertEquals(lo.minusSeconds(5), Z.date().max(hi).parse(lo.minusSeconds(5)));
        assertEquals(hi.plusSeconds(5), Z.date().min(lo).parse(hi.plusSeconds(5)));
        assertEquals(IssueCode.TOO_BIG, code(Z.date().max(hi), hi.plusSeconds(1)));
        assertEquals(IssueCode.TOO_SMALL, code(Z.date().min(lo), lo.minusSeconds(1)));
    }

    @Test
    void dateSchemaMetaAndErrorsShouldPreserveBehavior() {
        var lo = Instant.parse("2025-01-01T00:00:00Z");
        var s = Z.date().min(lo);
        assertEquals("when", s.meta(b -> b.title("when")).getMeta().title());
        assertEquals(IssueCode.TOO_SMALL, code(s.meta(b -> b.title("when")), lo.minusSeconds(1)));
        assertEquals("custom", first(s.error("custom"), "x").message());
        assertEquals("fn x", first(s.errorFn(i -> "fn " + i.input()), "x").message());
        assertEquals(lo, s.error("e").minDate());
    }

    @Test
    void dateSchemaWithCustomNodeShouldKeepItAcrossMetaAndErrors() {
        var coerced = Z.coerce().date();
        assertEquals(NodeKind.DATE, coerced.zodNode().kind());
        assertEquals(Instant.ofEpochSecond(1_700_000_000L), coerced.meta(b -> b.title("t")).parse(1_700_000_000L));
        assertEquals("t", coerced.meta(b -> b.title("t")).getMeta().title());
        assertEquals(Instant.ofEpochSecond(5), coerced.error("boom").parse(5));
        assertEquals("boom", first(coerced.error("boom"), "garbage").message());
        assertEquals("fn garbage", first(coerced.errorFn(i -> "fn " + i.input()), "garbage").message());
        // public constructor with a custom node
        var custom = new DateSchema(coerced.zodNode(), Meta.EMPTY);
        assertEquals(Instant.ofEpochSecond(7), custom.parse(7));
    }

    // ---- CoerceNamespace --------------------------------------------------------------------------

    @Test
    void coerceDateShouldConvertManyInputs() {
        var s = Z.coerce().date();
        var inst = Instant.parse("2025-01-01T00:00:00Z");
        assertEquals(inst, s.parse(inst));
        assertEquals(inst, s.parse(OffsetDateTime.of(2025, 1, 1, 1, 0, 0, 0, ZoneOffset.ofHours(1))));
        assertEquals(inst, s.parse(Date.from(inst)));
        assertEquals(inst, s.parse("2025-01-01T00:00:00Z"));
        assertEquals(inst, s.parse("  2025-01-01T01:00:00+01:00 "));
        assertEquals(Instant.parse("2016-12-31T23:59:60Z"), s.parse("2016-12-31T23:59:60Z"));
        assertEquals(Instant.ofEpochMilli(1_700_000_000_123L), s.parse("1700000000123"));
        assertEquals(Instant.ofEpochSecond(1_700_000_000L), s.parse(1_700_000_000L));
        assertEquals(Instant.ofEpochMilli(1_700_000_000_123L), s.parse(1_700_000_000_123L));
        assertEquals(Instant.ofEpochSecond(-5), s.parse(-5));
        assertEquals(Instant.ofEpochMilli(-1_700_000_000_123L), s.parse(-1_700_000_000_123L));
        assertEquals(Instant.ofEpochSecond(1_700_000_000L), s.parse(new JsonNumber("1700000000")));
        assertEquals(Instant.ofEpochSecond(3), s.parse(3.9));
        var bad = first(s, "garbage");
        assertEquals(IssueCode.INVALID_TYPE, bad.code());
        assertEquals("date", bad.expected());
        assertEquals(IssueCode.INVALID_TYPE, code(s, true));
        assertEquals(IssueCode.INVALID_TYPE, code(s, null));
        assertEquals(IssueCode.INVALID_TYPE, code(s, new Object()));
    }

    @Test
    void coerceBoolShouldConvertNumbersAndKnownStrings() {
        var s = Z.coerce().bool();
        assertEquals(Boolean.TRUE, s.parse(true));
        assertEquals(Boolean.FALSE, s.parse(false));
        assertEquals(Boolean.TRUE, s.parse(2));
        assertEquals(Boolean.TRUE, s.parse(-0.5));
        assertEquals(Boolean.FALSE, s.parse(0));
        assertEquals(Boolean.FALSE, s.parse(0.0));
        for (String t : List.of("true", "TRUE", " 1 ", "yes", "On")) {
            assertEquals(Boolean.TRUE, s.parse(t), t);
        }
        for (String f : List.of("false", "FALSE", "0", "no", "Off", "", "   ")) {
            assertEquals(Boolean.FALSE, s.parse(f), "'" + f + "'");
        }
        var bad = first(s, "maybe");
        assertEquals(IssueCode.INVALID_TYPE, bad.code());
        assertEquals("boolean", bad.expected());
        assertEquals(IssueCode.INVALID_TYPE, code(s, null));
        assertEquals(IssueCode.INVALID_TYPE, code(s, List.of()));
        assertEquals(NodeKind.BOOLEAN, s.zodNode().kind());
    }

    @Test
    void coerceNamespaceShouldExposeEveryFactory() {
        assertEquals(CoerceNamespace.INSTANCE, Z.coerce());
        assertEquals(1.0, Z.coerce().float64().parse("1"));
        assertEquals(1.0f, Z.coerce().float32().parse("1"));
        assertEquals(1, Z.coerce().int32().parse("1"));
        assertEquals(1, Z.coerce().integer().parse("1"));
        assertEquals(1L, Z.coerce().int64().parse("1"));
        assertEquals("1", Z.coerce().string().parse(1));
        assertEquals(java.math.BigInteger.ONE, Z.coerce().bigInt().parse("1"));
    }
}
