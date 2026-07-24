package dev.featherparkour.run;

/** Result of activating a checkpoint during an active run. */
public enum CheckpointProgress {
    REACHED,
    ALREADY_REACHED,
    OUT_OF_ORDER,
    WRONG_COURSE,
    NO_ACTIVE_RUN
}
