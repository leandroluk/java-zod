# API Payload Validation

Validating an HTTP request body straight from UTF-8 JSON into a Java 21 `record` with localized error messages (`Accept-Language`) and structured flattened responses.

```java
import com.github.leandroluk.zod.*;
import com.github.leandroluk.zod.schema.StructSchema;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class SignupControllerExample {

    public record SignupCommand(
            String email,
            String name,
            String password,
            int age,
            List<String> interests
    ) {}

    private static final StructSchema<SignupCommand> SIGNUP_SCHEMA = Z.struct(
            SignupCommand.class,
            s -> s
                    .field(SignupCommand::email, Z.email())
                    .field(SignupCommand::name, Z.string().trim().min(2).max(80))
                    .field(SignupCommand::password, Z.string().min(10))
                    .field(SignupCommand::age, Z.integer().gte(18))
                    .field(SignupCommand::interests, Z.array(Z.string().min(1)).defaultValue(List.of()))
    ).strict();

    public static void handlePost(byte[] body, String acceptLanguage) {
        Locale locale = Z.resolveLocale(acceptLanguage);
        ParseOptions opts = ParseOptions.locale(locale);

        switch (SIGNUP_SCHEMA.safeParseJson(body, opts)) {
            case ParseResult.Success<SignupCommand> ok -> {
                SignupCommand cmd = ok.value();
                System.out.println("201 Created: " + cmd.email());
            }
            case ParseResult.Failure<SignupCommand> fail -> {
                FlattenedErrors flat = fail.error().flatten();
                System.out.println("400 Bad Request: " + flat.fieldErrors());
            }
        }
    }

    public static void main(String[] args) {
        byte[] badPayload = "{\"email\":\"nope\",\"name\":\"A\",\"password\":\"123\",\"age\":15}"
                .getBytes(StandardCharsets.UTF_8);
        handlePost(badPayload, "pt-BR,pt;q=0.9,en;q=0.8");
    }
}
```
