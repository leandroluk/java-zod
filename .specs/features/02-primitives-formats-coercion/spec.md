# Spec: 02 — Primitives, Top-Level String Formats, Numbers & Coercion

## Summary
Implements Milestone 2 (`M2-primitives`):
1. Primitives: `Z.string()`, `Z.bool()`, `Z.nullValue()` / `Z.nullSchema()`, `Z.any()`, `Z.unknown()`, `Z.never()`, `Z.date()` (`Instant`), `Z.bytes()` (`byte[]`), `Z.literal(...)`.
2. `StringSchema` checks (chainable, immutable): `.min(n)`, `.max(n)`, `.length(n)`, `.nonEmpty()`, `.regex(...)`, `.includes(...)`, `.startsWith(...)`, `.endsWith(...)`, `.lowercase()`, `.uppercase()`; transforms: `.trim()`, `.toLowerCase()`, `.toUpperCase()`, `.slugify()`, `.normalize(...)`.
3. Top-level string formats on `Z`:
   - Identifiers: `uuid`, `uuidv4`, `uuidv6`, `uuidv7`, `guid`, `ulid`, `nanoid`, `cuid`, `cuid2`, `xid`, `ksuid`.
   - Web & network: `email`, `url`, `httpUrl`, `hostname`, `ipv4`, `ipv6`, `mac`, `cidrv4`, `cidrv6`.
   - Encoding & tokens: `base64`, `base64Url`, `hex`, `jwt`, `emoji`, `e164`, `creditCard`, `iban`, `currencyCode`, `hash`, `stringFormat`.
   - ISO namespace `Z.iso()`: `date()`, `time()`, `dateTime(...)`, `duration()`.
4. Numbers: `NumberSchema<T extends Number>` for `Z.number()` (`Double`), `Z.float64()` (`Double`), `Z.float32()` (`Float`), `Z.int8()` (`Byte`), `Z.int16()` (`Short`), `Z.int32()` / `Z.integer()` (`Integer`), `Z.int64()` (`Long`), plus `Z.bigInt()` (`BigInteger`) and `Z.bigDecimal()` (`BigDecimal`).
5. Numeric checks: `.gt`, `.gte`/`.min`, `.lt`, `.lte`/`.max`, `.positive()`, `.nonNegative()`, `.negative()`, `.nonPositive()`, `.multipleOf(...)`.
6. Coercion under `Z.coerce()`: `string()`, `bool()`, `number()`, `float64()`, `float32()`, `int32()`, `int64()`, `bigInt()`, `date()`.

## Requirements
- REQ-PRIM-001: Implement `BooleanSchema`, `NullSchema`, `AnyPrimitiveSchema`, `NeverSchema`, `DateSchema` (`Instant`, accepting `Instant`/`OffsetDateTime`/`ZonedDateTime`/`Date`/RFC-3339 strings, with `.min`/`.max`), `BytesSchema` (`byte[]`, accepting `byte[]` or base64 strings), and `LiteralSchema<T>` (single or multiple values; failure is `INVALID_VALUE` with `values`).
- REQ-PRIM-002: Implement `StringSchema` checks and transforms. Transforms run in order before checks; `.normalize()` uses `java.text.Normalizer` (JDK stdlib). All checks accept optional `CheckOption...` (`Z.message(...)`, `Z.messageFn(...)`, `Z.abort(...)`).
- REQ-PRIM-003: Implement identifier formats (`uuid`, `uuid_v4`, `uuid_v6`, `uuid_v7`, `guid`, `ulid`, `nanoid`, `cuid`, `cuid2`, `xid`, `ksuid`). Failure is `INVALID_FORMAT` with `format` set.
- REQ-PRIM-004: Implement network/web formats (`email`, `url`, `http_url`, `hostname`, `ipv4`, `ipv6`, `mac`, `cidrv4`, `cidrv6`) using pure JDK parsing (no DNS lookups).
- REQ-PRIM-005: Implement encoding/token formats (`base64`, `base64url`, `hex`, `jwt`, `emoji`, `e164`, `credit_card`, `iban`, `currency_code`, `hash`, `stringFormat`).
- REQ-PRIM-006: Implement `Z.iso()` namespace (`date`, `time`, `dateTime` with `IsoDateTimeOptions` precision/offset/local, `duration`).
- REQ-PRIM-007: Implement numeric constructors and checks. Integer kinds reject fractional inputs (`INVALID_TYPE`) and out-of-range inputs (`TOO_SMALL`/`TOO_BIG`, `origin: "number"`). `int64`, `bigInt`, and `bigDecimal` preserve precision from `JsonNumber` without passing through `double`. Reject `NaN` and `±Infinity`. `multipleOf` failure is `NOT_MULTIPLE_OF`.
- REQ-PRIM-008: Implement `Z.coerce()` namespace (`string`, `bool`, `number`, `float64`, `float32`, `int32`, `int64`, `bigInt`, `date`) running coercion before validation.
- REQ-PRIM-009: Every M2 concrete schema carries `.meta(...)`, `.error(...)`, `.errorFn(...)` (copy-on-write, preserving immutability).

## Affected Components
- `CheckOption.java`, `HashAlgorithm.java`, `HashEncoding.java`, `IsoDateTimeOptions.java`
- `schema/StringSchema.java`, `schema/StringFormats.java`, `schema/IsoNamespace.java`
- `schema/NumberSchema.java`, `schema/BigIntSchema.java`, `schema/BigDecimalSchema.java`
- `schema/BooleanSchema.java`, `schema/NullSchema.java`, `schema/AnyPrimitiveSchema.java`, `schema/NeverSchema.java`, `schema/DateSchema.java`, `schema/BytesSchema.java`, `schema/LiteralSchema.java`, `schema/CoerceNamespace.java`
- `Z.java`

## Out of Scope
- Collection schemas (`Array`, `Tuple`, `Set`, `Map`) — Milestone 3.
- Wrapper modifiers (`.optional()`, `.nullable()`, `.nullish()`, `.defaultValue()`) — Milestone 5.

## Open Questions
- None.
