package io.github.leandroluk.zod.schema;

import io.github.leandroluk.zod.IsoDateTimeOptions;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/**
 * ISO 8601 date, time, datetime, and duration validators accessed via {@code Z.iso()}.
 */
// @spec REQ-PRIM-006
public final class IsoNamespace {
    public static final IsoNamespace INSTANCE = new IsoNamespace();

    private static final Pattern ISO_DATE_REGEX = Pattern.compile("^\\d{4}-(?:0[1-9]|1[0-2])-(?:0[1-9]|[12]\\d|3[01])$");
    private static final Pattern ISO_TIME_REGEX = Pattern.compile(
            "^(?:[01]\\d|2[0-3]):[0-5]\\d:[0-5]\\d(?:\\.\\d+)?(?:Z|[+-](?:[01]\\d|2[0-3]):[0-5]\\d)?$"
    );
    private static final Pattern ISO_DURATION_REGEX = Pattern.compile(
            "^P(?:\\d+W|(?=\\d|T\\d)(?:\\d+Y)?(?:\\d+M)?(?:\\d+D)?(?:T(?=\\d)(?:\\d+H)?(?:\\d+M)?(?:\\d+(?:\\.\\d+)?S)?)?)$"
    );

    private IsoNamespace() {}

    // @spec REQ-PRIM-006
    public StringSchema date() {
        return new StringSchema().withCustomCheck("iso_date", s -> {
            if (!ISO_DATE_REGEX.matcher(s).matches()) {
                return false;
            }
            try {
                LocalDate.parse(s);
                return true;
            } catch (DateTimeParseException e) {
                return false;
            }
        });
    }

    // @spec REQ-PRIM-006
    public StringSchema time() {
        return new StringSchema().withCustomCheck("iso_time", s -> ISO_TIME_REGEX.matcher(s).matches());
    }

    // @spec REQ-PRIM-006
    public StringSchema dateTime() {
        return dateTime(IsoDateTimeOptions.DEFAULT);
    }

    // @spec REQ-PRIM-006
    public StringSchema dateTime(IsoDateTimeOptions options) {
        IsoDateTimeOptions opts = options == null ? IsoDateTimeOptions.DEFAULT : options;
        return new StringSchema().withCustomCheck("iso_datetime", s -> {
            if (!s.contains("T")) {
                return false;
            }
            if (opts.precision() >= 0) {
                int dot = s.indexOf('.');
                if (opts.precision() == 0) {
                    if (dot >= 0) {
                        return false;
                    }
                } else {
                    if (dot < 0) {
                        return false;
                    }
                    int end = dot + 1;
                    while (end < s.length() && Character.isDigit(s.charAt(end))) {
                        end++;
                    }
                    if (end - (dot + 1) != opts.precision()) {
                        return false;
                    }
                }
            }
            try {
                OffsetDateTime.parse(s);
                // Without the offset option only the "Z" designator is allowed (Zod v4 semantics).
                return opts.offset() || s.endsWith("Z");
            } catch (DateTimeParseException e) {
                if (opts.local()) {
                    try {
                        LocalDateTime.parse(s);
                        return true;
                    } catch (DateTimeParseException ignored) {
                        return false;
                    }
                }
                return false;
            }
        });
    }

    // @spec REQ-PRIM-006
    public StringSchema duration() {
        return new StringSchema().withCustomCheck("iso_duration", s -> {
            if (s.length() <= 1 || "PT".equals(s)) {
                return false;
            }
            return ISO_DURATION_REGEX.matcher(s).matches();
        });
    }
}
