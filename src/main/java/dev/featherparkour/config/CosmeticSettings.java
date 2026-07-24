package dev.featherparkour.config;

import java.util.Objects;

/** Immutable collection of active-run cosmetic settings. */
public record CosmeticSettings(
        HudSettings hud,
        CueSettings start,
        CueSettings finish,
        CueSettings fail) {

    public CosmeticSettings {
        Objects.requireNonNull(hud, "hud");
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(finish, "finish");
        Objects.requireNonNull(fail, "fail");
    }
}
