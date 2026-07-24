package dev.featherparkour.course;

import java.util.UUID;

/** Receives successful course changes on Paper's primary thread. */
@FunctionalInterface
public interface CourseChangeListener {
    /** Called after an existing course is updated or deleted. */
    void courseChanged(UUID courseId);
}
