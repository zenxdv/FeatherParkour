package dev.featherparkour.presentation;

import java.util.Locale;
import java.util.Objects;

/** Formats elapsed parkour times using the configured token template. */
public final class TimeFormatter {
    /** Formats a non-negative duration in milliseconds. */
    public String format(final long elapsedMillis, final String template) {
        if (elapsedMillis < 0L) {
            throw new IllegalArgumentException("elapsedMillis must not be negative");
        }
        Objects.requireNonNull(template, "template");

        final long hours = elapsedMillis / 3_600_000L;
        final long totalMinutes = elapsedMillis / 60_000L;
        final long seconds = elapsedMillis / 1_000L % 60L;
        final long milliseconds = elapsedMillis % 1_000L;
        return template
                .replace("<hours>", Long.toString(hours))
                .replace("<minutes>", String.format(Locale.ROOT, "%02d", totalMinutes))
                .replace("<seconds>", String.format(Locale.ROOT, "%02d", seconds))
                .replace("<milliseconds>", String.format(Locale.ROOT, "%03d", milliseconds));
    }
}
