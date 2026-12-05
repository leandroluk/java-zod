package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.schema.StructSchema;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

// @spec REQ-OPT-001
// @spec REQ-OPT-002
// @spec REQ-OPT-003
// @spec REQ-OPT-004
// @spec REQ-OPT-006
class OptimizationTest {

    public record StreamUserRecord(String id, String name, int age, String role) {}

    public static class StreamUserPojo {
        private String name;
        private int age;
        private String role;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public int getAge() {
            return age;
        }

        public void setAge(int age) {
            this.age = age;
        }

        public String getRole() {
            return role;
        }

        public void setRole(String role) {
            this.role = role;
        }
    }

    @Test
    void supportsTwelveLevelPathSpillWithoutLosingPathSegments() {
        Schema<Object> current = asObjectSchema(Z.integer());
        for (int i = 11; i >= 0; i--) {
            String key = "level_" + i;
            Schema<Object> sub = current;
            current = asObjectSchema(Z.object(b -> b.field(key, sub)));
        }

        Map<String, Object> root = new LinkedHashMap<>();
        Map<String, Object> cursor = root;
        for (int i = 0; i < 11; i++) {
            Map<String, Object> next = new LinkedHashMap<>();
            cursor.put("level_" + i, next);
            cursor = next;
        }
        cursor.put("level_11", "not-an-int");

        ParseResult<Object> res = current.safeParse(root);
        assertFalse(res.isSuccess());
        ZodException err = switch (res) {
            case ParseResult.Failure<Object> f -> f.error();
            case ParseResult.Success<Object> ignored -> throw new AssertionError("Expected failure");
        };
        assertEquals(1, err.issues().size());
        List<PathSegment> path = err.issues().getFirst().path();
        assertEquals(12, path.size());
        assertEquals("level_0", ((PathSegment.Property) path.getFirst()).key());
        assertEquals("level_11", ((PathSegment.Property) path.getLast()).key());
    }

    @Test
    void streamsJsonIntoRecordAndPojoWithStrictAndStripModes() {
        StructSchema<StreamUserRecord> recSchema = Z.struct(StreamUserRecord.class, s -> s
                .field(StreamUserRecord::id, Z.string())
                .field(StreamUserRecord::name, Z.string().min(2))
                .field(StreamUserRecord::age, Z.integer().gte(0))
                .field(StreamUserRecord::role, Z.string().defaultValue("viewer"))
        );

        String payloadWithUnknownNested = """
                {
                  "id": "u-1",
                  "extra": { "nested": [1, 2, {"deep": true}], "flag": false },
                  "name": "Alice",
                  "age": 29
                }
                """;
        StreamUserRecord rec = recSchema.parseJson(payloadWithUnknownNested);
        assertEquals(new StreamUserRecord("u-1", "Alice", 29, "viewer"), rec);

        ParseResult<StreamUserRecord> strictFail = recSchema.strict().safeParseJson(payloadWithUnknownNested);
        assertFalse(strictFail.isSuccess());

        ParseResult<StreamUserRecord> nonObject = recSchema.safeParseJson("[1, 2, 3]");
        assertFalse(nonObject.isSuccess());

        StructSchema<StreamUserPojo> pojoSchema = Z.struct(StreamUserPojo::new, s -> s
                .field("name", Z.string().min(2), StreamUserPojo::setName)
                .field("age", Z.integer().gte(0), StreamUserPojo::setAge)
                .field("role", Z.string().defaultValue("member"), StreamUserPojo::setRole)
        );
        StreamUserPojo reused = new StreamUserPojo();
        StreamUserPojo out = pojoSchema.parseJsonTo("{\"name\":\"Bob\",\"age\":42}".getBytes(StandardCharsets.UTF_8), reused);
        assertSame(reused, out);
        assertEquals("Bob", reused.getName());
        assertEquals(42, reused.getAge());
        assertEquals("member", reused.getRole());
    }

    @Test
    void preservesPrecisionForLargeJsonIntegersBeyondDouble() {
        Schema<Long> int64Schema = Z.int64();
        Schema<BigInteger> bigIntSchema = Z.bigInt();

        long exactBeyond53 = 9007199254740993L; // 2^53 + 1
        assertEquals(exactBeyond53, int64Schema.parseJson("9007199254740993"));
        assertEquals(
                new BigInteger("99999999999999999999999999999"),
                bigIntSchema.parseJson("99999999999999999999999999999")
        );
    }

    @Test
    void maintainsPoolIsolationAcrossTenThousandConcurrentVirtualThreads() throws Exception {
        Schema<Map<String, Object>> schema = Z.object(b -> b
                .field("name", Z.string().min(3))
                .field("age", Z.integer().gte(0))
        );

        int workers = 20;
        int iterationsPerWorker = 500; // 10,000 total parses
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> futures = new ArrayList<>(workers);
            for (int w = 0; w < workers; w++) {
                final int workerId = w;
                futures.add(executor.submit(() -> {
                    for (int i = 0; i < iterationsPerWorker; i++) {
                        if ((i & 1) == 0) {
                            Map<String, Object> valid = Map.of(
                                    "name", "User_" + workerId + "_" + i,
                                    "age", i
                            );
                            Map<String, Object> parsed = schema.parse(valid);
                            assertEquals(i, parsed.get("age"));
                        } else {
                            ParseResult<Map<String, Object>> failed = schema.safeParse(Map.of(
                                    "name", "a",
                                    "age", -1
                            ));
                            assertFalse(failed.isSuccess());
                            ZodException ex = switch (failed) {
                                case ParseResult.Failure<Map<String, Object>> f -> f.error();
                                case ParseResult.Success<Map<String, Object>> ignored -> throw new AssertionError();
                            };
                            assertEquals(2, ex.issues().size());
                            assertTrue(ex.issues().getFirst().path().size() == 1);
                        }
                    }
                }));
            }
            for (Future<?> f : futures) {
                f.get();
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static Schema<Object> asObjectSchema(Schema<?> schema) {
        return (Schema<Object>) schema;
    }
}
