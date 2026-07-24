package dev.featherparkour.config;

import java.util.Objects;

/** A complete configuration generation swapped atomically after validation. */
public record ConfigSnapshot(PluginConfig pluginConfig, LanguageBundle language) {
    public ConfigSnapshot {
        Objects.requireNonNull(pluginConfig, "pluginConfig");
        Objects.requireNonNull(language, "language");
    }
}
