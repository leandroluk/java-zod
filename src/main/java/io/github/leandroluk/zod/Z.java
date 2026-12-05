package io.github.leandroluk.zod;

import io.github.leandroluk.zod.exporter.GraphQLExporter;
import io.github.leandroluk.zod.exporter.JsonSchemaExporter;
import io.github.leandroluk.zod.exporter.JsonSchemaImporter;
import io.github.leandroluk.zod.schema.AnyPrimitiveSchema;
import io.github.leandroluk.zod.schema.ArraySchema;
import io.github.leandroluk.zod.schema.BigDecimalSchema;
import io.github.leandroluk.zod.schema.BigIntSchema;
import io.github.leandroluk.zod.schema.BooleanSchema;
import io.github.leandroluk.zod.schema.BytesSchema;
import io.github.leandroluk.zod.schema.CodecRecipes;
import io.github.leandroluk.zod.schema.CodecSchema;
import io.github.leandroluk.zod.schema.CoerceNamespace;
import io.github.leandroluk.zod.schema.DateSchema;
import io.github.leandroluk.zod.schema.EnumSchema;
import io.github.leandroluk.zod.schema.ExtraSchemas;
import io.github.leandroluk.zod.schema.IntersectionSchema;
import io.github.leandroluk.zod.schema.IsoNamespace;
import io.github.leandroluk.zod.schema.LazySchema;
import io.github.leandroluk.zod.schema.LiteralSchema;
import io.github.leandroluk.zod.schema.MapSchema;
import io.github.leandroluk.zod.schema.NeverSchema;
import io.github.leandroluk.zod.schema.NullSchema;
import io.github.leandroluk.zod.schema.NumberSchema;
import io.github.leandroluk.zod.schema.ObjectSchema;
import io.github.leandroluk.zod.schema.PreprocessSchema;
import io.github.leandroluk.zod.schema.RecordSchema;
import io.github.leandroluk.zod.schema.SetSchema;
import io.github.leandroluk.zod.schema.StringFormats;
import io.github.leandroluk.zod.schema.StringSchema;
import io.github.leandroluk.zod.schema.StructSchema;
import io.github.leandroluk.zod.schema.TupleSchema;
import io.github.leandroluk.zod.schema.UnionSchema;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Entry point for {@code java-zod} runtime schema validation and serialization.
 */
// @spec REQ-CORE-009
// @spec REQ-CORE-013
// @spec REQ-CORE-014
// @spec REQ-CORE-016
// @spec REQ-PRIM-001
// @spec REQ-PRIM-002
// @spec REQ-PRIM-003
// @spec REQ-PRIM-004
// @spec REQ-PRIM-005
// @spec REQ-PRIM-006
// @spec REQ-PRIM-007
// @spec REQ-PRIM-008
public final class Z {
    private Z() {}

    public static String version() {
        return "0.1.1";
    }

    // --- Configuration & i18n ---

    public static ZodConfig config() {
        return ZodConfig.INSTANCE;
    }

    public static void setLocale(Locale locale) {
        Locales.setGlobal(locale);
    }

    public static Locale getLocale() {
        return Locales.getGlobal();
    }

    public static void registerLocale(String tag, Locale locale) {
        Locales.register(tag, locale);
    }

    public static Locale resolveLocale(String tagOrAcceptLanguage) {
        return Locales.resolve(tagOrAcceptLanguage);
    }

    public static <T> T withLocale(String tagOrAcceptLanguage, Supplier<T> action) {
        return Locales.withLocale(tagOrAcceptLanguage, action);
    }

    public static void withLocale(String tagOrAcceptLanguage, Runnable action) {
        Locales.withLocale(tagOrAcceptLanguage, action);
    }

    // --- Check options ---

    public static CheckOption message(String message) {
        return CheckOption.message(message);
    }

    public static CheckOption messageFn(Function<ZodIssue, String> fn) {
        return CheckOption.messageFn(fn);
    }

    public static CheckOption abort(boolean abort) {
        return CheckOption.abort(abort);
    }

    // --- Primitives ---

    public static StringSchema string() {
        return new StringSchema();
    }

    public static BooleanSchema bool() {
        return new BooleanSchema();
    }

    /** Schema matching only {@code null}. PascalCase because {@code null} is a reserved word in Java. */
    public static NullSchema Null() {
        return new NullSchema();
    }

    public static AnyPrimitiveSchema any() {
        return new AnyPrimitiveSchema();
    }

    public static AnyPrimitiveSchema unknown() {
        return new AnyPrimitiveSchema();
    }

    public static NeverSchema never() {
        return new NeverSchema();
    }

    public static DateSchema date() {
        return new DateSchema();
    }

    public static BytesSchema bytes() {
        return new BytesSchema();
    }

    @SafeVarargs
    public static <T> LiteralSchema<T> literal(T... values) {
        return new LiteralSchema<>(values);
    }

    // --- Numbers ---

    public static NumberSchema<Double> number() {
        return NumberSchema.number();
    }

    public static NumberSchema<Double> float64() {
        return NumberSchema.float64();
    }

    public static NumberSchema<Float> float32() {
        return NumberSchema.float32();
    }

    public static NumberSchema<Byte> int8() {
        return NumberSchema.int8();
    }

    public static NumberSchema<Short> int16() {
        return NumberSchema.int16();
    }

    public static NumberSchema<Integer> int32() {
        return NumberSchema.int32();
    }

    public static NumberSchema<Integer> integer() {
        return NumberSchema.int32();
    }

    public static NumberSchema<Long> int64() {
        return NumberSchema.int64();
    }

    public static BigIntSchema bigInt() {
        return new BigIntSchema();
    }

    public static BigDecimalSchema bigDecimal() {
        return new BigDecimalSchema();
    }

    // --- String Formats & ISO ---

    public static StringSchema uuid() {
        return StringFormats.uuid();
    }

    public static StringSchema uuidv4() {
        return StringFormats.uuidv4();
    }

    public static StringSchema uuidv6() {
        return StringFormats.uuidv6();
    }

    public static StringSchema uuidv7() {
        return StringFormats.uuidv7();
    }

    public static StringSchema guid() {
        return StringFormats.guid();
    }

    public static StringSchema ulid() {
        return StringFormats.ulid();
    }

    public static StringSchema nanoid() {
        return StringFormats.nanoid();
    }

    public static StringSchema cuid() {
        return StringFormats.cuid();
    }

    public static StringSchema cuid2() {
        return StringFormats.cuid2();
    }

    public static StringSchema xid() {
        return StringFormats.xid();
    }

    public static StringSchema ksuid() {
        return StringFormats.ksuid();
    }

    public static StringSchema email() {
        return StringFormats.email();
    }

    public static StringSchema url() {
        return StringFormats.url();
    }

    public static StringSchema httpUrl() {
        return StringFormats.httpUrl();
    }

    public static StringSchema hostname() {
        return StringFormats.hostname();
    }

    public static StringSchema ipv4() {
        return StringFormats.ipv4();
    }

    public static StringSchema ipv6() {
        return StringFormats.ipv6();
    }

    public static StringSchema mac() {
        return StringFormats.mac();
    }

    public static StringSchema cidrv4() {
        return StringFormats.cidrv4();
    }

    public static StringSchema cidrv6() {
        return StringFormats.cidrv6();
    }

    public static StringSchema base64() {
        return StringFormats.base64();
    }

    public static StringSchema base64Url() {
        return StringFormats.base64Url();
    }

    public static StringSchema hex() {
        return StringFormats.hex();
    }

    public static StringSchema jwt() {
        return StringFormats.jwt();
    }

    public static StringSchema emoji() {
        return StringFormats.emoji();
    }

    public static StringSchema e164() {
        return StringFormats.e164();
    }

    public static StringSchema creditCard() {
        return StringFormats.creditCard();
    }

    public static StringSchema iban() {
        return StringFormats.iban();
    }

    public static StringSchema currencyCode() {
        return StringFormats.currencyCode();
    }

    public static StringSchema hash(HashAlgorithm alg, HashEncoding... enc) {
        return StringFormats.hash(alg, enc);
    }

    public static StringSchema stringFormat(String name, Predicate<String> check) {
        return StringFormats.stringFormat(name, check);
    }

    public static IsoNamespace iso() {
        return IsoNamespace.INSTANCE;
    }

    public static CoerceNamespace coerce() {
        return CoerceNamespace.INSTANCE;
    }

    // --- Enums & Collections ---

    // @spec REQ-COLL-001
    public static EnumSchema<String> enumeration(String... values) {
        return EnumSchema.ofStrings(values);
    }

    // @spec REQ-COLL-001
    public static EnumSchema<String> enumeration(List<String> values) {
        return EnumSchema.ofStrings(values);
    }

    // @spec REQ-COLL-001
    public static <E extends Enum<E>> EnumSchema<E> enumeration(Class<E> enumClass) {
        return EnumSchema.ofEnum(enumClass);
    }

    // @spec REQ-COLL-002
    public static <T> ArraySchema<T> array(Schema<T> element) {
        return new ArraySchema<>(element);
    }

    // @spec REQ-COLL-003
    public static TupleSchema tuple(AnySchema... items) {
        return new TupleSchema(items);
    }

    // @spec REQ-COLL-004
    public static <T> SetSchema<T> set(Schema<T> element) {
        return new SetSchema<>(element);
    }

    // @spec REQ-COLL-005
    public static <K, V> MapSchema<K, V> map(Schema<K> keySchema, Schema<V> valueSchema) {
        return new MapSchema<>(keySchema, valueSchema);
    }

    // --- Objects, Structs & Records ---

    // @spec REQ-OBJ-001
    public static ObjectSchema object(Consumer<ObjectSchema.ObjectBuilder> build) {
        return ObjectSchema.create(build);
    }

    // @spec REQ-OBJ-001
    public static ObjectSchema strictObject(Consumer<ObjectSchema.ObjectBuilder> build) {
        return ObjectSchema.create(build, UnknownKeysMode.STRICT);
    }

    // @spec REQ-OBJ-001
    public static ObjectSchema looseObject(Consumer<ObjectSchema.ObjectBuilder> build) {
        return ObjectSchema.create(build, UnknownKeysMode.LOOSE);
    }

    // @spec REQ-OBJ-004
    public static <T extends Record> StructSchema<T> struct(
            Class<T> recordClass,
            Consumer<StructSchema.RecordBuilder<T>> build
    ) {
        return StructSchema.forRecord(recordClass, build);
    }

    // @spec REQ-OBJ-005
    public static <T> StructSchema<T> struct(
            Supplier<T> factory,
            Consumer<StructSchema.PojoBuilder<T>> build
    ) {
        return StructSchema.forPojo(factory, build);
    }

    // @spec REQ-OBJ-008
    public static <K, V> RecordSchema<K, V> record(Schema<K> keySchema, Schema<V> valueSchema) {
        return RecordSchema.create(keySchema, valueSchema);
    }

    // @spec REQ-OBJ-008
    public static <K, V> RecordSchema<K, V> partialRecord(Schema<K> keySchema, Schema<V> valueSchema) {
        return RecordSchema.partial(keySchema, valueSchema);
    }

    // @spec REQ-OBJ-008
    public static <K, V> RecordSchema<K, V> looseRecord(Schema<K> keySchema, Schema<V> valueSchema) {
        return RecordSchema.loose(keySchema, valueSchema);
    }

    // --- Combinators & Recursion ---

    // @spec REQ-COMB-001
    public static UnionSchema union(AnySchema... options) {
        return UnionSchema.union(options);
    }

    // @spec REQ-COMB-003
    public static UnionSchema xor(AnySchema... options) {
        return UnionSchema.xor(options);
    }

    // @spec REQ-COMB-002
    public static UnionSchema discriminatedUnion(String discriminator, ObjectNode... options) {
        return UnionSchema.discriminatedUnion(discriminator, options);
    }

    // @spec REQ-COMB-004
    public static IntersectionSchema intersection(AnySchema left, AnySchema right) {
        return new IntersectionSchema(left, right);
    }

    // @spec REQ-COMB-005
    public static <T> LazySchema<T> lazy(Supplier<Schema<T>> supplier) {
        return new LazySchema<>(supplier);
    }

    // --- Refine Options, Pipelines & Codecs ---

    public static RefineOption refineMessage(String message) {
        return RefineOption.message(message);
    }

    public static RefineOption refineMessageFn(Function<ZodIssue, String> fn) {
        return RefineOption.messageFn(fn);
    }

    public static RefineOption refineCode(IssueCode code) {
        return RefineOption.code(code);
    }

    public static RefineOption refinePath(PathSegment... path) {
        return RefineOption.path(path);
    }

    public static RefineOption refinePath(String... propertyKeys) {
        return RefineOption.path(propertyKeys);
    }

    public static RefineOption refineAbort(boolean abort) {
        return RefineOption.abort(abort);
    }

    // @spec REQ-PIPE-004
    public static <T> PreprocessSchema<T> preprocess(Function<Object, Object> fn, Schema<T> schema) {
        return new PreprocessSchema<>(fn, schema);
    }

    // @spec REQ-PIPE-005
    public static <A, B> CodecSchema<A, B> codec(
            Schema<A> inSchema,
            Schema<B> outSchema,
            Function<A, B> decode,
            Function<B, A> encode
    ) {
        return new CodecSchema<>(inSchema, outSchema, decode, encode);
    }

    // @spec REQ-PIPE-009
    public static <A, B> CodecSchema<B, A> invertCodec(CodecSchema<A, B> codec) {
        return codec.invert();
    }

    // @spec REQ-PIPE-006
    public static CodecSchema<String, Boolean> stringBool() {
        return CodecRecipes.stringBool(StringBoolOptions.DEFAULT);
    }

    // @spec REQ-PIPE-006
    public static CodecSchema<String, Boolean> stringBool(StringBoolOptions options) {
        return CodecRecipes.stringBool(options);
    }

    // @spec REQ-PIPE-008
    public static CodecRecipes codecs() {
        return CodecRecipes.INSTANCE;
    }

    // --- Extras ---

    // @spec REQ-PIPE-009
    public static <T> ExtraSchemas.CustomSchema<T> custom(Class<T> type, Predicate<Object> predicate) {
        return new ExtraSchemas.CustomSchema<>(type, predicate, null);
    }

    // @spec REQ-PIPE-009
    public static <T> ExtraSchemas.CustomSchema<T> custom(Class<T> type, Predicate<Object> predicate, String message) {
        return new ExtraSchemas.CustomSchema<>(type, predicate, message);
    }

    // @spec REQ-PIPE-009
    public static ExtraSchemas.NanSchema nan() {
        return new ExtraSchemas.NanSchema();
    }

    // @spec REQ-PIPE-009
    public static ExtraSchemas.JsonValueSchema json() {
        return new ExtraSchemas.JsonValueSchema();
    }

    // @spec REQ-PIPE-009
    public static ExtraSchemas.SuccessSchema success(Schema<?> inner) {
        return new ExtraSchemas.SuccessSchema(inner);
    }

    // @spec REQ-PIPE-009
    public static StringSchema templateLiteral(Object... parts) {
        return ExtraSchemas.templateLiteral(parts);
    }

    // --- JSON Schema, OpenAPI & GraphQL Exporters / Importers ---

    // @spec REQ-EXP-001
    public static String toJsonSchema(AnySchema schema) {
        return JsonSchemaExporter.export(schema, JsonSchemaOptions.defaults());
    }

    // @spec REQ-EXP-001
    public static String toJsonSchema(AnySchema schema, JsonSchemaOptions options) {
        return JsonSchemaExporter.export(schema, options);
    }

    // @spec REQ-EXP-001
    public static String toOpenApiSchema(AnySchema schema) {
        return JsonSchemaExporter.export(schema, JsonSchemaOptions.target(JsonSchemaTarget.OPENAPI_3_1));
    }

    // @spec REQ-EXP-001
    public static String toOpenApiSchema(AnySchema schema, JsonSchemaOptions options) {
        JsonSchemaOptions base = options == null ? JsonSchemaOptions.defaults() : options;
        JsonSchemaOptions resolved = base.target() == JsonSchemaTarget.OPENAPI_3_0
                || base.target() == JsonSchemaTarget.OPENAPI_3_1
                ? base
                : base.withTarget(JsonSchemaTarget.OPENAPI_3_1);
        return JsonSchemaExporter.export(schema, resolved);
    }

    // @spec REQ-EXP-005
    public static Schema<?> fromJsonSchema(String json) {
        return JsonSchemaImporter.fromJsonSchema(json);
    }

    // @spec REQ-EXP-005
    public static Schema<?> fromJsonSchema(byte[] utf8Json) {
        return JsonSchemaImporter.fromJsonSchema(utf8Json);
    }

    // @spec REQ-GQL-001
    public static String toGraphQLSDL(AnySchema schema) {
        return GraphQLExporter.toSDL(schema, GraphQLOptions.defaults());
    }

    // @spec REQ-GQL-001
    public static String toGraphQLSDL(AnySchema schema, GraphQLOptions options) {
        return GraphQLExporter.toSDL(schema, options);
    }
}
