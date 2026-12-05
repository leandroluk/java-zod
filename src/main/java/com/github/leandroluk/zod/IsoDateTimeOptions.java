package com.github.leandroluk.zod;

/**
 * Options for {@link com.github.leandroluk.zod.schema.IsoNamespace#dateTime(IsoDateTimeOptions)}.
 *
 * @param offset    whether timezone offset (or Z) is allowed/required
 * @param local     whether local datetime without timezone offset is accepted
 * @param precision required sub-second fractional digits ({@code -1} means any)
 */
// @spec REQ-PRIM-006
public record IsoDateTimeOptions(boolean offset, boolean local, int precision) {
    public static final IsoDateTimeOptions DEFAULT = new IsoDateTimeOptions(true, false, -1);

    public static IsoDateTimeOptions of() {
        return DEFAULT;
    }

    public IsoDateTimeOptions withOffset(boolean offset) {
        return new IsoDateTimeOptions(offset, local, precision);
    }

    public IsoDateTimeOptions withLocal(boolean local) {
        return new IsoDateTimeOptions(offset, local, precision);
    }

    public IsoDateTimeOptions withPrecision(int precision) {
        return new IsoDateTimeOptions(offset, local, precision);
    }
}
