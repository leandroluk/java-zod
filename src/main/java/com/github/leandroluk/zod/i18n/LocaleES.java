package com.github.leandroluk.zod.i18n;

import com.github.leandroluk.zod.Locale;
import com.github.leandroluk.zod.ZodIssue;
import java.util.Objects;

/**
 * Spanish ({@code es}) locale catalog.
 */
// @spec REQ-CORE-008
// @spec REQ-CORE-009
public final class LocaleES implements Locale {
    @Override
    public String tag() {
        return "es";
    }

    @Override
    public String formatMessage(ZodIssue issue) {
        return switch (issue.code()) {
            case INVALID_TYPE -> {
                String expected = issue.expected();
                yield (expected != null && !expected.isEmpty())
                        ? "Se esperaba " + expected
                        : "Entrada no válida";
            }
            case TOO_BIG -> formatTooBig(issue);
            case TOO_SMALL -> formatTooSmall(issue);
            case INVALID_FORMAT -> formatInvalidFormat(issue);
            case NOT_MULTIPLE_OF -> "El número debe ser un múltiplo de " + formatValue(issue.divisor());
            case UNRECOGNIZED_KEYS -> "Clave(s) no reconocida(s) en el objeto: " + String.join(", ", issue.keys());
            case INVALID_UNION -> "Entrada no válida para la unión";
            case INVALID_KEY -> "Clave no válida en " + nullToEmpty(issue.origin());
            case INVALID_ELEMENT -> "Elemento no válido en " + nullToEmpty(issue.origin());
            case INVALID_VALUE -> "Valor no válido";
            case CUSTOM -> "Entrada no válida";
        };
    }

    private static String formatTooBig(ZodIssue issue) {
        String limit = formatValue(issue.maximum());
        boolean exact = issue.exact();
        boolean inclusive = issue.inclusive();
        return switch (nullToEmpty(issue.origin())) {
            case "string" -> exact ? "El texto debe contener exactamente " + limit + " carácter(es)"
                    : inclusive ? "El texto debe contener como máximo " + limit + " carácter(es)"
                    : "El texto debe contener menos de " + limit + " carácter(es)";
            case "array" -> exact ? "El array debe contener exactamente " + limit + " elemento(s)"
                    : inclusive ? "El array debe contener como máximo " + limit + " elemento(s)"
                    : "El array debe contener menos de " + limit + " elemento(s)";
            case "set" -> exact ? "El conjunto debe contener exactamente " + limit + " elemento(s)"
                    : inclusive ? "El conjunto debe contener como máximo " + limit + " elemento(s)"
                    : "El conjunto debe contener menos de " + limit + " elemento(s)";
            case "map" -> exact ? "El mapa debe contener exactamente " + limit + " entrada(s)"
                    : inclusive ? "El mapa debe contener como máximo " + limit + " entrada(s)"
                    : "El mapa debe contener menos de " + limit + " entrada(s)";
            case "bytes", "file" -> exact ? "El archivo/bytes debe contener exactamente " + limit + " byte(s)"
                    : inclusive ? "El archivo/bytes debe contener como máximo " + limit + " byte(s)"
                    : "El archivo/bytes debe contener menos de " + limit + " byte(s)";
            case "date" -> inclusive ? "La fecha debe ser anterior o igual a " + limit
                    : "La fecha debe ser anterior a " + limit;
            default -> inclusive ? "El número debe ser menor o igual a " + limit
                    : "El número debe ser menor que " + limit;
        };
    }

    private static String formatTooSmall(ZodIssue issue) {
        String limit = formatValue(issue.minimum());
        boolean exact = issue.exact();
        boolean inclusive = issue.inclusive();
        return switch (nullToEmpty(issue.origin())) {
            case "string" -> exact ? "El texto debe contener exactamente " + limit + " carácter(es)"
                    : inclusive ? "El texto debe contener al menos " + limit + " carácter(es)"
                    : "El texto debe contener más de " + limit + " carácter(es)";
            case "array" -> exact ? "El array debe contener exactamente " + limit + " elemento(s)"
                    : inclusive ? "El array debe contener al menos " + limit + " elemento(s)"
                    : "El array debe contener más de " + limit + " elemento(s)";
            case "set" -> exact ? "El conjunto debe contener exactamente " + limit + " elemento(s)"
                    : inclusive ? "El conjunto debe contener al menos " + limit + " elemento(s)"
                    : "El conjunto debe contener más de " + limit + " elemento(s)";
            case "map" -> exact ? "El mapa debe contener exactamente " + limit + " entrada(s)"
                    : inclusive ? "El mapa debe contener al menos " + limit + " entrada(s)"
                    : "El mapa debe contener más de " + limit + " entrada(s)";
            case "bytes", "file" -> exact ? "El archivo/bytes debe contener exactamente " + limit + " byte(s)"
                    : inclusive ? "El archivo/bytes debe contener al menos " + limit + " byte(s)"
                    : "El archivo/bytes debe contener más de " + limit + " byte(s)";
            case "date" -> inclusive ? "La fecha debe ser posterior o igual a " + limit
                    : "La fecha debe ser posterior a " + limit;
            default -> inclusive ? "El número debe ser mayor o igual a " + limit
                    : "El número debe ser mayor que " + limit;
        };
    }

    private static String formatInvalidFormat(ZodIssue issue) {
        if (nonEmpty(issue.pattern())) {
            return "Texto no válido: debe coincidir con el patrón " + issue.pattern();
        }
        if (nonEmpty(issue.prefix())) {
            return "Texto no válido: debe comenzar con \"" + issue.prefix() + "\"";
        }
        if (nonEmpty(issue.suffix())) {
            return "Texto no válido: debe terminar con \"" + issue.suffix() + "\"";
        }
        if (nonEmpty(issue.includes())) {
            return "Texto no válido: debe contener \"" + issue.includes() + "\"";
        }
        String format = nonEmpty(issue.format()) ? issue.format() : "entrada";
        return "Formato no válido para " + format;
    }

    private static boolean nonEmpty(String s) {
        return s != null && !s.isEmpty();
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    private static String formatValue(Object v) {
        return v == null ? "" : Objects.toString(v);
    }
}
