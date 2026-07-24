package dev.featherparkour.command;

import dev.featherparkour.course.BlockPosition;
import dev.featherparkour.course.Position;
import dev.featherparkour.course.TriggerPoint;
import java.util.Optional;
import org.bukkit.Location;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;

/** Selects only an existing pressure plate without placing or modifying any block. */
public final class AdminBlockSelector {
    private static final int TARGET_DISTANCE = 5;
    private static final double REMOTE_RETURN_OFFSET = 0.125D;

    /** Selects a plate at the player's feet, below them, or in their line of sight. */
    public Optional<PressurePlateSelection> select(final Player player) {
        final Location playerLocation = player.getLocation();
        final Block feet = playerLocation.getBlock();
        if (isPressurePlate(feet)) {
            return Optional.of(selection(feet, toPosition(playerLocation)));
        }

        final Block below = feet.getRelative(BlockFace.DOWN);
        if (isPressurePlate(below)) {
            return Optional.of(selection(below, toPosition(playerLocation)));
        }

        final Block targeted = player.getTargetBlockExact(TARGET_DISTANCE);
        if (targeted == null || !isPressurePlate(targeted)) {
            return Optional.empty();
        }
        return Optional.of(selection(targeted, centeredReturnPosition(targeted, playerLocation)));
    }

    private static boolean isPressurePlate(final Block block) {
        return Tag.PRESSURE_PLATES.isTagged(block.getType());
    }

    private static PressurePlateSelection selection(
            final Block block,
            final Position returnPosition) {
        return new PressurePlateSelection(
                block,
                new TriggerPoint(toBlockPosition(block), returnPosition));
    }

    private static BlockPosition toBlockPosition(final Block block) {
        return new BlockPosition(block.getX(), block.getY(), block.getZ());
    }

    private static Position centeredReturnPosition(
            final Block block,
            final Location playerLocation) {
        return new Position(
                block.getX() + 0.5D,
                block.getY() + REMOTE_RETURN_OFFSET,
                block.getZ() + 0.5D,
                playerLocation.getYaw(),
                playerLocation.getPitch());
    }

    private static Position toPosition(final Location location) {
        return new Position(
                location.getX(),
                location.getY(),
                location.getZ(),
                location.getYaw(),
                location.getPitch());
    }

    /** Selected Bukkit block plus its persistent trigger and recovery representation. */
    public record PressurePlateSelection(Block block, TriggerPoint point) {
    }
}
