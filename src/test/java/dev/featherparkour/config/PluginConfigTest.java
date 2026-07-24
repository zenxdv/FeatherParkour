package dev.featherparkour.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.featherparkour.course.FailBehavior;
import dev.featherparkour.course.TeleportBehavior;
import org.junit.jupiter.api.Test;

final class PluginConfigTest {
    private static final LeaderboardSettings LEADERBOARD = new LeaderboardSettings(
            10,
            true,
            "<gold><course></gold>",
            "<rank>. <player> <time>",
            "No records",
            true,
            false);
    private static final EffectSettings EFFECTS = new EffectSettings(
            true,
            "minecraft:happy_villager",
            8,
            true,
            "minecraft:block.note_block.pling",
            0.7F,
            1.5F);
    private static final IntegritySettings INTEGRITY = new IntegritySettings(
            true,
            true,
            true,
            true,
            true,
            true,
            12.0D,
            2,
            true);
    private static final CueSettings CUE = new CueSettings(
            true,
            true,
            "minecraft:block.note_block.chime",
            0.8F,
            1.0F,
            true,
            "minecraft:cloud",
            10,
            true,
            "<aqua>GO!</aqua>",
            "<course>",
            2,
            15,
            5);
    private static final CosmeticSettings COSMETICS = new CosmeticSettings(
            new HudSettings(true, 2, true, "<course> <time>"),
            CUE,
            CUE,
            CUE);

    @Test
    void acceptsProductionDefaults() {
        final PluginConfig config = validConfig(LEADERBOARD, 10.0D);

        assertEquals(10, config.leaderboardSize());
        assertTrue(config.defaultCourseSettings().integrityEnabled());
        assertEquals(
                TeleportBehavior.RESET_VELOCITY,
                config.defaultCourseSettings().teleportBehavior());
    }

    @Test
    void rejectsExcessiveLeaderboardSizes() {
        assertThrows(
                IllegalArgumentException.class,
                () -> validConfig(
                        new LeaderboardSettings(
                                101,
                                true,
                                "title",
                                "entry",
                                "empty",
                                true,
                                false),
                        10.0D));
    }

    @Test
    void rejectsInvalidDefaultFailOffset() {
        assertThrows(
                IllegalArgumentException.class,
                () -> validConfig(LEADERBOARD, 0.0D));
    }

    @Test
    void parsesYamlStyleFailBehaviors() {
        assertEquals(FailBehavior.LATEST_CHECKPOINT, FailBehavior.parse("latest-checkpoint"));
        assertEquals(FailBehavior.END_ATTEMPT, FailBehavior.parse("end-attempt"));
    }

    private static PluginConfig validConfig(
            final LeaderboardSettings leaderboard,
            final double failOffset) {
        return new PluginConfig(
                leaderboard,
                failOffset,
                true,
                false,
                FailBehavior.LATEST_CHECKPOINT,
                false,
                INTEGRITY,
                EFFECTS,
                COSMETICS,
                "<minutes>:<seconds>.<milliseconds>");
    }
}
