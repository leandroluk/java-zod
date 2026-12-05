package com.github.leandroluk.zod.schema;

import static com.github.leandroluk.zod.schema.CovPrimSupport.code;
import static com.github.leandroluk.zod.schema.CovPrimSupport.first;
import static com.github.leandroluk.zod.schema.CovPrimSupport.issues;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.ParseOptions;
import com.github.leandroluk.zod.Z;
import com.github.leandroluk.zod.json.JsonNumber;
import java.text.Normalizer;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class CovPrimStringTest {

    @Test
    void typeMismatchShouldReportExpectedString() {
        var i = first(Z.string(), 5);
        assertEquals(IssueCode.INVALID_TYPE, i.code());
        assertEquals("string", i.expected());
        assertEquals(5, i.input());
        assertEquals(IssueCode.INVALID_TYPE, code(Z.string(), null));
        assertEquals("abc", Z.string().parse("abc"));
    }

    @Test
    void lengthChecksShouldReportBoundsAndExactness() {
        var min = Z.string().min(3);
        assertEquals("abc", min.parse("abc"));
        var a = first(min, "ab");
        assertEquals(IssueCode.TOO_SMALL, a.code());
        assertEquals("string", a.origin());
        assertEquals(3, a.minimum());
        assertTrue(a.inclusive());
        assertFalse(a.exact());
        assertEquals(IssueCode.TOO_SMALL, code(Z.string().nonEmpty(), ""));
        assertEquals("x", Z.string().nonEmpty().parse("x"));

        var max = Z.string().max(3);
        assertEquals("abc", max.parse("abc"));
        var b = first(max, "abcd");
        assertEquals(IssueCode.TOO_BIG, b.code());
        assertEquals(3, b.maximum());

        var len = Z.string().length(3);
        assertEquals("abc", len.parse("abc"));
        var c = first(len, "ab");
        assertEquals(IssueCode.TOO_SMALL, c.code());
        assertTrue(c.exact());
        assertEquals(IssueCode.TOO_SMALL, code(len, "abcd"));
    }

    @Test
    void textChecksShouldReportFormatMetadata() {
        var rx = Z.string().regex("^a+$");
        assertEquals("aaa", rx.parse("aaa"));
        var a = first(rx, "b");
        assertEquals(IssueCode.INVALID_FORMAT, a.code());
        assertEquals("regex", a.format());
        assertEquals("^a+$", a.pattern());
        assertEquals("^a+$", rx.firstPattern());
        assertEquals("zz", Z.string().regex(Pattern.compile("z+")).parse("zz"));
        assertThrows(NullPointerException.class, () -> Z.string().regex((String) null));
        assertThrows(NullPointerException.class, () -> Z.string().regex((Pattern) null));

        var inc = Z.string().includes("ell");
        assertEquals("hello", inc.parse("hello"));
        assertEquals("ell", first(inc, "world").includes());
        assertEquals("includes", first(inc, "world").format());

        var sw = Z.string().startsWith("he");
        assertEquals("hello", sw.parse("hello"));
        assertEquals("he", first(sw, "world").prefix());
        assertEquals("starts_with", first(sw, "world").format());

        var ew = Z.string().endsWith("lo");
        assertEquals("hello", ew.parse("hello"));
        assertEquals("lo", first(ew, "world").suffix());
        assertEquals("ends_with", first(ew, "world").format());

        var lc = Z.string().lowercase();
        assertEquals("abc", lc.parse("abc"));
        assertEquals("lowercase", first(lc, "aBc").format());
        assertEquals("^[a-z0-9_]*$", first(lc, "aBc").pattern());

        var uc = Z.string().uppercase();
        assertEquals("ABC", uc.parse("ABC"));
        assertEquals("uppercase", first(uc, "aBc").format());
        assertEquals("^[A-Z0-9_]*$", first(uc, "aBc").pattern());

        assertThrows(NullPointerException.class, () -> Z.string().includes(null));
        assertThrows(NullPointerException.class, () -> Z.string().startsWith(null));
        assertThrows(NullPointerException.class, () -> Z.string().endsWith(null));
        assertThrows(NullPointerException.class, () -> Z.string().withCustomCheck("x", null));
        assertThrows(NullPointerException.class, () -> Z.string().normalize(null));
    }

    @Test
    void accessorsShouldSummarizeChecks() {
        var plain = Z.string();
        assertNull(plain.minLength());
        assertNull(plain.maxLength());
        assertNull(plain.firstPattern());
        assertEquals("", plain.formatName());
        assertFalse(plain.isCoerced());

        var s = Z.string().min(2).min(5).max(10).max(8).length(6);
        assertEquals(6, s.minLength());
        assertEquals(6, s.maxLength());
        var t = Z.string().min(2).max(9);
        assertEquals(2, t.minLength());
        assertEquals(9, t.maxLength());
        var onlyCustom = Z.string().withCustomCheck("t", v -> true).regex(Pattern.compile("a"));
        assertEquals("a", onlyCustom.firstPattern());
        assertEquals("t", onlyCustom.formatName());
        assertTrue(Z.coerce().string().isCoerced());
        assertEquals("email", Z.email().formatName());
        assertEquals("first", Z.string().withCustomCheck("first", v -> true).withCustomCheck("second", v -> true).formatName());
    }

    @Test
    void customChecksShouldUseTagOrFormatName() {
        var tagged = Z.string().withCustomCheck("mine", s -> s.startsWith("x"));
        assertEquals("xy", tagged.parse("xy"));
        assertEquals("mine", first(tagged, "y").format());
        var nullTag = Z.string().withCustomCheck(null, s -> s.startsWith("x"));
        assertEquals("", first(nullTag, "y").format());
        var emptyTag = Z.string().withCustomCheck("fmt", s -> true).withCustomCheck("", s -> false);
        assertEquals("fmt", first(emptyTag, "y").format());
        assertEquals("", first(Z.stringFormat(null, s -> false), "y").format());
        assertEquals("named", first(Z.stringFormat("named", s -> false), "y").format());
    }

    @Test
    void transformsShouldRunBeforeChecks() {
        assertEquals("abc", Z.string().trim().parse("  abc  "));
        assertEquals("abc", Z.string().toLowerCase().parse("ABC"));
        assertEquals("ABC", Z.string().toUpperCase().parse("abc"));
        assertEquals("abc", Z.string().trim().toLowerCase().min(3).parse("  ABC "));
        assertEquals(IssueCode.TOO_SMALL, code(Z.string().trim().min(3), "  a  "));
        assertEquals("é", Z.string().normalize().parse("é"));
        assertEquals("é", Z.string().normalize(Normalizer.Form.NFD).parse("é"));
    }

    @Test
    void slugifyShouldCollapseSeparatorsAndKeepUnicodeLetters() {
        var slug = Z.string().slugify();
        assertEquals("hello-world", slug.parse("  Hello,   World!  "));
        assertEquals("a-b", slug.parse("a---b"));
        assertEquals("hello", slug.parse("hello---"));
        assertEquals("", slug.parse("!!!"));
        assertEquals("", slug.parse(""));
        assertEquals("café-123", slug.parse("Café 123"));
        // supplementary code point that is a letter
        assertEquals("a𝐀b", slug.parse("a𝐀b".toLowerCase()));
        // supplementary code point that is not a letter/digit becomes a separator
        assertEquals("a-b", slug.parse("a😀b"));
    }

    @Test
    void messagesMetaAndAbortShouldWork() {
        var s = Z.string().min(3, Z.message("short")).max(5, Z.messageFn(is -> "long " + is.input()));
        assertEquals("short", first(s, "a").message());
        assertEquals("long abcdefg", first(s, "abcdefg").message());
        assertEquals("boom", first(Z.string().error("boom"), 1).message());
        assertEquals("fn 1", first(Z.string().errorFn(i -> "fn " + i.input()), 1).message());
        var m = Z.string().meta(b -> b.title("T"));
        assertEquals("T", m.getMeta().title());
        assertEquals("ok", m.parse("ok"));

        var abort = Z.string().min(3, Z.abort(true)).regex("^z");
        assertEquals(1, issues(abort, "a").size());
        var plain = Z.string().min(3).regex("^z");
        assertEquals(2, issues(plain, "a").size());
        assertEquals(1, plain.safeParse("a", ParseOptions.abortEarly(true)).error().issues().size());
    }

    @Test
    void coercedStringShouldStringifyAnyInput() {
        var s = Z.coerce().string();
        assertEquals("", s.parse(null));
        assertEquals("abc", s.parse("abc"));
        assertEquals("42", s.parse(42));
        assertEquals("42", s.parse(42.0));
        assertEquals("-3", s.parse(-3.0));
        assertEquals("1.5", s.parse(1.5));
        assertEquals("NaN", s.parse(Double.NaN));
        assertEquals("Infinity", s.parse(Double.POSITIVE_INFINITY));
        assertEquals("1.0E16", s.parse(1e16));
        assertEquals("12345678901234567890", s.parse(new JsonNumber("12345678901234567890")));
        assertEquals("true", s.parse(true));
        assertEquals("5", s.parse(5L));
        assertEquals("abc", s.trim().parse("  abc  "));
        assertEquals(IssueCode.TOO_SMALL, code(s.min(5), 123));
        assertEquals("12345678901234567890", Z.coerce().string().parseJson("12345678901234567890"));
        assertEquals("x", Z.coerce().string().meta(b -> b.title("c")).parse("x"));
        assertTrue(Z.coerce().string().error("e").isCoerced());
    }

    @Test
    void nodeKindShouldBeString() {
        assertEquals(com.github.leandroluk.zod.internal.NodeKind.STRING, Z.string().zodNode().kind());
        assertEquals(com.github.leandroluk.zod.internal.NodeKind.STRING, Z.coerce().string().zodNode().kind());
    }
}
