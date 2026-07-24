package dev.featherparkour.course;

import java.util.Locale;
import java.util.Objects;

/** Defines what happens when an active runner falls below a course's fail height. */
public enum FailBehavior {
    LATEST_CHECKPOINT,
    COURSE_START,
    END_ATTEMPT,
    NONE;

    /** Parses a human-friendly configuration or database value. */
    public static FailBehavior parse(final String value) {
        Objects.requireNonNull(value, "value");
        return valueOf(value.trim().replace('-', '_').toUpperCase(Locale.ROOT));
    }
}
