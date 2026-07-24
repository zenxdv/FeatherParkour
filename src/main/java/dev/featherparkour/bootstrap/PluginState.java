package dev.featherparkour.bootstrap;

/** Represents the current lifecycle state of FeatherParkour. */
public enum PluginState {
    NEW,
    STARTING,
    READY,
    FAILED,
    STOPPING,
    STOPPED
}
