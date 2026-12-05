package io.github.leandroluk.zod.schema;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leandroluk.zod.IssueCode;
import io.github.leandroluk.zod.Nullable;
import io.github.leandroluk.zod.Option;
import io.github.leandroluk.zod.ParseResult;
import io.github.leandroluk.zod.Z;
import io.github.leandroluk.zod.ZodException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class KeyFieldRenameTest {

    record User(String id, String email, String referralCode) {}

    record Full(String a, Optional<String> b, Option<String> c, Nullable<String> d) {}

    private static StructSchema<User> userSchema() {
        return Z.struct(User.class, s -> {
            s.field(User::id, Z.string()).key("user_id");
            s.field(User::email, Z.string());
            s.field(User::referralCode, Z.string()).key("referral_code");
        });
    }

    private static ZodException failure(ParseResult<?> r) {
        return ((ParseResult.Failure<?>) r).error();
    }

    @Test
    void parsesMapWithWireKeys() {
        User u = userSchema().parse(Map.of("user_id", "1", "email", "e", "referral_code", "r"));
        assertEquals(new User("1", "e", "r"), u);
    }

    @Test
    void parsesJsonStreamWithWireKeys() {
        User u = userSchema().parseJson("{\"user_id\":\"1\",\"email\":\"e\",\"referral_code\":\"r\"}");
        assertEquals(new User("1", "e", "r"), u);
    }

    @Test
    void originalNameNotAcceptedAndMissingReported() {
        var r = userSchema().safeParse(Map.of("id", "1", "email", "e", "referral_code", "r"));
        assertTrue(r.isFailure());
        assertTrue(failure(r).issues().get(0).path().toString().contains("user_id"));
    }

    @Test
    void strictRejectsOldNameAndListsWireKeys() {
        var strict = userSchema().strict();
        var r = strict.safeParse(Map.of("id", "1", "user_id", "1", "email", "e", "referral_code", "r"));
        ZodException ex = failure(r);
        assertEquals(IssueCode.UNRECOGNIZED_KEYS, ex.issues().get(0).code());
        assertEquals(List.of("id"), ex.issues().get(0).keys());

        var rj = strict.safeParseJson("{\"id\":\"1\",\"user_id\":\"1\",\"email\":\"e\",\"referral_code\":\"r\"}");
        assertEquals(List.of("id"), failure(rj).issues().get(0).keys());
    }

    @Test
    void issuePathUsesWireKey() {
        var r = userSchema().safeParse(Map.of("user_id", 5, "email", "e", "referral_code", "r"));
        assertTrue(failure(r).issues().get(0).path().toString().contains("user_id"));
        var rj = userSchema().safeParseJson("{\"user_id\":5,\"email\":\"e\",\"referral_code\":\"r\"}");
        assertTrue(failure(rj).issues().get(0).path().toString().contains("user_id"));
    }

    @Test
    void fieldNamesPickOmitUseWireKeys() {
        var s = userSchema();
        assertEquals(List.of("user_id", "email", "referral_code"), s.fieldNames());
        assertEquals(List.of("user_id"), s.pick("user_id").fieldNames());
        assertEquals(List.of("email"), s.omit("user_id", "referral_code").fieldNames());
        assertThrows(IllegalArgumentException.class, () -> s.pick("id"));
    }

    @Test
    void exportersUseWireKeys() {
        String json = Z.toJsonSchema(userSchema());
        assertTrue(json.contains("\"user_id\""));
        assertTrue(json.contains("\"referral_code\""));
        assertFalse(json.contains("\"referralCode\""));
        assertFalse(json.contains("\"id\""));

        String sdl = Z.toGraphQLSDL(userSchema().meta(m -> m.id("UserType")));
        assertTrue(sdl.contains("user_id"));
        assertTrue(sdl.contains("referral_code"));
        assertFalse(sdl.contains("referralCode"));
    }

    @Test
    void variantsSupportKey() {
        var s = Z.struct(Full.class, b -> {
            b.field(Full::a, Z.string()).key("aa");
            b.fieldOptional(Full::b, Z.string().optional()).key("bb");
            b.fieldOption(Full::c, Z.string().optional()).key("cc");
            b.fieldNullable(Full::d, Z.string().optional()).key("dd");
        });
        Full f = s.parse(Map.of("aa", "x", "bb", "y", "cc", "z", "dd", "w"));
        assertEquals("x", f.a());
        assertEquals(Optional.of("y"), f.b());
        assertEquals(Option.some("z"), f.c());
        assertEquals(Nullable.of("w"), f.d());
        Full g = s.parse(Map.of("aa", "x"));
        assertEquals(Optional.empty(), g.b());
        assertEquals(Option.none(), g.c());
        assertEquals(Nullable.ofNull(), g.d());
    }

    @Test
    void oldChainedStyleStillWorks() {
        var s = Z.struct(User.class, b -> b
                .field(User::id, Z.string())
                .field(User::email, Z.string())
                .field("referral_code", User::referralCode, Z.string()));
        assertEquals(new User("1", "e", "r"), s.parse(Map.of("id", "1", "email", "e", "referral_code", "r")));
    }

    @Test
    void chainedAllVariantsAndKeyAfterChain() {
        var s = Z.struct(Full.class, b -> b
                .field("a", Full::a, Z.string())
                .fieldOptional("b", Full::b, Z.string())
                .fieldOption("c", Full::c, Z.string())
                .fieldNullable("d", Full::d, Z.string()));
        assertEquals(List.of("a", "b", "c", "d"), s.fieldNames());
        var s2 = Z.struct(Full.class, b -> b
                .fieldNullable(Full::d, Z.string())
                .fieldOption(Full::c, Z.string())
                .fieldOptional(Full::b, Z.string())
                .field(Full::a, Z.string()));
        assertEquals(List.of("d", "c", "b", "a"), s2.fieldNames());
        var s3 = Z.struct(Full.class, b -> b
                .field("a", Z.string())
                .field("b", Z.string().optional())
                .field("cc", "c", Z.string().optional())
                .fieldNullable(Full::d, Z.string()));
        assertTrue(s3.fieldNames().contains("cc"));
    }

    @Test
    void stringKeyOverloadStillWorksAndKeyWithSameValueIsAllowed() {
        var s = Z.struct(User.class, b -> {
            b.field("user_id", User::id, Z.string()).key("user_id");
            b.field(User::email, Z.string());
            b.field(User::referralCode, Z.string());
        });
        assertEquals(new User("1", "e", "r"), s.parse(Map.of("user_id", "1", "email", "e", "referralCode", "r")));
    }

    @Test
    void explicitKeyConflictingWithKeyFails() {
        var ex = assertThrows(IllegalArgumentException.class, () -> Z.struct(User.class, b ->
                b.field("user_id", User::id, Z.string()).key("other")));
        assertTrue(ex.getMessage().contains("Conflicting"));
    }

    @Test
    void blankAndNullNamesFail() {
        assertThrows(IllegalArgumentException.class, () -> Z.struct(User.class, b ->
                b.field(User::id, Z.string()).key(null)));
        var ex = assertThrows(IllegalArgumentException.class, () -> Z.struct(User.class, b ->
                b.field(User::id, Z.string()).key("  ")));
        assertTrue(ex.getMessage().contains("blank"));
    }

    @Test
    void doubleKeyFails() {
        var ex = assertThrows(IllegalArgumentException.class, () -> Z.struct(User.class, b ->
                b.field(User::id, Z.string()).key("a").key("b")));
        assertTrue(ex.getMessage().contains("already renamed"));
    }

    @Test
    void collisionsFail() {
        var ex = assertThrows(IllegalArgumentException.class, () -> Z.struct(User.class, b -> {
            b.field(User::id, Z.string()).key("email");
            b.field(User::email, Z.string());
        }));
        assertTrue(ex.getMessage().contains("Duplicate JSON key"));
        assertThrows(IllegalArgumentException.class, () -> Z.struct(User.class, b -> {
            b.field(User::id, Z.string()).key("x");
            b.field(User::email, Z.string()).key("x");
        }));
        // swap is fine: the rename frees the original name
        var ok = Z.struct(User.class, b -> {
            b.field(User::id, Z.string()).key("email");
            b.field(User::email, Z.string()).key("id");
        });
        assertEquals(List.of("email", "id"), ok.fieldNames());
    }
}
