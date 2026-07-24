package dev.featherparkour.config;

import dev.featherparkour.course.FailBehavior;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Loads and validates FeatherParkour configuration files.
 *
 * <p>A reload is transactional: a candidate snapshot is fully parsed and validated before it
 * replaces the currently active snapshot.</p>
 */
public final class ConfigManager {
    private static final List<String> REQUIRED_MESSAGES = List.of(
            "prefix",
            "plugin.enabled",
            "plugin.disabled",
            "plugin.not-ready",
            "command.no-permission",
            "command.players-only",
            "command.reload-success",
            "command.reload-failed",
            "command.invalid-course-name",
            "command.invalid-setting-value",
            "command.course-exists",
            "command.course-not-found",
            "command.course-busy",
            "command.course-created",
            "command.course-deleted",
            "command.wrong-world",
            "command.pressure-plate-required",
            "command.trigger-conflict",
            "command.course-save-failed",
            "command.start-set",
            "command.finish-set",
            "command.checkpoint-added",
            "command.checkpoint-removed",
            "command.no-checkpoints",
            "command.leaderboard-created",
            "command.leaderboard-removed",
            "command.no-leaderboard",
            "command.setting-updated",
            "command.course-list-header",
            "command.course-list-entry",
            "command.course-list-empty",
            "command.course-info-header",
            "command.course-info-body",
            "command.stats-header",
            "command.stats-body",
            "command.hologram-status",
            "command.hologram-refresh-success",
            "command.hologram-refresh-failed",
            "run.course-incomplete",
            "run.started",
            "run.not-active",
            "run.restarted",
            "run.left",
            "run.checkpoint",
            "run.checkpoint-out-of-order",
            "run.finish-missing-checkpoints",
            "run.finished",
            "run.fail-ended",
            "run.fail-recovered",
            "run.teleport-failed",
            "run.world-changed",
            "run.ended-on-death",
            "run.course-changed",
            "run.integrity-ended",
            "run.integrity-start-blocked",
            "record.first",
            "record.improved",
            "record.course-record",
            "record.unchanged",
            "record.save-failed",
            "leaderboard.header",
            "leaderboard.entry",
            "leaderboard.empty",
            "leaderboard.query-failed",
            "integrity.staff-notification");

    private static final List<String> REQUIRED_MESSAGE_LISTS = List.of("command.help");

    private final JavaPlugin plugin;
    private final MiniMessage miniMessage;
    private final AtomicReference<ConfigSnapshot> current = new AtomicReference<>();

    public ConfigManager(final JavaPlugin plugin, final MiniMessage miniMessage) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.miniMessage = Objects.requireNonNull(miniMessage, "miniMessage");
    }

    /** Creates missing defaults and loads the initial configuration snapshot. */
    public void initialize() throws ConfigValidationException {
        ensureDefaultsExist();
        mergeMissingDefaults("config.yml");
        mergeMissingDefaults("lang.yml");
        this.current.set(loadCandidate());
    }

    /** Reloads both YAML files and atomically swaps them on successful validation. */
    public void reload() throws ConfigValidationException {
        this.current.set(loadCandidate());
    }

    /** Returns the active snapshot. */
    public ConfigSnapshot snapshot() {
        final ConfigSnapshot snapshot = this.current.get();
        if (snapshot == null) {
            throw new IllegalStateException("Configuration has not been initialized");
        }
        return snapshot;
    }

    private void ensureDefaultsExist() {
        if (!this.plugin.getDataFolder().exists() && !this.plugin.getDataFolder().mkdirs()) {
            throw new IllegalStateException(
                    "Could not create plugin data directory: " + this.plugin.getDataFolder());
        }
        saveIfMissing("config.yml");
        saveIfMissing("lang.yml");
    }

    private void saveIfMissing(final String resourceName) {
        final File destination = new File(this.plugin.getDataFolder(), resourceName);
        if (!destination.isFile()) {
            this.plugin.saveResource(resourceName, false);
        }
    }

    private void mergeMissingDefaults(final String resourceName) {
        final File destination = new File(this.plugin.getDataFolder(), resourceName);
        try (InputStream resource = this.plugin.getResource(resourceName)) {
            if (resource == null) {
                throw new IllegalStateException("Missing bundled resource: " + resourceName);
            }
            final YamlConfiguration user = YamlConfiguration.loadConfiguration(destination);
            final YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(resource, StandardCharsets.UTF_8));
            final boolean hasMissingValues = defaults.getKeys(true).stream()
                    .filter(path -> !defaults.isConfigurationSection(path))
                    .anyMatch(path -> !user.contains(path));
            if (!hasMissingValues) {
                return;
            }
            user.setDefaults(defaults);
            user.options().copyDefaults(true);
            user.save(destination);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not merge missing defaults into " + resourceName,
                    exception);
        }
    }

    private ConfigSnapshot loadCandidate() throws ConfigValidationException {
        try {
            final YamlConfiguration config = loadYaml("config.yml");
            final YamlConfiguration language = loadYaml("lang.yml");
            final PluginConfig pluginConfig = parsePluginConfig(config);
            final LanguageBundle languageBundle = parseLanguage(language);
            validateMiniMessage(pluginConfig, languageBundle);
            return new ConfigSnapshot(pluginConfig, languageBundle);
        } catch (RuntimeException exception) {
            throw new ConfigValidationException(exception.getMessage(), exception);
        }
    }

    private YamlConfiguration loadYaml(final String fileName) throws ConfigValidationException {
        final File file = new File(this.plugin.getDataFolder(), fileName);
        final YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
            return yaml;
        } catch (Exception exception) {
            throw new ConfigValidationException("Could not load " + fileName, exception);
        }
    }

    private PluginConfig parsePluginConfig(final YamlConfiguration yaml) {
        final EffectSettings checkpointEffects = new EffectSettings(
                yaml.getBoolean("checkpoint.particles.enabled", true),
                requireString(yaml, "checkpoint.particles.type"),
                yaml.getInt("checkpoint.particles.count", 8),
                yaml.getBoolean("checkpoint.sound.enabled", true),
                requireString(yaml, "checkpoint.sound.type"),
                (float) yaml.getDouble("checkpoint.sound.volume", 0.7D),
                (float) yaml.getDouble("checkpoint.sound.pitch", 1.5D));

        final LeaderboardSettings leaderboard = new LeaderboardSettings(
                yaml.getInt("leaderboard.size", 10),
                yaml.getBoolean("leaderboard.hologram.enabled", true),
                requireString(yaml, "leaderboard.hologram.title"),
                requireString(yaml, "leaderboard.hologram.entry"),
                requireString(yaml, "leaderboard.hologram.empty"),
                yaml.getBoolean("leaderboard.hologram.text-shadow", true),
                yaml.getBoolean("leaderboard.hologram.see-through", false));

        final HudSettings hud = new HudSettings(
                yaml.getBoolean("cosmetics.hud.enabled", true),
                yaml.getInt("cosmetics.hud.update-interval-ticks", 2),
                yaml.getBoolean("cosmetics.hud.clear-on-end", true),
                requireString(yaml, "cosmetics.hud.action-bar"));
        final CosmeticSettings cosmetics = new CosmeticSettings(
                hud,
                parseCue(yaml, "cosmetics.start"),
                parseCue(yaml, "cosmetics.finish"),
                parseCue(yaml, "cosmetics.fail"));
        final IntegritySettings integrity = new IntegritySettings(
                yaml.getBoolean("integrity.enabled", true),
                yaml.getBoolean("integrity.cancel-creative-or-spectator", true),
                yaml.getBoolean("integrity.cancel-flight", true),
                yaml.getBoolean("integrity.cancel-external-teleport", true),
                yaml.getBoolean("integrity.cancel-vehicle", true),
                yaml.getBoolean("integrity.cancel-elytra", true),
                yaml.getDouble("integrity.maximum-move-distance", 12.0D),
                yaml.getInt("integrity.movement-strikes", 2),
                yaml.getBoolean("integrity.notify-staff", true));

        return new PluginConfig(
                leaderboard,
                yaml.getDouble("fail.default-offset", 10.0D),
                yaml.getBoolean("fail.recovery-enabled", true),
                yaml.getBoolean("fail.reset-timer", false),
                FailBehavior.parse(requireString(yaml, "fail.behavior")),
                yaml.getBoolean("teleport.preserve-velocity", false),
                integrity,
                checkpointEffects,
                cosmetics,
                requireString(yaml, "formatting.time"));
    }

    private CueSettings parseCue(final YamlConfiguration yaml, final String path) {
        return new CueSettings(
                yaml.getBoolean(path + ".enabled", true),
                yaml.getBoolean(path + ".sound.enabled", true),
                requireString(yaml, path + ".sound.type"),
                (float) yaml.getDouble(path + ".sound.volume", 0.8D),
                (float) yaml.getDouble(path + ".sound.pitch", 1.0D),
                yaml.getBoolean(path + ".particles.enabled", true),
                requireString(yaml, path + ".particles.type"),
                yaml.getInt(path + ".particles.count", 12),
                yaml.getBoolean(path + ".title.enabled", false),
                yaml.getString(path + ".title.title", ""),
                yaml.getString(path + ".title.subtitle", ""),
                yaml.getInt(path + ".title.fade-in", 5),
                yaml.getInt(path + ".title.stay", 25),
                yaml.getInt(path + ".title.fade-out", 10));
    }

    private LanguageBundle parseLanguage(final YamlConfiguration yaml) {
        final Map<String, String> messages = new HashMap<>();
        for (final String key : REQUIRED_MESSAGES) {
            messages.put(key, requireString(yaml, key));
        }

        final Map<String, List<String>> messageLists = new HashMap<>();
        for (final String key : REQUIRED_MESSAGE_LISTS) {
            final List<String> values = yaml.getStringList(key);
            if (values.isEmpty()) {
                throw new IllegalArgumentException("Missing or empty language list: " + key);
            }
            messageLists.put(key, values);
        }
        return new LanguageBundle(messages, messageLists);
    }

    private void validateMiniMessage(
            final PluginConfig pluginConfig,
            final LanguageBundle language) {
        this.miniMessage.deserialize(pluginConfig.leaderboard().hologramTitle());
        this.miniMessage.deserialize(pluginConfig.leaderboard().hologramEntry());
        this.miniMessage.deserialize(pluginConfig.leaderboard().hologramEmpty());
        this.miniMessage.deserialize(pluginConfig.cosmetics().hud().actionBarFormat());
        validateCue(pluginConfig.cosmetics().start());
        validateCue(pluginConfig.cosmetics().finish());
        validateCue(pluginConfig.cosmetics().fail());
        for (final String value : language.messages().values()) {
            this.miniMessage.deserialize(value);
        }
        for (final List<String> values : language.messageLists().values()) {
            for (final String value : values) {
                this.miniMessage.deserialize(value);
            }
        }
    }

    private void validateCue(final CueSettings cue) {
        if (cue.titleEnabled()) {
            this.miniMessage.deserialize(cue.title());
            this.miniMessage.deserialize(cue.subtitle());
        }
    }

    private static String requireString(final YamlConfiguration yaml, final String path) {
        final String value = yaml.getString(path);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing or blank configuration value: " + path);
        }
        return value;
    }
}
