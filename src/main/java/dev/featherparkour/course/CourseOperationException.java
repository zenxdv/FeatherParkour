package dev.featherparkour.course;

import java.util.Objects;

/** Domain-level failure returned by asynchronous course administration operations. */
public final class CourseOperationException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final CourseOperationReason reason;

    public CourseOperationException(
            final CourseOperationReason reason,
            final String message) {
        super(message);
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public CourseOperationException(
            final CourseOperationReason reason,
            final String message,
            final Throwable cause) {
        super(message, cause);
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public CourseOperationReason reason() {
        return this.reason;
    }
}
