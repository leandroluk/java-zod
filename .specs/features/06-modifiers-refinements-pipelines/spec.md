# Spec: 06 — Modifiers, Refinements, Pipelines & Codecs

## Summary
Implements Milestone 5 (`M5-modifiers-pipelines`):
1. Refinements on `Schema<T>`: `.check(fn)`, `.refine(pred, opts...)`, `.superRefine(fn)`, `.refineCtx((opts, val) -> ...)`.
2. Transforms & Pipelines: `.transform(fn)`, `.pipe(next)`, `Z.preprocess(fn, schema)`.
3. Bidirectional Codecs: `Z.codec(in, out, decode, encode)` (`CodecSchema<A, B>`), `.encode(B)`, `Z.invertCodec(codec)`, `Z.stringBool(opts...)`, and `Z.codecs()` (`jsonString`, `base64Bytes`, `stringInt`, `stringNumber`, `epochDate`).
4. Extras & 5-level Error Precedence: `Z.custom(...)`, `Z.nan()`, `Z.json()`, `Z.success(...)`, `Z.templateLiteral(...)`, `NumberSchema.step()`/`safe()`/`finite()`, and verified error override precedence.

## Requirements
- REQ-PIPE-001: Presence/fallback wrappers (`OptionalSchema`, `NullableSchema`, `NullishSchema`, `DefaultSchema`, `PrefaultSchema`, `CatchSchema`, `ReadonlySchema`) integrated with `Schema<T>`.
- REQ-PIPE-002: All wrapper and pipeline schemas implement `Schema<T>` and expose `.meta()`, `.error()`, `.errorFn()`.
- REQ-PIPE-003: `.check`, `.refine`, `.superRefine`, `.refineCtx` (receives active `ParseOptions` and checks cancellation).
- REQ-PIPE-004: `.transform`, `.pipe`, `Z.preprocess`. Transform exceptions become `CUSTOM` issues.
- REQ-PIPE-005: `Z.codec` supporting `parse`/`decodeValue` and `encode` (validating `B` against `outSchema`, encoding `B -> A`, validating `A` against `inSchema`). One-way steps throw `ZodEncodeException`. `Z.invertCodec` swaps decode/encode.
- REQ-PIPE-006: `Z.stringBool` with `truthy`, `falsy`, and `caseSensitive` options, emitting the first truthy/falsy string on `encode`.
- REQ-PIPE-007: 5-level error precedence verified: (1) check-level `CheckOption`, (2) schema-level `.error/.errorFn`, (3) per-parse `ParseOptions.errorMapper`, (4) global `Z.config().useError(...)`, (5) active `Locale`.
- REQ-PIPE-008: `Z.codecs()` recipes (`jsonString`, `base64Bytes`, `stringInt`, `stringNumber`, `epochDate`) backed by zero-dependency `JsonWriter`.
- REQ-PIPE-009: Extras (`custom`, `nan`, `json`, `success`, `templateLiteral`, `step`, `safe`, `finite`) and thread-safe execution.

## Affected Components
- `RefineOption.java`, `RefineContext.java`, `StringBoolOptions.java`, `ZodEncodeException.java`
- `json/JsonWriter.java`
- `schema/RefinedSchema.java`, `TransformSchema.java`, `PipeSchema.java`, `PreprocessSchema.java`, `CodecSchema.java`, `CodecRecipes.java`, `ExtraSchemas.java`
- `Schema.java`, `NumberSchema.java`, `Z.java`

## Open Questions
- None.
