package com.github.leandroluk.zod.i18n;

import com.github.leandroluk.zod.Locale;
import com.github.leandroluk.zod.ZodIssue;
import java.util.Objects;

/**
 * Brazilian Portuguese ({@code pt-BR}) locale catalog.
 */
// @spec REQ-CORE-008
// @spec REQ-CORE-009
public final class LocalePtBR implements Locale {
    @Override
    public String tag() {
        return "pt-BR";
    }

    @Override
    public String formatMessage(ZodIssue issue) {
        return switch (issue.code()) {
            case INVALID_TYPE -> {
                String expected = issue.expected();
                yield (expected != null && !expected.isEmpty())
                        ? "Esperado " + expected
                        : "Entrada inválida";
            }
            case TOO_BIG -> formatTooBig(issue);
            case TOO_SMALL -> formatTooSmall(issue);
            case INVALID_FORMAT -> formatInvalidFormat(issue);
            case NOT_MULTIPLE_OF -> "Número deve ser um múltiplo de " + formatValue(issue.divisor());
            case UNRECOGNIZED_KEYS -> "Chave(s) não reconhecida(s) no objeto: " + String.join(", ", issue.keys());
            case INVALID_UNION -> "Entrada inválida para a união";
            case INVALID_KEY -> "Chave inválida em " + nullToEmpty(issue.origin());
            case INVALID_ELEMENT -> "Elemento inválido em " + nullToEmpty(issue.origin());
            case INVALID_VALUE -> "Valor inválido";
            case CUSTOM -> "Entrada inválida";
        };
    }

    private static String formatTooBig(ZodIssue issue) {
        String limit = formatValue(issue.maximum());
        boolean exact = issue.exact();
        boolean inclusive = issue.inclusive();
        return switch (nullToEmpty(issue.origin())) {
            case "string" -> exact ? "String deve conter exatamente " + limit + " caractere(s)"
                    : inclusive ? "String deve conter no máximo " + limit + " caractere(s)"
                    : "String deve conter menos de " + limit + " caractere(s)";
            case "array" -> exact ? "Array deve conter exatamente " + limit + " elemento(s)"
                    : inclusive ? "Array deve conter no máximo " + limit + " elemento(s)"
                    : "Array deve conter menos de " + limit + " elemento(s)";
            case "set" -> exact ? "Conjunto deve conter exatamente " + limit + " elemento(s)"
                    : inclusive ? "Conjunto deve conter no máximo " + limit + " elemento(s)"
                    : "Conjunto deve conter menos de " + limit + " elemento(s)";
            case "map" -> exact ? "Mapa deve conter exatamente " + limit + " entrada(s)"
                    : inclusive ? "Mapa deve conter no máximo " + limit + " entrada(s)"
                    : "Mapa deve conter menos de " + limit + " entrada(s)";
            case "bytes", "file" -> exact ? "Arquivo/bytes deve conter exatamente " + limit + " byte(s)"
                    : inclusive ? "Arquivo/bytes deve conter no máximo " + limit + " byte(s)"
                    : "Arquivo/bytes deve conter menos de " + limit + " byte(s)";
            case "date" -> inclusive ? "Data deve ser anterior ou igual a " + limit
                    : "Data deve ser anterior a " + limit;
            default -> inclusive ? "Número deve ser menor ou igual a " + limit
                    : "Número deve ser menor que " + limit;
        };
    }

    private static String formatTooSmall(ZodIssue issue) {
        String limit = formatValue(issue.minimum());
        boolean exact = issue.exact();
        boolean inclusive = issue.inclusive();
        return switch (nullToEmpty(issue.origin())) {
            case "string" -> exact ? "String deve conter exatamente " + limit + " caractere(s)"
                    : inclusive ? "String deve conter no mínimo " + limit + " caractere(s)"
                    : "String deve conter mais de " + limit + " caractere(s)";
            case "array" -> exact ? "Array deve conter exatamente " + limit + " elemento(s)"
                    : inclusive ? "Array deve conter no mínimo " + limit + " elemento(s)"
                    : "Array deve conter mais de " + limit + " elemento(s)";
            case "set" -> exact ? "Conjunto deve conter exatamente " + limit + " elemento(s)"
                    : inclusive ? "Conjunto deve conter no mínimo " + limit + " elemento(s)"
                    : "Conjunto deve conter mais de " + limit + " elemento(s)";
            case "map" -> exact ? "Mapa deve conter exatamente " + limit + " entrada(s)"
                    : inclusive ? "Mapa deve conter no mínimo " + limit + " entrada(s)"
                    : "Mapa deve conter mais de " + limit + " entrada(s)";
            case "bytes", "file" -> exact ? "Arquivo/bytes deve conter exatamente " + limit + " byte(s)"
                    : inclusive ? "Arquivo/bytes deve conter no mínimo " + limit + " byte(s)"
                    : "Arquivo/bytes deve conter mais de " + limit + " byte(s)";
            case "date" -> inclusive ? "Data deve ser posterior ou igual a " + limit
                    : "Data deve ser posterior a " + limit;
            default -> inclusive ? "Número deve ser maior ou igual a " + limit
                    : "Número deve ser maior que " + limit;
        };
    }

    private static String formatInvalidFormat(ZodIssue issue) {
        if (nonEmpty(issue.pattern())) {
            return "String inválida: deve corresponder ao padrão " + issue.pattern();
        }
        if (nonEmpty(issue.prefix())) {
            return "String inválida: deve começar com \"" + issue.prefix() + "\"";
        }
        if (nonEmpty(issue.suffix())) {
            return "String inválida: deve terminar com \"" + issue.suffix() + "\"";
        }
        if (nonEmpty(issue.includes())) {
            return "String inválida: deve conter \"" + issue.includes() + "\"";
        }
        String format = nonEmpty(issue.format()) ? issue.format() : "entrada";
        return "Formato inválido para " + format;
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
