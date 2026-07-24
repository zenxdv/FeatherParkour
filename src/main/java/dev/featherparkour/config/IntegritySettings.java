package dev.featherparkour.config;

/** Conservative active-attempt integrity settings. */
public record IntegritySettings(
        boolean enabled,
        boolean cancelCreativeOrSpectator,
        boolean cancelFlight,
        boolean cancelExternalTeleport,
        boolean cancelVehicle,
        boolean cancelElytra,
        double maximumMoveDistance,
        int movementStrikes,
        boolean notifyStaff) {

    public IntegritySettings {
        if (!Double.isFinite(maximumMoveDistance)
                || maximumMoveDistance < 2.0D
                || maximumMoveDistance > 128.0D) {
            throw new IllegalArgumentException(
                    "maximumMoveDistance must be between 2 and 128");
        }
        if (movementStrikes < 1 || movementStrikes > 10) {
            throw new IllegalArgumentException("movementStrikes must be between 1 and 10");
        }
    }
}
