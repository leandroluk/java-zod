package com.github.leandroluk.zod.i18n;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Locale;
import com.github.leandroluk.zod.ZodIssue;
import java.util.List;
import org.junit.jupiter.api.Test;

class CovCoreLocaleTest {

    /** Per-locale vocabulary used to derive every expected size/length message. */
    private record Vocab(
            Locale locale,
            String tag,
            // size messages: prefix per origin, in order string, array, set, map, bytes
            List<String> prefixes,
            List<String> units,
            String exactly,
            String atMost,
            String lessThan,
            String atLeast,
            String moreThan,
            // date / number
            String dateBeforeOrEqual,
            String dateBefore,
            String dateAfterOrEqual,
            String dateAfter,
            String numLessOrEqual,
            String numLess,
            String numGreaterOrEqual,
            String numGreater,
            // other messages
            String expectedPrefix,
            String invalidInput,
            String multipleOf,
            String unrecognized,
            String union,
            String keyIn,
            String elementIn,
            String invalidValue,
            String custom,
            String regex,
            String startsWith,
            String endsWith,
            String includes,
            String formatPrefix,
            String defaultFormat
    ) {}

    private static final List<Vocab> VOCABS = List.of(
            new Vocab(new LocaleEN(), "en",
                    List.of("String must contain ", "Array must contain ", "Set must contain ",
                            "Map must contain ", "File/bytes must contain "),
                    List.of("character(s)", "element(s)", "element(s)", "entry/entries", "byte(s)"),
                    "exactly", "at most", "less than", "at least", "more than",
                    "Date must be before or equal to ", "Date must be before ",
                    "Date must be after or equal to ", "Date must be after ",
                    "Number must be less than or equal to ", "Number must be less than ",
                    "Number must be greater than or equal to ", "Number must be greater than ",
                    "Expected ", "Invalid input", "Number must be a multiple of ",
                    "Unrecognized key(s) in object: ", "Invalid input matching union",
                    "Invalid key in ", "Invalid element in ", "Invalid value", "Invalid input",
                    "Invalid string: must match regex ", "Invalid string: must start with \"",
                    "Invalid string: must end with \"", "Invalid string: must include \"",
                    "Invalid ", "input"),
            new Vocab(new LocalePtBR(), "pt-BR",
                    List.of("String deve conter ", "Array deve conter ", "Conjunto deve conter ",
                            "Mapa deve conter ", "Arquivo/bytes deve conter "),
                    List.of("caractere(s)", "elemento(s)", "elemento(s)", "entrada(s)", "byte(s)"),
                    "exatamente", "no máximo", "menos de", "no mínimo", "mais de",
                    "Data deve ser anterior ou igual a ", "Data deve ser anterior a ",
                    "Data deve ser posterior ou igual a ", "Data deve ser posterior a ",
                    "Número deve ser menor ou igual a ", "Número deve ser menor que ",
                    "Número deve ser maior ou igual a ", "Número deve ser maior que ",
                    "Esperado ", "Entrada inválida", "Número deve ser um múltiplo de ",
                    "Chave(s) não reconhecida(s) no objeto: ", "Entrada inválida para a união",
                    "Chave inválida em ", "Elemento inválido em ", "Valor inválido", "Entrada inválida",
                    "String inválida: deve corresponder ao padrão ", "String inválida: deve começar com \"",
                    "String inválida: deve terminar com \"", "String inválida: deve conter \"",
                    "Formato inválido para ", "entrada"),
            new Vocab(new LocaleES(), "es",
                    List.of("El texto debe contener ", "El array debe contener ", "El conjunto debe contener ",
                            "El mapa debe contener ", "El archivo/bytes debe contener "),
                    List.of("carácter(es)", "elemento(s)", "elemento(s)", "entrada(s)", "byte(s)"),
                    "exactamente", "como máximo", "menos de", "al menos", "más de",
                    "La fecha debe ser anterior o igual a ", "La fecha debe ser anterior a ",
                    "La fecha debe ser posterior o igual a ", "La fecha debe ser posterior a ",
                    "El número debe ser menor o igual a ", "El número debe ser menor que ",
                    "El número debe ser mayor o igual a ", "El número debe ser mayor que ",
                    "Se esperaba ", "Entrada no válida", "El número debe ser un múltiplo de ",
                    "Clave(s) no reconocida(s) en el objeto: ", "Entrada no válida para la unión",
                    "Clave no válida en ", "Elemento no válido en ", "Valor no válido", "Entrada no válida",
                    "Texto no válido: debe coincidir con el patrón ", "Texto no válido: debe comenzar con \"",
                    "Texto no válido: debe terminar con \"", "Texto no válido: debe contener \"",
                    "Formato no válido para ", "entrada"));

    private static final List<String> SIZE_ORIGINS = List.of("string", "array", "set", "map", "bytes");

    private static ZodIssue sized(IssueCode code, String origin, boolean exact, boolean inclusive, Object limit) {
        ZodIssue.Builder b = ZodIssue.builder(code).origin(origin).exact(exact).inclusive(inclusive);
        return (code == IssueCode.TOO_BIG ? b.maximum(limit) : b.minimum(limit)).build();
    }

    @Test
    void tagsMatch() {
        for (Vocab v : VOCABS) {
            assertEquals(v.tag(), v.locale().tag());
        }
    }

    @Test
    void sizeMessagesForCollectionLikeOrigins() {
        for (Vocab v : VOCABS) {
            for (int i = 0; i < SIZE_ORIGINS.size(); i++) {
                String origin = SIZE_ORIGINS.get(i);
                String p = v.prefixes().get(i);
                String u = v.units().get(i);
                String ctx = v.tag() + "/" + origin;
                assertEquals(p + v.exactly() + " 5 " + u,
                        v.locale().formatMessage(sized(IssueCode.TOO_BIG, origin, true, true, 5)), ctx);
                assertEquals(p + v.exactly() + " 5 " + u,
                        v.locale().formatMessage(sized(IssueCode.TOO_BIG, origin, true, false, 5)), ctx);
                assertEquals(p + v.atMost() + " 5 " + u,
                        v.locale().formatMessage(sized(IssueCode.TOO_BIG, origin, false, true, 5)), ctx);
                assertEquals(p + v.lessThan() + " 5 " + u,
                        v.locale().formatMessage(sized(IssueCode.TOO_BIG, origin, false, false, 5)), ctx);
                assertEquals(p + v.exactly() + " 2 " + u,
                        v.locale().formatMessage(sized(IssueCode.TOO_SMALL, origin, true, true, 2)), ctx);
                assertEquals(p + v.exactly() + " 2 " + u,
                        v.locale().formatMessage(sized(IssueCode.TOO_SMALL, origin, true, false, 2)), ctx);
                assertEquals(p + v.atLeast() + " 2 " + u,
                        v.locale().formatMessage(sized(IssueCode.TOO_SMALL, origin, false, true, 2)), ctx);
                assertEquals(p + v.moreThan() + " 2 " + u,
                        v.locale().formatMessage(sized(IssueCode.TOO_SMALL, origin, false, false, 2)), ctx);
            }
            // "file" shares the bytes vocabulary
            String p = v.prefixes().get(4);
            String u = v.units().get(4);
            assertEquals(p + v.exactly() + " 1 " + u,
                    v.locale().formatMessage(sized(IssueCode.TOO_BIG, "file", true, true, 1)));
            assertEquals(p + v.atMost() + " 1 " + u,
                    v.locale().formatMessage(sized(IssueCode.TOO_BIG, "file", false, true, 1)));
            assertEquals(p + v.lessThan() + " 1 " + u,
                    v.locale().formatMessage(sized(IssueCode.TOO_BIG, "file", false, false, 1)));
            assertEquals(p + v.exactly() + " 1 " + u,
                    v.locale().formatMessage(sized(IssueCode.TOO_SMALL, "file", true, true, 1)));
            assertEquals(p + v.atLeast() + " 1 " + u,
                    v.locale().formatMessage(sized(IssueCode.TOO_SMALL, "file", false, true, 1)));
            assertEquals(p + v.moreThan() + " 1 " + u,
                    v.locale().formatMessage(sized(IssueCode.TOO_SMALL, "file", false, false, 1)));
        }
    }

    @Test
    void dateAndNumberMessages() {
        for (Vocab v : VOCABS) {
            Locale l = v.locale();
            assertEquals(v.dateBeforeOrEqual() + "2024-01-01", l.formatMessage(sized(IssueCode.TOO_BIG, "date", false, true, "2024-01-01")));
            assertEquals(v.dateBefore() + "2024-01-01", l.formatMessage(sized(IssueCode.TOO_BIG, "date", false, false, "2024-01-01")));
            assertEquals(v.dateAfterOrEqual() + "2024-01-01", l.formatMessage(sized(IssueCode.TOO_SMALL, "date", false, true, "2024-01-01")));
            assertEquals(v.dateAfter() + "2024-01-01", l.formatMessage(sized(IssueCode.TOO_SMALL, "date", false, false, "2024-01-01")));

            for (String origin : new String[] {"number", "weird", null, ""}) {
                assertEquals(v.numLessOrEqual() + "9", l.formatMessage(sized(IssueCode.TOO_BIG, origin, false, true, 9)), v.tag() + origin);
                assertEquals(v.numLess() + "9", l.formatMessage(sized(IssueCode.TOO_BIG, origin, false, false, 9)));
                assertEquals(v.numGreaterOrEqual() + "1", l.formatMessage(sized(IssueCode.TOO_SMALL, origin, false, true, 1)));
                assertEquals(v.numGreater() + "1", l.formatMessage(sized(IssueCode.TOO_SMALL, origin, false, false, 1)));
            }
            // null limit renders as an empty value
            assertEquals(v.numLess(), l.formatMessage(sized(IssueCode.TOO_BIG, "number", false, false, null)));
            assertEquals(v.numGreater(), l.formatMessage(sized(IssueCode.TOO_SMALL, "number", false, false, null)));
        }
    }

    @Test
    void invalidTypeAndSimpleCodes() {
        for (Vocab v : VOCABS) {
            Locale l = v.locale();
            assertEquals(v.expectedPrefix() + "string",
                    l.formatMessage(ZodIssue.builder(IssueCode.INVALID_TYPE).expected("string").build()));
            assertEquals(v.invalidInput(), l.formatMessage(ZodIssue.builder(IssueCode.INVALID_TYPE).build()));
            assertEquals(v.invalidInput(), l.formatMessage(ZodIssue.builder(IssueCode.INVALID_TYPE).expected("").build()));
            assertEquals(v.multipleOf() + "3", l.formatMessage(ZodIssue.builder(IssueCode.NOT_MULTIPLE_OF).divisor(3).build()));
            assertEquals(v.multipleOf(), l.formatMessage(ZodIssue.builder(IssueCode.NOT_MULTIPLE_OF).build()));
            assertEquals(v.unrecognized() + "a, b",
                    l.formatMessage(ZodIssue.builder(IssueCode.UNRECOGNIZED_KEYS).keys(List.of("a", "b")).build()));
            assertEquals(v.unrecognized(), l.formatMessage(ZodIssue.builder(IssueCode.UNRECOGNIZED_KEYS).build()));
            assertEquals(v.union(), l.formatMessage(ZodIssue.builder(IssueCode.INVALID_UNION).build()));
            assertEquals(v.keyIn() + "map", l.formatMessage(ZodIssue.builder(IssueCode.INVALID_KEY).origin("map").build()));
            assertEquals(v.keyIn(), l.formatMessage(ZodIssue.builder(IssueCode.INVALID_KEY).build()));
            assertEquals(v.elementIn() + "set", l.formatMessage(ZodIssue.builder(IssueCode.INVALID_ELEMENT).origin("set").build()));
            assertEquals(v.elementIn(), l.formatMessage(ZodIssue.builder(IssueCode.INVALID_ELEMENT).build()));
            assertEquals(v.invalidValue(), l.formatMessage(ZodIssue.builder(IssueCode.INVALID_VALUE).build()));
            assertEquals(v.custom(), l.formatMessage(ZodIssue.builder(IssueCode.CUSTOM).build()));
        }
    }

    @Test
    void invalidFormatMessages() {
        for (Vocab v : VOCABS) {
            Locale l = v.locale();
            ZodIssue.Builder base = ZodIssue.builder(IssueCode.INVALID_FORMAT);
            assertEquals(v.regex() + "^a$", l.formatMessage(base.pattern("^a$").prefix("p").suffix("s").includes("i").format("f").build()));
            assertEquals(v.startsWith() + "p\"", l.formatMessage(ZodIssue.builder(IssueCode.INVALID_FORMAT).pattern("").prefix("p").suffix("s").includes("i").format("f").build()));
            assertEquals(v.endsWith() + "s\"", l.formatMessage(ZodIssue.builder(IssueCode.INVALID_FORMAT).prefix("").suffix("s").includes("i").format("f").build()));
            assertEquals(v.includes() + "i\"", l.formatMessage(ZodIssue.builder(IssueCode.INVALID_FORMAT).suffix("").includes("i").format("f").build()));
            assertEquals(v.formatPrefix() + "email", l.formatMessage(ZodIssue.builder(IssueCode.INVALID_FORMAT).includes("").format("email").build()));
            assertEquals(v.formatPrefix() + v.defaultFormat(), l.formatMessage(ZodIssue.builder(IssueCode.INVALID_FORMAT).format("").build()));
            assertEquals(v.formatPrefix() + v.defaultFormat(), l.formatMessage(ZodIssue.builder(IssueCode.INVALID_FORMAT).build()));
        }
    }
}
