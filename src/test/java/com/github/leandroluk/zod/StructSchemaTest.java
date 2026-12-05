package com.github.leandroluk.zod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StructSchemaTest {

    record Address(String city, String zip) {}

    record UserRecord(
            String id,
            String email,
            Optional<String> bio,
            Option<Integer> level,
            Nullable<String> deletedAt,
            Address address,
            String createdAt
    ) {}

    record PrimitiveRecord(int count) {}

    static final class UserPojo {
        private String email;
        private int age;

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public int getAge() {
            return age;
        }

        public void setAge(int age) {
            this.age = age;
        }
    }

    // @spec REQ-OBJ-004
    // @spec REQ-OBJ-006
    @Test
    void recordStructShouldBindViaMethodReferenceAndMethodHandle() {
        var addressSchema = Z.struct(Address.class, s -> {
            s.field(Address::city, Z.string().min(2));
            s.field(Address::zip, Z.string().length(5));
        });

        var userSchema = Z.struct(UserRecord.class, s -> {
            s.field(UserRecord::id, Z.uuid());
            s.field(UserRecord::email, Z.email());
            s.fieldOptional(UserRecord::bio, Z.string().max(280).optional());
            s.fieldOption(UserRecord::level, Z.int32().positive().optional());
            s.fieldNullable(UserRecord::deletedAt, Z.string().nullable());
            s.field(UserRecord::address, addressSchema);
            s.field("created_at", UserRecord::createdAt, Z.iso().dateTime());
        });

        String json = """
                {
                  "id": "123e4567-e89b-42d3-a456-426614174000",
                  "email": "alice@example.com",
                  "deletedAt": null,
                  "address": {"city": "Sao Paulo", "zip": "01001"},
                  "created_at": "2026-01-01T10:00:00Z",
                  "ignored": "strip me"
                }
                """;
        UserRecord user = userSchema.parseJson(json);
        assertEquals("alice@example.com", user.email());
        assertEquals(Optional.empty(), user.bio());
        assertEquals(Option.none(), user.level());
        assertTrue(user.deletedAt().isNull());
        assertEquals("Sao Paulo", user.address().city());
        assertEquals("2026-01-01T10:00:00Z", user.createdAt());

        assertThrows(ZodException.class, () -> userSchema.strict().parseJson(json));
        assertEquals(List.of("id", "email"), userSchema.pick("id", "email").fieldNames());
        assertNull(userSchema.omit("created_at").parse(Map.of(
                "id", "123e4567-e89b-42d3-a456-426614174000",
                "email", "alice@example.com",
                "deletedAt", "2026-01-02",
                "address", Map.of("city", "RJ", "zip", "20000")
        )).createdAt());
    }

    // @spec REQ-OBJ-004
    @Test
    void recordStructShouldFailFastOnSyntheticLambdaOrOptionalPrimitive() {
        IllegalArgumentException lambdaErr = assertThrows(IllegalArgumentException.class,
                () -> Z.struct(Address.class, s -> s.field(a -> a.city(), Z.string())));
        assertTrue(lambdaErr.getMessage().contains("method reference"));

        assertThrows(IllegalArgumentException.class,
                () -> Z.struct(PrimitiveRecord.class, s -> s.field(PrimitiveRecord::count, Z.int32().optional())));
    }

    // @spec REQ-OBJ-005
    @Test
    void pojoStructShouldBindSettersAndSupportParseToWithoutReflection() {
        var pojoSchema = Z.struct(UserPojo::new, s -> {
            s.field("email", Z.email(), UserPojo::setEmail);
            s.field("age", Z.int32().gte(18), UserPojo::setAge);
        });

        UserPojo parsed = pojoSchema.parseJson("{\"email\":\"bob@example.com\",\"age\":30}");
        assertEquals("bob@example.com", parsed.getEmail());
        assertEquals(30, parsed.getAge());

        UserPojo reused = new UserPojo();
        UserPojo returned = pojoSchema.parseTo(Map.of("email", "carol@example.com", "age", 25), reused);
        assertSame(reused, returned);
        assertEquals("carol@example.com", reused.getEmail());
        assertEquals(25, reused.getAge());
    }
}
