package dev.featherparkour.run;

/** Result of activating a finish trigger. */
public enum FinishStatus {
    FINISHED,
    CHECKPOINTS_MISSING,
    WRONG_COURSE,
    NO_ACTIVE_RUN
}
