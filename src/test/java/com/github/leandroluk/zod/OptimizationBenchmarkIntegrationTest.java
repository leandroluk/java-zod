package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.leandroluk.zod.schema.StructSchema;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;

// @spec REQ-OPT-005
// @spec REQ-OPT-007
class OptimizationBenchmarkIntegrationTest {

    public record BenchRecord(int id, String name, String email, int age, boolean active, String role) {}

    public static final class BenchPojo {
        private int id;
        private String name;
        private String email;
        private int age;
        private boolean active;
        private String role;

        public void setId(int id) { this.id = id; }
        public void setName(String name) { this.name = name; }
        public void setEmail(String email) { this.email = email; }
        public void setAge(int age) { this.age = age; }
        public void setActive(boolean active) { this.active = active; }
        public void setRole(String role) { this.role = role; }
    }

    @Test
    void runsBenchmarkSuiteAndReportsThroughputAndAllocations() {
        Schema<String> strSchema = Z.string().min(3).max(64);
        Schema<String> emailSchema = Z.email();

        Schema<Map<String, Object>> objSchema = Z.object(b -> b
                .field("id", Z.integer().gte(1))
                .field("name", Z.string().min(2))
                .field("email", Z.email())
                .field("age", Z.integer().gte(0).lte(150))
                .field("active", Z.bool())
                .field("role", Z.string().defaultValue("member"))
        );

        StructSchema<BenchRecord> recSchema = Z.struct(BenchRecord.class, s -> s
                .field(BenchRecord::id, Z.integer().gte(1))
                .field(BenchRecord::name, Z.string().min(2))
                .field(BenchRecord::email, Z.email())
                .field(BenchRecord::age, Z.integer().gte(0).lte(150))
                .field(BenchRecord::active, Z.bool())
                .field(BenchRecord::role, Z.string().defaultValue("member"))
        );

        StructSchema<BenchPojo> pojoSchema = Z.struct(BenchPojo::new, s -> s
                .field("id", Z.integer().gte(1), BenchPojo::setId)
                .field("name", Z.string().min(2), BenchPojo::setName)
                .field("email", Z.email(), BenchPojo::setEmail)
                .field("age", Z.integer().gte(0).lte(150), BenchPojo::setAge)
                .field("active", Z.bool(), BenchPojo::setActive)
                .field("role", Z.string().defaultValue("member"), BenchPojo::setRole)
        );

        Map<String, Object> validMap = Map.of(
                "id", 42,
                "name", "Alice",
                "email", "alice@example.com",
                "age", 30,
                "active", true,
                "role", "admin"
        );
        byte[] validJson = "{\"id\":42,\"name\":\"Alice\",\"email\":\"alice@example.com\",\"age\":30,\"active\":true,\"role\":\"admin\"}"
                .getBytes(StandardCharsets.UTF_8);
        Map<String, Object> invalidMap = Map.of(
                "id", 0,
                "name", "A",
                "email", "bad",
                "age", -5,
                "active", "nope",
                "role", "x"
        );

        BenchPojo reusedPojo = new BenchPojo();

        assertEquals("hello", strSchema.parse("hello"));
        assertTrue(emailSchema.safeParse("alice@example.com").isSuccess());
        assertTrue(objSchema.safeParse(validMap).isSuccess());
        assertEquals("Alice", recSchema.parseJson(validJson).name());
        assertFalse(objSchema.safeParse(invalidMap).isSuccess());

        int warmup = 3_000;
        int iters = 20_000;
        StringBuilder report = new StringBuilder("\n=== java-zod M7 Micro-Benchmark Baseline (warmup=" + warmup + ", iters=" + iters + ") ===\n");
        report.append(measure("PrimitiveString.parse", warmup, iters, () -> strSchema.parse("hello-world")));
        report.append(measure("Email.parse", warmup, iters, () -> emailSchema.parse("alice@example.com")));
        report.append(measure("Object6Fields.parse(Map)", warmup, iters, () -> objSchema.parse(validMap)));
        report.append(measure("Object6Fields.parseJson(bytes)", warmup, iters, () -> objSchema.parseJson(validJson)));
        report.append(measure("StructRecord6.parseJson(bytes)", warmup, iters, () -> recSchema.parseJson(validJson)));
        report.append(measure("StructPojo6.parseJson(bytes)", warmup, iters, () -> pojoSchema.parseJson(validJson)));
        report.append(measure("StructPojo6.parseJsonTo(reused)", warmup, iters, () -> pojoSchema.parseJsonTo(validJson, reusedPojo)));
        report.append(measure("InvalidObject6.safeParse", warmup, iters, () -> objSchema.safeParse(invalidMap)));
        System.out.println(report);
        assertTrue(report.length() > 0);
    }

    private static String measure(String name, int warmup, int iters, Runnable op) {
        for (int i = 0; i < warmup; i++) {
            op.run();
        }
        long allocBefore = currentThreadAllocatedBytes();
        long start = System.nanoTime();
        for (int i = 0; i < iters; i++) {
            op.run();
        }
        long elapsedNs = System.nanoTime() - start;
        long allocAfter = currentThreadAllocatedBytes();
        double nsPerOp = (double) elapsedNs / iters;
        double bytesPerOp = (allocBefore >= 0 && allocAfter >= allocBefore)
                ? (double) (allocAfter - allocBefore) / iters
                : -1.0;
        return String.format("%-32s %8.1f ns/op   %10.0f ops/s   %8.1f B/op%n",
                name, nsPerOp, 1_000_000_000.0 / nsPerOp, bytesPerOp);
    }

    private static long currentThreadAllocatedBytes() {
        if (ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean sunBean) {
            return sunBean.getCurrentThreadAllocatedBytes();
        }
        return -1L;
    }
}
