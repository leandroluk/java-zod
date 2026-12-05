package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import java.io.StringReader;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class CoreIntegrationTest {

    @AfterEach
    void tearDown() {
        Z.config().reset();
        SchemaIdRegistry.clearForTest();
    }

    private static final class NonEmptyStringStubSchema extends BaseSchema<String> {
        NonEmptyStringStubSchema() {
            this(Meta.EMPTY);
        }

        private NonEmptyStringStubSchema(Meta meta) {
            super(new Node() {
                @Override
                public Object parse(ParseContext ctx, Object input) {
                    ctx.checkCancelled();
                    if (!(input instanceof String str)) {
                        ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE).expected("string").input(input));
                        return ParseContext.FAILED;
                    }
                    if (str.isEmpty()) {
                        ctx.addIssue(ZodIssue.builder(IssueCode.TOO_SMALL)
                                .origin("string")
                                .minimum(1)
                                .inclusive(true)
                                .input(input));
                        return ParseContext.FAILED;
                    }
                    return str;
                }

                @Override
                public NodeKind kind() {
                    return NodeKind.STRING;
                }
            }, meta);
        }

        @Override
        public NonEmptyStringStubSchema meta(Consumer<MetaBuilder> configure) {
            return new NonEmptyStringStubSchema(applyMeta(getMeta(), configure));
        }
    }

    // @spec REQ-CORE-002
    // @spec REQ-CORE-011
    // @spec REQ-CORE-015
    @Test
    void shouldIsolateLocalesAcrossConcurrentVirtualThreads() throws Exception {
        Schema<String> schema = new NonEmptyStringStubSchema();

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < 60; i++) {
                final String lang = switch (i % 3) {
                    case 0 -> "en";
                    case 1 -> "pt-BR";
                    default -> "es";
                };
                futures.add(executor.submit(() -> {
                    ParseResult<String> result = schema.safeParse(123, ParseOptions.locale(lang));
                    assertTrue(result.isFailure());
                    return result.error().issues().getFirst().message();
                }));
            }
            for (int i = 0; i < futures.size(); i++) {
                String expected = switch (i % 3) {
                    case 0 -> "Expected string";
                    case 1 -> "Esperado string";
                    default -> "Se esperaba string";
                };
                assertEquals(expected, futures.get(i).get());
            }
        }
    }

    // @spec REQ-CORE-002
    // @spec REQ-CORE-003
    // @spec REQ-CORE-016
    // @spec REQ-CORE-017
    @Test
    void shouldSupportSafeParseDecodeGlobalConfigAndCancellation() {
        Schema<String> schema = new NonEmptyStringStubSchema();

        assertEquals("ok", schema.parseJson("\"ok\""));
        assertEquals("ok", schema.decode(new StringReader("\"ok\"")));

        ParseResult<String> ok = schema.safeParse("abc");
        assertTrue(ok.isSuccess());
        assertEquals("abc", ok.getOrThrow());

        Z.config().useError(issue -> "CUSTOM:" + issue.code().wireValue());
        ParseResult<String> fail = schema.safeParse("");
        assertFalse(fail.isSuccess());
        var failure = assertInstanceOf(ParseResult.Failure.class, fail);
        assertEquals("CUSTOM:too_small", failure.error().issues().getFirst().message());

        ParseOptions expired = ParseOptions.defaults().withDeadline(Instant.now().minusSeconds(1));
        assertThrows(ZodCancelledException.class, () -> schema.parse("ok", expired));
    }
}
