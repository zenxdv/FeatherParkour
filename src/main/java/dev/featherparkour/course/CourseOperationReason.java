package dev.featherparkour.course;

/** Stable reason codes for rejected course administration operations. */
public enum CourseOperationReason {
    NOT_INITIALIZED,
    ALREADY_EXISTS,
    NOT_FOUND,
    BUSY,
    TRIGGER_CONFLICT,
    INVALID_COURSE
}
