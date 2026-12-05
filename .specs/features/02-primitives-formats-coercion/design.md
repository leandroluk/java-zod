# Design: 02 — Primitives, Top-Level String Formats, Numbers & Coercion

## Architecture Overview
Each M2 schema extends `BaseSchema<T>` in `com.github.leandroluk.zod.schema`, wrapping a dedicated `Node` implementation with an explicit `NodeKind` (`STRING`, `NUMBER`, `BIG_INT`, `BOOLEAN`, `DATE`, `BYTES`, `LITERAL`, etc.) and exposing metadata/constraint accessors needed later by JSON Schema and GraphQL exporters.

## Dependency Paths
- `REQ-PRIM-002..006` → `StringSchema` → `StringFormats` / `IsoNamespace` → `Z`
- `REQ-PRIM-007` → `NumberSchema<T>` / `BigIntSchema` / `BigDecimalSchema` → `JsonNumber`
- `REQ-PRIM-001` → `BooleanSchema` / `NullSchema` / `AnyPrimitiveSchema` / `NeverSchema` / `DateSchema` / `BytesSchema` / `LiteralSchema<T>`
- `REQ-PRIM-008` → `CoerceNamespace` → wraps `StringSchema`, `BooleanSchema`, `NumberSchema`, `BigIntSchema`, `DateSchema`

## Key Design Decisions
1. **CheckOption per-check overrides**: `CheckOption` encapsulates `ErrorOverride` (`message`, `messageFn`, `abort`). `ParseContext` tracks active `checkErr` during individual check execution so check-level error messages outrank schema-level `.error(...)` and global locales.
2. **Exact Numeric Conversion**: `NumberSchema<T>` uses a `NumberKind` descriptor (`BYTE`, `SHORT`, `INT`, `LONG`, `FLOAT`, `DOUBLE`) specifying exact bounds, integral checks, and `JsonNumber` parsing. `Long` checks `BigDecimal`/`BigInteger` bounds (`[Long.MIN_VALUE, Long.MAX_VALUE]`) and explicitly treats `double` `2^63` (`9223372036854775808.0`) as `TOO_BIG` while `-2^63` (`-9223372036854775808.0`) converts cleanly.
3. **Pure JDK Network Validation**: IPv4/IPv6/CIDR validation parses octets/hex groups purely in memory (never calling `InetAddress.getByName` on hostnames to avoid blocking DNS lookups).
4. **Coercion Retention**: Coercing nodes wrap the validation `Node`, and cloning (`min`, `max`, `meta`, etc.) preserves the coercion wrapper automatically so chained calls like `Z.coerce().string().min(3)` keep coercion active.

## Risks
- `NumberSchema` `double`-to-`long` boundary cases (`2^63` vs `-2^63`) must be tested explicitly because `(long) 9223372036854775808.0` saturates to `Long.MAX_VALUE` in Java.
