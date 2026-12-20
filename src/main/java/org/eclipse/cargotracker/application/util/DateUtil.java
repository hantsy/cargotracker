package org.eclipse.cargotracker.application.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Locale;

/**
 * A few utilities for working with Date.
 */
public class DateUtil {
    // The wire format uses English AM/PM, independent of the server's default locale.
    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("M/d/uuuu h:m a", Locale.US).withResolverStyle(ResolverStyle.STRICT);

    private DateUtil() {
    }

    public static LocalDateTime toDateTime(String datetime) {
        return LocalDateTime.parse(datetime, DATE_TIME_FORMATTER);
    }

    public static String toString(LocalDateTime dateTime) {
        return dateTime.format(DATE_TIME_FORMATTER);
    }
}
