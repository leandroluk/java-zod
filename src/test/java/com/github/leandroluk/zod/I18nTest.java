package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class I18nTest {

    @AfterEach
    void tearDown() {
        Z.config().reset();
    }

    // @spec REQ-CORE-008
    // @spec REQ-CORE-009
    @Test
    void builtInLocalesShouldFormatAllIssueCodes() {
        ZodIssue invalidType = ZodIssue.builder(IssueCode.INVALID_TYPE).expected("string").build();
        ZodIssue tooSmallStr = ZodIssue.builder(IssueCode.TOO_SMALL).origin("string").minimum(3).inclusive(true).build();
        ZodIssue unrecognized = ZodIssue.builder(IssueCode.UNRECOGNIZED_KEYS).keys(java.util.List.of("extra")).build();

        assertEquals("Expected string", Locales.EN.formatMessage(invalidType));
        assertEquals("Esperado string", Locales.PT_BR.formatMessage(invalidType));
        assertEquals("Se esperaba string", Locales.ES.formatMessage(invalidType));

        assertEquals("String must contain at least 3 character(s)", Locales.EN.formatMessage(tooSmallStr));
        assertEquals("String deve conter no mínimo 3 caractere(s)", Locales.PT_BR.formatMessage(tooSmallStr));
        assertEquals("El texto debe contener al menos 3 carácter(es)", Locales.ES.formatMessage(tooSmallStr));

        assertEquals("Unrecognized key(s) in object: extra", Locales.EN.formatMessage(unrecognized));
        assertEquals("Chave(s) não reconhecida(s) no objeto: extra", Locales.PT_BR.formatMessage(unrecognized));
        assertEquals("Clave(s) no reconocida(s) en el objeto: extra", Locales.ES.formatMessage(unrecognized));
    }

    // @spec REQ-CORE-013
    // @spec REQ-CORE-014
    @Test
    void shouldNegotiateAcceptLanguageAndRegisterCustomLocale() {
        assertSame(Locales.PT_BR, Z.resolveLocale("fr-FR;q=0.5, pt-BR;q=0.9, en;q=0.8"));
        assertSame(Locales.ES, Z.resolveLocale("es-MX"));
        assertSame(Locales.PT_BR, Z.resolveLocale("pt"));
        assertNull(Z.resolveLocale("ja-JP"));
        assertNull(Z.resolveLocale(""));

        Locale customFr = new Locale() {
            @Override
            public String tag() {
                return "fr";
            }

            @Override
            public String formatMessage(ZodIssue issue) {
                return "FR:" + issue.code().wireValue();
            }
        };
        Z.registerLocale("fr-FR", customFr);
        assertSame(customFr, Z.resolveLocale("fr-CA;q=0.9, en;q=0.5"));
    }

    // @spec REQ-CORE-013
    @Test
    void localeResolutionOrderShouldPreferParseOptionsThenScopedThenGlobal() {
        Z.setLocale(Locales.ES);
        assertSame(Locales.ES, Locales.resolveActive(ParseOptions.defaults()));

        String scopedTag = Z.withLocale("pt-BR", () -> Locales.resolveActive(ParseOptions.defaults()).tag());
        assertEquals("pt-BR", scopedTag);
        assertSame(Locales.ES, Locales.resolveActive(ParseOptions.defaults()));

        assertSame(Locales.EN, Locales.resolveActive(ParseOptions.locale("en")));
    }
}
