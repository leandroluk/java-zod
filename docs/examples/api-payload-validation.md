# Example: Web API Payload Validation

This recipe shows how to integrate `java-zod` into a Java HTTP service, using the JDK's built-in `com.sun.net.httpserver` here (the same calls work in Spring, Javalin, Vert.x or any servlet container), with per-request internationalization.

## Complete Example

```java
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.leandroluk.zod.FlattenedErrors;
import io.github.leandroluk.zod.ParseOptions;
import io.github.leandroluk.zod.ParseResult;
import io.github.leandroluk.zod.Z;
import io.github.leandroluk.zod.ZodJsonException;
import io.github.leandroluk.zod.json.JsonWriter;
import io.github.leandroluk.zod.schema.StructSchema;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SignupApi {

    // 1. Define the domain type: a plain Java record
    public record SignupRequest(
            String name,
            String email,
            int age,
            String password,
            List<String> interests
    ) {}

    // 2. Compile the schema once; schemas are immutable and safe to share across threads
    static final StructSchema<SignupRequest> SIGNUP = Z.struct(SignupRequest.class, s -> {
        s.field(SignupRequest::name, Z.string().trim().min(2).max(80));
        s.field(SignupRequest::email, Z.email());
        s.field(SignupRequest::age, Z.integer().gte(18));
        s.field(SignupRequest::password, Z.string().min(8)).key("pass");   // wire name differs from the component
        s.field(SignupRequest::interests, Z.array(Z.string().min(1)).defaultValue(List.of()));
    }).strict();

    // 3. HTTP handler with Accept-Language negotiation
    static void signup(HttpExchange ex) throws IOException {
        if (!"POST".equals(ex.getRequestMethod())) {
            send(ex, 405, Map.of("error", "method_not_allowed"));
            return;
        }

        byte[] body = ex.getRequestBody().readAllBytes();

        // Negotiate the language from the client's Accept-Language header
        String acceptLanguage = ex.getRequestHeaders().getFirst("Accept-Language");
        ParseOptions options = ParseOptions.locale(acceptLanguage == null ? "en" : acceptLanguage);

        try {
            // Validate and parse the raw UTF-8 JSON directly into the typed record
            switch (SIGNUP.safeParseJson(body, options)) {
                case ParseResult.Success<SignupRequest> ok -> {
                    SignupRequest user = ok.value();
                    send(ex, 201, Map.of("status", "user_created", "email", user.email()));
                }
                case ParseResult.Failure<SignupRequest> fail -> {
                    FlattenedErrors errors = fail.error().flatten();
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("error", "validation_failed");
                    payload.put("formErrors", errors.formErrors());
                    payload.put("fieldErrors", errors.fieldErrors());
                    send(ex, 422, payload);
                }
            }
        } catch (ZodJsonException malformed) {
            send(ex, 400, Map.of("error", "malformed_json"));
        }
    }

    static void send(HttpExchange ex, int status, Object payload) throws IOException {
        byte[] out = JsonWriter.stringifySorted(payload).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(status, out.length);
        try (var os = ex.getResponseBody()) {
            os.write(out);
        }
    }

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/api/signup", SignupApi::signup);
        server.start();
        System.out.println("Server running at :8080");
    }
}
```

## Trying It

Valid request (`name` is trimmed before it is checked):

```bash
curl -i -X POST localhost:8080/api/signup -H 'Accept-Language: en' \
  -d '{"name":"  Ada  ","email":"ada@example.com","age":36,"pass":"s3cretpass"}'
# HTTP/1.1 201 Created
# {"email":"ada@example.com","status":"user_created"}
```

Invalid request, negotiated to English and to Brazilian Portuguese:

```bash
curl -X POST localhost:8080/api/signup -H 'Accept-Language: en' \
  -d '{"name":"A","email":"nope","age":15,"pass":"123"}'
# {"error":"validation_failed","fieldErrors":{"age":["Number must be greater than or equal to 18"],"email":["Invalid email"],"name":["String must contain at least 2 character(s)"],"pass":["String must contain at least 8 character(s)"]},"formErrors":[]}

curl -X POST localhost:8080/api/signup -H 'Accept-Language: pt-BR,pt;q=0.9,en;q=0.8' \
  -d '{"name":"A","email":"nope","age":15,"pass":"123"}'
# {"error":"validation_failed","fieldErrors":{"age":["Número deve ser maior ou igual a 18"],"email":["Formato inválido para email"],"name":["String deve conter no mínimo 2 caractere(s)"],"pass":["String deve conter no mínimo 8 caractere(s)"]},"formErrors":[]}
```

Because the schema is `.strict()`, the record component name `password` is no longer accepted once it is renamed with `.key("pass")`; unknown keys land in `formErrors`:

```bash
curl -X POST localhost:8080/api/signup \
  -d '{"name":"Ada","email":"ada@example.com","age":36,"password":"s3cretpass","pass":"s3cretpass"}'
# {"error":"validation_failed","fieldErrors":{},"formErrors":["Unrecognized key(s) in object: password"]}
```

Malformed JSON never reaches the schema and is answered with `400`:

```bash
curl -X POST localhost:8080/api/signup -d '{bad'
# {"error":"malformed_json"}
```

> [!NOTE]
> Java notes: `ParseOptions.locale(...)` accepts either a tag (`"pt-BR"`) or a full `Accept-Language` header value, and picks the best registered locale. To set the language for a whole block of code instead of passing options around, wrap it in `Z.withLocale(acceptLanguage, () -> ...)`. `safeParseJson` returns a sealed `ParseResult`, so the `switch` above is exhaustive without a `default` branch; use `parseJson` instead when you prefer a thrown `ZodException`.
