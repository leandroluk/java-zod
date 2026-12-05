package com.github.leandroluk.zod;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * Immutable configuration options for JSON Schema and OpenAPI schema generation.
 */
// @spec REQ-EXP-001
// @spec REQ-EXP-003
// @spec REQ-EXP-004
public final class JsonSchemaOptions {

    public enum SchemaIO {
        OUTPUT,
        INPUT
    }

    public enum UnrepresentablePolicy {
        THROW,
        ANY
    }

    public enum CyclesPolicy {
        REF,
        THROW
    }

    public enum ReusedPolicy {
        INLINE,
        REF
    }

    @FunctionalInterface
    public interface UnrepresentableHandler {
        Map<String, Object> handle(AnySchema schema, String path, String reason);
    }

    @FunctionalInterface
    public interface OverrideHook {
        void apply(AnySchema schema, String path, Map<String, Object> jsonSchema);
    }

    private static final JsonSchemaOptions DEFAULTS = new JsonSchemaOptions(
            JsonSchemaTarget.DRAFT_2020_12,
            SchemaIO.OUTPUT,
            UnrepresentablePolicy.THROW,
            null,
            CyclesPolicy.REF,
            ReusedPolicy.INLINE,
            null,
            null,
            null
    );

    private final JsonSchemaTarget target;
    private final SchemaIO io;
    private final UnrepresentablePolicy unrepresentable;
    private final UnrepresentableHandler unrepresentableHandler;
    private final CyclesPolicy cycles;
    private final ReusedPolicy reused;
    private final UnaryOperator<String> uriMapper;
    private final OverrideHook override;
    private final Function<AnySchema, Optional<Meta>> metadataProvider;

    private JsonSchemaOptions(
            JsonSchemaTarget target,
            SchemaIO io,
            UnrepresentablePolicy unrepresentable,
            UnrepresentableHandler unrepresentableHandler,
            CyclesPolicy cycles,
            ReusedPolicy reused,
            UnaryOperator<String> uriMapper,
            OverrideHook override,
            Function<AnySchema, Optional<Meta>> metadataProvider
    ) {
        this.target = target;
        this.io = io;
        this.unrepresentable = unrepresentable;
        this.unrepresentableHandler = unrepresentableHandler;
        this.cycles = cycles;
        this.reused = reused;
        this.uriMapper = uriMapper;
        this.override = override;
        this.metadataProvider = metadataProvider;
    }

    public static JsonSchemaOptions defaults() {
        return DEFAULTS;
    }

    public static JsonSchemaOptions target(JsonSchemaTarget target) {
        return DEFAULTS.withTarget(target);
    }

    public JsonSchemaOptions withTarget(JsonSchemaTarget target) {
        return new JsonSchemaOptions(Objects.requireNonNull(target, "target"), io, unrepresentable,
                unrepresentableHandler, cycles, reused, uriMapper, override, metadataProvider);
    }

    public JsonSchemaOptions withIO(SchemaIO io) {
        return new JsonSchemaOptions(target, Objects.requireNonNull(io, "io"), unrepresentable,
                unrepresentableHandler, cycles, reused, uriMapper, override, metadataProvider);
    }

    public JsonSchemaOptions withUnrepresentable(UnrepresentablePolicy policy) {
        return new JsonSchemaOptions(target, io, Objects.requireNonNull(policy, "policy"),
                null, cycles, reused, uriMapper, override, metadataProvider);
    }

    public JsonSchemaOptions withUnrepresentableHandler(UnrepresentableHandler handler) {
        return new JsonSchemaOptions(target, io, UnrepresentablePolicy.THROW,
                Objects.requireNonNull(handler, "handler"), cycles, reused, uriMapper, override, metadataProvider);
    }

    public JsonSchemaOptions withCycles(CyclesPolicy cycles) {
        return new JsonSchemaOptions(target, io, unrepresentable, unrepresentableHandler,
                Objects.requireNonNull(cycles, "cycles"), reused, uriMapper, override, metadataProvider);
    }

    public JsonSchemaOptions withReused(ReusedPolicy reused) {
        return new JsonSchemaOptions(target, io, unrepresentable, unrepresentableHandler,
                cycles, Objects.requireNonNull(reused, "reused"), uriMapper, override, metadataProvider);
    }

    public JsonSchemaOptions withUriMapper(UnaryOperator<String> uriMapper) {
        return new JsonSchemaOptions(target, io, unrepresentable, unrepresentableHandler,
                cycles, reused, uriMapper, override, metadataProvider);
    }

    public JsonSchemaOptions withOverride(OverrideHook override) {
        return new JsonSchemaOptions(target, io, unrepresentable, unrepresentableHandler,
                cycles, reused, uriMapper, override, metadataProvider);
    }

    public JsonSchemaOptions withMetadataProvider(Function<AnySchema, Optional<Meta>> metadataProvider) {
        return new JsonSchemaOptions(target, io, unrepresentable, unrepresentableHandler,
                cycles, reused, uriMapper, override, metadataProvider);
    }

    public JsonSchemaTarget target() {
        return target;
    }

    public SchemaIO io() {
        return io;
    }

    public UnrepresentablePolicy unrepresentable() {
        return unrepresentable;
    }

    public UnrepresentableHandler unrepresentableHandler() {
        return unrepresentableHandler;
    }

    public CyclesPolicy cycles() {
        return cycles;
    }

    public ReusedPolicy reused() {
        return reused;
    }

    public UnaryOperator<String> uriMapper() {
        return uriMapper;
    }

    public OverrideHook override() {
        return override;
    }

    public Function<AnySchema, Optional<Meta>> metadataProvider() {
        return metadataProvider;
    }
}
